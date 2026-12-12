package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.MensajeContactoRequest;
import cl.agenciaproyecta.api.dto.MensajeContactoResponse;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.entity.MensajeContacto;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.mapper.MensajeContactoMapper;
import cl.agenciaproyecta.api.repository.MensajeContactoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class MensajeContactoService {

    private final MensajeContactoRepository mensajeContactoRepository;
    private final MensajeContactoMapper mensajeContactoMapper;

    @Transactional
    public MensajeContactoResponse crear(MensajeContactoRequest request) {
        MensajeContacto mensaje = mensajeContactoMapper.toEntity(request);
        mensaje.setNombre(mensaje.getNombre().trim());
        mensaje.setCorreo(mensaje.getCorreo().trim());
        mensaje.setComentario(mensaje.getComentario().trim());
        mensaje.setAsunto(mensaje.getAsunto() == null || mensaje.getAsunto().isBlank() ? null : mensaje.getAsunto().trim());
        mensaje.setLeido(false);

        MensajeContacto guardado = mensajeContactoRepository.save(mensaje);
        log.info("Mensaje de contacto {} recibido", guardado.getId());
        return mensajeContactoMapper.toResponse(guardado);
    }

    @Transactional(readOnly = true)
    public PageResponse<MensajeContactoResponse> listar(Boolean leido, Pageable pageable) {
        Page<MensajeContacto> pagina = leido == null
                ? mensajeContactoRepository.findAll(pageable)
                : mensajeContactoRepository.findByLeido(leido, pageable);
        return PageResponse.de(pagina.map(mensajeContactoMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public MensajeContactoResponse buscarPorId(Long id) {
        MensajeContacto mensaje = mensajeContactoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Mensaje de contacto", id));
        return mensajeContactoMapper.toResponse(mensaje);
    }

    @Transactional
    public MensajeContactoResponse marcarLeido(Long id, boolean leido) {
        MensajeContacto mensaje = mensajeContactoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Mensaje de contacto", id));
        mensaje.setLeido(leido);
        return mensajeContactoMapper.toResponse(mensajeContactoRepository.save(mensaje));
    }

    @Transactional
    public void eliminar(Long id) {
        if (!mensajeContactoRepository.existsById(id)) {
            throw new RecursoNoEncontradoException("Mensaje de contacto", id);
        }
        mensajeContactoRepository.deleteById(id);
        log.info("Mensaje de contacto {} eliminado", id);
    }
}
