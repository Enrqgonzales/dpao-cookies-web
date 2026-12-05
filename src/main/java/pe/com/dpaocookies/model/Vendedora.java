package pe.com.dpaocookies.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

/** Persona responsable de las ventas y de la caja de un punto de venta. Tabla {@code vendedora}. */
@Entity
@Table(name = "vendedora")
public class Vendedora {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_vendedora")
    private Integer id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_punto_venta", nullable = false)
    private PuntoVenta puntoVenta;

    @Column(nullable = false)
    private boolean activo = true;

    protected Vendedora() {
        // Requerido por JPA.
    }

    public Vendedora(Integer id, String nombre, PuntoVenta puntoVenta) {
        this.id = id;
        this.nombre = nombre;
        this.puntoVenta = puntoVenta;
    }

    public Integer getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public PuntoVenta getPuntoVenta() {
        return puntoVenta;
    }

    public boolean isActivo() {
        return activo;
    }
}
