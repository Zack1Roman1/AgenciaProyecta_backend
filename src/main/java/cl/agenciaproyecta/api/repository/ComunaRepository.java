package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Comuna;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComunaRepository extends JpaRepository<Comuna, Integer> {

    List<Comuna> findByNombre(String nombre);

    List<Comuna> findByRegionIdOrderByNombreAsc(Integer regionId);

    List<Comuna> findAllByOrderByNombreAsc();
}
