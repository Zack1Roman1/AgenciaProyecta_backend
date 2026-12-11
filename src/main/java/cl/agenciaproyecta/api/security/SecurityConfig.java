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
                        .requestMatchers(HttpMethod.GET, "/api/v1/categorias/gestion", "/api/v1/categorias/gestion/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/marcas/gestion", "/api/v1/marcas/gestion/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/categorias", "/api/v1/categorias/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/marcas", "/api/v1/marcas/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/categorias/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/categorias/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/categorias/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.POST, "/api/v1/marcas/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/marcas/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/marcas/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Vincular Google exige haber iniciado sesión con contraseña
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/google/vincular").authenticated()

                        // Checkout público (invitados y clientes); asociar el usuario lo decide el servicio
                        .requestMatchers(HttpMethod.POST, "/api/v1/pedidos", "/api/v1/pedidos/cotizar").permitAll()

                        // Pedidos: cliente ve los suyos; personal gestiona y consulta
                        .requestMatchers(HttpMethod.GET, "/api/v1/pedidos/mios").hasRole(ROL_CLIENTE)
                        .requestMatchers(HttpMethod.GET, "/api/v1/pedidos").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/pedidos/*").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/pedidos/*/estado").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.POST, "/api/v1/pedidos/*/boleta")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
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

                        // Contacto: cualquier persona puede enviar; solo el administrador lee
                        .requestMatchers(HttpMethod.POST, "/api/v1/contactos").permitAll()
                        .requestMatchers("/api/v1/contactos/**").hasRole(ROL_ADMINISTRADOR)

                        // Cualquier usuario con sesión: ver y editar su propio perfil
                        .requestMatchers(HttpMethod.GET, "/api/v1/usuarios/me").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/usuarios/me").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/usuarios/me/password").authenticated()

                        // Un cliente solo puede desactivar su cuenta, no borrarla: sus compras se resguardan
                        // (ANTES de /api/v1/usuarios/{id}; DELETE /me cae en la regla de administrador)
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/usuarios/me/desactivar").hasRole(ROL_CLIENTE)

                        // Listado para los paneles: personal (admin y vendedor), solo lectura
                        // (ANTES de /api/v1/usuarios/**, que es solo administrador)
                        .requestMatchers(HttpMethod.GET, "/api/v1/usuarios")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // El resto de /api/v1/usuarios (incluye desactivar y borrar vendedores): solo administrador
                        .requestMatchers("/api/v1/usuarios/**").hasRole(ROL_ADMINISTRADOR)

                        // Gestión de blogs (incluye desactivados y datos del autor): ANTES de la lectura pública
                        .requestMatchers(HttpMethod.GET, "/api/v1/blogs/gestion/**")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Lectura pública solo de las rutas necesarias (no todo /api/v1/blogs/**)
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/blogs",
                                "/api/v1/blogs/*",
                                "/api/v1/blogs/*/imagen",
                                "/api/v1/blogs/*/imagenes").permitAll()

                        // Los metadatos de imágenes ya no son públicos; /uploads/** sí, para los <img>
                        .requestMatchers(HttpMethod.GET, "/api/v1/imagenes/**")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()

                        // Crear blogs, subir imágenes y cambiar portadas: administrador o vendedor
                        .requestMatchers(HttpMethod.POST, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        // Activar/desactivar y borrar blogs, o quitarles imágenes (el servicio exige además ser personal)
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/blogs/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Administrador y vendedor: subir, reemplazar, desacoplar y borrar imágenes
                        .requestMatchers(HttpMethod.POST, "/api/v1/imagenes/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/imagenes/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/imagenes/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Dashboard admin/vendedor
                        .requestMatchers(HttpMethod.GET, "/api/v1/dashboard/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Catálogo de perfumes: lectura pública; gestión y escritura solo personal
                        .requestMatchers(HttpMethod.GET, "/api/v1/perfumes/gestion/**")
                        .hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.GET, "/api/v1/perfumes", "/api/v1/perfumes/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/perfumes/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PUT, "/api/v1/perfumes/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/perfumes/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/perfumes/**").hasAnyRole(ROL_ADMINISTRADOR, ROL_VENDEDOR)

                        // Fail-closed: cualquier ruta nueva sin regla explícita queda denegada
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
