package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.UsuarioRequest;
import cl.agenciaproyecta.api.dto.UsuarioResponse;
import cl.agenciaproyecta.api.security.JwtService;
import cl.agenciaproyecta.api.security.SecurityConfig;
import cl.agenciaproyecta.api.service.BlogService;
import cl.agenciaproyecta.api.service.ImagenService;
import cl.agenciaproyecta.api.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reglas de acceso y códigos HTTP de los endpoints de gestión de blogs, imágenes y vendedores. */
@WebMvcTest({BlogController.class, ImagenController.class, UsuarioController.class})
@Import(SecurityConfig.class)
class GestionSeguridadTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BlogService blogService;
    @MockitoBean
    private ImagenService imagenService;
    @MockitoBean
    private UsuarioService usuarioService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private UserDetailsService userDetailsService;

    private static final String JSON_VENDEDOR = """
            {
              "run": 12345678, "runDv": "5", "nombre": "Luis", "apellidos": "Soto",
              "correo": "luis@correo.cl", "clave": "Clave12345",
              "fechaNacimiento": "1990-05-20", "direccion": "Calle 1",
              "telefono": "+56912345678", "idComuna": 13101
            }
            """;

    private static final String JSON_PERFIL = """
            {
              "run": 12345678, "runDv": "5", "nombre": "Luis", "apellidos": "Soto",
              "fechaNacimiento": "1990-05-20", "direccion": "Calle 1",
              "telefono": "+56912345678", "idComuna": 13101
            }
            """;

    @Test
    void adminCreaVendedorYRecibe201() throws Exception {
        when(usuarioService.crearVendedor(any(UsuarioRequest.class))).thenReturn(new UsuarioResponse(
                8L, 12345678, "5", "Luis", "Soto", "luis@correo.cl", LocalDate.of(1990, 5, 20),
                "Calle 1", "+56912345678", true, "VENDEDOR", "Santiago", "Metropolitana"));

        mockMvc.perform(post("/api/v1/usuarios/vendedores").with(user("admin@correo.cl").roles("ADMINISTRADOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_VENDEDOR))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/usuarios/8"))
                .andExpect(jsonPath("$.tipoUsuario").value("VENDEDOR"))
                .andExpect(jsonPath("$.clave").doesNotExist());
    }

    @Test
    void vendedorNoPuedeCrearVendedores() throws Exception {
        mockMvc.perform(post("/api/v1/usuarios/vendedores").with(user("ana@correo.cl").roles("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_VENDEDOR))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonimoNoPuedeCrearVendedores() throws Exception {
        mockMvc.perform(post("/api/v1/usuarios/vendedores")
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_VENDEDOR))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cualquierUsuarioConSesionPuedeEditarSuPerfil() throws Exception {
        when(usuarioService.actualizarPerfil(any(), any())).thenReturn(new UsuarioResponse(
                8L, 12345678, "5", "Luis", "Soto", "luis@correo.cl", LocalDate.of(1990, 5, 20),
                "Calle 1", "+56912345678", true, "CLIENTE", "Santiago", "Metropolitana"));

        for (String rol : new String[]{"CLIENTE", "VENDEDOR", "ADMINISTRADOR"}) {
            mockMvc.perform(put("/api/v1/usuarios/me").with(user("usuario@correo.cl").roles(rol))
                            .contentType(MediaType.APPLICATION_JSON).content(JSON_PERFIL))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void vendedorBorraSuBlogYRecibe204() throws Exception {
        mockMvc.perform(delete("/api/v1/blogs/1").with(user("ana@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isNoContent());
        verify(blogService).eliminar(org.mockito.ArgumentMatchers.eq(1L), any());
    }

    @Test
    void clienteNoPuedeBorrarNiDesactivarBlogs() throws Exception {
        mockMvc.perform(delete("/api/v1/blogs/1").with(user("c@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/blogs/1/desactivar").with(user("c@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonimoNoPuedeBorrarBlogs() throws Exception {
        mockMvc.perform(delete("/api/v1/blogs/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void vendedorDesactivaYActivaBlogs() throws Exception {
        mockMvc.perform(patch("/api/v1/blogs/1/desactivar").with(user("ana@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/blogs/1/activar").with(user("ana@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isOk());
    }

    @Test
    void actualizarBlogValidaElCuerpo() throws Exception {
        mockMvc.perform(put("/api/v1/blogs/1").with(user("ana@correo.cl").roles("VENDEDOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"titulo\": \"\", \"contenido\": \"x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void gestionDeBlogsExigeSesionDeVendedorOAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/blogs/gestion")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/blogs/gestion").with(user("c@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/blogs/gestion/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/blogs/gestion/1").with(user("c@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void metadatosDeImagenesExigenPersonal() throws Exception {
        mockMvc.perform(get("/api/v1/imagenes")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/imagenes/7")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/imagenes").with(user("c@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/imagenes/7").with(user("c@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void losArchivosSubidosSiguenSiendoPublicos() throws Exception {
        // No hay recurso real en el contexto de prueba: lo relevante es que no exige sesión.
        mockMvc.perform(get("/uploads/blog/a.jpg")).andExpect(status().isNotFound());
    }

    @Test
    void unaRutaSinReglaExplicitaQuedaDenegada() throws Exception {
        mockMvc.perform(get("/api/v1/ruta-sin-regla")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/ruta-sin-regla").with(user("ana@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorBorraUnaImagenLibreYRecibe204() throws Exception {
        mockMvc.perform(delete("/api/v1/imagenes/7").with(user("ana@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isNoContent());
        verify(imagenService).eliminar(7L);
    }

    @Test
    void desacoplarExigeSesion() throws Exception {
        mockMvc.perform(delete("/api/v1/imagenes/7/duenos")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/imagenes/7/duenos/BLOG/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void tipoDeDuenoInvalidoDevuelve400() throws Exception {
        mockMvc.perform(delete("/api/v1/imagenes/7/duenos/MARCIANO/1").with(user("ana@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isBadRequest());
    }
}
