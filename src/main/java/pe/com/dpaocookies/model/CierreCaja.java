package pe.com.dpaocookies.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.CollectionTable;
import javax.persistence.Column;
import javax.persistence.ElementCollection;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OrderBy;
import javax.persistence.Table;

/**
 * Cierre diario de caja de una vendedora en un punto de venta: total esperado según las ventas
 * registradas, total declarado, diferencia y, si la hay, su motivo y detalle.
 */
@Entity
@Table(name = "cierre_caja")
public class CierreCaja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cierre")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_punto_venta", nullable = false)
    private PuntoVenta puntoVenta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_vendedora", nullable = false)
    private Vendedora vendedora;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "total_esperado", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalEsperado;

    @Column(name = "total_declarado", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalDeclarado;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal diferencia;

    @Column(length = 60)
    private String motivo;

    @Column(length = 255)
    private String detalle;

    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cierre_detalle", joinColumns = @JoinColumn(name = "id_cierre"))
    @OrderBy("medioPago")
    private List<DetalleCierre> detalles = new ArrayList<>();

    protected CierreCaja() {
        // Requerido por JPA.
    }

    public CierreCaja(PuntoVenta puntoVenta, Vendedora vendedora, LocalDate fecha,
            List<DetalleCierre> detalles, String motivo, String detalle) {
        this.puntoVenta = puntoVenta;
        this.vendedora = vendedora;
        this.fecha = fecha;
        this.detalles = new ArrayList<>(detalles);
        this.totalEsperado = detalles.stream().map(DetalleCierre::getEsperado).reduce(BigDecimal.ZERO, BigDecimal::add);
        this.totalDeclarado = detalles.stream().map(DetalleCierre::getDeclarado).reduce(BigDecimal.ZERO, BigDecimal::add);
        this.diferencia = totalDeclarado.subtract(totalEsperado);
        this.motivo = motivo;
        this.detalle = detalle;
    }

    public Long getId() {
        return id;
    }

    public PuntoVenta getPuntoVenta() {
        return puntoVenta;
    }

    public Vendedora getVendedora() {
        return vendedora;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public BigDecimal getTotalEsperado() {
        return totalEsperado;
    }

    public BigDecimal getTotalDeclarado() {
        return totalDeclarado;
    }

    public BigDecimal getDiferencia() {
        return diferencia;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getDetalle() {
        return detalle;
    }

    public LocalDateTime getFechaRegistro() {
        return fechaRegistro;
    }

    public List<DetalleCierre> getDetalles() {
        return detalles;
    }
}
