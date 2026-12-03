package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.BlogImagen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BlogImagenRepository extends JpaRepository<BlogImagen, Long> {

    List<BlogImagen> findByBlogIdOrderByOrdenAscIdAsc(Long blogId);

    Optional<BlogImagen> findFirstByBlogIdAndTipoOrderByOrdenAscIdAsc(Long blogId, String tipo);

    Optional<BlogImagen> findByBlogIdAndImagenId(Long blogId, Long imagenId);

    List<BlogImagen> findByImagenId(Long imagenId);

    boolean existsByImagenId(Long imagenId);
}
