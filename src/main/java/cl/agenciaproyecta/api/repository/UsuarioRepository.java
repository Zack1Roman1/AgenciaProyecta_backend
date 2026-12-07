package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
