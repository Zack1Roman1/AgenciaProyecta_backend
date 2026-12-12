package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Etiqueta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EtiquetaRepository extends JpaRepository<Etiqueta, Long> {
    List<Etiqueta> findByTipoAndActivoTrueOrderByOrdenAscNombreAsc(String tipo);
    Optional<Etiqueta> findByNombreIgnoreCaseAndTipo(String nombre, String tipo);
}
