package cl.agenciaproyecta.api.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
public class SecurityConfig {

    private static final String ROL_ADMINISTRADOR = "ADMINISTRADOR";
    private static final String ROL_VENDEDOR = "VENDEDOR";
    private static final String ROL_CLIENTE = "CLIENTE";

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Lo usa AuthService para comprobar correo y clave contra la base de datos. */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                       PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(userDetailsService);
        proveedor.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(proveedor);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtService jwtService,
            UserDetailsService userDetailsService,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {

        ManejadorErroresSeguridad errores = new ManejadorErroresSeguridad(resolver);

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Públicos: documentación, salud y manejo de errores
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Públicos: login (contraseña y Google) y registro de clientes
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/auth/login",
                                "/api/v1/auth/google",
                                "/api/v1/auth/google/completar").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/usuarios").permitAll()

                        // Públicos: datos maestros para formularios
                        .requestMatchers(HttpMethod.GET, "/api/v1/regiones/**", "/api/v1/comunas/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/etiquetas", "/api/v1/etiquetas/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/notas", "/api/v1/notas/**").permitAll()

                        // Catálogo: lectura pública / gestión lectura; escrituras solo ADMIN (4.8)
                        .requestMatchers(HttpMethod.GET, "/api/v1/categorias/gestion", "/api/v1/categorias/gestion/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/marcas/gestion", "/api/v1/marcas/gestion/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/categorias", "/api/v1/categorias/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/marcas", "/api/v1/marcas/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/categorias/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/categorias/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/categorias/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.POST, "/api/v1/marcas/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/marcas/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/marcas/**").hasRole(ROL_ADMINISTRADOR)

                        // Vincular Google exige haber iniciado sesión con contraseña
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/google/vincular").authenticated()

                        // Checkout: autenticado como CLIENTE (4.9)
                        .requestMatchers(HttpMethod.POST, "/api/v1/pedidos", "/api/v1/pedidos/cotizar").hasRole(ROL_CLIENTE)

                        // Pedidos: cliente ve los suyos; personal consulta; admin gestiona estado/boleta
                        .requestMatchers(HttpMethod.GET, "/api/v1/pedidos/mios").hasRole(ROL_CLIENTE)
                        .requestMatchers(HttpMethod.GET, "/api/v1/pedidos").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/pedidos/*").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/pedidos/*/estado").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.POST, "/api/v1/pedidos/*/boleta").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers("/api/v1/pedidos/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Pagos: preferencia, simulador y webhook son públicos (el webhook valida firma;
                        // el simulador responde 404 fuera del modo simulado)
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/pagos/mercadopago/preferencia",
                                "/api/v1/pagos/webhook",
                                "/api/v1/pagos/simulado/*",
                                "/api/v1/pagos/simulado/*/resolver").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/pagos/simulado/*").permitAll()
                        // Consultar pagos: el servicio verifica que el pedido sea del usuario (o personal)
                        .requestMatchers(HttpMethod.GET, "/api/v1/pagos/pedido/*").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/pagos/mios").hasRole(ROL_CLIENTE)
                        .requestMatchers(HttpMethod.POST, "/api/v1/pagos/*/reembolso").hasRole(ROL_ADMINISTRADOR)

                        // Contacto: cualquier persona puede enviar; solo el administrador gestiona
                        .requestMatchers(HttpMethod.POST, "/api/v1/contactos").permitAll()
                        .requestMatchers("/api/v1/contactos/**").hasRole(ROL_ADMINISTRADOR)

                        // Cualquier usuario con sesión: ver y editar su propio perfil
                        .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/me").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/usuarios/me").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/usuarios/me/password").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/usuarios/me/desactivar").hasRole(ROL_CLIENTE)

                        // Usuarios: solo administrador (4.8)
                        .requestMatchers("/api/v1/usuarios/**").hasRole(ROL_ADMINISTRADOR)

                        // Blogs: lectura pública limitada; gestión y escrituras para administrador y vendedor
                        .requestMatchers(HttpMethod.GET, "/api/v1/blogs/gestion/**")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/blogs",
                                "/api/v1/blogs/*",
                                "/api/v1/blogs/*/imagen",
                                "/api/v1/blogs/*/imagenes").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Imágenes: metadatos para personal; archivos públicos; escrituras admin y vendedor
                        .requestMatchers(HttpMethod.GET, "/api/v1/imagenes/**")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/imagenes/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/imagenes/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/imagenes/**").hasRole(ROL_ADMINISTRADOR)

                        // Dashboard: solo administrador (4.8)
                        .requestMatchers(HttpMethod.GET, "/api/v1/dashboard/**").hasRole(ROL_ADMINISTRADOR)

                        // Catálogo de perfumes: lectura pública (incluye slug/vista); gestión lectura; escrituras admin y vendedor
                        .requestMatchers(HttpMethod.GET, "/api/v1/perfumes/gestion/**")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/perfumes", "/api/v1/perfumes/*", "/api/v1/perfumes/*/imagen",
                                "/api/v1/perfumes/*/imagenes", "/api/v1/perfumes/slug/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/perfumes/slug/*/vista").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/perfumes/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/perfumes/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/perfumes/**").hasRole(ROL_ADMINISTRADOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/perfumes/**").hasRole(ROL_ADMINISTRADOR)

                        // Fail-closed
                        .anyRequest().denyAll()
                )
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errores)
                        .accessDeniedHandler(errores))
                .addFilterBefore(new JwtAuthFilter(jwtService, userDetailsService),
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
