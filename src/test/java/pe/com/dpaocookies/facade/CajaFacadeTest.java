package pe.com.dpaocookies.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.com.dpaocookies.dto.CajaDiaDTO;
import pe.com.dpaocookies.dto.CierreDTO;
import pe.com.dpaocookies.dto.MedioCajaDTO;
import pe.com.dpaocookies.dto.SolicitudCierreDTO;
import pe.com.dpaocookies.dto.SolicitudVentaDTO;
import pe.com.dpaocookies.dto.VentaDTO;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.StockInsuficienteException;
import pe.com.dpaocookies.support.CajaEnMemoria;

/**
 * Reglas del cierre de caja sin base de datos (TDD sobre la fachada). El caso central es el de la
 * hoja de Plaza Mayor: lo vendido no coincide con lo recibido y la diferencia debe justificarse.
 */
class CajaFacadeTest {

    private static final String PLAZA = "Plaza Mayor";
    private static final LocalDate HOY = LocalDate.of(2026, 12, 2);
    private CajaEnMemoria repositorio;
    private CajaFacade facade;

    @BeforeEach
    void preparar() {
        repositorio = new CajaEnMemoria();
        facade = new CajaFacade(repositorio, () -> HOY);
    }

    private VentaDTO vender(int idProducto, int cantidad, String medio) {
        return facade.registrarVenta(PLAZA, new SolicitudVentaDTO(1, idProducto, cantidad, medio));
    }

    private static Map<String, BigDecimal> declarado(String efectivo, String yape, String plin, String transferencia) {
        Map<String, BigDecimal> montos = new LinkedHashMap<>();
        montos.put("EFECTIVO", new BigDecimal(efectivo));
        montos.put("YAPE", new BigDecimal(yape));
        montos.put("PLIN", new BigDecimal(plin));
        montos.put("TRANSFERENCIA", new BigDecimal(transferencia));
        return montos;
    }

    @Test
    void laVentaCalculaElImporteYDescuentaStock() {
        VentaDTO venta = vender(1, 3, "EFECTIVO");
        assertEquals(new BigDecimal("21.00"), venta.getImporte());
        assertEquals("Efectivo", venta.getMedioEtiqueta());
        assertEquals(new BigDecimal("17.00"), repositorio.stock.get(1));
    }

    @Test
    void elMedioDePagoSeAceptaPorNombreOPorLaLetraDeLaHoja() {
        assertEquals("YAPE", vender(1, 1, "Y").getMedioPago());
        assertEquals("PLIN", vender(1, 1, "plin").getMedioPago());
    }

    @Test
    void unaLetraInexistenteComoLaRDeLaHojaSeRechaza() {
        NegocioException error = assertThrows(NegocioException.class, () -> vender(11, 1, "R"));
        assertTrue(error.getMessage().startsWith("Medio de pago no válido"));
        assertTrue(repositorio.ventas.isEmpty());
    }

    @Test
    void cantidadFueraDeRangoSeRechaza() {
        assertThrows(NegocioException.class, () -> vender(1, 0, "YAPE"));
        assertThrows(NegocioException.class, () -> vender(1, 101, "YAPE"));
    }

    @Test
    void sinStockLaVentaNoSeRegistra() {
        StockInsuficienteException error = assertThrows(StockInsuficienteException.class, () -> vender(16, 2, "YAPE"));
        assertEquals(new BigDecimal("1.00"), error.getDisponible());
        assertTrue(repositorio.ventas.isEmpty());
    }

    @Test
    void unaVendedoraDeOtroLocalNoPuedeVenderAqui() {
        assertThrows(NegocioException.class,
                () -> facade.registrarVenta(PLAZA, new SolicitudVentaDTO(3, 1, 1, "YAPE")));
    }

    @Test
    void sinLocalElegidoNoHayCaja() {
        assertThrows(NegocioException.class, () -> facade.caja(null, 1, null));
        assertThrows(NegocioException.class, () -> facade.caja("Miraflores", 1, null));
    }

    @Test
    void elCuadreSumaLoEsperadoPorMedioYMuestraLosCuatroMedios() {
        vender(1, 2, "EFECTIVO");
        vender(11, 1, "YAPE");
        vender(11, 2, "YAPE");
        CajaDiaDTO caja = facade.caja(PLAZA, 1, null);
        assertEquals(4, caja.getMedios().size());
        MedioCajaDTO yape = caja.getMedios().get(1);
        assertEquals(2, yape.getVentas());
        assertEquals(new BigDecimal("27.00"), yape.getEsperado());
        assertEquals("pendiente", yape.getEstado());
        assertEquals(new BigDecimal("41.00"), caja.getTotalEsperado());
        assertEquals(5, caja.getUnidades());
        assertEquals(HOY, caja.getFecha());
    }

    /** Caso real de Plaza Mayor: faltan S/ 8.00 de efectivo y una venta de Arándano no se cobró. */
    @Test
    void conDiferenciaElCierreExigeMotivoYDetalle() {
        vender(1, 7, "EFECTIVO");      // 49.00 esperados en efectivo
        vender(11, 1, "YAPE");          // 9.00 que no llegaron
        SolicitudCierreDTO solicitud = new SolicitudCierreDTO(1, null, declarado("41.00", "0", "0", "0"), null, null);

        NegocioException sinMotivo = assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA, solicitud));
        assertEquals("Hay diferencia: elige el motivo.", sinMotivo.getMessage());

        solicitud.setMotivo("Código de pago mal anotado");
        solicitud.setDetalle("corto");
        assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA, solicitud));

        solicitud.setDetalle("  Faltan   8 soles del vuelto y el Arándano no se cobró.  ");
        CierreDTO cierre = facade.cerrarCaja(PLAZA, solicitud);
        assertEquals(new BigDecimal("-17.00"), cierre.getDiferencia());
        assertEquals("Faltan 8 soles del vuelto y el Arándano no se cobró.", cierre.getDetalle());
        assertEquals(new BigDecimal("-8.00"), cierre.getMedios().get(0).getDiferencia());
        assertEquals(new BigDecimal("-9.00"), cierre.getMedios().get(1).getDiferencia());
    }

    @Test
    void unMotivoFueraDeLaListaSeRechaza() {
        vender(1, 1, "EFECTIVO");
        SolicitudCierreDTO solicitud = new SolicitudCierreDTO(1, null, declarado("0", "0", "0", "0"),
                "Me robaron", "Texto suficientemente largo");
        assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA, solicitud));
    }

    @Test
    void siCuadraSeCierraSinMotivo() {
        vender(1, 2, "EFECTIVO");
        vender(11, 1, "PLIN");
        CierreDTO cierre = facade.cerrarCaja(PLAZA, new SolicitudCierreDTO(1, null,
                declarado("14.00", "0", "9.00", "0"), null, null));
        assertTrue(cierre.isCuadra());
        assertNull(cierre.getMotivo());
        assertEquals(new BigDecimal("23.00"), cierre.getTotalDeclarado());
    }

    @Test
    void unSobranteEnUnMedioYUnFaltanteEnOtroTambienSeJustifican() {
        vender(1, 1, "EFECTIVO");
        vender(11, 1, "YAPE");
        // Se cobró por Yape lo que era efectivo: el total cuadra, pero no cada medio.
        SolicitudCierreDTO solicitud = new SolicitudCierreDTO(1, null, declarado("0", "16.00", "0", "0"), null, null);
        assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA, solicitud));
    }

    @Test
    void todosLosMediosDebenDeclararse() {
        vender(1, 1, "EFECTIVO");
        Map<String, BigDecimal> incompleto = new LinkedHashMap<>(Map.of("EFECTIVO", new BigDecimal("7.00")));
        NegocioException error = assertThrows(NegocioException.class,
                () -> facade.cerrarCaja(PLAZA, new SolicitudCierreDTO(1, null, incompleto, null, null)));
        assertTrue(error.getMessage().startsWith("Yape"));
    }

    @Test
    void noSeCierraDosVecesNiSeVendeDespuesDelCierre() {
        vender(1, 1, "EFECTIVO");
        SolicitudCierreDTO solicitud = new SolicitudCierreDTO(1, null, declarado("7.00", "0", "0", "0"), null, null);
        facade.cerrarCaja(PLAZA, solicitud);
        assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA, solicitud));
        assertThrows(NegocioException.class, () -> vender(1, 1, "EFECTIVO"));
        assertThrows(NegocioException.class, () -> facade.cambiarMedio(PLAZA, 1, "YAPE"));
        assertTrue(facade.caja(PLAZA, 1, null).isCerrada());
    }

    @Test
    void sinVentasOFechaFuturaNoHayCierre() {
        assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA,
                new SolicitudCierreDTO(1, null, declarado("0", "0", "0", "0"), null, null)));
        assertThrows(NegocioException.class, () -> facade.cerrarCaja(PLAZA,
                new SolicitudCierreDTO(1, HOY.plusDays(1), declarado("0", "0", "0", "0"), null, null)));
    }

    @Test
    void elMedioSeCorrigeAntesDelCierre() {
        VentaDTO venta = vender(11, 1, "EFECTIVO");
        VentaDTO corregida = facade.cambiarMedio(PLAZA, venta.getId(), "T");
        assertEquals("TRANSFERENCIA", corregida.getMedioPago());
        assertThrows(NegocioException.class, () -> facade.cambiarMedio("Delivery", venta.getId(), "YAPE"));
    }

    @Test
    void lasVendedorasSonLasDelLocal() {
        assertEquals(List.of("Vendedora turno mañana", "Vendedora turno tarde"),
                facade.vendedoras(PLAZA).stream().map(v -> v.getNombre()).toList());
    }
}
