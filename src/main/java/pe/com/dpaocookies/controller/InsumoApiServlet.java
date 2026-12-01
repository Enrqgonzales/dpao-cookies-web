package pe.com.dpaocookies.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import pe.com.dpaocookies.dto.InsumoDTO;
import pe.com.dpaocookies.dto.MovimientoDTO;
import pe.com.dpaocookies.exception.AplicacionException;
import pe.com.dpaocookies.exception.DatosInvalidosException;
import pe.com.dpaocookies.exception.NegocioException;

/**
 * API REST de insumos que responde en JSON. Usa el mismo MVC de la aplicación:
 * modelo {@link InsumoDTO}, controlador este servlet y servicio {@code InventarioFacade}
 * (las mismas reglas que las pantallas JSF y JSP).
 *
 * <ul>
 *   <li>{@code GET  /api/insumos}: lista los insumos.</li>
 *   <li>{@code POST /api/insumos}: registra un insumo enviado en JSON.</li>
 *   <li>{@code PUT  /api/insumos/{id}}: fija el stock contado ({@code {"stockContado": 12.5}});
 *       la diferencia queda como AJUSTE en el Kardex.</li>
 * </ul>
 * La sesión y el token CSRF (cabecera {@code X-CSRF-Token}) los revisa {@link SeguridadFilter}.
 */
@WebServlet(name = "InsumoApiServlet", urlPatterns = {"/api/insumos", "/api/insumos/*"})
public class InsumoApiServlet extends BaseServlet {

    private static final long serialVersionUID = 1L;

    /** Convierte objetos Java a JSON y al revés; ignora campos que la API no usa. */
    static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS, true);

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (request.getPathInfo() != null) {
            responder(response, 404, mensaje("La ruta solicitada no existe."));
            return;
        }
        try {
            responder(response, 200, facade.listarInsumos());
        } catch (AplicacionException exception) {
            responderError(response, exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            InsumoDTO datos = leerInsumo(request.getInputStream());
            int id = facade.registrarInsumo(datos);
            Map<String, Object> respuesta = mensaje("Insumo registrado correctamente.");
            respuesta.put("idInsumo", id);
            responder(response, 201, respuesta);
        } catch (JsonProcessingException exception) {
            responder(response, 400, mensaje("El cuerpo de la solicitud no es un JSON válido."));
        } catch (AplicacionException exception) {
            responderError(response, exception);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        int idInsumo = idDeRuta(request.getPathInfo());
        if (idInsumo <= 0) {
            responder(response, 404, mensaje("Indica el insumo en la ruta, por ejemplo /api/insumos/5."));
            return;
        }
        try {
            BigDecimal contado = leerStockContado(request.getInputStream());
            Optional<MovimientoDTO> ajuste = facade.ajustarStockInsumo(idInsumo, contado);
            Map<String, Object> respuesta;
            if (ajuste.isPresent()) {
                respuesta = mensaje("Stock actualizado; ajuste registrado en el Kardex.");
                respuesta.put("stockAnterior", ajuste.get().getStockAnterior());
                respuesta.put("stockPosterior", ajuste.get().getStockPosterior());
            } else {
                respuesta = mensaje("El stock no cambió; no se registró ningún movimiento.");
            }
            responder(response, 200, respuesta);
        } catch (JsonProcessingException exception) {
            responder(response, 400, mensaje("El cuerpo de la solicitud no es un JSON válido."));
        } catch (AplicacionException exception) {
            responderError(response, exception);
        }
    }

    static InsumoDTO leerInsumo(InputStream cuerpo) throws IOException {
        InsumoDTO datos = JSON.readValue(cuerpo, InsumoDTO.class);
        if (datos == null) {
            throw new NegocioException("Los datos del insumo son obligatorios.");
        }
        return datos;
    }

    /** {@code null} si falta el número: la fachada responde con el mensaje del campo. */
    static BigDecimal leerStockContado(InputStream cuerpo) throws IOException {
        JsonNode nodo = JSON.readTree(cuerpo);
        if (nodo == null || !nodo.hasNonNull("stockContado") || !nodo.get("stockContado").isNumber()) {
            return null;
        }
        return nodo.get("stockContado").decimalValue();
    }

    /** "/5" → 5; cualquier otra cosa → -1. */
    static int idDeRuta(String ruta) {
        if (ruta == null || !ruta.matches("/\\d{1,9}")) {
            return -1;
        }
        return Integer.parseInt(ruta.substring(1));
    }

    /** Errores de datos o de negocio → 400; falla del servidor o la base de datos → 500. */
    static int estado(AplicacionException exception) {
        return exception instanceof NegocioException ? 400 : 500;
    }

    private static void responderError(HttpServletResponse response, AplicacionException exception)
            throws IOException {
        Map<String, Object> respuesta = mensaje(exception.getMessage());
        if (exception instanceof DatosInvalidosException) {
            respuesta.put("errores", ((DatosInvalidosException) exception).getErrores());
        }
        responder(response, estado(exception), respuesta);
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
