package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Blog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlogRepository extends JpaRepository<Blog, Long> {

    @EntityGraph(attributePaths = {"usuario"})
    Page<Blog> findByVisibleTrue(Pageable pageable);

    /** Listado de gestión: todos los blogs, visibles o no. */
    @Override
    @EntityGraph(attributePaths = {"usuario"})
    Page<Blog> findAll(Pageable pageable);

    /** ¿El usuario es autor de algún blog? Impide borrar su cuenta (la FK es NOT NULL). */
    boolean existsByUsuarioId(Long idUsuario);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    java.util.Optional<Blog> findBySlug(String slug);
}
