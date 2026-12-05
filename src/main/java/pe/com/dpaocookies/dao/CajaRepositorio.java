package pe.com.dpaocookies.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import pe.com.dpaocookies.model.CierreCaja;
import pe.com.dpaocookies.model.DetalleCierre;
import pe.com.dpaocookies.model.MedioPago;
import pe.com.dpaocookies.model.PuntoVenta;
import pe.com.dpaocookies.model.Vendedora;
import pe.com.dpaocookies.model.Venta;

/**
 * Persistencia del módulo de caja. Se define como interfaz (principio de inversión de
 * dependencias, la «D» de SOLID): la fachada no conoce JPA y las pruebas usan una versión en memoria.
 */
public interface CajaRepositorio {

    Optional<PuntoVenta> puntoPorNombre(String nombre);

    List<Vendedora> vendedoras(int idPuntoVenta);

    /**
     * Registra la venta y su movimiento VENTA del Kardex en UNA transacción: bloquea el sabor,
     * descuenta el stock, inserta el movimiento y la venta; si algo falla, no queda nada.
     *
     * @throws pe.com.dpaocookies.exception.StockInsuficienteException si no hay unidades suficientes
     */
    Venta registrarVenta(int idPuntoVenta, int idVendedora, int idProducto, int cantidad,
            MedioPago medio, LocalDate fecha);

    List<Venta> ventas(int idPuntoVenta, int idVendedora, LocalDate fecha);

    Optional<Venta> venta(long idVenta);

    /** Corrige el medio de pago de una venta (solo mientras su caja no esté cerrada). */
    Venta cambiarMedio(long idVenta, MedioPago medio);

    Optional<CierreCaja> cierre(int idPuntoVenta, int idVendedora, LocalDate fecha);

    CierreCaja guardarCierre(int idPuntoVenta, int idVendedora, LocalDate fecha,
            List<DetalleCierre> detalles, String motivo, String detalle);

    /** Últimos cierres, del más reciente al más antiguo. */
    List<CierreCaja> cierres(int limite);

    /** Cierres de un punto de venta entre dos fechas (ambas incluidas), del más antiguo al más reciente. */
    List<CierreCaja> cierres(int idPuntoVenta, LocalDate desde, LocalDate hasta);
}
