package pe.com.dpaocookies.controller;
import javax.servlet.*;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.UUID;

/**
 * Seguridad común a las vistas JSP, JSF y la API REST: UTF-8, cabeceras, token CSRF en todo
 * POST/PUT/DELETE (los formularios lo envían como parámetro {@code csrf}; las llamadas Ajax, en la
 * cabecera {@code X-CSRF-Token}) y sesión obligatoria.
 */
@WebFilter("/*")
public class SeguridadFilter implements Filter {
    static final String ACCESO_JSF = "/app/acceso.xhtml";
    static final String CABECERA_CSRF = "X-CSRF-Token";

    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest r=(HttpServletRequest)req; HttpServletResponse p=(HttpServletResponse)res;
        r.setCharacterEncoding("UTF-8");
        String db=System.getProperty("DPAO_DB_URL",System.getenv("DPAO_DB_URL"));
        if(db!=null && db.startsWith("jdbc:mysql://127.0.0.1:3307/dpao_test?"))
            p.setHeader("X-DPAO-Test-Database","isolated");
        p.setHeader("X-Content-Type-Options","nosniff"); p.setHeader("X-Frame-Options","DENY");
        p.setHeader("Referrer-Policy","same-origin");
        String path=r.getServletPath();
        // Archivos estáticos: sin fijar el charset de la respuesta; si se fija, Tomcat los lee con la
        // codificación del sistema y los vuelve a codificar (las tildes de un .js salían dañadas).
        if(path.startsWith("/assets/") || path.startsWith("/webjars/") || path.startsWith("/javax.faces.resource/")) { chain.doFilter(req,res); return; }
        p.setCharacterEncoding("UTF-8");
        p.setHeader("Cache-Control","no-store");
        HttpSession s=r.getSession();
        if(s.getAttribute("csrf")==null) s.setAttribute("csrf",UUID.randomUUID().toString());
        if(esApi(path)) { filtrarApi(r,p,s,chain); return; }
        String acceso=r.getContextPath()+(path.startsWith("/app/") ? ACCESO_JSF : "/acceso");
        if(requiereToken(r.getMethod()) && !s.getAttribute("csrf").equals(tokenEnviado(r))) {
            // Sin sesión previa (venció) no hay formulario válido que procesar: se vuelve a ingresar.
            if(s.isNew() && path.startsWith("/app/")) p.sendRedirect(acceso); else p.sendError(403);
            return;
        }
        if(!esPublica(path) && s.getAttribute("usuario")==null) { p.sendRedirect(acceso); return; }
        chain.doFilter(req,res);
    }

    /**
     * La API responde siempre JSON: sin sesión da 401 y sin token da 403. No redirige al acceso,
     * porque una llamada Ajax seguiría la redirección y recibiría la página HTML de ingreso.
     */
    private void filtrarApi(HttpServletRequest r, HttpServletResponse p, HttpSession s, FilterChain chain)
            throws IOException, ServletException {
        if(s.getAttribute("usuario")==null) { errorJson(p,401,"La sesión venció. Vuelve a ingresar."); return; }
        if(requiereToken(r.getMethod()) && !s.getAttribute("csrf").equals(tokenEnviado(r))) {
            errorJson(p,403,"La solicitud no tiene un token de seguridad válido. Recarga la página.");
            return;
        }
        chain.doFilter(r,p);
    }

    private static void errorJson(HttpServletResponse p, int estado, String mensaje) throws IOException {
        p.setStatus(estado);
        p.setContentType("application/json;charset=UTF-8");
        p.getWriter().write("{\"mensaje\":\"" + mensaje + "\"}");
    }

    /** GET, HEAD y OPTIONS solo consultan; los demás métodos cambian datos y exigen el token. */
    static boolean requiereToken(String metodo) {
        return !("GET".equals(metodo) || "HEAD".equals(metodo) || "OPTIONS".equals(metodo));
    }

    /** El token llega en la cabecera X-CSRF-Token (Ajax) o en el parámetro csrf (formularios). */
    private static String tokenEnviado(HttpServletRequest r) {
        return tokenEnviado(r.getHeader(CABECERA_CSRF), r.getParameter("csrf"));
    }

    static String tokenEnviado(String cabecera, String parametro) {
        return cabecera != null ? cabecera : parametro;
    }

    static boolean esApi(String path) {
        return path.equals("/api") || path.startsWith("/api/");
    }

    static boolean esPublica(String path) {
        return path.equals("/acceso") || path.equals(ACCESO_JSF) || path.equals("/index.jsp") || path.equals("/");
    }
}
