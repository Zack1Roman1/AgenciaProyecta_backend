package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BoletaEnviadaResponse;
import cl.agenciaproyecta.api.dto.PedidoCreadoResponse;
import cl.agenciaproyecta.api.dto.PedidoItemRequest;
import cl.agenciaproyecta.api.dto.PedidoRequest;
import cl.agenciaproyecta.api.entity.Comuna;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.Perfume;
import cl.agenciaproyecta.api.entity.Region;
import cl.agenciaproyecta.api.event.PedidoCreadoEvent;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.ComunaRepository;
import cl.agenciaproyecta.api.repository.MarcaRepository;
import cl.agenciaproyecta.api.repository.PagoRepository;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {

    @Mock
    private PerfumeRepository perfumeRepository;
    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private ComunaRepository comunaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PagoRepository pagoRepository;
    @Mock
    private MarcaRepository marcaRepository;
    @Mock
    private BoletaEmailService boletaEmailService;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private StockService stockService;

    private PedidoService service;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        service = new PedidoService(
                pedidoRepository,
                perfumeRepository,
                usuarioRepository,
                comunaRepository,
                pagoRepository,
                marcaRepository,
                eventPublisher,
                boletaEmailService,
                stockService,
                new BigDecimal("4990"),
                new BigDecimal("50000"));
    }

    private static Perfume perfume(Long id, String nombre, String precio, int stock) {
        Perfume p = new Perfume();
        p.setId(id);
        p.setNombre(nombre);
        p.setCodigo("PERF-00" + id);
        p.setMl(100);
        p.setPrecio(new BigDecimal(precio));
        p.setStock(stock);
        p.setActivo(true);
        return p;
    }

    private static Comuna comuna() {
        Region region = new Region();
        region.setId(13);
        region.setNombre("Metropolitana");

        Comuna comuna = new Comuna();
        comuna.setId(13101);
        comuna.setNombre("Santiago");
        comuna.setRegion(region);
        return comuna;
    }

    private static PedidoRequest request() {
        return new PedidoRequest(
                List.of(new PedidoItemRequest(1L, 2)),
                "Ana Pérez",
                "ana@correo.cl",
                "+56912345678",
                "Calle 1",
                13101);
    }

    @Test
    void creaElPedidoCongelaPreciosYPublicaEventoDeBoleta() {
        Perfume p = perfume(1L, "Perfume Uno", "19990.00", 10);
        when(perfumeRepository.findAllById(any())).thenReturn(List.of(p));
        when(comunaRepository.findById(13101)).thenReturn(Optional.of(comuna()));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido pedido = inv.getArgument(0);
            if (pedido.getId() == null) pedido.setId(10L);
            return pedido;
        });

        PedidoCreadoResponse respuesta = service.crear(request(), null);

        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        Pedido guardado = captor.getValue();

        assertEquals(10L, respuesta.id());
        assertEquals(10010L, respuesta.numero());
        assertEquals(EstadoPedido.pendiente, respuesta.estado());
        assertEquals(new BigDecimal("39980.00"), respuesta.subtotal());
        assertEquals(new BigDecimal("4990"), respuesta.envio());
        assertEquals(new BigDecimal("44970.00"), respuesta.total());
        assertEquals("ana@correo.cl", respuesta.correoContacto());
        assertEquals(1, guardado.getItems().size());
        assertEquals(new BigDecimal("19990.00"), guardado.getItems().get(0).getPrecioUnitario());
        assertEquals(new BigDecimal("39980.00"), guardado.getItems().get(0).getSubtotal());
        assertEquals(10010L, guardado.getNumero());

        ArgumentCaptor<PedidoCreadoEvent> evento = ArgumentCaptor.forClass(PedidoCreadoEvent.class);
        verify(eventPublisher).publishEvent(evento.capture());
        assertEquals("ana@correo.cl", evento.getValue().boleta().correoContacto());
        assertEquals("Santiago", evento.getValue().boleta().comuna());
        assertEquals(new BigDecimal("4990"), evento.getValue().boleta().envio());

        // La regla del proyecto descuenta stock al aprobar el pago, no al crear el pedido.
        verify(perfumeRepository, never()).save(any());
    }

    @Test
    void asociaElPedidoAlClienteAutenticado() {
        Perfume p = perfume(1L, "Perfume Uno", "1000.00", 10);
        cl.agenciaproyecta.api.entity.Usuario cliente = new cl.agenciaproyecta.api.entity.Usuario();
        cliente.setId(7L);

        when(perfumeRepository.findAllById(any())).thenReturn(List.of(p));
        when(comunaRepository.findById(13101)).thenReturn(Optional.of(comuna()));
        when(usuarioRepository.findByCorreo("ana@correo.cl")).thenReturn(Optional.of(cliente));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(inv -> {
            Pedido pedido = inv.getArgument(0);
            if (pedido.getId() == null) pedido.setId(10L);
            return pedido;
        });

        service.crear(request(), "ana@correo.cl");

        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        assertEquals(7L, captor.getValue().getUsuarioId());
    }

    @Test
    void rechazaUnPerfumeSinStock() {
        Perfume p = perfume(1L, "Perfume Uno", "19990.00", 1);
        when(comunaRepository.findById(13101)).thenReturn(Optional.of(comuna()));
        when(perfumeRepository.findAllById(any())).thenReturn(List.of(p));

        assertThrows(ReglaNegocioException.class, () -> service.crear(request(), null));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void rechazaUnPerfumeSinPrecio() {
        Perfume p = perfume(1L, "Perfume Uno", "0", 10);
        p.setPrecio(null);
        when(comunaRepository.findById(13101)).thenReturn(Optional.of(comuna()));
        when(perfumeRepository.findAllById(any())).thenReturn(List.of(p));

        assertThrows(ReglaNegocioException.class, () -> service.crear(request(), null));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void rechazaUnPerfumeInexistente() {
        when(comunaRepository.findById(13101)).thenReturn(Optional.of(comuna()));
        when(perfumeRepository.findAllById(any())).thenReturn(List.of());

        assertThrows(RecursoNoEncontradoException.class, () -> service.crear(request(), null));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void reenviarBoletaUsaElCorreoDelPedido() {
        Pedido pedido = new Pedido();
        pedido.setId(10L);
        pedido.setEstado(EstadoPedido.pendiente);
        pedido.setCorreoContacto("ana@correo.cl");
        pedido.setComunaId(13101);

        when(pedidoRepository.findById(10L)).thenReturn(Optional.of(pedido));
        when(comunaRepository.findById(13101)).thenReturn(Optional.of(comuna()));

        BoletaEnviadaResponse respuesta = service.reenviarBoleta(10L);

        assertEquals(10L, respuesta.pedidoId());
        assertEquals("ana@correo.cl", respuesta.correo());
        assertFalse(respuesta.mensaje().isBlank());
        verify(boletaEmailService).enviar(any());
    }
}
