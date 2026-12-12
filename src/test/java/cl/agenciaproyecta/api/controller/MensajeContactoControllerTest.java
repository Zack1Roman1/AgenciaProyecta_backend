package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.MensajeContactoRequest;
import cl.agenciaproyecta.api.dto.MensajeContactoResponse;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.security.JwtService;
import cl.agenciaproyecta.api.security.SecurityConfig;
import cl.agenciaproyecta.api.service.MensajeContactoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MensajeContactoController.class)
@Import(SecurityConfig.class)
class MensajeContactoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MensajeContactoService mensajeContactoService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static final String JSON_VALIDO = """
            {"nombre": "Ana", "correo": "ana@correo.cl", "comentario": "Hola, quiero más información"}
            """;

    private static MensajeContactoResponse respuesta() {
        return new MensajeContactoResponse(1L, "Ana", "ana@correo.cl", null,
                "Hola, quiero más información", false, LocalDateTime.of(2026, 11, 3, 12, 0));
    }

    @Test
    void crearSinSesionDevuelve201ConLocation() throws Exception {
        when(mensajeContactoService.crear(any(MensajeContactoRequest.class))).thenReturn(respuesta());

        mockMvc.perform(post("/api/v1/contactos")
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/contactos/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.correo").value("ana@correo.cl"));
    }

    @Test
    void crearConCorreoInvalidoDevuelve400() throws Exception {
        mockMvc.perform(post("/api/v1/contactos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Ana\", \"correo\": \"no-es-correo\", \"comentario\": \"Hola\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.correo").exists());

        verify(mensajeContactoService, never()).crear(any());
    }

    @Test
    void crearSinComentarioDevuelve400() throws Exception {
        mockMvc.perform(post("/api/v1/contactos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Ana\", \"correo\": \"ana@correo.cl\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.comentario").exists());

        verify(mensajeContactoService, never()).crear(any());
    }

    @Test
    void crearConComentarioDemasiadoLargoDevuelve400() throws Exception {
        String largo = "x".repeat(501);
        mockMvc.perform(post("/api/v1/contactos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Ana\", \"correo\": \"ana@correo.cl\", \"comentario\": \"" + largo + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.comentario").exists());

        verify(mensajeContactoService, never()).crear(any());
    }

    @Test
    void listarComoAdministradorDevuelve200() throws Exception {
        when(mensajeContactoService.listar(any(), any()))
                .thenReturn(new PageResponse<>(List.of(respuesta()), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/contactos").with(user("admin@correo.cl").roles("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].nombre").value("Ana"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void listarSinSesionDevuelve401() throws Exception {
        mockMvc.perform(get("/api/v1/contactos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarComoClienteDevuelve403() throws Exception {
        mockMvc.perform(get("/api/v1/contactos").with(user("cliente@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void buscarComoAdministradorDevuelve200() throws Exception {
        when(mensajeContactoService.buscarPorId(1L)).thenReturn(respuesta());

        mockMvc.perform(get("/api/v1/contactos/1").with(user("admin@correo.cl").roles("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comentario").value("Hola, quiero más información"));
    }

    @Test
    void buscarInexistenteDevuelve404() throws Exception {
        when(mensajeContactoService.buscarPorId(99L))
                .thenThrow(new RecursoNoEncontradoException("Mensaje de contacto", 99L));

        mockMvc.perform(get("/api/v1/contactos/99").with(user("admin@correo.cl").roles("ADMINISTRADOR")))
                .andExpect(status().isNotFound());
    }

    @Test
    void buscarComoVendedorDevuelve403() throws Exception {
        mockMvc.perform(get("/api/v1/contactos/1").with(user("vendedor@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isForbidden());
    }
}
