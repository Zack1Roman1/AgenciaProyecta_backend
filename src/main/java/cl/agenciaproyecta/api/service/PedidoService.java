package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BoletaEnviadaResponse;
import cl.agenciaproyecta.api.dto.BoletaPedido;
import cl.agenciaproyecta.api.dto.CotizacionItemRequest;
import cl.agenciaproyecta.api.dto.CotizacionItemResponse;
import cl.agenciaproyecta.api.dto.CotizacionRequest;
import cl.agenciaproyecta.api.dto.CotizacionResponse;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PedidoCreadoResponse;
import cl.agenciaproyecta.api.dto.PedidoItemRequest;
import cl.agenciaproyecta.api.dto.PedidoItemResponse;
import cl.agenciaproyecta.api.dto.PedidoRequest;
import cl.agenciaproyecta.api.dto.PedidoResponse;
import cl.agenciaproyecta.api.entity.Comuna;
import cl.agenciaproyecta.api.util.Clp;
import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.entity.Perfume;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.event.PedidoCreadoEvent;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.ComunaRepository;
import cl.agenciaproyecta.api.repository.MarcaRepository;
import cl.agenciaproyecta.api.repository.PagoRepository;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final PerfumeRepository perfumeRepository;
    private final UsuarioRepository usuarioRepository;
    private final ComunaRepository comunaRepository;
    private final PagoRepository pagoRepository;
    private final MarcaRepository marcaRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final BoletaEmailService boletaEmailService;
    private final StockService stockService;
    private final BigDecimal costoEnvio;
    private final BigDecimal umbralEnvioGratis;

    public PedidoService(PedidoRepository pedidoRepository,
                         PerfumeRepository perfumeRepository,
                         UsuarioRepository usuarioRepository,
                         ComunaRepository comunaRepository,
                         PagoRepository pagoRepository,
                         MarcaRepository marcaRepository,
                         ApplicationEventPublisher eventPublisher,
                         BoletaEmailService boletaEmailService,
                         StockService stockService,
                         @Value("${tienda.envio.costo:4990}") BigDecimal costoEnvio,
                         @Value("${tienda.envio.umbral-gratis:50000}") BigDecimal umbralEnvioGratis) {
        this.pedidoRepository = pedidoRepository;
        this.perfumeRepository = perfumeRepository;
        this.usuarioRepository = usuarioRepository;
        this.comunaRepository = comunaRepository;
        this.pagoRepository = pagoRepository;
        this.marcaRepository = marcaRepository;
        this.eventPublisher = eventPublisher;
        this.boletaEmailService = boletaEmailService;
        this.stockService = stockService;
        this.costoEnvio = costoEnvio;
        this.umbralEnvioGratis = umbralEnvioGratis;
    }

    @Transactional
    public PedidoCreadoResponse crear(PedidoRequest request, String correoAutenticado) {
        Comuna comuna = comunaRepository.findById(request.idComuna())
                .orElseThrow(() -> new RecursoNoEncontradoException("Comuna", request.idComuna()));

        Map<Long, Integer> cantidades = agruparCantidades(request.items());
        Map<Long, Perfume> perfumes = cargarPerfumes(cantidades);
        Map<Long, String> marcas = cargarNombresMarcas(perfumes);

        Pedido pedido = new Pedido();
        pedido.setUsuarioId(buscarUsuarioId(correoAutenticado));
        pedido.setEstado(EstadoPedido.pendiente);
        pedido.setNombreContacto(request.nombreContacto().trim());
        pedido.setCorreoContacto(request.correoContacto().trim());
        pedido.setTelefonoContacto(request.telefonoContacto().trim());
        pedido.setDireccionEntrega(request.direccionEntrega().trim());
        pedido.setComunaId(comuna.getId());

        Totales totales = calcularTotales(cantidades, perfumes);
        pedido.setSubtotal(totales.subtotal());
        pedido.setDescuento(totales.descuento());
        pedido.setEnvio(totales.envio());
        pedido.setTotal(totales.total());

        List<PedidoItem> items = new ArrayList<>();
        for (Map.Entry<Long, Integer> linea : cantidades.entrySet()) {
            Perfume perfume = perfumes.get(linea.getKey());
            BigDecimal precioUnitario = precioEfectivo(perfume);
            PedidoItem item = new PedidoItem();
            item.setPedido(pedido);
            item.setPerfumeId(perfume.getId());
            item.setNombre(perfume.getNombre());
            item.setMarca(marcas.getOrDefault(perfume.getMarcaId(), ""));
            item.setFamilia(familiaPrincipal(perfume));
            item.setCodigo(perfume.getCodigo());
            item.setMl(perfume.getMl());
            item.setPrecioUnitario(precioUnitario);
            item.setCantidad(linea.getValue());
            item.setSubtotal(precioUnitario.multiply(BigDecimal.valueOf(linea.getValue())));
            items.add(item);
        }
        pedido.setItems(items);

        Pedido guardado = pedidoRepository.save(pedido);
        guardado.setNumero(10000L + guardado.getId());
        guardado = pedidoRepository.save(guardado);
        eventPublisher.publishEvent(new PedidoCreadoEvent(construirBoleta(guardado, comuna)));
        return new PedidoCreadoResponse(
                guardado.getId(),
                guardado.getNumero(),
                guardado.getEstado(),
                Clp.entero(guardado.getSubtotal()),
                Clp.entero(guardado.getDescuento()),
                Clp.entero(guardado.getEnvio()),
                Clp.entero(guardado.getTotal()),
                guardado.getCorreoContacto(),
                guardado.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public CotizacionResponse cotizar(CotizacionRequest request) {
        List<CotizacionItemResponse> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        boolean valida = true;

        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (CotizacionItemRequest item : request.items()) {
            cantidades.merge(item.perfumeId(), item.cantidad(), Integer::sum);
        }

        for (Map.Entry<Long, Integer> linea : cantidades.entrySet()) {
            Long perfumeId = linea.getKey();
            int cantidad = linea.getValue();
            Perfume perfume = perfumeRepository.findById(perfumeId).orElse(null);
            if (perfume == null) {
                valida = false;
                items.add(new CotizacionItemResponse(perfumeId, null, null, null, BigDecimal.ZERO, cantidad, BigDecimal.ZERO, 0, false, "Perfume no encontrado"));
                continue;
            }

            int stockDisponible = perfume.getStock() == null ? 0 : perfume.getStock();
            boolean activo = Boolean.TRUE.equals(perfume.getActivo()) && perfume.getDeletedAt() == null;
            boolean vendible = perfume.getPrecio() != null && perfume.getMl() != null && perfume.getMl() > 0;
            boolean stockOk = stockDisponible >= cantidad;
            boolean disponible = activo && vendible && stockOk;
            String mensaje = null;
            if (!activo) mensaje = "No disponible";
            else if (!vendible) mensaje = "Aún no está a la venta";
            else if (!stockOk) mensaje = "Stock insuficiente";

            BigDecimal precioUnitario = disponible ? precioEfectivo(perfume) : BigDecimal.ZERO;
            BigDecimal lineaSubtotal = precioUnitario.multiply(BigDecimal.valueOf(cantidad));
            if (disponible) {
                subtotal = subtotal.add(lineaSubtotal);
                descuento = descuento.add(precioLista(perfume).subtract(precioUnitario).multiply(BigDecimal.valueOf(cantidad)));
                if (descuento.signum() < 0) descuento = BigDecimal.ZERO;
            } else {
                valida = false;
            }

            items.add(new CotizacionItemResponse(
                    perfume.getId(), perfume.getNombre(), perfume.getCodigo(), perfume.getMl(),
                    Clp.entero(precioUnitario), cantidad, Clp.entero(lineaSubtotal), stockDisponible, disponible, mensaje));
        }
        BigDecimal envio = calcularEnvio(subtotal);
        return new CotizacionResponse(items, Clp.entero(subtotal), Clp.entero(descuento), Clp.entero(envio),
                Clp.entero(subtotal.add(envio)), valida);
    }

    @Transactional(readOnly = true)
    public PageResponse<PedidoResponse> listar(EstadoPedido estado, String q, LocalDate desde, LocalDate hasta, Pageable pageable) {
        Page<Pedido> pagina = pedidoRepository.buscarAdmin(estado, blankToNull(q), inicio(desde), fin(hasta), pageable);
        return mapPage(pagina);
    }

    @Transactional(readOnly = true)
    public PageResponse<PedidoResponse> listarMios(String correo, Pageable pageable) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
        return listarPorUsuarioId(usuario.getId(), pageable);
    }

    @Transactional(readOnly = true)
    public PageResponse<PedidoResponse> listarPorUsuarioId(Long usuarioId, Pageable pageable) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new RecursoNoEncontradoException("Usuario", usuarioId);
        }
        Page<Pedido> pagina = pedidoRepository.findByUsuarioIdOrderByCreatedAtDesc(usuarioId, pageable);
        return mapPage(pagina);
    }

    @Transactional(readOnly = true)
    public PedidoResponse buscarPorId(Long id, String correo, boolean esPersonal) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", id));
        if (!esPersonal) {
            Usuario usuario = usuarioRepository.findByCorreo(correo)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
            if (pedido.getUsuarioId() == null || !pedido.getUsuarioId().equals(usuario.getId())) {
                throw new AccessDeniedException("El pedido no pertenece al usuario");
            }
        }
        return mapResponse(pedido, pagoEstadoDe(pedido.getId()), clienteDe(pedido));
    }

    @Transactional
    public PedidoResponse cambiarEstado(Long id, EstadoPedido estado) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", id));
        EstadoPedido actual = pedido.getEstado();
        if (actual == EstadoPedido.cancelada) {
            throw new ReglaNegocioException("Un pedido cancelado no se puede modificar");
        }
        if (estado == actual) {
            return mapResponse(pedido, pagoEstadoDe(pedido.getId()), clienteDe(pedido));
        }
        // pagada/preparando/enviada/entregada <-> pago aprobado; pendiente <-> pago pendiente;
        // cancelada <-> rechazado. El paso a "pagada" lo hace la aprobación del pago, no el admin.
        if (estado == EstadoPedido.pendiente) {
            throw new ReglaNegocioException("Un pedido no puede volver a pendiente");
        }
        if (actual == EstadoPedido.pendiente && estado != EstadoPedido.cancelada) {
            throw new ReglaNegocioException("Un pedido pendiente solo puede cancelarse hasta que el pago sea aprobado");
        }
        if (estado == EstadoPedido.cancelada) {
            reponerStockDePagos(pedido);
        }
        pedido.setEstado(estado);
        Pedido guardado = pedidoRepository.save(pedido);
        return mapResponse(guardado, pagoEstadoDe(guardado.getId()), clienteDe(guardado));
    }

    /** Al cancelar un pedido cuyo pago ya había descontado stock, el stock vuelve al catálogo. */
    private void reponerStockDePagos(Pedido pedido) {
        for (Pago pago : pagoRepository.findByPedidoIdOrderByCreatedAtDescIdDesc(pedido.getId())) {
            stockService.reponerSiCorresponde(pedido, pago);
        }
    }

    /** Reenvío manual de la boleta. La excepción del correo sube como 502. */
    public BoletaEnviadaResponse reenviarBoleta(Long id) {
        BoletaPedido boleta = armarBoleta(id);
        boletaEmailService.enviar(boleta);
        return new BoletaEnviadaResponse(id, boleta.correoContacto(), "Boleta reenviada");
    }

    /** Carga el pedido con sus relaciones para armar una boleta fuera de la transacción original. */
    @Transactional(readOnly = true)
    public BoletaPedido armarBoleta(Long pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", pedidoId));
        Comuna comuna = comunaRepository.findById(pedido.getComunaId()).orElse(null);
        return construirBoleta(pedido, comuna);
    }

    @Transactional(readOnly = true)
    public BoletaPedido armarBoleta(Pedido pedido) {
        Comuna comuna = comunaRepository.findById(pedido.getComunaId()).orElse(null);
        return construirBoleta(pedido, comuna);
    }

    private PageResponse<PedidoResponse> mapPage(Page<Pedido> pagina) {
        List<Long> ids = pagina.getContent().stream().map(Pedido::getId).toList();
        Map<Long, String> pagoPorPedido = pagoEstadoPorPedido(ids);
        Map<Integer, Comuna> comunas = comunasPorId(pagina.getContent());
        List<PedidoResponse> contenido = pagina.getContent().stream()
                .map(p -> mapResponse(p, pagoPorPedido.getOrDefault(p.getId(), "pendiente"), clienteDe(p, comunas.get(p.getComunaId()))))
                .toList();
        return new PageResponse<>(contenido, pagina.getNumber(), pagina.getSize(), pagina.getTotalElements(), pagina.getTotalPages());
    }

    private PedidoResponse mapResponse(Pedido pedido, String pagoEstado, PedidoResponse.ClientePedidoResponse cliente) {
        List<PedidoItemResponse> items = pedido.getItems().stream()
                .map(item -> new PedidoItemResponse(
                        item.getId(),
                        item.getPerfumeId(),
                        item.getCodigo(),
                        item.getNombre(),
                        item.getMarca(),
                        item.getFamilia() == null ? "Sin familia" : item.getFamilia(),
                        item.getMl(),
                        Clp.entero(item.getPrecioUnitario()),
                        item.getCantidad(),
                        Clp.entero(item.getSubtotal())))
                .toList();
        // cancelada <-> rechazado; "reembolsado" es el único valor extra del frontend
        String pagoVisible = pedido.getEstado() == EstadoPedido.cancelada
                && !EstadoPago.reembolsado.name().equals(pagoEstado)
                ? EstadoPago.rechazado.name() : pagoEstado;
        return new PedidoResponse(
                pedido.getId(),
                pedido.getNumero(),
                pedido.getUsuarioId(),
                pedido.getEstado(),
                "MercadoPago",
                pagoVisible,
                pedido.getCreatedAt(),
                Clp.entero(pedido.getSubtotal()),
                Clp.entero(pedido.getDescuento()),
                Clp.entero(pedido.getEnvio()),
                Clp.entero(pedido.getTotal()),
                cliente,
                items);
    }

    private PedidoResponse.ClientePedidoResponse clienteDe(Pedido pedido) {
        Comuna comuna = comunaRepository.findById(pedido.getComunaId()).orElse(null);
        return clienteDe(pedido, comuna);
    }

    private PedidoResponse.ClientePedidoResponse clienteDe(Pedido pedido, Comuna comuna) {
        return new PedidoResponse.ClientePedidoResponse(
                pedido.getNombreContacto(),
                pedido.getCorreoContacto(),
                pedido.getTelefonoContacto(),
                pedido.getDireccionEntrega(),
                pedido.getComunaId(),
                comuna != null ? comuna.getNombre() : null,
                comuna != null && comuna.getRegion() != null ? comuna.getRegion().getId() : null,
                comuna != null && comuna.getRegion() != null ? comuna.getRegion().getNombre() : null);
    }

    private String pagoEstadoDe(Long pedidoId) {
        return pagoRepository.findFirstByPedidoIdOrderByCreatedAtDescIdDesc(pedidoId)
                .map(Pago::getEstado)
                .map(EstadoPago::name)
                .orElse("pendiente");
    }

    private Map<Long, String> pagoEstadoPorPedido(List<Long> pedidoIds) {
        if (pedidoIds.isEmpty()) return Map.of();
        List<Pago> pagos = pagoRepository.findByPedidoIdInOrderByCreatedAtDescIdDesc(pedidoIds);
        Map<Long, String> mapa = new LinkedHashMap<>();
        for (Pago pago : pagos) {
            mapa.putIfAbsent(pago.getPedidoId(), pago.getEstado().name());
        }
        return mapa;
    }

    private Map<Integer, Comuna> comunasPorId(List<Pedido> pedidos) {
        List<Integer> ids = pedidos.stream().map(Pedido::getComunaId).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        return comunaRepository.findAllById(ids).stream().collect(Collectors.toMap(Comuna::getId, Function.identity()));
    }

    private Long buscarUsuarioId(String correoAutenticado) {
        if (correoAutenticado == null || correoAutenticado.isBlank()) {
            return null;
        }
        return usuarioRepository.findByCorreo(correoAutenticado)
                .map(Usuario::getId)
                .orElse(null);
    }

    private Map<Long, Integer> agruparCantidades(List<PedidoItemRequest> items) {
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (PedidoItemRequest item : items) {
            cantidades.merge(item.perfumeId(), item.cantidad(), Integer::sum);
        }
        return cantidades;
    }

    private Map<Long, Perfume> cargarPerfumes(Map<Long, Integer> cantidades) {
        List<Perfume> encontrados = perfumeRepository.findAllById(cantidades.keySet());
        Map<Long, Perfume> porId = encontrados.stream()
                .collect(Collectors.toMap(Perfume::getId, Function.identity()));

        for (Map.Entry<Long, Integer> linea : cantidades.entrySet()) {
            Long id = linea.getKey();
            Perfume perfume = porId.get(id);
            if (perfume == null) {
                throw new RecursoNoEncontradoException("Perfume", id);
            }
            if (!Boolean.TRUE.equals(perfume.getActivo()) || perfume.getDeletedAt() != null) {
                throw new ReglaNegocioException("El perfume '" + perfume.getNombre() + "' no está disponible");
            }
            if (perfume.getPrecio() == null || perfume.getMl() == null || perfume.getMl() <= 0) {
                throw new ReglaNegocioException("El perfume '" + perfume.getNombre() + "' todavía no está a la venta");
            }
            if (perfume.getStock() == null || perfume.getStock() < linea.getValue()) {
                throw new ReglaNegocioException("No hay stock suficiente de '" + perfume.getNombre() + "'");
            }
        }
        return porId;
    }

    private Map<Long, String> cargarNombresMarcas(Map<Long, Perfume> perfumes) {
        List<Long> marcaIds = perfumes.values().stream().map(Perfume::getMarcaId).distinct().toList();
        if (marcaIds.isEmpty()) return Map.of();
        return marcaRepository.findAllById(marcaIds).stream()
                .collect(Collectors.toMap(m -> m.getId(), m -> m.getNombre()));
    }

    private Totales calcularTotales(Map<Long, Integer> cantidades, Map<Long, Perfume> perfumes) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> linea : cantidades.entrySet()) {
            Perfume perfume = perfumes.get(linea.getKey());
            BigDecimal precio = precioEfectivo(perfume);
            BigDecimal lista = precioLista(perfume);
            subtotal = subtotal.add(precio.multiply(BigDecimal.valueOf(linea.getValue())));
            descuento = descuento.add(lista.subtract(precio).multiply(BigDecimal.valueOf(linea.getValue())));
        }
        BigDecimal envio = calcularEnvio(subtotal);
        return new Totales(subtotal, descuento.max(BigDecimal.ZERO), envio, subtotal.add(envio));
    }

    private BigDecimal calcularEnvio(BigDecimal subtotal) {
        if (subtotal == null || subtotal.signum() <= 0) return BigDecimal.ZERO;
        if (subtotal.compareTo(umbralEnvioGratis) < 0) return costoEnvio;
        return BigDecimal.ZERO;
    }

    private static BigDecimal precioEfectivo(Perfume perfume) {
        if (Boolean.TRUE.equals(perfume.getDescuento() != null && perfume.getDescuento() > 0)
                && perfume.getPrecioOferta() != null) {
            return perfume.getPrecioOferta();
        }
        return perfume.getPrecio();
    }

    private static BigDecimal precioLista(Perfume perfume) {
        return perfume.getPrecio() != null ? perfume.getPrecio() : BigDecimal.ZERO;
    }

    private static String familiaPrincipal(Perfume perfume) {
        if (perfume.getEtiquetas() == null) return null;
        return perfume.getEtiquetas().stream()
                .filter(e -> e != null && "FAMILIA".equals(e.getTipo()))
                .map(cl.agenciaproyecta.api.entity.Etiqueta::getNombre)
                .findFirst()
                .orElse(null);
    }

    private static LocalDateTime inicio(LocalDate desde) {
        return desde == null ? null : desde.atStartOfDay();
    }

    private static LocalDateTime fin(LocalDate hasta) {
        return hasta == null ? null : hasta.plusDays(1).atStartOfDay().minusNanos(1);
    }

    private static String blankToNull(String q) {
        return (q == null || q.isBlank()) ? null : q.trim();
    }

    private BoletaPedido construirBoleta(Pedido pedido, Comuna comuna) {
        List<BoletaPedido.ItemBoleta> items = pedido.getItems().stream()
                .map(item -> new BoletaPedido.ItemBoleta(
                        item.getNombre(),
                        item.getCodigo(),
                        item.getMl(),
                        item.getCantidad(),
                        item.getPrecioUnitario(),
                        item.getSubtotal()))
                .toList();

        return new BoletaPedido(
                pedido.getId(),
                pedido.getNumero(),
                pedido.getEstado(),
                pedido.getCreatedAt(),
                pedido.getNombreContacto(),
                pedido.getCorreoContacto(),
                pedido.getTelefonoContacto(),
                pedido.getDireccionEntrega(),
                comuna != null ? comuna.getNombre() : "",
                comuna != null && comuna.getRegion() != null ? comuna.getRegion().getNombre() : "",
                items,
                pedido.getSubtotal(),
                pedido.getDescuento(),
                pedido.getEnvio(),
                pedido.getTotal());
    }

    private record Totales(BigDecimal subtotal, BigDecimal descuento, BigDecimal envio, BigDecimal total) {
    }
}
