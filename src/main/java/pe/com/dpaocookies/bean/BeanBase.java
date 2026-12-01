package pe.com.dpaocookies.bean;

import java.io.Serializable;
import pe.com.dpaocookies.exception.AplicacionException;
import pe.com.dpaocookies.exception.DatosInvalidosException;
import pe.com.dpaocookies.facade.InventarioFacade;

/**
 * Base de los beans de pantalla: la fachada y la vista se crean al primer uso y no se
 * serializan con el estado de la vista (se recrean si la sesión se restaura).
 */
public abstract class BeanBase implements Serializable {

    private static final long serialVersionUID = 1L;

    private transient InventarioFacade facade;
    private transient Vista vista;

    protected BeanBase() {
    }

    /** Para pruebas: fachada y vista falsas. */
    protected BeanBase(InventarioFacade facade, Vista vista) {
        this.facade = facade;
        this.vista = vista;
    }

    protected InventarioFacade facade() {
        if (facade == null) {
            facade = new InventarioFacade();
        }
        return facade;
    }

    protected Vista vista() {
        if (vista == null) {
            vista = new VistaJsf();
        }
        return vista;
    }

    /**
     * Muestra el error de un formulario: cada campo inválido recibe su mensaje junto a él
     * ({@code formulario:codigo}); lo demás (código repetido, falla de conexión) va arriba.
     */
    protected void mostrarError(String idFormulario, AplicacionException exception) {
        if (exception instanceof DatosInvalidosException) {
            ((DatosInvalidosException) exception).getErrores()
                    .forEach((campo, mensaje) -> vista().errorEn(idFormulario + ":" + campo, mensaje));
        } else {
            vista().errorEn(idFormulario, exception.getMessage());
        }
    }

    /** Redirección tras un POST correcto (Post/Redirect/Get). */
    protected static String redirigir(String pagina) {
        return pagina + "?faces-redirect=true";
    }
}
