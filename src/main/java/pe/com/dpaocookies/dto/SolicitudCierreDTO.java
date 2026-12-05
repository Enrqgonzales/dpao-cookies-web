package pe.com.dpaocookies.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Datos de entrada del cierre: monto declarado por medio de pago y, si hay diferencia, su explicación. */
public class SolicitudCierreDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int idVendedora;
    private LocalDate fecha;
    private Map<String, BigDecimal> declarado = new LinkedHashMap<>();
    private String motivo;
    private String detalle;

    public SolicitudCierreDTO() {
    }

    public SolicitudCierreDTO(int idVendedora, LocalDate fecha, Map<String, BigDecimal> declarado,
            String motivo, String detalle) {
        this.idVendedora = idVendedora;
        this.fecha = fecha;
        this.declarado = declarado;
        this.motivo = motivo;
        this.detalle = detalle;
    }

    public int getIdVendedora() { return idVendedora; }
    public void setIdVendedora(int idVendedora) { this.idVendedora = idVendedora; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public Map<String, BigDecimal> getDeclarado() { return declarado; }
    public void setDeclarado(Map<String, BigDecimal> declarado) { this.declarado = declarado; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public String getDetalle() { return detalle; }
    public void setDetalle(String detalle) { this.detalle = detalle; }
}
