package pe.com.dpaocookies.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import pe.com.dpaocookies.bean.SesionBean;
import pe.com.dpaocookies.dto.SolicitudVentaDTO;
import pe.com.dpaocookies.dto.VentaDTO;
import pe.com.dpaocookies.exception.AplicacionException;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.StockInsuficienteException;
import pe.com.dpaocookies.facade.CajaFacade;

/**
 * API REST de la caja que responde en JSON. Controlador del MVC: recibe la petición, llama a
 * {@link CajaFacade} (las mismas reglas que la pantalla JSF) y responde con el código HTTP.
 *
 * <ul>
 *   <li>{@code GET  /api/caja?vendedora=1}: ventas y cuadre del día de la vendedora.</li>
 *   <li>{@code GET  /api/caja/vendedoras}: vendedoras del local de la sesión.</li>
 *   <li>{@code GET  /api/caja/cierres}: últimos cierres.</li>
 *   <li>{@code GET  /api/caja/semana?fecha=2026-12-02}: resumen de la semana (lunes a domingo) del local.</li>
 *   <li>{@code POST /api/caja/ventas}: registra una venta y descuenta el stock en el Kardex (201).</li>
 *   <li>{@code PUT  /api/caja/ventas/{id}}: corrige el medio de pago de una venta.</li>
 * </ul>
 * La sesión y el token CSRF (cabecera {@code X-CSRF-Token}) los revisa {@link SeguridadFilter}.
 */
@WebServlet(name = "CajaApiServlet", urlPatterns = {"/api/caja", "/api/caja/*"})
public class CajaApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    static final String LOCAL_POR_DEFECTO = "Plaza Mayor";

    /** Las fechas viajan como texto ISO (2026-12-05), sin depender de otro módulo de Jackson. */
    static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(DeserializationFeature.ACCEPT_FLOAT_AS_INT, false)
            .registerModule(new SimpleModule().addSerializer(LocalDate.class, ToStringSerializer.instance));

    private transient CajaFacade caja;

    public CajaApiServlet() {
    }

    CajaApiServlet(CajaFacade caja) {
        this.caja = caja;
    }

    private CajaFacade caja() {
        if (caja == null) {
            caja = new CajaFacade();
        }
        return caja;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String ruta = request.getPathInfo();
        try {
            if (ruta == null || "/".equals(ruta)) {
                responder(response, 200, caja().caja(local(request), entero(request.getParameter("vendedora")),
                        fecha(request.getParameter("fecha"))));
            } else if ("/vendedoras".equals(ruta)) {
                responder(response, 200, caja().vendedoras(local(request)));
            } else if ("/semana".equals(ruta)) {
                responder(response, 200, caja().resumenSemana(local(request), fecha(request.getParameter("fecha"))));
            } else if ("/cierres".equals(ruta)) {
                int limite = entero(request.getParameter("limite"));
                responder(response, 200, caja().cierres(limite <= 0 || limite > 100 ? 30 : limite));
            } else {
                responder(response, 404, mensaje("La ruta solicitada no existe."));
            }
        } catch (AplicacionException exception) {
            responderError(response, exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!"/ventas".equals(request.getPathInfo())) {
            responder(response, 404, mensaje("La ruta solicitada no existe."));
            return;
        }
        try {
            SolicitudVentaDTO solicitud = JSON.readValue(request.getInputStream(), SolicitudVentaDTO.class);
            VentaDTO venta = caja().registrarVenta(local(request), solicitud);
            response.setHeader("Location", request.getContextPath() + "/api/caja/ventas/" + venta.getId());
            responder(response, 201, venta);
        } catch (JsonProcessingException exception) {
            responder(response, 400, mensaje("Los datos enviados no tienen el formato correcto."));
        } catch (AplicacionException exception) {
            responderError(response, exception);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        long idVenta = idVenta(request.getPathInfo());
        if (idVenta <= 0) {
            responder(response, 404, mensaje("Indica la venta en la ruta, por ejemplo /api/caja/ventas/5."));
            return;
        }
        try {
            SolicitudVentaDTO cambio = JSON.readValue(request.getInputStream(), SolicitudVentaDTO.class);
            responder(response, 200, caja().cambiarMedio(local(request), idVenta,
                    cambio == null ? null : cambio.getMedioPago()));
        } catch (JsonProcessingException exception) {
            responder(response, 400, mensaje("Los datos enviados no tienen el formato correcto."));
        } catch (AplicacionException exception) {
            responderError(response, exception);
        }
    }

    /** Punto de venta elegido al ingresar (Plaza Mayor o Delivery). */
    static String local(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        Object bean = sesion == null ? null : sesion.getAttribute("sesion");
        String local = bean instanceof SesionBean ? ((SesionBean) bean).getLocal() : null;
        return local == null || local.isBlank() ? LOCAL_POR_DEFECTO : local;
    }

    /** "/ventas/5" → 5; cualquier otra cosa → -1. */
    static long idVenta(String ruta) {
        if (ruta == null || !ruta.matches("/ventas/\\d{1,12}")) {
            return -1;
        }
        return Long.parseLong(ruta.substring("/ventas/".length()));
    }

    private static int entero(String texto) {
        try {
            return texto == null ? 0 : Integer.parseInt(texto.trim());
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private static LocalDate fecha(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException exception) {
            throw new NegocioException("Fecha no válida: usa el formato AAAA-MM-DD.");
        }
    }

    /** Stock insuficiente → 409; otros errores de negocio → 400; falla del servidor o la base → 500. */
    static int estado(AplicacionException exception) {
        if (exception instanceof StockInsuficienteException) {
            return 409;
        }
        return exception instanceof NegocioException ? 400 : 500;
    }

    private static void responderError(HttpServletResponse response, AplicacionException exception)
            throws IOException {
        responder(response, estado(exception), mensaje(exception.getMessage()));
    }

    private static Map<String, Object> mensaje(String texto) {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("mensaje", texto);
        return respuesta;
    }

    private static void responder(HttpServletResponse response, int estado, Object cuerpo) throws IOException {
        response.setStatus(estado);
        response.setContentType("application/json;charset=UTF-8");
        JSON.writeValue(response.getWriter(), cuerpo);
    }
}
