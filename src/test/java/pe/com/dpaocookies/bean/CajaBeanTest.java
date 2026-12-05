package pe.com.dpaocookies.bean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.com.dpaocookies.bean.Dobles.FachadaFalsa;
import pe.com.dpaocookies.bean.Dobles.VistaFalsa;
import pe.com.dpaocookies.dto.MedioCajaDTO;
import pe.com.dpaocookies.dto.ResumenSemanaDTO;
import pe.com.dpaocookies.dto.SolicitudVentaDTO;
import pe.com.dpaocookies.facade.CajaFacade;
import pe.com.dpaocookies.support.CajaEnMemoria;

/** Pantalla de caja sin JSF: elección de vendedora, cuadre en vivo y cierre con justificación. */
class CajaBeanTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 2);
    private final VistaFalsa vista = new VistaFalsa();
    private CajaEnMemoria repositorio;
    private CajaFacade cajaFacade;
    private CajaBean bean;

    @BeforeEach
    void preparar() {
        repositorio = new CajaEnMemoria();
        cajaFacade = new CajaFacade(repositorio, () -> HOY);
        SesionBean sesion = new SesionBean();
        sesion.abrir("dueno", "Plaza Mayor");
        bean = new CajaBean(cajaFacade, new FachadaFalsa(), vista, sesion);
    }

    private void vender(int idProducto, int cantidad, String medio) {
        cajaFacade.registrarVenta("Plaza Mayor", new SolicitudVentaDTO(1, idProducto, cantidad, medio));
    }

    private void declarar(String efectivo, String yape, String plin, String transferencia) {
        bean.getDeclarado().put("EFECTIVO", new BigDecimal(efectivo));
        bean.getDeclarado().put("YAPE", new BigDecimal(yape));
        bean.getDeclarado().put("PLIN", new BigDecimal(plin));
        bean.getDeclarado().put("TRANSFERENCIA", new BigDecimal(transferencia));
    }

    @Test
    void sinVendedoraEnLaDireccionEligeLaPrimeraDelLocal() {
        bean.preparar();
        assertEquals(1, bean.getVendedora());
        assertEquals(2, bean.getVendedoras().size());
        assertEquals(HOY, bean.getCaja().getFecha());
        assertEquals("miércoles 2 de diciembre", bean.getFechaTexto());
        assertEquals(bean.getVendedoras().get(0).getNombre(), bean.getNombreVendedora(), "el resumen del cierre dice quién atiende");
    }

    @Test
    void unaVendedoraDeOtroLocalSeReemplazaPorUnaDelLocal() {
        bean.setVendedora(3);
        bean.preparar();
        assertEquals(1, bean.getVendedora());
    }

    @Test
    void enElPostbackLaVendedoraNoSePierde() {
        bean.setVendedora(2);
        bean.setVendedora(0);
        assertEquals(2, bean.getVendedora());
    }

    @Test
    void elCuadreSeCalculaMientrasSeEscribenLosMontos() {
        vender(1, 2, "EFECTIVO");
        vender(11, 1, "YAPE");
        bean.preparar();

        assertNull(bean.getDiferenciaTotal());
        bean.getDeclarado().put("EFECTIVO", new BigDecimal("14.00"));
        MedioCajaDTO efectivo = bean.getCuadre().get(0);
        assertEquals("cuadra", efectivo.getEstado());
        assertNull(bean.getDiferenciaTotal());

        declarar("14.00", "5.00", "0.00", "0.00");
        assertEquals(new BigDecimal("-4.00"), bean.getDiferenciaTotal());
        assertEquals(new BigDecimal("19.00"), bean.getTotalDeclarado());
        assertTrue(bean.isConDiferencia());
    }

    @Test
    void cerrarSinDiferenciaRedirigeYAvisaQueCuadra() {
        vender(1, 2, "EFECTIVO");
        bean.preparar();
        declarar("14.00", "0.00", "0.00", "0.00");

        assertEquals("caja?faces-redirect=true&vendedora=1", bean.cerrar());
        assertEquals(List.of("Caja cerrada · cuadra al céntimo"), vista.exitos);
        assertEquals(1, repositorio.cierres.size());
    }

    @Test
    void conDiferenciaSinMotivoNoCierraYMarcaElFormulario() {
        vender(1, 2, "EFECTIVO");
        bean.preparar();
        declarar("10.00", "0.00", "0.00", "0.00");

        assertNull(bean.cerrar());
        assertEquals(1, vista.erroresEn.size());
        assertTrue(vista.erroresEn.get(0).startsWith("cierre|"));
        assertTrue(repositorio.cierres.isEmpty());
    }

    @Test
    void conDiferenciaJustificadaCierraYMuestraElMonto() {
        vender(1, 2, "EFECTIVO");
        bean.preparar();
        declarar("10.00", "0.00", "0.00", "0.00");
        bean.setMotivo("Vuelto mal entregado");
        bean.setDetalle("Se entregaron S/ 4 de más de vuelto.");

        assertEquals("caja?faces-redirect=true&vendedora=1", bean.cerrar());
        assertEquals(List.of("Caja cerrada · diferencia de S/ 4.00 justificada"), vista.exitos);
    }

    @Test
    void siOtraPestanaYaCerroLaCajaSeAvisaYSeMuestraCerrada() {
        vender(1, 2, "EFECTIVO");
        bean.preparar();
        CajaBean otraPestana = new CajaBean(cajaFacade, new FachadaFalsa(), vista, sesionPlaza());
        otraPestana.preparar();
        otraPestana.getDeclarado().put("EFECTIVO", new BigDecimal("14.00"));
        otraPestana.getDeclarado().put("YAPE", BigDecimal.ZERO);
        otraPestana.getDeclarado().put("PLIN", BigDecimal.ZERO);
        otraPestana.getDeclarado().put("TRANSFERENCIA", BigDecimal.ZERO);
        otraPestana.cerrar();
        vista.exitos.clear();

        assertEquals("caja?faces-redirect=true&vendedora=1", bean.cerrar(), "esta pestaña seguía mostrando la caja abierta");
        assertEquals(List.of(CajaBean.MENSAJE_CERRADA_EN_OTRA), vista.exitos);
        assertTrue(vista.erroresEn.isEmpty());
        assertEquals(1, repositorio.cierres.size());
    }

    @Test
    void unaCajaCerradaMuestraLoGuardadoYNoLoEscrito() {
        vender(1, 2, "EFECTIVO");
        bean.preparar();
        declarar("14.00", "0.00", "0.00", "0.00");
        bean.cerrar();

        CajaBean otra = new CajaBean(cajaFacade, new FachadaFalsa(), vista, sesionPlaza());
        otra.preparar();
        assertTrue(otra.getCaja().isCerrada());
        otra.getDeclarado().put("EFECTIVO", new BigDecimal("99.00"));
        assertEquals(new BigDecimal("14.00"), otra.getCuadre().get(0).getDeclarado());
        assertFalse(otra.isConDiferencia());
    }

    @Test
    void ofreceLosMotivosYLosCuatroMedios() {
        assertEquals(CajaFacade.MOTIVOS, bean.getMotivos());
        assertEquals(4, bean.getMedios().length);
        assertEquals(HOY, bean.getHoy());
    }

    private static SesionBean sesionPlaza() {
        SesionBean sesion = new SesionBean();
        sesion.abrir("dueno", "Plaza Mayor");
        return sesion;
    }

    @Test
    void elResumenDeLaSemanaEsDelLocalDeLaSesion() {
        vender(1, 2, "EFECTIVO");
        declarar("14.00", "0", "0", "0");
        bean.preparar();
        bean.cerrar();
        ResumenSemanaDTO semana = bean.getSemana();
        assertEquals("Plaza Mayor", semana.getLocal());
        assertEquals(LocalDate.of(2026, 11, 30), semana.getDesde());
        assertEquals(1, semana.getCierres());
        assertEquals(new BigDecimal("14.00"), semana.getMedios().get(0).getDeclarado());
        assertEquals("30 nov. al 6 dic.", bean.getSemanaTexto());
    }
}
