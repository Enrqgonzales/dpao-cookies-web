package pe.com.dpaocookies.dto;

import java.io.Serializable;

/** Vendedora de un punto de venta (para listas de selección). */
public class VendedoraDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private String nombre;

    public VendedoraDTO() {
    }

    public VendedoraDTO(int id, String nombre) {
        this.id = id;
        this.nombre = nombre;
    }

    public int getId() { return id; }
    public String getNombre() { return nombre; }
}
