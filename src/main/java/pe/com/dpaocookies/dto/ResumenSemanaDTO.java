package pe.com.dpaocookies.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Resumen de los cierres de caja de una semana (lunes a domingo) en un punto de venta. */
public class ResumenSemanaDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String local;
    private LocalDate desde;
    private LocalDate hasta;
    private int cierres;
    private int cierresConDiferencia;
    private List<MedioCajaDTO> medios;

    public ResumenSemanaDTO() {
    }

    public ResumenSemanaDTO(String local, LocalDate desde, LocalDate hasta, int cierres, int cierresConDiferencia,
            List<MedioCajaDTO> medios) {
        this.local = local;
        this.desde = desde;
        this.hasta = hasta;
        this.cierres = cierres;
        this.cierresConDiferencia = cierresConDiferencia;
        this.medios = medios;
    }

    public String getLocal() { return local; }
    public LocalDate getDesde() { return desde; }
    public LocalDate getHasta() { return hasta; }
    public int getCierres() { return cierres; }
    public int getCierresConDiferencia() { return cierresConDiferencia; }
    public List<MedioCajaDTO> getMedios() { return medios; }
}
