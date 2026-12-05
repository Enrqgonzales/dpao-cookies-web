package pe.com.dpaocookies.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** La URL de conexión siempre trabaja en hora de Lima, venga como venga la variable DPAO_DB_URL. */
class ConexionBDTest {

    private static final String LIMA = "connectionTimeZone=America/Lima&sessionVariables=time_zone='-05:00'";

    @Test
    void reemplazaLaZonaQueTraigaLaUrl() {
        assertEquals("jdbc:mysql://h:3306/db?useSSL=false&characterEncoding=UTF-8&" + LIMA,
                ConexionBD.conHoraDeLima("jdbc:mysql://h:3306/db?useSSL=false&serverTimezone=UTC&characterEncoding=UTF-8"));
    }

    @Test
    void agregaLaZonaSiLaUrlNoTieneParametros() {
        assertEquals("jdbc:mysql://h:3306/db?" + LIMA, ConexionBD.conHoraDeLima("jdbc:mysql://h:3306/db"));
    }
}
