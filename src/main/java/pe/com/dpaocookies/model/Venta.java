package pe.com.dpaocookies.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

/**
 * Venta en tienda de un sabor, con su medio de pago. Cada venta queda enlazada al movimiento
 * VENTA del Kardex que descontó el stock en la misma transacción ({@code id_movimiento}).
 */
@Entity
@Table(name = "venta")
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_venta")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_punto_venta", nullable = false)
    private PuntoVenta puntoVenta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_vendedora", nullable = false)
    private Vendedora vendedora;

    @Column(name = "id_producto", nullable = false)
    private Integer idProducto;

    /** Nombre del sabor al momento de la consulta (no se persiste). */
    @javax.persistence.Transient
    private String nombreProducto;

    @Column(nullable = false)
    private int cantidad;

    @Column(name = "precio_unitario", nullable = false, precision = 10, scale = 2)
    private BigDecimal precioUnitario;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal importe;

    @Enumerated(EnumType.STRING)
    @Column(name = "medio_pago", nullable = false, columnDefinition = "ENUM('EFECTIVO','YAPE','PLIN','TRANSFERENCIA')")
    private MedioPago medioPago;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @Column(name = "id_movimiento", nullable = false, unique = true)
    private Long idMovimiento;

    protected Venta() {
        // Requerido por JPA.
    }

    public Venta(PuntoVenta puntoVenta, Vendedora vendedora, Integer idProducto, int cantidad,
            BigDecimal precioUnitario, MedioPago medioPago, LocalDate fecha, Long idMovimiento) {
        this.puntoVenta = puntoVenta;
        this.vendedora = vendedora;
        this.idProducto = idProducto;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
        this.importe = precioUnitario.multiply(BigDecimal.valueOf(cantidad));
        this.medioPago = medioPago;
        this.fecha = fecha;
        this.idMovimiento = idMovimiento;
    }

    public Long getId() {
        return id;
    }

    /** Para pruebas sin base de datos. */
    public void setId(Long id) {
        this.id = id;
    }

    public PuntoVenta getPuntoVenta() {
        return puntoVenta;
    }

    public Vendedora getVendedora() {
        return vendedora;
    }

    public Integer getIdProducto() {
        return idProducto;
    }

    public String getNombreProducto() {
        return nombreProducto;
    }

    public void setNombreProducto(String nombreProducto) {
        this.nombreProducto = nombreProducto;
    }

    public int getCantidad() {
        return cantidad;
    }

    public BigDecimal getPrecioUnitario() {
        return precioUnitario;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public MedioPago getMedioPago() {
        return medioPago;
    }

    public void setMedioPago(MedioPago medioPago) {
        this.medioPago = medioPago;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalDateTime getFechaRegistro() {
        return fechaRegistro;
    }

    public Long getIdMovimiento() {
        return idMovimiento;
    }
}
