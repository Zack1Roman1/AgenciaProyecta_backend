package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Perfume;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PerfumeRepository extends JpaRepository<Perfume, Long> {

    boolean existsByCategoriaId(Long categoriaId);

    Page<Perfume> findByActivoTrueAndDeletedAtIsNull(Pageable pageable);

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

    @Query("""
            select p from Perfume p
            where (:soloActivos = false or (p.activo = true and p.deletedAt is null))
              and (:categoriaId is null or p.categoriaId = :categoriaId)
              and (:marcaId is null or p.marcaId = :marcaId)
              and (:q is null or lower(p.nombre) like lower(concat('%', :q, '%'))
                   or lower(p.codigo) like lower(concat('%', :q, '%')))
              and (:minPrecio is null or coalesce(p.precioOferta, p.precio) >= :minPrecio)
              and (:maxPrecio is null or coalesce(p.precioOferta, p.precio) <= :maxPrecio)
              and (:soloCriticos = false or p.stock <= p.stockCritico)
            """)
    Page<Perfume> buscar(
            @Param("q") String q,
            @Param("categoriaId") Long categoriaId,
            @Param("marcaId") Long marcaId,
            @Param("minPrecio") java.math.BigDecimal minPrecio,
            @Param("maxPrecio") java.math.BigDecimal maxPrecio,
            @Param("soloActivos") boolean soloActivos,
            @Param("soloCriticos") boolean soloCriticos,
            Pageable pageable);
}
