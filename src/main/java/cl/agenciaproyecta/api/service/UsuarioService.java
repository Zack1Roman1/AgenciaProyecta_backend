package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PerfilRequest;
import cl.agenciaproyecta.api.dto.UsuarioRequest;
import cl.agenciaproyecta.api.dto.UsuarioResponse;
import cl.agenciaproyecta.api.entity.Comuna;
import cl.agenciaproyecta.api.entity.Rol;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.mapper.UsuarioMapper;
import cl.agenciaproyecta.api.repository.BlogRepository;
import cl.agenciaproyecta.api.repository.ComunaRepository;
import cl.agenciaproyecta.api.repository.RolRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import cl.agenciaproyecta.api.validation.RunUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
@Slf4j
public class UsuarioService {

    private static final String ROL_ADMINISTRADOR = "ADMINISTRADOR";
    private static final String ROL_CLIENTE = "CLIENTE";
    private static final String ROL_VENDEDOR = "VENDEDOR";

    private final UsuarioRepository usuarioRepository;
    private final RolRepository rolRepository;
    private final ComunaRepository comunaRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioMapper usuarioMapper;
    private final BlogRepository blogRepository;

    @Transactional
    public boolean crearAdministradorSiNoExiste(DatosAdministrador datos) {
        if (usuarioRepository.existsByRolNombre(ROL_ADMINISTRADOR)) {
            log.info("Ya existe un administrador: no se crea otro");
            return false;
        }

        Rol rol = rolRepository.findByNombre(ROL_ADMINISTRADOR)
                .orElseThrow(() -> new RecursoNoEncontradoException("Rol", ROL_ADMINISTRADOR));

        Comuna comuna = comunaRepository.findById(datos.idComuna())
                .orElseThrow(() -> new RecursoNoEncontradoException("Comuna", datos.idComuna()));

        Usuario admin = new Usuario();
        admin.setRun(RunUtil.normalizar(datos.run()));
        admin.setNombre(datos.nombre());
        admin.setApellidos(datos.apellidos());
        admin.setCorreo(datos.correo());
        admin.setPasswordHash(passwordEncoder.encode(datos.clave()));
        admin.setFechaNacimiento(datos.fechaNacimiento());
        admin.setDireccion(datos.direccion());
        admin.setTelefono(datos.telefono());
        admin.setRol(rol);
        admin.setComuna(comuna);

        usuarioRepository.save(admin);
        log.info("Administrador inicial creado con el correo {}", admin.getCorreo());
        return true;
    }

    /** Registro público: siempre crea un CLIENTE. */
    @Transactional
    public UsuarioResponse registrar(UsuarioRequest request) {
        return crearConRol(request, ROL_CLIENTE);
    }

    /** Solo lo invoca el administrador (lo garantiza SecurityConfig sobre /api/usuarios/**). */
    @Transactional
    public UsuarioResponse crearVendedor(UsuarioRequest request) {
        return crearConRol(request, ROL_VENDEDOR);
    }

    private UsuarioResponse crearConRol(UsuarioRequest request, String nombreRol) {
        if (usuarioRepository.existsByCorreo(request.correo())) {
            throw new ReglaNegocioException("El correo ya está registrado");
        }
        if (usuarioRepository.existsByRun(RunUtil.normalizar(request.run()))) {
            throw new ReglaNegocioException("El RUN ya está registrado");
        }

        Comuna comuna = comunaRepository.findById(request.idComuna())
                .orElseThrow(() -> new RecursoNoEncontradoException("Comuna", request.idComuna()));

        Rol rol = rolRepository.findByNombre(nombreRol)
                .orElseThrow(() -> new RecursoNoEncontradoException("Rol", nombreRol));

        Usuario usuario = usuarioMapper.toEntity(request);
        usuario.setRun(RunUtil.normalizar(request.run()));
        usuario.setPasswordHash(passwordEncoder.encode(request.clave()));
        usuario.setRol(rol);
        usuario.setComuna(comuna);

        Usuario guardado = usuarioRepository.save(usuario);
        log.info("Usuario {} registrado con el correo {}", nombreRol, guardado.getCorreo());
        return usuarioMapper.toResponse(guardado);
    }

    /** Listado paginado para los paneles: administrador y vendedor leen, nadie edita desde aquí. */
    @Transactional(readOnly = true)
    public PageResponse<UsuarioResponse> listar(Pageable pageable) {
        return PageResponse.de(usuarioRepository.findAll(pageable).map(usuarioMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public UsuarioResponse buscarPorId(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
        return usuarioMapper.toResponse(usuario);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse buscarPorCorreo(String correo) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
        return usuarioMapper.toResponse(usuario);
    }

    /** Cambia la contraseña del usuario autenticado (requiere contraseña actual). */
    @Transactional
    public void cambiarPassword(String correo, String claveActual, String claveNueva) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
        if (usuario.getPasswordHash() == null || !passwordEncoder.matches(claveActual, usuario.getPasswordHash())) {
            throw new ReglaNegocioException("La clave actual no es válida");
        }
        usuario.setPasswordHash(passwordEncoder.encode(claveNueva));
        usuarioRepository.save(usuario);
        log.info("Usuario {} cambió su contraseña", correo);
    }

    /** Cualquier usuario autenticado actualiza sus propios datos personales. */
    @Transactional
    public UsuarioResponse actualizarPerfil(String correo, PerfilRequest request) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));

        String run = RunUtil.normalizar(request.run());
        // El RUN es único, pero el propio usuario puede conservar el suyo.
        if (usuarioRepository.existsByRunAndIdNot(run, usuario.getId())) {
            throw new ReglaNegocioException("El RUN ya está registrado");
        }

        Comuna comuna = comunaRepository.findById(request.idComuna())
                .orElseThrow(() -> new RecursoNoEncontradoException("Comuna", request.idComuna()));

        usuario.setRun(run);
        usuario.setNombre(request.nombre());
        usuario.setApellidos(request.apellidos());
        usuario.setFechaNacimiento(request.fechaNacimiento());
        usuario.setDireccion(request.direccion());
        usuario.setTelefono(request.telefono());
        usuario.setComuna(comuna);

        Usuario guardado = usuarioRepository.save(usuario);
        log.info("Usuario {} actualizó su perfil", guardado.getCorreo());
        return usuarioMapper.toResponse(guardado);
    }

    // ---- Baja de cuentas -------------------------------------------------------------------

    /** Un CLIENTE desactiva su propia cuenta: pierde el acceso al instante y sus datos y compras se conservan (no puede borrarla). */
    @Transactional
    public void desactivarMiCuenta(String correo) {
        Usuario usuario = buscarClienteAutenticado(correo);
        usuario.setActivo(false);
        usuarioRepository.save(usuario);
        log.info("Cliente {} desactivó su cuenta", correo);
    }

    /** El administrador desactiva la cuenta de un VENDEDOR (no la de clientes ni la de otros administradores). */
    @Transactional
    public UsuarioResponse desactivarVendedor(Long id) {
        Usuario vendedor = buscarVendedor(id);
        vendedor.setActivo(false);
        Usuario guardado = usuarioRepository.save(vendedor);
        log.info("Vendedor {} desactivado por un administrador", guardado.getCorreo());
        return usuarioMapper.toResponse(guardado);
    }

    /** El administrador borra la cuenta de un VENDEDOR. Si ya escribió blogs, se pide desactivarla. */
    @Transactional
    public void eliminarVendedor(Long id) {
        Usuario vendedor = buscarVendedor(id);
        if (blogRepository.existsByUsuarioId(id)) {
            throw new ReglaNegocioException("El vendedor tiene blogs asociados; desactiva su cuenta en lugar de borrarla");
        }
        borrar(vendedor);
        log.info("Vendedor {} borrado por un administrador", vendedor.getCorreo());
    }

    private Usuario buscarClienteAutenticado(String correo) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
        if (!ROL_CLIENTE.equals(usuario.getRol().getNombre())) {
            throw new ReglaNegocioException("Esta acción es solo para cuentas de cliente");
        }
        return usuario;
    }

    private Usuario buscarVendedor(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
        if (!ROL_VENDEDOR.equals(usuario.getRol().getNombre())) {
            throw new ReglaNegocioException("Solo se pueden gestionar cuentas de vendedores por esta vía");
        }
        return usuario;
    }

    /** flush() hace que una FK falle aquí y salga como 409, no al cerrar la transacción. */
    private void borrar(Usuario usuario) {
        usuarioRepository.delete(usuario);
        usuarioRepository.flush();
    }
}
