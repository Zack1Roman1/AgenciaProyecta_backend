package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.AuthResponse;
import cl.agenciaproyecta.api.dto.GoogleLoginRequest;
import cl.agenciaproyecta.api.dto.GooglePerfilPendienteResponse;
import cl.agenciaproyecta.api.dto.LoginRequest;
import cl.agenciaproyecta.api.security.JwtService;
import cl.agenciaproyecta.api.security.SecurityConfig;
import cl.agenciaproyecta.api.service.AuthService;
import cl.agenciaproyecta.api.service.GoogleAuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private GoogleAuthService googleAuthService;

    // SecurityConfig los necesita para construir el filtro JWT y el AuthenticationManager
    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static final String JSON_LOGIN = """
            { "correo": "ana@correo.cl", "clave": "Clave12345" }
            """;

    @Test
    void loginCorrectoDevuelve200ConToken() throws Exception {
        when(authService.login(any(LoginRequest.class)))
                .thenReturn(new AuthResponse("jwt-de-prueba", "Bearer", "ana@correo.cl", "CLIENTE"));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(JSON_LOGIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-de-prueba"))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.rol").value("CLIENTE"));
    }

    @Test
    void loginConCredencialesIncorrectasDevuelve401() throws Exception {
        when(authService.login(any(LoginRequest.class))).thenThrow(new BadCredentialsException("mal"));

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(JSON_LOGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Correo o contraseña incorrectos"));
    }

    @Test
    void loginConCorreoVacioDevuelve400ConDetalle() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"correo\": \"\", \"clave\": \"Clave12345\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.correo").value("El correo es obligatorio"));
    }

    private static final String JSON_GOOGLE = """
            { "credential": "id-token-de-google" }
            """;

    @Test
    void loginConGoogleDeCuentaExistenteDevuelve200() throws Exception {
        when(googleAuthService.iniciarSesion(any(GoogleLoginRequest.class)))
                .thenReturn(GoogleAuthService.Resultado.completado(
                        new AuthResponse("jwt-google", "Bearer", "ana@correo.cl", "CLIENTE")));

        mockMvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content(JSON_GOOGLE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-google"))
                .andExpect(jsonPath("$.rol").value("CLIENTE"));
    }

    @Test
    void loginConGoogleDeCuentaNuevaDevuelve202ConTokenTemporal() throws Exception {
        when(googleAuthService.iniciarSesion(any(GoogleLoginRequest.class)))
                .thenReturn(GoogleAuthService.Resultado.pendiente(new GooglePerfilPendienteResponse(
                        true, "registro-token", "ana@correo.cl", "Ana", "Pérez")));

        mockMvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content(JSON_GOOGLE))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.requiereCompletarPerfil").value(true))
                .andExpect(jsonPath("$.registroToken").value("registro-token"))
                .andExpect(jsonPath("$.correo").value("ana@correo.cl"));
    }

    @Test
    void completarPerfilDevuelve201() throws Exception {
        when(googleAuthService.completarPerfil(any())).thenReturn(
                new AuthResponse("jwt-google", "Bearer", "ana@correo.cl", "CLIENTE"));

        String json = """
                {
                  "registroToken": "registro-token",
                  "run": "123456785", "nombre": "Ana", "apellidos": "Pérez",
                  "fechaNacimiento": "1990-05-20", "direccion": "Calle 1",
                  "telefono": "+56912345678", "idComuna": 13101
                }
                """;

        mockMvc.perform(post("/api/v1/auth/google/completar")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("jwt-google"));
    }

    @Test
    void vincularGoogleSinSesionDevuelve401() throws Exception {
        mockMvc.perform(post("/api/v1/auth/google/vincular")
                        .contentType(MediaType.APPLICATION_JSON).content(JSON_GOOGLE))
                .andExpect(status().isUnauthorized());
    }
}
