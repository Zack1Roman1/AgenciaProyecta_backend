package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Nota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotaRepository extends JpaRepository<Nota, Long> {
    Optional<Nota> findByNombreIgnoreCase(String nombre);
    Optional<Nota> findBySlug(String slug);
    List<Nota> findAllByOrderByNombreAsc();
}
