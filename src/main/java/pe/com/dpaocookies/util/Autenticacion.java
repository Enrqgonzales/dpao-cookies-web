package pe.com.dpaocookies.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.Function;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Valida la cuenta de acceso configurada fuera del código (DPAO_APP_USER y DPAO_APP_PASSWORD).
 * La usan el servlet de acceso (JSP) y el bean de acceso (JSF): la regla vive en un solo lugar.
 */
public class Autenticacion {

    private static final Logger LOGGER = LoggerFactory.getLogger(Autenticacion.class);

    private final Function<String, String> configuracion;

    public Autenticacion() {
        this(System::getenv);
    }

    public Autenticacion(Function<String, String> configuracion) {
        this.configuracion = configuracion;
    }

    /** {@code true} si la cuenta está configurada y coincide; compara la clave en tiempo constante. */
    public boolean valida(String usuario, String clave) {
        String usuarioEsperado = configuracion.apply("DPAO_APP_USER");
        String claveEsperada = configuracion.apply("DPAO_APP_PASSWORD");
        boolean correcta = usuarioEsperado != null && claveEsperada != null && !claveEsperada.isBlank()
                && usuarioEsperado.equals(usuario) && clave != null
                && MessageDigest.isEqual(claveEsperada.getBytes(StandardCharsets.UTF_8),
                        clave.getBytes(StandardCharsets.UTF_8));
        // Solo se registra el usuario escrito (en una sola línea), nunca la contraseña.
        String usuarioLog = StringUtils.normalizeSpace(usuario);
        if (correcta) {
            LOGGER.info("Ingreso correcto de {}", usuarioLog);
        } else {
            LOGGER.warn("Intento de ingreso fallido con el usuario {}", usuarioLog);
        }
        return correcta;
    }
}
