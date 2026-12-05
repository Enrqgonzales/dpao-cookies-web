package pe.com.dpaocookies.model;

import java.util.Arrays;
import pe.com.dpaocookies.exception.NegocioException;

/**
 * Medios de pago aceptados en tienda: lista CERRADA. En la hoja de Excel del dueño cada venta se
 * anotaba con una letra libre (E, Y, P, T) y una «R» inexistente dejó una venta sin cobrar;
 * aquí no hay forma de registrar un medio fuera de esta lista.
 */
public enum MedioPago {
    EFECTIVO("Efectivo", 'E'),
    YAPE("Yape", 'Y'),
    PLIN("Plin", 'P'),
    TRANSFERENCIA("Transferencia", 'T');

    private final String etiqueta;
    private final char letra;

    MedioPago(String etiqueta, char letra) {
        this.etiqueta = etiqueta;
        this.letra = letra;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /** Letra con la que se anotaba en la hoja de control diario. */
    public char getLetra() {
        return letra;
    }

    /** Acepta el nombre ({@code YAPE}) o la letra de la hoja ({@code Y}), sin distinguir mayúsculas. */
    public static MedioPago desde(String valor) {
        if (valor != null) {
            String limpio = valor.trim().toUpperCase();
            for (MedioPago medio : values()) {
                if (medio.name().equals(limpio) || (limpio.length() == 1 && medio.letra == limpio.charAt(0))) {
                    return medio;
                }
            }
        }
        throw new NegocioException("Medio de pago no válido. Usa: "
                + String.join(", ", Arrays.stream(values()).map(MedioPago::getEtiqueta).toList()) + ".");
    }
}
