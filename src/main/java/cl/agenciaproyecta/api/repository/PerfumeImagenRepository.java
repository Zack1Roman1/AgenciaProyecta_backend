package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.PerfumeImagen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PerfumeImagenRepository extends JpaRepository<PerfumeImagen, Long> {
    List<PerfumeImagen> findByPerfumeIdOrderByOrdenAscIdAsc(Long perfumeId);
    Optional<PerfumeImagen> findByPerfumeIdAndImagenId(Long perfumeId, Long imagenId);
    boolean existsByPerfumeIdAndImagenId(Long perfumeId, Long imagenId);
    boolean existsByImagenId(Long imagenId);
    List<PerfumeImagen> findByImagenId(Long imagenId);
    Optional<PerfumeImagen> findFirstByPerfumeIdAndTipoOrderByOrdenAscIdAsc(Long perfumeId, String tipo);
}
