package pe.com.dpaocookies.util;

import java.math.BigDecimal;
import org.apache.commons.lang3.StringUtils;
import pe.com.dpaocookies.exception.NegocioException;

/** Reglas de formato compartidas; coinciden con las columnas DECIMAL(10,2) y VARCHAR. */
public final class Validacion {

    public static final BigDecimal MAXIMO = new BigDecimal("99999999.99");

    private Validacion() {
    }

    /** Texto escrito (no vacío) y dentro del límite de la columna. */
    public static boolean esTexto(String valor, int limite) {
        return StringUtils.isNotBlank(valor) && StringUtils.trim(valor).length() <= limite;
    }

    /** Número de 0 o más, con hasta dos decimales, que cabe en DECIMAL(10,2). */
    public static boolean esDecimal(BigDecimal valor) {
        return valor != null && valor.signum() >= 0 && valor.scale() <= 2 && valor.compareTo(MAXIMO) <= 0;
    }

    public static String texto(String valor, int limite, String campo) {
        if (!esTexto(valor, limite)) {
            throw new NegocioException(campo + ": escríbelo (hasta " + limite + " caracteres).");
        }
        return valor.trim();
    }

    public static BigDecimal decimal(BigDecimal valor) {
        if (!esDecimal(valor)) {
            throw new NegocioException("Escribe un número de 0 o más, con hasta dos decimales.");
        }
        return valor;
    }


    /** Un identificador válido es mayor que cero; si no, se avisa con el mensaje del campo. */
    public static int identificador(int valor, String mensaje) {
        if (valor <= 0) {
            throw new NegocioException(mensaje);
        }
        return valor;
    }
}
