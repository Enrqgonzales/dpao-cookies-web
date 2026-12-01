package pe.com.dpaocookies.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SeguridadFilterTest {

    @Test
    void soloElAccesoYLaEntradaSonPublicos() {
        assertTrue(SeguridadFilter.esPublica("/acceso"));
        assertTrue(SeguridadFilter.esPublica("/app/acceso.xhtml"));
        assertTrue(SeguridadFilter.esPublica("/index.jsp"));
        assertFalse(SeguridadFilter.esPublica("/app/tablero.xhtml"));
        assertFalse(SeguridadFilter.esPublica("/app/kardex.xhtml"));
        assertFalse(SeguridadFilter.esPublica("/tablero"));
    }

    @Test
    void soloLasConsultasNoPidenToken() {
        assertFalse(SeguridadFilter.requiereToken("GET"));
        assertFalse(SeguridadFilter.requiereToken("HEAD"));
        assertTrue(SeguridadFilter.requiereToken("POST"));
        assertTrue(SeguridadFilter.requiereToken("PUT"));
        assertTrue(SeguridadFilter.requiereToken("DELETE"));
    }

    @Test
    void elTokenSeLeeDeLaCabeceraOdelFormulario() {
        assertEquals("ajax", SeguridadFilter.tokenEnviado("ajax", "form"));
        assertEquals("form", SeguridadFilter.tokenEnviado(null, "form"));
    }

    @Test
    void reconoceLasRutasDeLaApi() {
        assertTrue(SeguridadFilter.esApi("/api/insumos"));
        assertFalse(SeguridadFilter.esApi("/insumos"));
        assertFalse(SeguridadFilter.esApi("/apidoc"));
    }
}
