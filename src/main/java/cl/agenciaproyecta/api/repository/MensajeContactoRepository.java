package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.MensajeContacto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensajeContactoRepository extends JpaRepository<MensajeContacto, Long> {

    Page<MensajeContacto> findByLeido(boolean leido, Pageable pageable);
}
