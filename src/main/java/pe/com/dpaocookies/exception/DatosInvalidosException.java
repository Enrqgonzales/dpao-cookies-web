package pe.com.dpaocookies.exception;

import com.google.common.base.Joiner;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Uno o más campos de un formulario no cumplen las reglas. Guarda cada mensaje con la clave
 * de su campo para mostrarlos todos a la vez, cada uno junto a su campo.
 */
public class DatosInvalidosException extends NegocioException {

    private final Map<String, String> errores;

    /** @param errores clave del campo → mensaje, en el orden del formulario (no vacío) */
    public DatosInvalidosException(Map<String, String> errores) {
        super(Joiner.on(' ').join(errores.values()));
        this.errores = Collections.unmodifiableMap(new LinkedHashMap<>(errores));
    }

    public Map<String, String> getErrores() {
        return errores;
    }
}
