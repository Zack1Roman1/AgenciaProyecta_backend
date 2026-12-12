package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PerfilRequest;
import cl.agenciaproyecta.api.dto.UsuarioActualizarRequest;
import cl.agenciaproyecta.api.dto.UsuarioAdminRequest;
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
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.RolRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import cl.agenciaproyecta.api.validation.RunUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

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
    private final PedidoRepository pedidoRepository;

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

    /** Listado del panel (solo administrador). q busca en nombre, apellidos y correo. */
    @Transactional(readOnly = true)
    public PageResponse<UsuarioResponse> listar(String q, String rol, Boolean activo, Pageable pageable) {
        String patron = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        String rolFiltro = rol == null || rol.isBlank() ? null : rol.trim().toUpperCase(Locale.ROOT);
        return PageResponse.de(usuarioRepository.buscar(patron, rolFiltro, activo, pageable)
                .map(usuarioMapper::toResponse));
    }

    /** Alta por el administrador con cualquier rol. */
    @Transactional
    public UsuarioResponse crearComoAdministrador(UsuarioAdminRequest request) {
        UsuarioRequest base = new UsuarioRequest(request.run(), request.nombre(), request.apellidos(),
                request.correo(), request.clave(), request.fechaNacimiento(), request.direccion(),
                request.telefono(), request.idComuna());
        return crearConRol(base, request.rol());
    }

    /** Edición de datos personales por el administrador (no toca clave ni rol). */
    @Transactional
    public UsuarioResponse actualizar(Long id, UsuarioActualizarRequest request) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
        String correo = request.correo().trim();
        String run = RunUtil.normalizar(request.run());
        if (usuarioRepository.existsByCorreoAndIdNot(correo, id)) {
            throw new ReglaNegocioException("El correo ya está registrado");
        }
        if (usuarioRepository.existsByRunAndIdNot(run, id)) {
            throw new ReglaNegocioException("El RUN ya está registrado");
        }
        Comuna comuna = comunaRepository.findById(request.idComuna())
                .orElseThrow(() -> new RecursoNoEncontradoException("Comuna", request.idComuna()));

        usuario.setRun(run);
        usuario.setNombre(request.nombre());
        usuario.setApellidos(request.apellidos());
        usuario.setCorreo(correo);
        usuario.setFechaNacimiento(request.fechaNacimiento());
        usuario.setDireccion(request.direccion());
        usuario.setTelefono(request.telefono());
        usuario.setComuna(comuna);
        Usuario guardado = usuarioRepository.save(usuario);
        log.info("Usuario {} editado por un administrador", id);
        return usuarioMapper.toResponse(guardado);
    }

    /** Cambia el rol. Un administrador no puede cambiarse el suyo ni dejar al sistema sin administrador activo. */
    @Transactional
    public UsuarioResponse cambiarRol(Long id, String nombreRol, String correoActor) {
        Usuario usuario = buscarUsuario(id);
        Rol nuevo = rolRepository.findByNombre(nombreRol)
                .orElseThrow(() -> new RecursoNoEncontradoException("Rol", nombreRol));
        if (esElMismo(usuario, correoActor)) {
            throw new ReglaNegocioException("No puedes cambiar tu propio rol");
        }
        if (!nuevo.getNombre().equals(usuario.getRol().getNombre())) {
            exigirOtroAdministradorActivo(usuario);
            usuario.setRol(nuevo);
            usuario = usuarioRepository.save(usuario);
            log.info("Usuario {} ahora tiene el rol {}", id, nombreRol);
        }
        return usuarioMapper.toResponse(usuario);
    }

    @Transactional
    public UsuarioResponse activar(Long id) {
        Usuario usuario = buscarUsuario(id);
        usuario.setActivo(true);
        Usuario guardado = usuarioRepository.save(usuario);
        log.info("Usuario {} activado por un administrador", id);
        return usuarioMapper.toResponse(guardado);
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

    /**
     * El administrador desactiva una cuenta (de cualquier rol). No puede desactivarse a sí mismo ni dejar
     * al sistema sin ningún administrador activo. El usuario pierde el acceso al instante (JwtAuthFilter).
     */
    @Transactional
    public UsuarioResponse desactivar(Long id, String correoActor) {
        Usuario usuario = buscarUsuario(id);
        if (esElMismo(usuario, correoActor)) {
            throw new ReglaNegocioException("No puedes desactivar tu propia cuenta");
        }
        exigirOtroAdministradorActivo(usuario);
        usuario.setActivo(false);
        Usuario guardado = usuarioRepository.save(usuario);
        log.info("Usuario {} desactivado por un administrador", guardado.getCorreo());
        return usuarioMapper.toResponse(guardado);
    }

    /**
     * Borra una cuenta solo si no tiene historial: con pedidos o blogs se pide desactivarla, para no perder
     * ventas históricas. Mismas salvaguardas que desactivar.
     */
    @Transactional
    public void eliminar(Long id, String correoActor) {
        Usuario usuario = buscarUsuario(id);
        if (esElMismo(usuario, correoActor)) {
            throw new ReglaNegocioException("No puedes borrar tu propia cuenta");
        }
        exigirOtroAdministradorActivo(usuario);
        if (pedidoRepository.existsByUsuarioId(id)) {
            throw new ReglaNegocioException("El usuario tiene pedidos; desactiva su cuenta en lugar de borrarla");
        }
        if (blogRepository.existsByUsuarioId(id)) {
            throw new ReglaNegocioException("El usuario tiene blogs asociados; desactiva su cuenta en lugar de borrarla");
        }
        borrar(usuario);
        log.info("Usuario {} borrado por un administrador", usuario.getCorreo());
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }

    private static boolean esElMismo(Usuario usuario, String correoActor) {
        return correoActor != null && correoActor.equalsIgnoreCase(usuario.getCorreo());
    }

    /** Si el usuario es un administrador activo, debe quedar al menos otro administrador activo. */
    private void exigirOtroAdministradorActivo(Usuario usuario) {
        boolean esAdminActivo = ROL_ADMINISTRADOR.equals(usuario.getRol().getNombre())
                && Boolean.TRUE.equals(usuario.getActivo());
        if (esAdminActivo && usuarioRepository.countByRolNombreAndActivoTrue(ROL_ADMINISTRADOR) <= 1) {
            throw new ReglaNegocioException("Debe quedar al menos un administrador activo");
        }
    }

    private Usuario buscarClienteAutenticado(String correo) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
        if (!ROL_CLIENTE.equals(usuario.getRol().getNombre())) {
            throw new ReglaNegocioException("Esta acción es solo para cuentas de cliente");
        }
        return usuario;
    }

    /** flush() hace que una FK falle aquí y salga como 409, no al cerrar la transacción. */
    private void borrar(Usuario usuario) {
        usuarioRepository.delete(usuario);
        usuarioRepository.flush();
    }
}
