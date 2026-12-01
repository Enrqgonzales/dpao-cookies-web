package pe.com.dpaocookies.controller;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import pe.com.dpaocookies.util.JPAUtil;

/** Al detener o redesplegar la aplicación cierra la fábrica de JPA. */
@WebListener
public class CierreJPAListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent evento) {
        // JPA se inicia al primer uso (JPAUtil).
    }

    @Override
    public void contextDestroyed(ServletContextEvent evento) {
        JPAUtil.cerrar();
    }
}
