package cl.agenciaproyecta.api.repository;

import cl.agenciaproyecta.api.entity.TipoUsuario;
import cl.agenciaproyecta.api.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TipoUsuarioRepository extends JpaRepository<TipoUsuario, Long> {

    Optional<TipoUsuario> findByNombre(String nombre);

}