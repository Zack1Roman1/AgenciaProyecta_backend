package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BoletaEnviadaResponse;
import cl.agenciaproyecta.api.dto.BoletaPedido;
import cl.agenciaproyecta.api.dto.PedidoCreadoResponse;
import cl.agenciaproyecta.api.dto.PedidoItemRequest;
import cl.agenciaproyecta.api.dto.PedidoRequest;
import cl.agenciaproyecta.api.entity.Comuna;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.entity.Perfume;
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
