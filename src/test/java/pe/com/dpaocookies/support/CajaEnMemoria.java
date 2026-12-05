package pe.com.dpaocookies.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import pe.com.dpaocookies.dao.CajaRepositorio;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.StockInsuficienteException;
import pe.com.dpaocookies.model.CierreCaja;
import pe.com.dpaocookies.model.DetalleCierre;
import pe.com.dpaocookies.model.MedioPago;
import pe.com.dpaocookies.model.PuntoVenta;
import pe.com.dpaocookies.model.Vendedora;
import pe.com.dpaocookies.model.Venta;

/**
 * Repositorio de caja en memoria para las pruebas unitarias de la fachada: dos puntos de venta,
 * tres vendedoras y sabores con precio y stock. Imita las reglas que en MySQL aplican la
 * transacción y las restricciones (stock no negativo, un cierre por día).
 */
public class CajaEnMemoria implements CajaRepositorio {

    public final PuntoVenta plazaMayor = new PuntoVenta(1, "Plaza Mayor");
    public final PuntoVenta delivery = new PuntoVenta(2, "Delivery");
    public final Vendedora manana = new Vendedora(1, "Vendedora turno mañana", plazaMayor);
    public final Vendedora tarde = new Vendedora(2, "Vendedora turno tarde", plazaMayor);
    public final Vendedora repartidor = new Vendedora(3, "Repartidor delivery", delivery);
    public final Map<Integer, BigDecimal> precios = new HashMap<>();
    public final Map<Integer, BigDecimal> stock = new HashMap<>();
    public final Map<Integer, String> nombres = new HashMap<>();
    public final List<Venta> ventas = new ArrayList<>();
    public final List<CierreCaja> cierres = new ArrayList<>();
    private long secuencia;

    public CajaEnMemoria() {
        sabor(1, "Chispas", "7.00", 20);
        sabor(11, "Arándano", "9.00", 20);
        sabor(16, "Pistacho", "15.00", 1);
    }

    public final void sabor(int id, String nombre, String precio, int unidades) {
        nombres.put(id, nombre);
        precios.put(id, new BigDecimal(precio));
        stock.put(id, BigDecimal.valueOf(unidades).setScale(2));
    }

    @Override
    public Optional<PuntoVenta> puntoPorNombre(String nombre) {
        return List.of(plazaMayor, delivery).stream().filter(p -> p.getNombre().equals(nombre)).findFirst();
    }

    @Override
    public List<Vendedora> vendedoras(int idPuntoVenta) {
        return List.of(manana, tarde, repartidor).stream()
                .filter(v -> v.getPuntoVenta().getId() == idPuntoVenta).toList();
    }

    @Override
    public Venta registrarVenta(int idPuntoVenta, int idVendedora, int idProducto, int cantidad,
            MedioPago medio, LocalDate fecha) {
        if (cierre(idPuntoVenta, idVendedora, fecha).isPresent()) {
            throw new NegocioException("La caja de este día ya está cerrada: no se pueden agregar ventas.");
        }
        BigDecimal disponible = stock.get(idProducto);
        if (disponible == null) {
            throw new NegocioException("El sabor seleccionado no existe.");
        }
        BigDecimal unidades = BigDecimal.valueOf(cantidad).setScale(2);
        if (disponible.compareTo(unidades) < 0) {
            throw new StockInsuficienteException(disponible, unidades);
        }
        stock.put(idProducto, disponible.subtract(unidades));
        Vendedora vendedora = vendedoras(idPuntoVenta).stream().filter(v -> v.getId() == idVendedora).findFirst().orElseThrow();
        Venta venta = new Venta(vendedora.getPuntoVenta(), vendedora, idProducto, cantidad, precios.get(idProducto),
                medio, fecha, ++secuencia);
        venta.setId(secuencia);
        venta.setNombreProducto(nombres.get(idProducto));
        ventas.add(venta);
        return venta;
    }

    @Override
    public List<Venta> ventas(int idPuntoVenta, int idVendedora, LocalDate fecha) {
        return ventas.stream().filter(v -> v.getPuntoVenta().getId() == idPuntoVenta
                && v.getVendedora().getId() == idVendedora && v.getFecha().equals(fecha)).toList();
    }

    @Override
    public Optional<Venta> venta(long idVenta) {
        return ventas.stream().filter(v -> v.getId() == idVenta).findFirst();
    }

    @Override
    public Venta cambiarMedio(long idVenta, MedioPago medio) {
        Venta venta = venta(idVenta).orElseThrow(() -> new NegocioException("La venta no existe."));
        if (cierre(venta.getPuntoVenta().getId(), venta.getVendedora().getId(), venta.getFecha()).isPresent()) {
            throw new NegocioException("La caja de esa venta ya está cerrada: no se puede modificar.");
        }
        venta.setMedioPago(medio);
        return venta;
    }

    @Override
    public Optional<CierreCaja> cierre(int idPuntoVenta, int idVendedora, LocalDate fecha) {
        return cierres.stream().filter(c -> c.getPuntoVenta().getId() == idPuntoVenta
                && c.getVendedora().getId() == idVendedora && c.getFecha().equals(fecha)).findFirst();
    }

    @Override
    public CierreCaja guardarCierre(int idPuntoVenta, int idVendedora, LocalDate fecha,
            List<DetalleCierre> detalles, String motivo, String detalle) {
        Vendedora vendedora = vendedoras(idPuntoVenta).stream().filter(v -> v.getId() == idVendedora).findFirst().orElseThrow();
        CierreCaja cierre = new CierreCaja(vendedora.getPuntoVenta(), vendedora, fecha, detalles, motivo, detalle);
        cierres.add(cierre);
        return cierre;
    }

    @Override
    public List<CierreCaja> cierres(int limite) {
        return cierres.stream().limit(limite).toList();
    }

    @Override
    public List<CierreCaja> cierres(int idPuntoVenta, LocalDate desde, LocalDate hasta) {
        return cierres.stream().filter(c -> c.getPuntoVenta().getId() == idPuntoVenta
                && !c.getFecha().isBefore(desde) && !c.getFecha().isAfter(hasta)).toList();
    }
}
