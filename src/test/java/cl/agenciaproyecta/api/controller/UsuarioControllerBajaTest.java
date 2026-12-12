package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.UsuarioResponse;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.security.JwtService;
import cl.agenciaproyecta.api.security.SecurityConfig;
import cl.agenciaproyecta.api.service.PedidoService;
import cl.agenciaproyecta.api.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Baja de cuentas: quién puede desactivar o borrar qué. */
@WebMvcTest(UsuarioController.class)
@Import(SecurityConfig.class)
class UsuarioControllerBajaTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private PedidoService pedidoService;

    @MockitoBean
    private UsuarioService usuarioService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private UserDetailsService userDetailsService;

    private static org.springframework.test.web.servlet.request.RequestPostProcessor cliente() {
        return user("ana@correo.cl").roles("CLIENTE");
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor vendedor() {
        return user("luis@correo.cl").roles("VENDEDOR");
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return user("admin@correo.cl").roles("ADMINISTRADOR");
    }

    @Test
    void clienteDesactivaSuCuentaConElCorreoDeLaSesion() throws Exception {
        mockMvc.perform(patch("/api/v1/usuarios/me/desactivar").with(cliente()))
                .andExpect(status().isNoContent());
        verify(usuarioService).desactivarMiCuenta("ana@correo.cl");
    }

    @Test
    void clienteNoPuedeBorrarSuCuenta() throws Exception {
        // DELETE /me cae en la regla de administrador: el cliente recibe 403 y nada se borra
        mockMvc.perform(delete("/api/v1/usuarios/me").with(cliente())).andExpect(status().isForbidden());
        verify(usuarioService, never()).eliminar(any(), any());
    }

    @Test
    void vendedorYAdministradorNoUsanLaDesactivacionDeCliente() throws Exception {
        mockMvc.perform(patch("/api/v1/usuarios/me/desactivar").with(vendedor())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/usuarios/me/desactivar").with(admin())).andExpect(status().isForbidden());
        verify(usuarioService, never()).desactivarMiCuenta(any());
    }

    @Test
    void sinTokenDevuelve401() throws Exception {
        mockMvc.perform(patch("/api/v1/usuarios/me/desactivar")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/usuarios/2/desactivar")).andExpect(status().isUnauthorized());
    }

    @Test
    void administradorDesactivaUnVendedor() throws Exception {
        when(usuarioService.desactivar(eq(2L), any())).thenReturn(new UsuarioResponse(2L, "6000000K", "Luis", "Soto",
                "luis@correo.cl", LocalDate.of(1990, 5, 20), "Calle 1", "+56912345678",
                false, "VENDEDOR", "Santiago", "Metropolitana", 13101, 13, java.time.LocalDateTime.of(2026, 1, 1, 0, 0)));

        mockMvc.perform(patch("/api/v1/usuarios/2/desactivar").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false))
                .andExpect(jsonPath("$.rol").value("VENDEDOR"));
    }

    @Test
    void administradorBorraUnVendedor() throws Exception {
        mockMvc.perform(delete("/api/v1/usuarios/2").with(admin())).andExpect(status().isNoContent());
        verify(usuarioService).eliminar(eq(2L), any());
    }

    @Test
    void clienteYVendedorNoPuedenGestionarVendedores() throws Exception {
        mockMvc.perform(delete("/api/v1/usuarios/2").with(cliente())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/usuarios/2/desactivar").with(vendedor())).andExpect(status().isForbidden());
        verify(usuarioService, never()).eliminar(any(), any());
        verify(usuarioService, never()).desactivar(any(), any());
    }

    @Test
    void borrarUnVendedorConBlogsDevuelve409() throws Exception {
        doThrow(new ReglaNegocioException("El usuario tiene blogs asociados; desactiva su cuenta en lugar de borrarla"))
                .when(usuarioService).eliminar(eq(2L), any());

        mockMvc.perform(delete("/api/v1/usuarios/2").with(admin()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void borrarVendedorInexistenteDevuelve404() throws Exception {
        doThrow(new RecursoNoEncontradoException("Usuario", 99L)).when(usuarioService).eliminar(eq(99L), any());

        mockMvc.perform(delete("/api/v1/usuarios/99").with(admin())).andExpect(status().isNotFound());
    }
}
