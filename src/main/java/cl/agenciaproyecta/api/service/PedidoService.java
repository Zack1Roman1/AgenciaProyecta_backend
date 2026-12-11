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
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.entity.Perfume;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.event.PedidoCreadoEvent;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.ComunaRepository;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PedidoService {

    private final PerfumeRepository perfumeRepository;
    private final PedidoRepository pedidoRepository;
    private final ComunaRepository comunaRepository;
    private final UsuarioRepository usuarioRepository;
    private final BoletaEmailService boletaEmailService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Crea el pedido con los precios actuales del catálogo y congela los datos
     * en pedido_item. No descuenta stock: la regla del proyecto indica hacerlo
     * al aprobar el pago. La boleta se envía después del commit.
     */
    @Transactional
    public PedidoCreadoResponse crear(PedidoRequest request, String correoAutenticado) {
        Map<Long, Integer> cantidades = agruparCantidades(request.items());
        Map<Long, Perfume> perfumes = cargarPerfumes(cantidades);
        Comuna comuna = comunaRepository.findById(request.idComuna())
                .orElseThrow(() -> new RecursoNoEncontradoException("Comuna", request.idComuna()));

        Pedido pedido = new Pedido();
        pedido.setEstado(EstadoPedido.pendiente);
        pedido.setNombreContacto(request.nombreContacto().trim());
        pedido.setCorreoContacto(request.correoContacto().trim());
        pedido.setTelefonoContacto(request.telefonoContacto().trim());
        pedido.setDireccionEntrega(request.direccionEntrega().trim());
        pedido.setComunaId(request.idComuna());
        pedido.setDescuento(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> linea : cantidades.entrySet()) {
            Perfume perfume = perfumes.get(linea.getKey());
            int cantidad = linea.getValue();
            BigDecimal precio = perfume.getPrecio().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineaSubtotal = precio.multiply(BigDecimal.valueOf(cantidad))
                    .setScale(2, RoundingMode.HALF_UP);

            PedidoItem item = new PedidoItem();
            item.setPerfumeId(perfume.getId());
            item.setNombre(perfume.getNombre());
            item.setCodigo(perfume.getCodigo());
            item.setMl(perfume.getMl());
            item.setPrecioUnitario(precio);
            item.setCantidad(cantidad);
            item.setSubtotal(lineaSubtotal);
            pedido.agregarItem(item);

            subtotal = subtotal.add(lineaSubtotal);
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        pedido.setSubtotal(subtotal);
        pedido.setTotal(subtotal);

        if (StringUtils.hasText(correoAutenticado)) {
            usuarioRepository.findByCorreo(correoAutenticado)
                    .ifPresent(usuario -> pedido.setUsuarioId(usuario.getId()));
        }

        Pedido guardado = pedidoRepository.save(pedido);
        BoletaPedido boleta = construirBoleta(guardado, comuna);

        log.info("Pedido {} creado para {} con {} línea(s)", guardado.getId(),
                guardado.getCorreoContacto(), guardado.getItems().size());
        eventPublisher.publishEvent(new PedidoCreadoEvent(boleta));

        return new PedidoCreadoResponse(
                guardado.getId(),
                guardado.getEstado(),
                guardado.getSubtotal(),
                guardado.getDescuento(),
                guardado.getTotal(),
                guardado.getCorreoContacto(),
                guardado.getCreatedAt());
    }

    /** Reenvía la boleta de un pedido existente; aquí sí se informa el fallo al cliente. */
    @Transactional(readOnly = true)
    public BoletaEnviadaResponse reenviarBoleta(Long id) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", id));
        Comuna comuna = comunaRepository.findById(pedido.getComunaId()).orElse(null);
        BoletaPedido boleta = construirBoleta(pedido, comuna);

        boletaEmailService.enviar(boleta);
        return new BoletaEnviadaResponse(
                pedido.getId(),
                pedido.getCorreoContacto(),
                "Boleta enviada a " + pedido.getCorreoContacto());
    }

    /** Arma la boleta de un pedido ya cargado (la usa el flujo de pago al aprobar). */
    @Transactional(readOnly = true)
    public BoletaPedido armarBoleta(Pedido pedido) {
        Comuna comuna = comunaRepository.findById(pedido.getComunaId()).orElse(null);
        return construirBoleta(pedido, comuna);
    }

    @Transactional(readOnly = true)
    public PageResponse<PedidoResponse> listar(EstadoPedido estado, Pageable pageable) {
        var page = (estado == null)
                ? pedidoRepository.findAll(pageable)
                : pedidoRepository.findByEstadoOrderByCreatedAtDesc(estado, pageable);
        return PageResponse.de(page.map(this::aResponse));
    }

    @Transactional(readOnly = true)
    public PageResponse<PedidoResponse> listarMios(String correo, Pageable pageable) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
        return PageResponse.de(pedidoRepository.findByUsuarioIdOrderByCreatedAtDesc(usuario.getId(), pageable)
                .map(this::aResponse));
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
        return aResponse(pedido);
    }

    @Transactional
    public PedidoResponse cambiarEstado(Long id, EstadoPedido estado) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", id));
        if (pedido.getEstado() == EstadoPedido.cancelado) {
            throw new ReglaNegocioException("No se puede cambiar el estado de un pedido cancelado");
        }
        pedido.setEstado(estado);
        Pedido guardado = pedidoRepository.save(pedido);
        log.info("Pedido {} cambió a estado {}", id, estado);
        return aResponse(guardado);
    }

    private PedidoResponse aResponse(Pedido pedido) {
        List<PedidoItemResponse> items = pedido.getItems().stream()
                .map(item -> new PedidoItemResponse(
                        item.getId(),
                        item.getPerfumeId(),
                        item.getNombre(),
                        item.getCodigo(),
                        item.getMl(),
                        item.getCantidad(),
                        item.getPrecioUnitario(),
                        item.getSubtotal()))
                .toList();
        return new PedidoResponse(
                pedido.getId(),
                pedido.getUsuarioId(),
                pedido.getEstado(),
                pedido.getNombreContacto(),
                pedido.getCorreoContacto(),
                pedido.getTelefonoContacto(),
                pedido.getDireccionEntrega(),
                pedido.getComunaId(),
                pedido.getSubtotal(),
                pedido.getDescuento(),
                pedido.getTotal(),
                pedido.getCreatedAt(),
                items);
    }


    @Transactional(readOnly = true)
    public CotizacionResponse cotizar(CotizacionRequest request) {
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (CotizacionItemRequest item : request.items()) {
            cantidades.merge(item.perfumeId(), item.cantidad(), Integer::sum);
        }
        List<Perfume> encontrados = perfumeRepository.findAllById(cantidades.keySet());
        Map<Long, Perfume> porId = encontrados.stream().collect(Collectors.toMap(Perfume::getId, Function.identity()));

        boolean valida = true;
        BigDecimal subtotal = BigDecimal.ZERO;
        List<CotizacionItemResponse> items = new java.util.ArrayList<>();

        for (Map.Entry<Long, Integer> linea : cantidades.entrySet()) {
            Long id = linea.getKey();
            int cantidad = linea.getValue();
            Perfume perfume = porId.get(id);
            if (perfume == null) {
                valida = false;
                items.add(new CotizacionItemResponse(id, null, null, null, null, cantidad, BigDecimal.ZERO, 0, false, "Perfume no existe"));
                continue;
            }
            String mensaje = null;
            boolean disponible = true;
            if (!Boolean.TRUE.equals(perfume.getActivo()) || perfume.getDeletedAt() != null) {
                disponible = false; mensaje = "Producto no disponible";
            } else if (perfume.getPrecio() == null || perfume.getMl() == null || perfume.getMl() <= 0) {
                disponible = false; mensaje = "Producto no está a la venta";
            } else if (perfume.getStock() == null || perfume.getStock() < cantidad) {
                disponible = false; mensaje = "Stock insuficiente";
            }
            BigDecimal precio = perfume.getPrecio() == null ? BigDecimal.ZERO : perfume.getPrecio().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineaSubtotal = disponible ? precio.multiply(BigDecimal.valueOf(cantidad)).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            if (disponible) subtotal = subtotal.add(lineaSubtotal); else valida = false;
            items.add(new CotizacionItemResponse(perfume.getId(), perfume.getNombre(), perfume.getCodigo(), perfume.getMl(), precio,
                    cantidad, lineaSubtotal, perfume.getStock() == null ? 0 : perfume.getStock(), disponible, mensaje));
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        return new CotizacionResponse(items, subtotal, subtotal, valida);
    }
    private static Map<Long, Integer> agruparCantidades(List<PedidoItemRequest> items) {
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
                pedido.getEstado(),
                pedido.getCreatedAt(),
                pedido.getNombreContacto(),
                pedido.getCorreoContacto(),
                pedido.getTelefonoContacto(),
                pedido.getDireccionEntrega(),
                comuna != null ? comuna.getNombre() : "",
                comuna != null ? comuna.getRegion().getNombre() : "",
                items,
                pedido.getSubtotal(),
                pedido.getDescuento(),
                pedido.getTotal());
    }
}
