package pe.com.dpaocookies.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Cierre de caja registrado. */
public class CierreDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private long id;
    private String puntoVenta;
    private String vendedora;
    private LocalDate fecha;
    private BigDecimal totalEsperado;
    private BigDecimal totalDeclarado;
    private BigDecimal diferencia;
    private String motivo;
    private String detalle;
    private List<MedioCajaDTO> medios;

    public CierreDTO() {
    }

    public CierreDTO(long id, String puntoVenta, String vendedora, LocalDate fecha, BigDecimal totalEsperado,
            BigDecimal totalDeclarado, BigDecimal diferencia, String motivo, String detalle,
            List<MedioCajaDTO> medios) {
        this.id = id;
        this.puntoVenta = puntoVenta;
        this.vendedora = vendedora;
        this.fecha = fecha;
        this.totalEsperado = totalEsperado;
        this.totalDeclarado = totalDeclarado;
        this.diferencia = diferencia;
        this.motivo = motivo;
        this.detalle = detalle;
        this.medios = medios;
    }

    public long getId() { return id; }
    public String getPuntoVenta() { return puntoVenta; }
    public String getVendedora() { return vendedora; }
    public LocalDate getFecha() { return fecha; }
    public BigDecimal getTotalEsperado() { return totalEsperado; }
    public BigDecimal getTotalDeclarado() { return totalDeclarado; }
    public BigDecimal getDiferencia() { return diferencia; }
    public String getMotivo() { return motivo; }
    public String getDetalle() { return detalle; }
    public List<MedioCajaDTO> getMedios() { return medios; }

    public boolean isCuadra() {
        return diferencia != null && diferencia.signum() == 0;
    }
}
