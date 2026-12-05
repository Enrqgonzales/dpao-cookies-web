package pe.com.dpaocookies.dto;

import java.io.Serializable;

/** Datos de entrada de una venta (pantalla de caja o {@code POST /api/caja/ventas}). */
public class SolicitudVentaDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int idVendedora;
    private int idProducto;
    private int cantidad;
    private String medioPago;

    public SolicitudVentaDTO() {
    }

    public SolicitudVentaDTO(int idVendedora, int idProducto, int cantidad, String medioPago) {
        this.idVendedora = idVendedora;
        this.idProducto = idProducto;
        this.cantidad = cantidad;
        this.medioPago = medioPago;
    }

    public int getIdVendedora() { return idVendedora; }
    public void setIdVendedora(int idVendedora) { this.idVendedora = idVendedora; }
    public int getIdProducto() { return idProducto; }
    public void setIdProducto(int idProducto) { this.idProducto = idProducto; }
    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }
    public String getMedioPago() { return medioPago; }
    public void setMedioPago(String medioPago) { this.medioPago = medioPago; }
}
