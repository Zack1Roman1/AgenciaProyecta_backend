package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.BoletaEnviadaResponse;
import cl.agenciaproyecta.api.dto.PedidoCreadoResponse;
import cl.agenciaproyecta.api.dto.PedidoRequest;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.security.JwtService;
import cl.agenciaproyecta.api.security.SecurityConfig;
import cl.agenciaproyecta.api.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PedidoController.class)
@Import(SecurityConfig.class)
class PedidoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PedidoService pedidoService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static final String JSON_PEDIDO = """
            {
              "items": [{ "perfumeId": 1, "cantidad": 2 }],
              "nombreContacto": "Ana Pérez",
              "correoContacto": "ana@correo.cl",
              "telefonoContacto": "+56912345678",
              "direccionEntrega": "Calle 1",
              "idComuna": 13101
            }
            """;

    @Test
    void crearPedidoEsPublicoYDevuelve201ConLocation() throws Exception {
        when(pedidoService.crear(any(PedidoRequest.class), any())).thenReturn(new PedidoCreadoResponse(
                10L, EstadoPedido.pendiente, new BigDecimal("39980.00"), BigDecimal.ZERO,
                new BigDecimal("39980.00"), "ana@correo.cl", LocalDateTime.of(2026, 12, 7, 12, 0)));

        mockMvc.perform(post("/api/v1/pedidos").contentType(MediaType.APPLICATION_JSON).content(JSON_PEDIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/pedidos/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.correoContacto").value("ana@correo.cl"))
                .andExpect(jsonPath("$.total").value(39980.00));
    }

    @Test
    void crearPedidoValidaElCorreoDeContacto() throws Exception {
        mockMvc.perform(post("/api/v1/pedidos").contentType(MediaType.APPLICATION_JSON)
                        .content(JSON_PEDIDO.replace("ana@correo.cl", "sin-arroba")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detalles.correoContacto").exists());
    }

    @Test
    void reenviarBoletaSinSesionDevuelve401() throws Exception {
        mockMvc.perform(post("/api/v1/pedidos/10/boleta"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reenviarBoletaComoClienteDevuelve403() throws Exception {
        mockMvc.perform(post("/api/v1/pedidos/10/boleta")
                        .with(user("cliente@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorReenviaLaBoleta() throws Exception {
        when(pedidoService.reenviarBoleta(10L)).thenReturn(
                new BoletaEnviadaResponse(10L, "ana@correo.cl", "Boleta enviada a ana@correo.cl"));

        mockMvc.perform(post("/api/v1/pedidos/10/boleta")
                        .with(user("vendedor@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pedidoId").value(10))
                .andExpect(jsonPath("$.correo").value("ana@correo.cl"));
    }
}
