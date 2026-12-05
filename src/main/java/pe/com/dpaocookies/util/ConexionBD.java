package pe.com.dpaocookies.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class ConexionBD {

    /** Valor de configuración (propiedad JVM o variable de entorno); falla si no existe. */
    public static String configuracion(String nombre) throws SQLException {
        String valor = System.getProperty(nombre, System.getenv(nombre));
        if (valor == null) throw new SQLException("Falta configuración de base de datos: " + nombre);
        return valor;
    }

    private ConexionBD() {
        // Clase utilitaria.
    }

    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException exception) {
            throw new SQLException("No se encontró el driver JDBC de MySQL.", exception);
        }
        return DriverManager.getConnection(url(),
                configuracion("DPAO_DB_USER"), configuracion("DPAO_DB_PASSWORD"));
    }

    /**
     * URL de {@code DPAO_DB_URL} con la hora de Lima fija: la sesión MySQL trabaja en -05:00 y el
     * driver interpreta las fechas en America/Lima. Así las horas del Kardex y de la caja salen
     * bien aunque el servidor MySQL esté en UTC (Railway) o la URL traiga otra zona.
     */
    public static String url() throws SQLException {
        return conHoraDeLima(configuracion("DPAO_DB_URL"));
    }

    static String conHoraDeLima(String url) {
        int inicio = url.indexOf('?');
        StringBuilder limpia = new StringBuilder(inicio < 0 ? url : url.substring(0, inicio)).append('?');
        if (inicio >= 0) {
            for (String parte : url.substring(inicio + 1).split("&")) {
                String clave = parte.split("=", 2)[0].trim().toLowerCase(java.util.Locale.ROOT);
                if (!parte.isBlank() && !clave.equals("servertimezone") && !clave.equals("connectiontimezone")
                        && !clave.equals("forceconnectiontimezonetosession") && !clave.equals("sessionvariables")) {
                    limpia.append(parte).append('&');
                }
            }
        }
        return limpia.append("connectionTimeZone=America/Lima&sessionVariables=time_zone='-05:00'").toString();
    }

    /**
     * Alias de compatibilidad para código existente que use el nombre en español.
     */
    @Deprecated
    public static Connection getConexion() throws SQLException {
        return getConnection();
    }
}
