package pe.com.dpaocookies.bean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.faces.bean.ManagedBean;
import javax.faces.bean.ManagedProperty;
import javax.faces.bean.ViewScoped;
import pe.com.dpaocookies.dto.CajaDiaDTO;
import pe.com.dpaocookies.dto.CierreDTO;
import pe.com.dpaocookies.dto.ResumenSemanaDTO;
import pe.com.dpaocookies.dto.MedioCajaDTO;
import pe.com.dpaocookies.dto.ProductoDTO;
import pe.com.dpaocookies.dto.SolicitudCierreDTO;
import pe.com.dpaocookies.dto.VendedoraDTO;
import pe.com.dpaocookies.exception.AplicacionException;
import pe.com.dpaocookies.facade.CajaFacade;
import pe.com.dpaocookies.facade.InventarioFacade;
import pe.com.dpaocookies.model.MedioPago;
import pe.com.dpaocookies.util.Formato;

/**
 * Pantalla de caja: ventas del día de una vendedora (se registran por Ajax contra la API REST)
 * y cierre con monto declarado por medio de pago. La diferencia se recalcula con
 * {@code f:ajax} al escribir cada monto; las reglas viven en {@link CajaFacade}.
 */
@ManagedBean(name = "caja")
@ViewScoped
public class CajaBean extends BeanBase {

    static final String MENSAJE_CERRADA_EN_OTRA = "Esta caja ya se había cerrado desde otra pestaña o equipo. Así quedó el cuadre.";

    private static final long serialVersionUID = 1L;
    static final String ID_CIERRE = "cierre";
    static final int ULTIMOS_CIERRES = 10;
    private static final DateTimeFormatter FECHA_LARGA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-PE"));
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-PE"));

    @ManagedProperty("#{sesion}")
    private SesionBean sesion;
    private transient CajaFacade cajaFacade;

    private int vendedora;
    private List<VendedoraDTO> vendedoras;
    private CajaDiaDTO caja;
    private List<ProductoDTO> sabores;
    private List<CierreDTO> cierres;
    private ResumenSemanaDTO semana;
    private final Map<String, BigDecimal> declarado = new HashMap<>();
    private String motivo;
    private String detalle;

    public CajaBean() {
    }

    CajaBean(CajaFacade cajaFacade, InventarioFacade facade, Vista vista, SesionBean sesion) {
        super(facade, vista);
        this.cajaFacade = cajaFacade;
        this.sesion = sesion;
    }

    private CajaFacade cajaFacade() {
        if (cajaFacade == null) {
            cajaFacade = new CajaFacade();
        }
        return cajaFacade;
    }

    /** Local elegido al ingresar; si la sesión no lo trae, la tienda principal. */
    private String local() {
        String local = sesion == null ? null : sesion.getLocal();
        return local == null || local.isBlank() ? "Plaza Mayor" : local;
    }

    /** f:viewAction: elige la vendedora (la primera del local si no viene en la dirección) y carga su caja. */
    public void preparar() {
        try {
            vendedoras = cajaFacade().vendedoras(local());
            if (vendedoras.stream().noneMatch(v -> v.getId() == vendedora) && !vendedoras.isEmpty()) {
                vendedora = vendedoras.get(0).getId();
            }
            caja = vendedoras.isEmpty() ? null : cajaFacade().caja(local(), vendedora, null);
        } catch (AplicacionException exception) {
            vendedoras = List.of();
            caja = null;
            vista().error(exception.getMessage());
        }
    }

    /** Recarga la caja tras una venta registrada por Ajax (botón oculto con f:ajax). */
    public void refrescar() {
        try {
            caja = cajaFacade().caja(local(), vendedora, null);
        } catch (AplicacionException exception) {
            vista().error(exception.getMessage());
        }
    }

    public String cerrar() {
        SolicitudCierreDTO solicitud = new SolicitudCierreDTO(vendedora, caja == null ? null : caja.getFecha(),
                new HashMap<>(declarado), motivo, detalle);
        CierreDTO cierre;
        try {
            cierre = cajaFacade().cerrarCaja(local(), solicitud);
        } catch (AplicacionException exception) {
            if (cerradaEnOtraPestana()) {
                vista().exito(MENSAJE_CERRADA_EN_OTRA);
                return "caja?faces-redirect=true&vendedora=" + vendedora;
            }
            refrescar();   // si otra pestaña vendió mientras tanto, lo esperado se ve ya actualizado
            vista().errorEn(ID_CIERRE, exception.getMessage());
            return null;
        }
        vista().exito(cierre.isCuadra() ? "Caja cerrada · cuadra al céntimo"
                : "Caja cerrada · diferencia de S/ " + Formato.monto(cierre.getDiferencia().abs()) + " justificada");
        return "caja?faces-redirect=true&vendedora=" + vendedora;
    }

    /** La página puede llevar abierta un buen rato: se mira en la base de datos si la caja ya se cerró. */
    private boolean cerradaEnOtraPestana() {
        try {
            CajaDiaDTO actual = cajaFacade().caja(local(), vendedora, null);
            return actual != null && actual.isCerrada();
        } catch (AplicacionException exception) {
            return false;
        }
    }

    // ------------------------------------------------------------ Para la vista

    /** Cuadre con lo que se va escribiendo: esperado del servidor, declarado del formulario. */
    public List<MedioCajaDTO> getCuadre() {
        if (caja == null) {
            return List.of();
        }
        if (caja.isCerrada()) {
            return caja.getMedios();
        }
        return caja.getMedios().stream()
                .map(m -> new MedioCajaDTO(m.getMedio(), m.getEtiqueta(), m.getVentas(), m.getEsperado(),
                        declarado.get(m.getMedio())))
                .toList();
    }

    public BigDecimal getTotalDeclarado() {
        return getCuadre().stream().map(MedioCajaDTO::getDeclarado).filter(v -> v != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Diferencia total (declarado − esperado) o {@code null} mientras falte declarar algún medio. */
    public BigDecimal getDiferenciaTotal() {
        if (caja == null || getCuadre().stream().anyMatch(m -> m.getDeclarado() == null)) {
            return null;
        }
        return getTotalDeclarado().subtract(caja.getTotalEsperado());
    }

    /** Hay diferencia que justificar en algún medio (aunque el total se compense). */
    public boolean isConDiferencia() {
        return getCuadre().stream().anyMatch(m -> m.getDiferencia() != null && m.getDiferencia().signum() != 0);
    }

    public String getFechaTexto() {
        return caja == null ? "" : caja.getFecha().format(FECHA_LARGA);
    }

    public List<ProductoDTO> getSabores() {
        if (sabores == null) {
            try {
                sabores = facade().listarProductos();
            } catch (AplicacionException exception) {
                sabores = List.of();
            }
        }
        return sabores;
    }

    /** Resumen de la semana del local, para el dueño. */
    public ResumenSemanaDTO getSemana() {
        if (semana == null) {
            try {
                semana = cajaFacade().resumenSemana(local(), null);
            } catch (AplicacionException exception) {
                return null;
            }
        }
        return semana;
    }

    /** Por ejemplo, «30 nov. al 6 dic.». */
    public String getSemanaTexto() {
        ResumenSemanaDTO resumen = getSemana();
        return resumen == null ? "" : DIA_MES.format(resumen.getDesde()) + " al " + DIA_MES.format(resumen.getHasta());
    }

    public List<CierreDTO> getCierres() {
        if (cierres == null) {
            try {
                cierres = cajaFacade().cierres(ULTIMOS_CIERRES);
            } catch (AplicacionException exception) {
                cierres = List.of();
            }
        }
        return cierres;
    }

    public MedioPago[] getMedios() {
        return MedioPago.values();
    }

    public List<String> getMotivos() {
        return CajaFacade.MOTIVOS;
    }

    public LocalDate getHoy() {
        return cajaFacade().hoy();
    }

    // ------------------------------------------------------------ Propiedades

    public void setSesion(SesionBean sesion) {
        this.sesion = sesion;
    }

    public int getVendedora() {
        return vendedora;
    }

    /** En un postback la dirección ya no trae el parámetro: se conserva la vendedora elegida. */
    public void setVendedora(int vendedora) {
        if (vendedora > 0) {
            this.vendedora = vendedora;
        }
    }

    public List<VendedoraDTO> getVendedoras() {
        return vendedoras;
    }

    /** Nombre de quien atiende, para el resumen que se confirma antes de cerrar. */
    public String getNombreVendedora() {
        return vendedoras == null ? "hoy" : vendedoras.stream().filter(v -> v.getId() == vendedora)
                .map(VendedoraDTO::getNombre).findFirst().orElse("hoy");
    }

    public CajaDiaDTO getCaja() {
        return caja;
    }

    public Map<String, BigDecimal> getDeclarado() {
        return declarado;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }

    public String getDetalle() {
        return detalle;
    }

    public void setDetalle(String detalle) {
        this.detalle = detalle;
    }
}
