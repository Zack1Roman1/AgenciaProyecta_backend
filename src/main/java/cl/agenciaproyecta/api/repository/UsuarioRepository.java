package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreo(String correo);

    Optional<Usuario> findByRun(String run);

    Boolean existsByRun(String run);

    Boolean existsByRunAndIdNot(String run, Long id);

    Boolean existsByCorreo(String correo);

    Boolean existsByRolNombre(String nombre);

    Optional<List<Usuario>> findAllByRolNombre(String nombre);
}
