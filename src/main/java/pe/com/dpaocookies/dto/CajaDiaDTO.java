package pe.com.dpaocookies.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Caja de una vendedora en un día: ventas, cuadre por medio de pago y, si existe, su cierre. */
public class CajaDiaDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String puntoVenta;
    private int idVendedora;
    private String vendedora;
    private LocalDate fecha;
    private List<VentaDTO> ventas;
    private List<MedioCajaDTO> medios;
    private int unidades;
    private BigDecimal totalEsperado;
    private CierreDTO cierre;

    public CajaDiaDTO() {
    }

    public CajaDiaDTO(String puntoVenta, int idVendedora, String vendedora, LocalDate fecha, List<VentaDTO> ventas,
            List<MedioCajaDTO> medios, int unidades, BigDecimal totalEsperado, CierreDTO cierre) {
        this.puntoVenta = puntoVenta;
        this.idVendedora = idVendedora;
        this.vendedora = vendedora;
        this.fecha = fecha;
        this.ventas = ventas;
        this.medios = medios;
        this.unidades = unidades;
        this.totalEsperado = totalEsperado;
        this.cierre = cierre;
    }

    public String getPuntoVenta() { return puntoVenta; }
    public int getIdVendedora() { return idVendedora; }
    public String getVendedora() { return vendedora; }
    public LocalDate getFecha() { return fecha; }
    public List<VentaDTO> getVentas() { return ventas; }
    public List<MedioCajaDTO> getMedios() { return medios; }
    public int getUnidades() { return unidades; }
    public BigDecimal getTotalEsperado() { return totalEsperado; }
    public CierreDTO getCierre() { return cierre; }

    public boolean isCerrada() {
        return cierre != null;
    }
}
