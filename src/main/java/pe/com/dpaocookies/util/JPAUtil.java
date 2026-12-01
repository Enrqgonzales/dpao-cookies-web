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

    public static synchronized EntityManager crearEntityManager() throws SQLException {
        if (fabrica == null) {
            Map<String, String> propiedades = new HashMap<>();
            propiedades.put("javax.persistence.jdbc.url", ConexionBD.configuracion("DPAO_DB_URL"));
            propiedades.put("javax.persistence.jdbc.user", ConexionBD.configuracion("DPAO_DB_USER"));
            propiedades.put("javax.persistence.jdbc.password", ConexionBD.configuracion("DPAO_DB_PASSWORD"));
            try {
                fabrica = Persistence.createEntityManagerFactory("dpaoPU", propiedades);
            } catch (PersistenceException exception) {
                throw new SQLException("No se pudo iniciar JPA.", exception);
            }
        }
        return fabrica.createEntityManager();
    }

    /** Se llama al detener la aplicación para liberar las conexiones de JPA. */
    public static synchronized void cerrar() {
        if (fabrica != null) {
            fabrica.close();
            fabrica = null;
        }
    }
}
