package pe.com.dpaocookies.exception;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** El movimiento dejaría las existencias por debajo de cero. */
public class StockInsuficienteException extends NegocioException {

    private final BigDecimal disponible;
    private final BigDecimal solicitado;

    public StockInsuficienteException(BigDecimal disponible, BigDecimal solicitado) {
        super("Stock insuficiente: disponible " + dosDecimales(disponible)
                + ", solicitado " + dosDecimales(solicitado) + ".");
        this.disponible = disponible;
        this.solicitado = solicitado;
    }

    /** Las dos cifras con el mismo formato (100 → 100.00), como el resto de la pantalla. */
    private static String dosDecimales(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public BigDecimal getDisponible() {
        return disponible;
    }

    public BigDecimal getSolicitado() {
        return solicitado;
    }
}
