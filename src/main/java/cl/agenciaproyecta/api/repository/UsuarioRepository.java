package cl.agenciaproyecta.api.repository;


import cl.agenciaproyecta.api.entity.TipoUsuario;
import cl.agenciaproyecta.api.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreo(String correo);
    Optional<Usuario> findByRun(Integer run);

    Boolean existsByRun(Integer run);
    Boolean existsByRunAndIdNot(Integer run, Long id);
    Boolean existsByCorreo(String correo);
    Boolean existsByTipoUsuarioNombre(String nombre);

    Optional<List<Usuario>> findAllByTipoUsuarioNombre(String nombre);

}
