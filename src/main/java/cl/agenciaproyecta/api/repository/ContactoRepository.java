package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Contacto;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactoRepository extends JpaRepository<Contacto, Long> {
}
