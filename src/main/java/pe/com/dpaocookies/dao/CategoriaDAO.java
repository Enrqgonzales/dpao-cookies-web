package pe.com.dpaocookies.dao;

import java.sql.SQLException;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceException;
import pe.com.dpaocookies.model.Categoria;
import pe.com.dpaocookies.util.JPAUtil;

/**
 * Categorías con JPA (EclipseLink): la consulta se escribe en JPQL sobre la entidad
 * {@link Categoria}. Los demás DAO usan JDBC porque necesitan transacciones con bloqueo.
 */
public class CategoriaDAO {

    private static final String JPQL_LISTAR = "SELECT c FROM Categoria c ORDER BY c.nombre";

    public List<Categoria> listar() throws SQLException {
        EntityManager em = JPAUtil.crearEntityManager();
        try {
            return em.createQuery(JPQL_LISTAR, Categoria.class).getResultList();
        } catch (PersistenceException exception) {
            throw new SQLException("No se pudo consultar las categorías.", exception);
        } finally {
            em.close();
        }
    }
}
