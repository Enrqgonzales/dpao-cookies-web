package pe.com.dpaocookies.dao;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import javax.persistence.LockModeType;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.ServicioException;
import pe.com.dpaocookies.exception.StockInsuficienteException;
import pe.com.dpaocookies.model.CierreCaja;
import pe.com.dpaocookies.model.DetalleCierre;
import pe.com.dpaocookies.model.MedioPago;
import pe.com.dpaocookies.model.PuntoVenta;
import pe.com.dpaocookies.model.Vendedora;
import pe.com.dpaocookies.model.Venta;
import pe.com.dpaocookies.util.JPAUtil;

/**
 * Implementación JPA (EclipseLink) del repositorio de caja. Las consultas usan JPQL con
 * parámetros nombrados; el descuento de stock reutiliza las mismas reglas del Kardex
 * (bloqueo {@code FOR UPDATE}, saldo anterior y posterior) dentro de la transacción JPA.
 */
public class CajaDAO implements CajaRepositorio {

    private static final String OBSERVACION_VENTA = "Venta en tienda · %s · %s";
    /** Se muestra si entre el cálculo del cuadre y el guardado entró o cambió una venta (otra pestaña). */
    public static final String MENSAJE_CUADRE_CAMBIO = "Mientras cerrabas entró o cambió una venta de esta caja. "
            + "Revisa los montos y vuelve a cerrar.";

    @Override
    public Optional<PuntoVenta> puntoPorNombre(String nombre) {
        return leer(em -> em.createQuery("SELECT p FROM PuntoVenta p WHERE p.nombre = :nombre AND p.activo = true",
                PuntoVenta.class).setParameter("nombre", nombre).getResultList().stream().findFirst());
    }

    @Override
    public List<Vendedora> vendedoras(int idPuntoVenta) {
        return leer(em -> em.createQuery("SELECT v FROM Vendedora v JOIN FETCH v.puntoVenta p "
                + "WHERE p.id = :punto AND v.activo = true ORDER BY v.nombre", Vendedora.class)
                .setParameter("punto", idPuntoVenta).getResultList());
    }

    @Override
    public Venta registrarVenta(int idPuntoVenta, int idVendedora, int idProducto, int cantidad,
            MedioPago medio, LocalDate fecha) {
        return escribir(em -> {
            PuntoVenta punto = em.find(PuntoVenta.class, idPuntoVenta);
            // La caja de la vendedora se bloquea: una venta y un cierre de la misma caja no se cruzan.
            Vendedora vendedora = em.find(Vendedora.class, idVendedora, LockModeType.PESSIMISTIC_WRITE);
            if (punto == null || vendedora == null || !vendedora.getPuntoVenta().getId().equals(punto.getId())) {
                throw new NegocioException("La vendedora no pertenece a este punto de venta.");
            }
            if (existeCierre(em, idPuntoVenta, idVendedora, fecha)) {
                throw new NegocioException("La caja de este día ya está cerrada: no se pueden agregar ventas.");
            }
            // 1) Bloqueo pesimista del sabor: dos ventas simultáneas no pueden vender la misma unidad.
            List<?> filas = em.createNativeQuery("SELECT stock_actual, precio_venta, nombre FROM producto "
                    + "WHERE id_producto = ?1 FOR UPDATE").setParameter(1, idProducto).getResultList();
            if (filas.isEmpty()) {
                throw new NegocioException("El sabor seleccionado no existe.");
            }
            Object[] fila = (Object[]) filas.get(0);
            BigDecimal stock = (BigDecimal) fila[0];
            BigDecimal precio = (BigDecimal) fila[1];
            String nombre = (String) fila[2];
            BigDecimal unidades = BigDecimal.valueOf(cantidad).setScale(2);
            if (stock.compareTo(unidades) < 0) {
                throw new StockInsuficienteException(stock, unidades);
            }
            BigDecimal posterior = stock.subtract(unidades);
            // 2) Descuento de stock y 3) movimiento VENTA con saldos, igual que en el Kardex JDBC.
            em.createNativeQuery("UPDATE producto SET stock_actual = ?1 WHERE id_producto = ?2")
                    .setParameter(1, posterior).setParameter(2, idProducto).executeUpdate();
            em.createNativeQuery("INSERT INTO movimiento_kardex (id_producto, tipo_movimiento, cantidad, "
                    + "stock_anterior, stock_posterior, observacion) VALUES (?1, 'VENTA', ?2, ?3, ?4, ?5)")
                    .setParameter(1, idProducto).setParameter(2, unidades.negate())
                    .setParameter(3, stock).setParameter(4, posterior)
                    .setParameter(5, String.format(OBSERVACION_VENTA, punto.getNombre(), medio.getEtiqueta()))
                    .executeUpdate();
            long idMovimiento = ((Number) em.createNativeQuery("SELECT LAST_INSERT_ID()")
                    .getSingleResult()).longValue();
            // 4) La venta queda enlazada a su movimiento.
            Venta venta = new Venta(punto, vendedora, idProducto, cantidad, precio, medio, fecha, idMovimiento);
            em.persist(venta);
            venta.setNombreProducto(nombre);
            return venta;
        });
    }

    @Override
    public List<Venta> ventas(int idPuntoVenta, int idVendedora, LocalDate fecha) {
        return leer(em -> {
            List<Venta> ventas = em.createQuery("SELECT v FROM Venta v JOIN FETCH v.vendedora JOIN FETCH v.puntoVenta "
                    + "WHERE v.puntoVenta.id = :punto AND v.vendedora.id = :vendedora AND v.fecha = :fecha "
                    + "ORDER BY v.id DESC", Venta.class)
                    .setParameter("punto", idPuntoVenta).setParameter("vendedora", idVendedora)
                    .setParameter("fecha", fecha).getResultList();
            Map<Integer, String> nombres = nombresProducto(em);
            ventas.forEach(v -> v.setNombreProducto(nombres.get(v.getIdProducto())));
            return ventas;
        });
    }

    @Override
    public Optional<Venta> venta(long idVenta) {
        return leer(em -> em.createQuery("SELECT v FROM Venta v JOIN FETCH v.vendedora JOIN FETCH v.puntoVenta "
                + "WHERE v.id = :id", Venta.class).setParameter("id", idVenta).getResultList().stream().findFirst()
                .map(v -> {
                    v.setNombreProducto(nombresProducto(em).get(v.getIdProducto()));
                    return v;
                }));
    }

    @Override
    public Venta cambiarMedio(long idVenta, MedioPago medio) {
        return escribir(em -> {
            Venta venta = em.find(Venta.class, idVenta);
            if (venta == null) {
                throw new NegocioException("La venta no existe.");
            }
            em.find(Vendedora.class, venta.getVendedora().getId(), LockModeType.PESSIMISTIC_WRITE);
            if (existeCierre(em, venta.getPuntoVenta().getId(), venta.getVendedora().getId(), venta.getFecha())) {
                throw new NegocioException("La caja de esa venta ya está cerrada: no se puede modificar.");
            }
            venta.setMedioPago(medio);
            venta.getVendedora().getNombre();   // inicializa antes de cerrar el EntityManager
            venta.getPuntoVenta().getNombre();
            venta.setNombreProducto(nombresProducto(em).get(venta.getIdProducto()));
            return venta;
        });
    }

    @Override
    public Optional<CierreCaja> cierre(int idPuntoVenta, int idVendedora, LocalDate fecha) {
        return leer(em -> em.createQuery("SELECT c FROM CierreCaja c JOIN FETCH c.vendedora JOIN FETCH c.puntoVenta "
                + "WHERE c.puntoVenta.id = :punto AND c.vendedora.id = :vendedora AND c.fecha = :fecha", CierreCaja.class)
                .setParameter("punto", idPuntoVenta).setParameter("vendedora", idVendedora)
                .setParameter("fecha", fecha).getResultList().stream().findFirst()
                .map(CajaDAO::conDetalles));
    }

    @Override
    public CierreCaja guardarCierre(int idPuntoVenta, int idVendedora, LocalDate fecha,
            List<DetalleCierre> detalles, String motivo, String detalle) {
        return escribir(em -> {
            Vendedora vendedora = em.find(Vendedora.class, idVendedora, LockModeType.PESSIMISTIC_WRITE);
            if (existeCierre(em, idPuntoVenta, idVendedora, fecha)) {
                throw new NegocioException("La caja de este día ya fue cerrada.");
            }
            if (!coincideConLasVentas(em, idPuntoVenta, idVendedora, fecha, detalles)) {
                throw new NegocioException(MENSAJE_CUADRE_CAMBIO);
            }
            PuntoVenta punto = em.find(PuntoVenta.class, idPuntoVenta);
            CierreCaja cierre = new CierreCaja(punto, vendedora, fecha, detalles, motivo, detalle);
            em.persist(cierre);
            return cierre;
        });
    }

    @Override
    public List<CierreCaja> cierres(int limite) {
        return leer(em -> em.createQuery("SELECT DISTINCT c FROM CierreCaja c JOIN FETCH c.vendedora "
                + "JOIN FETCH c.puntoVenta ORDER BY c.fecha DESC, c.id DESC", CierreCaja.class)
                .setMaxResults(limite).getResultList().stream().map(CajaDAO::conDetalles).toList());
    }

    @Override
    public List<CierreCaja> cierres(int idPuntoVenta, LocalDate desde, LocalDate hasta) {
        return leer(em -> em.createQuery("SELECT DISTINCT c FROM CierreCaja c JOIN FETCH c.vendedora "
                + "JOIN FETCH c.puntoVenta WHERE c.puntoVenta.id = :punto AND c.fecha BETWEEN :desde AND :hasta "
                + "ORDER BY c.fecha, c.id", CierreCaja.class)
                .setParameter("punto", idPuntoVenta).setParameter("desde", desde).setParameter("hasta", hasta)
                .getResultList().stream().map(CajaDAO::conDetalles).toList());
    }

    /** Carga las líneas del cierre mientras el EntityManager sigue abierto. */
    private static CierreCaja conDetalles(CierreCaja cierre) {
        cierre.getDetalles().size();
        return cierre;
    }

    // --------------------------------------------------------------- Soporte

    /**
     * Con la caja ya bloqueada, vuelve a contar las ventas por medio de pago: el cuadre que se va a
     * guardar tiene que ser el de las ventas que hay ahora, no el de hace unos segundos.
     */
    private static boolean coincideConLasVentas(EntityManager em, int punto, int vendedora, LocalDate fecha,
            List<DetalleCierre> detalles) {
        Map<MedioPago, Object[]> actuales = new HashMap<>();
        for (Object[] fila : em.createQuery("SELECT v.medioPago, COUNT(v), SUM(v.importe) FROM Venta v "
                + "WHERE v.puntoVenta.id = :p AND v.vendedora.id = :v AND v.fecha = :f GROUP BY v.medioPago",
                Object[].class).setParameter("p", punto).setParameter("v", vendedora).setParameter("f", fecha)
                .getResultList()) {
            actuales.put((MedioPago) fila[0], fila);
        }
        for (DetalleCierre d : detalles) {
            Object[] fila = actuales.remove(d.getMedioPago());
            long ventas = fila == null ? 0 : ((Number) fila[1]).longValue();
            BigDecimal importe = fila == null ? BigDecimal.ZERO : (BigDecimal) fila[2];
            if (ventas != d.getVentas() || importe.compareTo(d.getEsperado()) != 0) {
                return false;
            }
        }
        return actuales.isEmpty();
    }

    private static boolean existeCierre(EntityManager em, int punto, int vendedora, LocalDate fecha) {
        return em.createQuery("SELECT COUNT(c) FROM CierreCaja c WHERE c.puntoVenta.id = :p "
                + "AND c.vendedora.id = :v AND c.fecha = :f", Long.class)
                .setParameter("p", punto).setParameter("v", vendedora).setParameter("f", fecha)
                .getSingleResult() > 0;
    }

    private static Map<Integer, String> nombresProducto(EntityManager em) {
        Map<Integer, String> nombres = new HashMap<>();
        for (Object fila : em.createNativeQuery("SELECT id_producto, nombre FROM producto").getResultList()) {
            Object[] columnas = (Object[]) fila;
            nombres.put(((Number) columnas[0]).intValue(), (String) columnas[1]);
        }
        return nombres;
    }

    private static EntityManager abrir() {
        try {
            return JPAUtil.crearEntityManager();
        } catch (SQLException exception) {
            throw new ServicioException("No se pudo conectar con la base de datos de la caja.", exception);
        }
    }

    private static <T> T leer(Function<EntityManager, T> consulta) {
        EntityManager em = abrir();
        try {
            return consulta.apply(em);
        } finally {
            em.close();
        }
    }

    /** Ejecuta en una transacción: commit si todo sale bien; rollback ante cualquier excepción. */
    private static <T> T escribir(Function<EntityManager, T> operacion) {
        EntityManager em = abrir();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            T resultado = operacion.apply(em);
            tx.commit();
            return resultado;
        } catch (RuntimeException exception) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }
}
