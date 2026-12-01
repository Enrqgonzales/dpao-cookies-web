package pe.com.dpaocookies.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import pe.com.dpaocookies.dto.InsumoDTO;
import pe.com.dpaocookies.exception.DatosInvalidosException;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.ServicioException;

class InsumoApiServletTest {

    private static InputStream cuerpo(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void leeUnInsumoDesdeJsonSinPerderDecimales() throws IOException {
        InsumoDTO insumo = InsumoApiServlet.leerInsumo(cuerpo(
                "{\"codigo\":\"HAR-01\",\"nombre\":\"Harina\",\"unidadMedida\":\"kg\","
                + "\"stockActual\":2.50,\"stockMinimo\":1,\"costoUnitario\":4.2,\"idCategoria\":1,\"otro\":true}"));
        assertEquals("HAR-01", insumo.getCodigo());
        assertEquals(new BigDecimal("2.50"), insumo.getStockActual());
        assertEquals(1, insumo.getIdCategoria());
    }

    @Test
    void unCuerpoQueNoEsJsonSeRechaza() {
        assertThrows(JsonProcessingException.class, () -> InsumoApiServlet.leerInsumo(cuerpo("codigo=HAR")));
    }

    @Test
    void elStockContadoDebeSerUnNumero() throws IOException {
        assertEquals(new BigDecimal("12.5"), InsumoApiServlet.leerStockContado(cuerpo("{\"stockContado\":12.5}")));
        assertNull(InsumoApiServlet.leerStockContado(cuerpo("{\"stockContado\":\"doce\"}")));
        assertNull(InsumoApiServlet.leerStockContado(cuerpo("{}")));
    }

    @Test
    void elIdSeTomaDeLaRuta() {
        assertEquals(5, InsumoApiServlet.idDeRuta("/5"));
        assertEquals(-1, InsumoApiServlet.idDeRuta("/cinco"));
        assertEquals(-1, InsumoApiServlet.idDeRuta(null));
    }

    @Test
    void losErroresDeDatosSon400YLosDelServidor500() {
        assertEquals(400, InsumoApiServlet.estado(new DatosInvalidosException(Map.of("codigo", "Código: escríbelo."))));
        assertEquals(400, InsumoApiServlet.estado(new NegocioException("El código ya existe.")));
        assertEquals(500, InsumoApiServlet.estado(new ServicioException("Sin conexión.", null)));
    }

    @Test
    void laListaSeEnviaComoJson() throws IOException {
        InsumoDTO insumo = new InsumoDTO();
        insumo.setCodigo("HAR-01");
        insumo.setStockActual(new BigDecimal("2.50"));
        String json = InsumoApiServlet.JSON.writeValueAsString(java.util.List.of(insumo));
        assertTrue(json.contains("\"codigo\":\"HAR-01\""), json);
        assertTrue(json.contains("\"stockActual\":2.50"), json);
    }
}
