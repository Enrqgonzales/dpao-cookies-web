package pe.com.dpaocookies.facade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.com.dpaocookies.dto.MedioCajaDTO;
import pe.com.dpaocookies.dto.ResumenSemanaDTO;
import pe.com.dpaocookies.dto.SolicitudCierreDTO;
import pe.com.dpaocookies.dto.SolicitudVentaDTO;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.support.CajaEnMemoria;

/**
 * Resumen semanal de caja para el dueño, escrito con TDD: estas pruebas se escribieron antes que el
 * código. La semana va de lunes a domingo y suma, por medio de pago, lo esperado y lo contado en
 * los cierres de un punto de venta.
 */
class ResumenSemanaTest {

    private static final String PLAZA = "Plaza Mayor";
    private static final LocalDate LUNES = LocalDate.of(2026, 11, 30);
    private static final LocalDate MIERCOLES = LocalDate.of(2026, 12, 2);
    private static final LocalDate DOMINGO = LocalDate.of(2026, 12, 6);
    private final AtomicReference<LocalDate> dia = new AtomicReference<>(MIERCOLES);
    private CajaFacade facade;

    @BeforeEach
    void preparar() {
        facade = new CajaFacade(new CajaEnMemoria(), dia::get);
    }

    private void vender(String local, int vendedora, int producto, int cantidad, String medio) {
        facade.registrarVenta(local, new SolicitudVentaDTO(vendedora, producto, cantidad, medio));
    }

    private void cerrar(String local, int vendedora, String efectivo, String yape, String plin, String motivo) {
        Map<String, BigDecimal> contado = new LinkedHashMap<>();
        contado.put("EFECTIVO", new BigDecimal(efectivo));
        contado.put("YAPE", new BigDecimal(yape));
        contado.put("PLIN", new BigDecimal(plin));
        contado.put("TRANSFERENCIA", BigDecimal.ZERO);
        facade.cerrarCaja(local, new SolicitudCierreDTO(vendedora, null, contado, motivo,
                motivo == null ? null : "Se dio un sol de más en el vuelto."));
    }

    private static void medio(MedioCajaDTO medio, String nombre, String esperado, String contado, String estado) {
        assertEquals(nombre, medio.getMedio());
        assertEquals(new BigDecimal(esperado), medio.getEsperado());
        assertEquals(new BigDecimal(contado), medio.getDeclarado());
        assertEquals(estado, medio.getEstado());
    }

    @Test
    void sumaPorMedioSoloLosCierresDeLaSemanaYDelLocal() {
        dia.set(LUNES.minusDays(1));                          // domingo anterior: otra semana
        vender(PLAZA, 1, 1, 1, "EFECTIVO");
        cerrar(PLAZA, 1, "7.00", "0", "0", null);
        dia.set(LUNES);                                       // lunes: cuadra
        vender(PLAZA, 1, 1, 2, "EFECTIVO");
        vender(PLAZA, 1, 11, 1, "YAPE");
        cerrar(PLAZA, 1, "14.00", "9.00", "0", null);
        dia.set(MIERCOLES);                                   // miércoles: falta 1.00 en Plin
        vender(PLAZA, 2, 1, 1, "PLIN");
        cerrar(PLAZA, 2, "0", "0", "6.00", "Vuelto mal entregado");
        vender("Delivery", 3, 11, 1, "EFECTIVO");              // otro local: no se mezcla
        cerrar("Delivery", 3, "9.00", "0", "0", null);

        ResumenSemanaDTO semana = facade.resumenSemana(PLAZA, MIERCOLES);

        assertEquals(PLAZA, semana.getLocal());
        assertEquals(LUNES, semana.getDesde());
        assertEquals(DOMINGO, semana.getHasta());
        assertEquals(2, semana.getCierres());
        assertEquals(1, semana.getCierresConDiferencia());
        List<MedioCajaDTO> medios = semana.getMedios();
        assertEquals(4, medios.size());
        medio(medios.get(0), "EFECTIVO", "14.00", "14.00", "cuadra");
        medio(medios.get(1), "YAPE", "9.00", "9.00", "cuadra");
        medio(medios.get(2), "PLIN", "7.00", "6.00", "falta");
        medio(medios.get(3), "TRANSFERENCIA", "0.00", "0.00", "cuadra");
        assertEquals(1, medios.get(2).getVentas());
    }

    @Test
    void laSemanaVaDeLunesADomingo() {
        assertEquals(LUNES, facade.resumenSemana(PLAZA, DOMINGO).getDesde());
        ResumenSemanaDTO siguiente = facade.resumenSemana(PLAZA, DOMINGO.plusDays(1));
        assertEquals(LocalDate.of(2026, 12, 7), siguiente.getDesde());
        assertEquals(LocalDate.of(2026, 12, 13), siguiente.getHasta());
    }

    @Test
    void sinCierresMuestraLosCuatroMediosEnCero() {
        ResumenSemanaDTO semana = facade.resumenSemana(PLAZA, MIERCOLES);
        assertEquals(0, semana.getCierres());
        assertEquals(0, semana.getCierresConDiferencia());
        assertEquals(4, semana.getMedios().size());
        semana.getMedios().forEach(m -> assertEquals(new BigDecimal("0.00"), m.getEsperado()));
    }

    @Test
    void sinFechaUsaLaSemanaDeHoy() {
        dia.set(LocalDate.of(2026, 12, 10));
        assertEquals(LocalDate.of(2026, 12, 7), facade.resumenSemana(PLAZA, null).getDesde());
    }

    @Test
    void unLocalQueNoExisteSeRechaza() {
        assertThrows(NegocioException.class, () -> facade.resumenSemana("Surco", MIERCOLES));
    }
}
