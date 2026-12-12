package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.MensajeContactoRequest;
import cl.agenciaproyecta.api.dto.MensajeContactoResponse;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.entity.MensajeContacto;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.mapper.MensajeContactoMapperImpl;
import cl.agenciaproyecta.api.repository.MensajeContactoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MensajeContactoServiceTest {

    @Mock
    private MensajeContactoRepository mensajeContactoRepository;

    private MensajeContactoService service;

    @BeforeEach
    void crearService() {
        service = new MensajeContactoService(mensajeContactoRepository, new MensajeContactoMapperImpl());
    }

    private static MensajeContacto mensaje() {
        MensajeContacto mensaje = new MensajeContacto();
        mensaje.setId(1L);
        mensaje.setNombre("Ana");
        mensaje.setCorreo("ana@correo.cl");
        mensaje.setComentario("Hola");
        return mensaje;
    }

    @Test
    void crearGuardaYDevuelveElMensaje() {
        when(mensajeContactoRepository.save(any(MensajeContacto.class))).thenAnswer(inv -> {
            MensajeContacto m = inv.getArgument(0);
            m.setId(1L);
            return m;
        });

        MensajeContactoResponse respuesta = service.crear(
                new MensajeContactoRequest("  Ana ", " ana@correo.cl ", null, " Hola "));

        ArgumentCaptor<MensajeContacto> captor = ArgumentCaptor.forClass(MensajeContacto.class);
        verify(mensajeContactoRepository).save(captor.capture());
        assertEquals("Ana", captor.getValue().getNombre());
        assertEquals("ana@correo.cl", captor.getValue().getCorreo());
        assertEquals("Hola", captor.getValue().getComentario());
        assertEquals(1L, respuesta.id());
        assertEquals("Ana", respuesta.nombre());
    }

    @Test
    void listarDevuelveLaPagina() {
        when(mensajeContactoRepository.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(mensaje())));

        PageResponse<MensajeContactoResponse> respuesta = service.listar(null, PageRequest.of(0, 20));

        assertEquals(1, respuesta.contenido().size());
        assertEquals("ana@correo.cl", respuesta.contenido().get(0).correo());
    }

    @Test
    void buscarPorIdDevuelveElMensaje() {
        when(mensajeContactoRepository.findById(1L)).thenReturn(Optional.of(mensaje()));

        assertEquals("Hola", service.buscarPorId(1L).comentario());
    }

    @Test
    void buscarPorIdInexistenteLanzaExcepcion() {
        when(mensajeContactoRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.buscarPorId(99L));
    }
}
