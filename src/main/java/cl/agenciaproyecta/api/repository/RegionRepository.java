package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Region;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RegionRepository extends JpaRepository<Region, Integer> {

    List<Region> findByNombre(String nombre);

    List<Region> findAllByOrderByNombreAsc();
}
