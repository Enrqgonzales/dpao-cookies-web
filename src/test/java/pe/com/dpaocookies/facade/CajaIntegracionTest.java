package pe.com.dpaocookies.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import pe.com.dpaocookies.dao.CajaDAO;
import pe.com.dpaocookies.dto.CajaDiaDTO;
import pe.com.dpaocookies.dto.CierreDTO;
import pe.com.dpaocookies.dto.ResumenSemanaDTO;
import pe.com.dpaocookies.dto.SolicitudCierreDTO;
import pe.com.dpaocookies.dto.SolicitudVentaDTO;
import pe.com.dpaocookies.dto.VentaDTO;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.StockInsuficienteException;
import pe.com.dpaocookies.support.BaseDatosPrueba;

/**
 * Caja con JPA/Hibernate contra MySQL real: cada venta descuenta stock y deja su movimiento en el
 * Kardex en la misma transacción; el cierre se guarda con su detalle y no se repite.
 */
@EnabledIfEnvironmentVariable(named = "DPAO_JDBC_TEST", matches = "true")
class CajaIntegracionTest {

    private static final String PLAZA = "Plaza Mayor";
    private static final LocalDate DIA = LocalDate.of(2026, 12, 2);
    private static int secuencia;
    private final CajaFacade facade = new CajaFacade(new CajaDAO(), () -> DIA);

    @BeforeAll
    static void preparar() throws Exception {
        BaseDatosPrueba.preparar();
    }

    /** Vendedora propia de cada prueba: el cierre es único por vendedora y día. */
    private static synchronized int nuevaVendedora() throws Exception {
        String nombre = "Vendedora prueba " + (++secuencia) + "-" + System.nanoTime();
        BaseDatosPrueba.ejecutar("INSERT INTO vendedora (nombre, id_punto_venta) SELECT '" + nombre
                + "', id_punto_venta FROM punto_venta WHERE nombre = '" + PLAZA + "'");
        return BaseDatosPrueba.decimal("SELECT id_vendedora FROM vendedora WHERE nombre = '" + nombre + "'").intValue();
    }

    private static int nuevoSabor(String codigo, String precio, String stock) throws Exception {
        BaseDatosPrueba.ejecutar("INSERT INTO producto (codigo, nombre, precio_venta, stock_actual, id_categoria) "
                + "VALUES ('" + codigo + "', 'Galleta " + codigo + "', " + precio + ", " + stock + ", 2)");
        return BaseDatosPrueba.decimal("SELECT id_producto FROM producto WHERE codigo = '" + codigo + "'").intValue();
    }

    private static BigDecimal stock(int idProducto) throws Exception {
        return BaseDatosPrueba.decimal("SELECT stock_actual FROM producto WHERE id_producto = " + idProducto);
    }

    private static Map<String, BigDecimal> declarado(String efectivo, String yape) {
        Map<String, BigDecimal> montos = new LinkedHashMap<>();
        montos.put("EFECTIVO", new BigDecimal(efectivo));
        montos.put("YAPE", new BigDecimal(yape));
        montos.put("PLIN", BigDecimal.ZERO);
        montos.put("TRANSFERENCIA", BigDecimal.ZERO);
        return montos;
    }

    @Test
    void laVentaDescuentaStockYQuedaEnElKardex() throws Exception {
        int vendedora = nuevaVendedora();
        int sabor = nuevoSabor("CAJA-KARDEX", "7.00", "10");

        VentaDTO venta = facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 3, "YAPE"));

        assertEquals(new BigDecimal("21.00"), venta.getImporte());
        assertEquals(new BigDecimal("7.00"), stock(sabor));
        assertEquals(new BigDecimal("-3.00"), BaseDatosPrueba.decimal(
                "SELECT m.cantidad FROM movimiento_kardex m JOIN venta v ON v.id_movimiento = m.id_movimiento "
                        + "WHERE v.id_venta = " + venta.getId() + " AND m.tipo_movimiento = 'VENTA'"));
        assertEquals(new BigDecimal("7.00"), BaseDatosPrueba.decimal(
                "SELECT m.stock_posterior FROM movimiento_kardex m JOIN venta v ON v.id_movimiento = m.id_movimiento "
                        + "WHERE v.id_venta = " + venta.getId()));
    }

    @Test
    void sinStockNoSeGuardaNiLaVentaNiElMovimiento() throws Exception {
        int vendedora = nuevaVendedora();
        int sabor = nuevoSabor("CAJA-SINSTOCK", "15.00", "1");
        BigDecimal movimientosAntes = BaseDatosPrueba.decimal("SELECT COUNT(*) FROM movimiento_kardex");

        assertThrows(StockInsuficienteException.class,
                () -> facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 2, "EFECTIVO")));

        assertEquals(new BigDecimal("1.00"), stock(sabor));
        assertEquals(movimientosAntes, BaseDatosPrueba.decimal("SELECT COUNT(*) FROM movimiento_kardex"));
        assertEquals(BigDecimal.ZERO.longValue(), BaseDatosPrueba.decimal(
                "SELECT COUNT(*) FROM venta WHERE id_producto = " + sabor).longValue());
    }

    @Test
    void corregirElMedioDePagoMueveElImporteEnElCuadre() throws Exception {
        int vendedora = nuevaVendedora();
        int sabor = nuevoSabor("CAJA-MEDIO", "9.00", "5");
        VentaDTO venta = facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 1, "YAPE"));

        facade.cambiarMedio(PLAZA, venta.getId(), "PLIN");

        CajaDiaDTO caja = facade.caja(PLAZA, vendedora, DIA);
        assertEquals(1, caja.getVentas().size());
        assertEquals("PLIN", caja.getVentas().get(0).getMedioPago());
        assertEquals(new BigDecimal("9.00"), caja.getMedios().get(2).getEsperado());
        assertEquals(0, caja.getMedios().get(1).getEsperado().signum());
    }

    @Test
    void elResumenSemanalSumaElCierreNuevoConsultandoMySql() throws Exception {
        ResumenSemanaDTO antes = facade.resumenSemana(PLAZA, DIA);
        int vendedora = nuevaVendedora();
        int sabor = nuevoSabor("CAJA-SEMANA", "6.00", "10");
        facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 3, "EFECTIVO"));
        facade.cerrarCaja(PLAZA, new SolicitudCierreDTO(vendedora, DIA, declarado("18.00", "0"), null, null));

        ResumenSemanaDTO despues = facade.resumenSemana(PLAZA, DIA);

        assertEquals(LocalDate.of(2026, 11, 30), despues.getDesde());
        assertEquals(antes.getCierres() + 1, despues.getCierres());
        assertEquals(antes.getMedios().get(0).getDeclarado().add(new BigDecimal("18.00")),
                despues.getMedios().get(0).getDeclarado());
    }

    @Test
    void elCierreConDiferenciaSeGuardaConSuDetalleYNoSeRepite() throws Exception {
        int vendedora = nuevaVendedora();
        int sabor = nuevoSabor("CAJA-CIERRE", "8.50", "10");
        facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 2, "EFECTIVO"));
        facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 1, "YAPE"));

        CierreDTO cierre = facade.cerrarCaja(PLAZA, new SolicitudCierreDTO(vendedora, DIA,
                declarado("12.00", "8.50"), "Vuelto mal entregado", "Se entregaron S/ 5 de más de vuelto."));

        assertFalse(cierre.isCuadra());
        assertEquals(new BigDecimal("-5.00"), cierre.getDiferencia());
        assertEquals(4L, BaseDatosPrueba.decimal(
                "SELECT COUNT(*) FROM cierre_detalle WHERE id_cierre = " + cierre.getId()).longValue());
        assertTrue(facade.caja(PLAZA, vendedora, DIA).isCerrada());

        assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA, new SolicitudCierreDTO(vendedora, DIA,
                declarado("17.00", "8.50"), null, null)));
        assertThrows(NegocioException.class,
                () -> facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 1, "EFECTIVO")));
        assertEquals(new BigDecimal("7.00"), stock(sabor));
    }

    @Test
    void unaVentaQueEntraMientrasSeCierraNoQuedaFueraDelCuadre() throws Exception {
        int vendedora = nuevaVendedora();
        int sabor = nuevoSabor("CAJA-CRUCE", "6.00", "10");
        facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 1, "EFECTIVO"));
        CajaDAO dao = new CajaDAO();
        int punto = dao.puntoPorNombre(PLAZA).orElseThrow().getId();
        // El cuadre se calculó con una venta; antes de guardarlo, otra pestaña vende una más.
        java.util.List<pe.com.dpaocookies.model.DetalleCierre> detalles = new ArrayList<>();
        for (pe.com.dpaocookies.dto.MedioCajaDTO m : CajaFacade.cuadre(dao.ventas(punto, vendedora, DIA),
                CajaFacade.declarados(declarado("6.00", "0")))) {
            detalles.add(new pe.com.dpaocookies.model.DetalleCierre(
                    pe.com.dpaocookies.model.MedioPago.valueOf(m.getMedio()), m.getVentas(), m.getEsperado(),
                    m.getDeclarado()));
        }
        facade.registrarVenta(PLAZA, new SolicitudVentaDTO(vendedora, sabor, 1, "YAPE"));

        NegocioException error = assertThrows(NegocioException.class,
                () -> dao.guardarCierre(punto, vendedora, DIA, detalles, null, null));
        assertEquals(CajaDAO.MENSAJE_CUADRE_CAMBIO, error.getMessage());
        assertFalse(facade.caja(PLAZA, vendedora, DIA).isCerrada(), "la caja sigue abierta para cuadrar bien");

        CierreDTO cierre = facade.cerrarCaja(PLAZA, new SolicitudCierreDTO(vendedora, DIA,
                declarado("6.00", "6.00"), null, null));
        assertTrue(cierre.isCuadra(), "al volver a cerrar entran las dos ventas");
    }

    @Test
    void laBaseRechazaUnaDiferenciaSinMotivoAunqueSeSalteLaFachada() throws Exception {
        int vendedora = nuevaVendedora();
        assertThrows(java.sql.SQLException.class, () -> BaseDatosPrueba.ejecutar(
                "INSERT INTO cierre_caja (id_punto_venta, id_vendedora, fecha, total_esperado, total_declarado, diferencia) "
                        + "SELECT id_punto_venta, " + vendedora + ", '2026-12-01', 10, 7, -3 FROM punto_venta WHERE nombre = '"
                        + PLAZA + "'"));
    }

    @Test
    void ventasSimultaneasNoVendenMasDeLoQueHay() throws Exception {
        int sabor = nuevoSabor("CAJA-CONCURRENCIA", "7.00", "5");
        List<Integer> vendedoras = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            vendedoras.add(nuevaVendedora());
        }
        ExecutorService hilos = Executors.newFixedThreadPool(8);
        List<Future<VentaDTO>> resultados = new ArrayList<>();
        for (int idVendedora : vendedoras) {
            Callable<VentaDTO> tarea = () -> new CajaFacade(new CajaDAO(), () -> DIA)
                    .registrarVenta(PLAZA, new SolicitudVentaDTO(idVendedora, sabor, 1, "EFECTIVO"));
            resultados.add(hilos.submit(tarea));
        }
        int vendidas = 0;
        int rechazadas = 0;
        for (Future<VentaDTO> resultado : resultados) {
            try {
                resultado.get();
                vendidas++;
            } catch (ExecutionException e) {
                assertTrue(e.getCause() instanceof StockInsuficienteException, e.getCause().toString());
                rechazadas++;
            }
        }
        hilos.shutdown();
        assertEquals(5, vendidas);
        assertEquals(3, rechazadas);
        assertEquals(0, stock(sabor).signum());
    }
}
