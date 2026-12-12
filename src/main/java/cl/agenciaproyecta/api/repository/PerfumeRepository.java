package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Perfume;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PerfumeRepository extends JpaRepository<Perfume, Long>, JpaSpecificationExecutor<Perfume> {

    boolean existsByCategoriaId(Long categoriaId);

    Optional<Perfume> findByIdAndActivoTrueAndDeletedAtIsNull(Long id);

    Optional<Perfume> findBySlugAndActivoTrueAndDeletedAtIsNull(String slug);

    Optional<Perfume> findBySlug(String slug);

    boolean existsByCodigo(String codigo);

    boolean existsByCodigoAndIdNot(String codigo, Long id);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    @Modifying(flushAutomatically = true)
    @Query("update versioned Perfume p set p.stock = p.stock - :cantidad "
            + "where p.id = :id and p.stock >= :cantidad")
    int descontarStock(@Param("id") Long id, @Param("cantidad") int cantidad);

    @Modifying(flushAutomatically = true)
    @Query("update versioned Perfume p set p.stock = p.stock + :cantidad "
            + "where p.id = :id")
    int reponerStock(@Param("id") Long id, @Param("cantidad") int cantidad);

    @Modifying
    @Query("update Perfume p set p.vistas = p.vistas + 1 where p.slug = :slug and p.activo = true and p.deletedAt is null")
    int incrementarVistaPorSlug(@Param("slug") String slug);

    @Query("select count(p) from Perfume p where p.activo = true and p.deletedAt is null and p.stock <= p.stockCritico")
    long countCriticosActivos();

    /** Otras presentaciones activas del mismo perfume (misma marca y mismo nombre). */
    List<Perfume> findByMarcaIdAndNombreIgnoreCaseAndIdNotAndActivoTrueAndDeletedAtIsNullOrderByMlAsc(
            Long marcaId, String nombre, Long id);
}
