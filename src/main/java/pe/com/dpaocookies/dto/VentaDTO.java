package pe.com.dpaocookies.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/** Venta de tienda tal como la ven la pantalla de caja y la API REST. */
public class VentaDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private long id;
    private String hora;
    private int idProducto;
    private String sabor;
    private int cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal importe;
    private String medioPago;
    private String medioEtiqueta;
    private String vendedora;

    public VentaDTO() {
    }

    public VentaDTO(long id, String hora, int idProducto, String sabor, int cantidad, BigDecimal precioUnitario,
            BigDecimal importe, String medioPago, String medioEtiqueta, String vendedora) {
        this.id = id;
        this.hora = hora;
        this.idProducto = idProducto;
        this.sabor = sabor;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
        this.importe = importe;
        this.medioPago = medioPago;
        this.medioEtiqueta = medioEtiqueta;
        this.vendedora = vendedora;
    }

    public long getId() { return id; }
    public String getHora() { return hora; }
    public int getIdProducto() { return idProducto; }
    public String getSabor() { return sabor; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getImporte() { return importe; }
    public String getMedioPago() { return medioPago; }
    public String getMedioEtiqueta() { return medioEtiqueta; }
    public String getVendedora() { return vendedora; }
}
