package pe.com.dpaocookies.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import pe.com.dpaocookies.dto.SolicitudVentaDTO;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.ServicioException;
import pe.com.dpaocookies.exception.StockInsuficienteException;

/** Rutas, códigos HTTP y JSON de la API de caja, sin servidor ni base de datos. */
class CajaApiServletTest {

    @Test
    void reconoceSoloRutasDeVentaConNumero() {
        assertEquals(15L, CajaApiServlet.idVenta("/ventas/15"));
        assertEquals(-1L, CajaApiServlet.idVenta("/ventas/"));
        assertEquals(-1L, CajaApiServlet.idVenta("/ventas/abc"));
        assertEquals(-1L, CajaApiServlet.idVenta(null));
    }

    @Test
    void stockInsuficienteEsConflictoYLasDemasReglasSon400() {
        assertEquals(409, CajaApiServlet.estado(new StockInsuficienteException(BigDecimal.ONE, BigDecimal.TEN)));
        assertEquals(400, CajaApiServlet.estado(new NegocioException("La caja ya está cerrada.")));
        assertEquals(500, CajaApiServlet.estado(new ServicioException("Sin base de datos", null)));
    }

    @Test
    void leeLaVentaEnJsonYRechazaCantidadesConDecimales() throws Exception {
        SolicitudVentaDTO venta = CajaApiServlet.JSON.readValue(
                "{\"idVendedora\":1,\"idProducto\":4,\"cantidad\":3,\"medioPago\":\"YAPE\",\"extra\":true}",
                SolicitudVentaDTO.class);
        assertEquals(3, venta.getCantidad());
        assertEquals("YAPE", venta.getMedioPago());
        boolean rechazada = false;
        try {
            CajaApiServlet.JSON.readValue("{\"cantidad\":2.5}", SolicitudVentaDTO.class);
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            rechazada = true;
        }
        assertTrue(rechazada, "2.5 galletas no se redondea en silencio");
    }

    @Test
    void lasFechasSalenComoTextoIso() throws Exception {
        String json = CajaApiServlet.JSON.writeValueAsString(Map.of("fecha", LocalDate.of(2026, 12, 5)));
        assertEquals("{\"fecha\":\"2026-12-05\"}", json);
    }
}
