package pe.com.dpaocookies.util;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;
import javax.persistence.PersistenceException;

/**
 * Crea la fábrica de JPA de la unidad {@code dpaoPU} una sola vez. La URL, el usuario y la
 * clave se leen de las mismas variables que JDBC (DPAO_DB_URL, DPAO_DB_USER, DPAO_DB_PASSWORD):
 * no se escriben en persistence.xml.
 */
public final class JPAUtil {

    private static EntityManagerFactory fabrica;

    private JPAUtil() {
        // Clase utilitaria.
    }

    /**
     * @throws SQLException si falta la configuración o la base no responde; así la fachada
     *         muestra el mismo mensaje que con JDBC y el siguiente intento vuelve a conectar.
     */
    public static synchronized EntityManager crearEntityManager() throws SQLException {
        try {
            if (fabrica == null) {
                Map<String, String> propiedades = new HashMap<>();
                propiedades.put("javax.persistence.jdbc.url", ConexionBD.configuracion("DPAO_DB_URL"));
                propiedades.put("javax.persistence.jdbc.user", ConexionBD.configuracion("DPAO_DB_USER"));
                propiedades.put("javax.persistence.jdbc.password", ConexionBD.configuracion("DPAO_DB_PASSWORD"));
                fabrica = Persistence.createEntityManagerFactory("dpaoPU", propiedades);
            }
            return fabrica.createEntityManager();
        } catch (PersistenceException exception) {
            cerrar();
            throw new SQLException("No se pudo conectar con JPA.", exception);
        }
    }

    /** Se llama al detener la aplicación (o tras un fallo) para liberar las conexiones de JPA. */
    public static synchronized void cerrar() {
        if (fabrica != null) {
            try {
                fabrica.close();
            } catch (PersistenceException exception) {
                // La fábrica ya estaba inutilizable: basta con descartarla.
            }
            fabrica = null;
        }
    }
}
