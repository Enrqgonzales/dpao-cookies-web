package pe.com.dpaocookies.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/** Cuadre de un medio de pago: ventas, esperado, declarado y diferencia (declarado − esperado). */
public class MedioCajaDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String medio;
    private String etiqueta;
    private int ventas;
    private BigDecimal esperado;
    private BigDecimal declarado;

    public MedioCajaDTO() {
    }

    public MedioCajaDTO(String medio, String etiqueta, int ventas, BigDecimal esperado, BigDecimal declarado) {
        this.medio = medio;
        this.etiqueta = etiqueta;
        this.ventas = ventas;
        this.esperado = esperado;
        this.declarado = declarado;
    }

    public String getMedio() { return medio; }
    public String getEtiqueta() { return etiqueta; }
    public int getVentas() { return ventas; }
    public BigDecimal getEsperado() { return esperado; }
    public BigDecimal getDeclarado() { return declarado; }

    /** {@code null} mientras no se declare el monto. */
    public BigDecimal getDiferencia() {
        return declarado == null ? null : declarado.subtract(esperado);
    }

    /** {@code cuadra}, {@code falta}, {@code sobra} o {@code pendiente}. */
    public String getEstado() {
        BigDecimal diferencia = getDiferencia();
        if (diferencia == null) {
            return "pendiente";
        }
        return diferencia.signum() == 0 ? "cuadra" : diferencia.signum() < 0 ? "falta" : "sobra";
    }
}
