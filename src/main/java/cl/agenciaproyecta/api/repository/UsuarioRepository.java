package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreo(String correo);

    Optional<Usuario> findByRun(String run);

    Optional<Usuario> findByGoogleId(String googleId);

    Boolean existsByRun(String run);

    Boolean existsByGoogleId(String googleId);

    Boolean existsByRunAndIdNot(String run, Long id);

    Boolean existsByCorreo(String correo);

    Boolean existsByRolNombre(String nombre);

    Optional<List<Usuario>> findAllByRolNombre(String nombre);

    Boolean existsByCorreoAndIdNot(String correo, Long id);

    long countByRolNombreAndActivoTrue(String nombre);

    /** Listado del panel: q busca en nombre, apellidos y correo (en minúsculas, con %); rol y activo son opcionales. */
    @Query(value = """
            select u from Usuario u join fetch u.rol join fetch u.comuna c join fetch c.region
            where (:rol is null or u.rol.nombre = :rol)
              and (:activo is null or u.activo = :activo)
              and (:q is null or lower(u.nombre) like :q or lower(u.apellidos) like :q or lower(u.correo) like :q)
            order by u.id
            """,
            countQuery = """
            select count(u) from Usuario u
            where (:rol is null or u.rol.nombre = :rol)
              and (:activo is null or u.activo = :activo)
              and (:q is null or lower(u.nombre) like :q or lower(u.apellidos) like :q or lower(u.correo) like :q)
            """)
    Page<Usuario> buscar(@Param("q") String q, @Param("rol") String rol, @Param("activo") Boolean activo,
                         Pageable pageable);
}
