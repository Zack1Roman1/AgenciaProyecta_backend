package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Imagen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ImagenRepository extends JpaRepository<Imagen, Long> {

    Optional<Imagen> findByRuta(String ruta);

    boolean existsByRuta(String ruta);
}
