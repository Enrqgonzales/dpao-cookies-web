package pe.com.dpaocookies.facade;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.math.BigDecimal;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.persistence.PersistenceException;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pe.com.dpaocookies.dao.CajaDAO;
import pe.com.dpaocookies.dao.CajaRepositorio;
import pe.com.dpaocookies.dto.CajaDiaDTO;
import pe.com.dpaocookies.dto.CierreDTO;
import pe.com.dpaocookies.dto.MedioCajaDTO;
import pe.com.dpaocookies.dto.ResumenSemanaDTO;
import pe.com.dpaocookies.dto.SolicitudCierreDTO;
import pe.com.dpaocookies.dto.SolicitudVentaDTO;
import pe.com.dpaocookies.dto.VendedoraDTO;
import pe.com.dpaocookies.dto.VentaDTO;
import pe.com.dpaocookies.exception.AplicacionException;
import pe.com.dpaocookies.exception.NegocioException;
import pe.com.dpaocookies.exception.ServicioException;
import pe.com.dpaocookies.model.CierreCaja;
import pe.com.dpaocookies.model.DetalleCierre;
import pe.com.dpaocookies.model.MedioPago;
import pe.com.dpaocookies.model.PuntoVenta;
import pe.com.dpaocookies.model.Vendedora;
import pe.com.dpaocookies.model.Venta;
import pe.com.dpaocookies.util.Validacion;

/**
 * Fachada del módulo de caja (requerimiento priorizado por el dueño): registra ventas con un
 * medio de pago de lista cerrada, calcula lo esperado por medio de pago y cierra la caja del día
 * exigiendo motivo y detalle ante cualquier diferencia. Es el único punto de entrada para los
 * beans JSF, la API REST y los reportes.
 */
public class CajaFacade {

    private static final Logger LOG = LoggerFactory.getLogger(CajaFacade.class);
    /** Motivos de diferencia aceptados (lista cerrada, como en el diseño aprobado). */
    public static final List<String> MOTIVOS = ImmutableList.of(
            "Vuelto mal entregado", "Código de pago mal anotado", "Venta no cobrada",
            "Pago pendiente de confirmar", "Otro");
    static final int MAXIMO_UNIDADES = 100;
    static final int DETALLE_MINIMO = 10;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final CajaRepositorio repositorio;
    private final Supplier<LocalDate> hoy;

    public CajaFacade() {
        this(new CajaDAO(), () -> LocalDate.now(InventarioFacade.ZONA));
    }

    public CajaFacade(CajaRepositorio repositorio, Supplier<LocalDate> hoy) {
        this.repositorio = Preconditions.checkNotNull(repositorio, "repositorio");
        this.hoy = Preconditions.checkNotNull(hoy, "hoy");
    }

    public LocalDate hoy() {
        return hoy.get();
    }

    // ---------------------------------------------------------------- Consultas

    public List<VendedoraDTO> vendedoras(String local) {
        PuntoVenta punto = punto(local);
        return ejecutar("listar vendedoras", () -> repositorio.vendedoras(punto.getId()).stream()
                .map(v -> new VendedoraDTO(v.getId(), v.getNombre())).toList());
    }

    /** Ventas, cuadre por medio y cierre (si existe) de una vendedora en un día. */
    public CajaDiaDTO caja(String local, int idVendedora, LocalDate fecha) {
        PuntoVenta punto = punto(local);
        Vendedora vendedora = vendedora(punto, idVendedora);
        LocalDate dia = fecha == null ? hoy() : fecha;
        return ejecutar("consultar caja", () -> {
            List<Venta> ventas = repositorio.ventas(punto.getId(), vendedora.getId(), dia);
            CierreDTO cierre = repositorio.cierre(punto.getId(), vendedora.getId(), dia)
                    .map(CajaFacade::cierre).orElse(null);
            List<MedioCajaDTO> medios = cierre != null ? cierre.getMedios() : cuadre(ventas, Map.of());
            int unidades = ventas.stream().mapToInt(Venta::getCantidad).sum();
            BigDecimal total = ventas.stream().map(Venta::getImporte).reduce(cero(), BigDecimal::add);
            return new CajaDiaDTO(punto.getNombre(), vendedora.getId(), vendedora.getNombre(), dia,
                    ventas.stream().map(CajaFacade::venta).toList(), medios, unidades, total, cierre);
        });
    }

    public List<CierreDTO> cierres(int limite) {
        return ejecutar("listar cierres", () -> repositorio.cierres(limite).stream().map(CajaFacade::cierre).toList());
    }

    /** Resumen de la semana (lunes a domingo) que contiene la fecha: lo esperado y lo contado por medio de pago. */
    public ResumenSemanaDTO resumenSemana(String local, LocalDate fecha) {
        PuntoVenta punto = punto(local);
        LocalDate dia = fecha == null ? hoy() : fecha;
        LocalDate desde = inicioDeSemana(dia);
        LocalDate hasta = desde.plusDays(6);
        return ejecutar("resumir la semana", () -> {
            List<CierreCaja> cierres = repositorio.cierres(punto.getId(), desde, hasta);
            Map<MedioPago, Integer> ventas = new EnumMap<>(MedioPago.class);
            Map<MedioPago, BigDecimal> esperado = new EnumMap<>(MedioPago.class);
            Map<MedioPago, BigDecimal> contado = new EnumMap<>(MedioPago.class);
            for (MedioPago medio : MedioPago.values()) {
                contado.put(medio, cero());
            }
            int conDiferencia = 0;
            for (CierreCaja cierre : cierres) {
                if (cierre.getDiferencia().signum() != 0) {
                    conDiferencia++;
                }
                for (DetalleCierre d : cierre.getDetalles()) {
                    ventas.merge(d.getMedioPago(), d.getVentas(), Integer::sum);
                    esperado.merge(d.getMedioPago(), d.getEsperado(), BigDecimal::add);
                    contado.merge(d.getMedioPago(), d.getDeclarado(), BigDecimal::add);
                }
            }
            return new ResumenSemanaDTO(punto.getNombre(), desde, hasta, cierres.size(), conDiferencia,
                    porMedio(ventas, esperado, contado));
        });
    }

    // ---------------------------------------------------------------- Operaciones

    /** Registra una venta de hoy y descuenta el stock del sabor en la misma transacción. */
    public VentaDTO registrarVenta(String local, SolicitudVentaDTO solicitud) {
        if (solicitud == null) {
            throw new NegocioException("Los datos de la venta son obligatorios.");
        }
        PuntoVenta punto = punto(local);
        Vendedora vendedora = vendedora(punto, solicitud.getIdVendedora());
        int idProducto = Validacion.identificador(solicitud.getIdProducto(), "Elige un sabor.");
        if (solicitud.getCantidad() < 1 || solicitud.getCantidad() > MAXIMO_UNIDADES) {
            throw new NegocioException("Cantidad: entre 1 y " + MAXIMO_UNIDADES + " galletas.");
        }
        MedioPago medio = MedioPago.desde(solicitud.getMedioPago());
        Venta venta = ejecutar("registrar venta", () -> repositorio.registrarVenta(punto.getId(), vendedora.getId(),
                idProducto, solicitud.getCantidad(), medio, hoy()));
        LOG.info("Venta {} registrada: {} x{} {} en {}", venta.getId(), venta.getNombreProducto(),
                venta.getCantidad(), medio, punto.getNombre());
        return venta(venta);
    }

    /** Corrige el medio de pago de una venta de este punto de venta mientras su caja siga abierta. */
    public VentaDTO cambiarMedio(String local, long idVenta, String medioPago) {
        PuntoVenta punto = punto(local);
        MedioPago medio = MedioPago.desde(medioPago);
        Venta actual = ejecutar("buscar venta", () -> repositorio.venta(idVenta))
                .orElseThrow(() -> new NegocioException("La venta no existe."));
        if (!actual.getPuntoVenta().getId().equals(punto.getId())) {
            throw new NegocioException("La venta no pertenece a este punto de venta.");
        }
        Venta venta = ejecutar("cambiar medio de pago", () -> repositorio.cambiarMedio(idVenta, medio));
        LOG.info("Venta {}: medio de pago {} → {}", idVenta, actual.getMedioPago(), medio);
        return venta(venta);
    }

    /**
     * Cierra la caja: lo esperado sale de las ventas registradas (no se escribe a mano), lo
     * declarado lo cuenta la vendedora. Si no cuadra, el motivo y el detalle son obligatorios.
     */
    public CierreDTO cerrarCaja(String local, SolicitudCierreDTO solicitud) {
        if (solicitud == null) {
            throw new NegocioException("Los datos del cierre son obligatorios.");
        }
        PuntoVenta punto = punto(local);
        Vendedora vendedora = vendedora(punto, solicitud.getIdVendedora());
        LocalDate dia = solicitud.getFecha() == null ? hoy() : solicitud.getFecha();
        if (dia.isAfter(hoy())) {
            throw new NegocioException("No se puede cerrar una caja de una fecha futura.");
        }
        Map<MedioPago, BigDecimal> declarado = declarados(solicitud.getDeclarado());
        return ejecutar("cerrar caja", () -> {
            if (repositorio.cierre(punto.getId(), vendedora.getId(), dia).isPresent()) {
                throw new NegocioException("La caja de este día ya fue cerrada.");
            }
            List<Venta> ventas = repositorio.ventas(punto.getId(), vendedora.getId(), dia);
            if (ventas.isEmpty()) {
                throw new NegocioException("No hay ventas registradas para cerrar.");
            }
            List<MedioCajaDTO> cuadre = cuadre(ventas, declarado);
            BigDecimal diferencia = cuadre.stream().map(MedioCajaDTO::getDiferencia).reduce(cero(), BigDecimal::add);
            String motivo = null;
            String detalle = null;
            if (diferencia.signum() != 0 || cuadre.stream().anyMatch(m -> m.getDiferencia().signum() != 0)) {
                motivo = StringUtils.trimToNull(solicitud.getMotivo());
                if (motivo == null || !MOTIVOS.contains(motivo)) {
                    throw new NegocioException("Hay diferencia: elige el motivo.");
                }
                detalle = StringUtils.normalizeSpace(StringUtils.trimToEmpty(solicitud.getDetalle()));
                if (detalle.length() < DETALLE_MINIMO || detalle.length() > 255) {
                    throw new NegocioException("Hay diferencia: cuenta qué pasó (entre "
                            + DETALLE_MINIMO + " y 255 caracteres).");
                }
            }
            List<DetalleCierre> detalles = new ArrayList<>();
            for (MedioCajaDTO m : cuadre) {
                detalles.add(new DetalleCierre(MedioPago.valueOf(m.getMedio()), m.getVentas(), m.getEsperado(),
                        m.getDeclarado()));
            }
            CierreCaja cierre = repositorio.guardarCierre(punto.getId(), vendedora.getId(), dia, detalles,
                    motivo, detalle);
            LOG.info("Caja cerrada: {} · {} · {} · diferencia {}", punto.getNombre(), vendedora.getNombre(), dia,
                    cierre.getDiferencia());
            return cierre(cierre);
        });
    }

    // ---------------------------------------------------------------- Reglas puras

    /**
     * Cuadre por medio de pago: cuenta ventas y suma importes de cada medio (lo esperado) y los
     * compara con lo declarado. Los cuatro medios aparecen siempre, aunque no tengan ventas.
     */
    public static List<MedioCajaDTO> cuadre(List<Venta> ventas, Map<MedioPago, BigDecimal> declarado) {
        Map<MedioPago, Integer> cantidad = new EnumMap<>(MedioPago.class);
        Map<MedioPago, BigDecimal> esperado = new EnumMap<>(MedioPago.class);
        for (Venta venta : ventas) {
            cantidad.merge(venta.getMedioPago(), 1, Integer::sum);
            esperado.merge(venta.getMedioPago(), venta.getImporte(), BigDecimal::add);
        }
        return porMedio(cantidad, esperado, declarado);
    }

    /** Lunes de la semana que contiene la fecha (la semana de caja va de lunes a domingo). */
    static LocalDate inicioDeSemana(LocalDate fecha) {
        return fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /**
     * Una fila por cada medio de pago, en el orden de la lista y aunque no tenga ventas. Lo esperado
     * vale 0.00 si falta; lo contado queda tal cual (puede ser {@code null} mientras no se declare).
     */
    private static List<MedioCajaDTO> porMedio(Map<MedioPago, Integer> ventas, Map<MedioPago, BigDecimal> esperado,
            Map<MedioPago, BigDecimal> contado) {
        List<MedioCajaDTO> medios = new ArrayList<>();
        for (MedioPago medio : MedioPago.values()) {
            BigDecimal declarado = contado.get(medio);
            medios.add(new MedioCajaDTO(medio.name(), medio.getEtiqueta(), ventas.getOrDefault(medio, 0),
                    esperado.getOrDefault(medio, cero()).setScale(2), declarado == null ? null : declarado.setScale(2)));
        }
        return medios;
    }

    /** Valida los montos declarados: obligatorios para los cuatro medios, en soles con dos decimales. */
    static Map<MedioPago, BigDecimal> declarados(Map<String, BigDecimal> valores) {
        Map<MedioPago, BigDecimal> declarado = new EnumMap<>(MedioPago.class);
        for (MedioPago medio : MedioPago.values()) {
            BigDecimal valor = valores == null ? null : valores.get(medio.name());
            try {
                declarado.put(medio, Validacion.decimal(valor).setScale(2));
            } catch (NegocioException exception) {
                throw new NegocioException(medio.getEtiqueta() + ": escribe cuánto contaste (0 si no hubo).");
            }
        }
        return declarado;
    }

    // ---------------------------------------------------------------- Soporte

    private PuntoVenta punto(String local) {
        if (StringUtils.isBlank(local)) {
            throw new NegocioException("Elige un punto de venta al ingresar.");
        }
        return ejecutar("buscar punto de venta", () -> repositorio.puntoPorNombre(local.trim()))
                .orElseThrow(() -> new NegocioException("El punto de venta «" + local + "» no está registrado."));
    }

    private Vendedora vendedora(PuntoVenta punto, int idVendedora) {
        Validacion.identificador(idVendedora, "Elige la vendedora.");
        return ejecutar("listar vendedoras", () -> repositorio.vendedoras(punto.getId())).stream()
                .filter(v -> v.getId() == idVendedora).findFirst()
                .orElseThrow(() -> new NegocioException("La vendedora no pertenece a " + punto.getNombre() + "."));
    }

    static VentaDTO venta(Venta v) {
        String hora = v.getFechaRegistro() == null ? "" : v.getFechaRegistro().format(HORA);
        return new VentaDTO(v.getId() == null ? 0 : v.getId(), hora, v.getIdProducto(), v.getNombreProducto(),
                v.getCantidad(), v.getPrecioUnitario(), v.getImporte().setScale(2), v.getMedioPago().name(),
                v.getMedioPago().getEtiqueta(), v.getVendedora().getNombre());
    }

    static CierreDTO cierre(CierreCaja c) {
        List<MedioCajaDTO> medios = c.getDetalles().stream()
                .map(d -> new MedioCajaDTO(d.getMedioPago().name(), d.getMedioPago().getEtiqueta(), d.getVentas(),
                        d.getEsperado(), d.getDeclarado()))
                .sorted((a, b) -> MedioPago.valueOf(a.getMedio()).compareTo(MedioPago.valueOf(b.getMedio())))
                .toList();
        return new CierreDTO(c.getId() == null ? 0 : c.getId(), c.getPuntoVenta().getNombre(),
                c.getVendedora().getNombre(), c.getFecha(), c.getTotalEsperado(), c.getTotalDeclarado(),
                c.getDiferencia(), c.getMotivo(), c.getDetalle(), medios);
    }

    private static BigDecimal cero() {
        return BigDecimal.ZERO.setScale(2);
    }

    /** Traduce los errores de JPA: las reglas de negocio pasan tal cual; lo técnico se registra y se oculta. */
    private static <T> T ejecutar(String operacion, Supplier<T> accion) {
        try {
            return accion.get();
        } catch (AplicacionException exception) {
            throw exception;
        } catch (PersistenceException exception) {
            Throwable causa = exception;
            while (causa != null) {
                if (causa instanceof SQLIntegrityConstraintViolationException) {
                    throw new NegocioException("La operación no cumple las reglas de la caja (¿ya estaba cerrada?).");
                }
                causa = causa.getCause();
            }
            LOG.error("Error de persistencia al {}", operacion, exception);
            throw new ServicioException("No se pudo completar la operación de caja. Inténtalo de nuevo.", exception);
        } catch (RuntimeException exception) {
            LOG.error("Error inesperado al {}", operacion, exception);
            throw new ServicioException("No se pudo completar la operación de caja. Inténtalo de nuevo.", exception);
        }
    }
}
