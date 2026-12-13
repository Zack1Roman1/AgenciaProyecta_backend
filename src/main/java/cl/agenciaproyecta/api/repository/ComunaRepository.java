package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Comuna;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComunaRepository extends JpaRepository<Comuna, Integer> {

    List<Comuna> findByNombre(String nombre);

    // La región se carga junto con las comunas: los controladores leen c.getRegion().getNombre()
    // fuera de una transacción y, con la relación LAZY, fallaba con LazyInitializationException.
    @EntityGraph(attributePaths = "region")
    List<Comuna> findByRegionIdOrderByNombreAsc(Integer regionId);

    @EntityGraph(attributePaths = "region")
    List<Comuna> findAllByOrderByNombreAsc();
}
