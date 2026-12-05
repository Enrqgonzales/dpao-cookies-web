package pe.com.dpaocookies.model;

import java.math.BigDecimal;
import javax.persistence.Column;
import javax.persistence.Embeddable;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;

/** Línea de un cierre: lo esperado según las ventas y lo declarado para un medio de pago. */
@Embeddable
public class DetalleCierre {

    @Enumerated(EnumType.STRING)
    @Column(name = "medio_pago", nullable = false, columnDefinition = "ENUM('EFECTIVO','YAPE','PLIN','TRANSFERENCIA')")
    private MedioPago medioPago;

    @Column(nullable = false)
    private int ventas;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal esperado;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal declarado;

    protected DetalleCierre() {
        // Requerido por JPA.
    }

    public DetalleCierre(MedioPago medioPago, int ventas, BigDecimal esperado, BigDecimal declarado) {
        this.medioPago = medioPago;
        this.ventas = ventas;
        this.esperado = esperado;
        this.declarado = declarado;
    }

    public MedioPago getMedioPago() {
        return medioPago;
    }

    public int getVentas() {
        return ventas;
    }

    public BigDecimal getEsperado() {
        return esperado;
    }

    public BigDecimal getDeclarado() {
        return declarado;
    }

    public BigDecimal getDiferencia() {
        return declarado.subtract(esperado);
    }
}
