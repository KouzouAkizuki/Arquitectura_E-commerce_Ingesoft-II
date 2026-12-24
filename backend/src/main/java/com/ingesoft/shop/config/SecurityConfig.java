package com.ingesoft.shop.config;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.ingesoft.shop.exception.ApiErrorWriter;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.security.JwtAuthFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Politica de seguridad del backend
 * 
 * <p>El filtro {@link JwtAuthFilter} se inserta antes del
 * {@link UsernamePasswordAuthenticationFilter} para autenticar cada peticion
 * a partir del token Bearer. 
 *
 * <p>El {@code PasswordEncoder} es BCrypt: nunca se almacena ni compara
 * una contrasena en texto plano.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /** Rutas públicas de SpringDoc / Swagger UI (sin autenticacion). */
    private static final String[] SWAGGER_PUBLIC_PATHS = {
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/swagger-ui-init",
            "/v3/api-docs/**",
            "/swagger-resources/**",
            "/webjars/**",
            "/api-docs/**"
    };

    /** Rutas que exigen un usuario autenticado, con cualquier rol. */
    private static final String[] AUTHENTICATED_PATHS = {
            "/api/users/**",
            "/api/cart/**",
            "/api/checkout",
            "/api/orders/**"
    };

    private final JwtAuthFilter jwtAuthFilter;

    private final ApiErrorWriter apiErrorWriter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, ApiErrorWriter apiErrorWriter) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.apiErrorWriter = apiErrorWriter;
    }

    /**
     * Cadena de filtros de seguridad de la aplicacion.
     *
     * @param http builder de seguridad de Spring Security
     * @return la cadena de filtros construida
     * @throws Exception si la configuracion no es valida
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        disableCsrfAndEnableCors(http);
        configureStatelessSessions(http);
        configureAccessByRole(http);
        configureErrorResponses(http);
        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * La API es stateless y sin CSRF; CORS habilitado para el dev server.
     */
    private void disableCsrfAndEnableCors(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults());
    }

    /**
     * Sin gestion de sesion: cada peticion se autentica con su propio token JWT.
     */
    private void configureStatelessSessions(HttpSecurity http) throws Exception {
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }

    private void configureAccessByRole(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST, "/api/auth/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/products/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/checkout/config").permitAll()
                .requestMatchers(SWAGGER_PUBLIC_PATHS).permitAll()
                .requestMatchers(AUTHENTICATED_PATHS).authenticated()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().permitAll());
    }

    /**
     * Respuestas de seguridad en el formato estandar de error del backend
     */
    private void configureErrorResponses(HttpSecurity http) throws Exception {
        http.exceptionHandling(ex -> ex
                .authenticationEntryPoint(new ApiErrorAuthenticationEntryPoint(apiErrorWriter))
                .accessDeniedHandler(new ApiErrorAccessDeniedHandler(apiErrorWriter)));
    }

    /**
     * Codificador de contrasenas BCrypt. Fuente unica para hashear y
     * comparar contrasenas en todo el backend.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Responde {@code 401 UNAUTHORIZED} en formato {@code ApiError} cuando
     * una ruta protegida se pide sin un token JWT valido.
     */
    private static final class ApiErrorAuthenticationEntryPoint implements AuthenticationEntryPoint {

        private final ApiErrorWriter apiErrorWriter;

        private ApiErrorAuthenticationEntryPoint(ApiErrorWriter apiErrorWriter) {
            this.apiErrorWriter = apiErrorWriter;
        }

        @Override
        public void commence(HttpServletRequest request, HttpServletResponse response,
                AuthenticationException authException) throws IOException {
            apiErrorWriter.write(response, ErrorCode.UNAUTHORIZED.getStatus(), ErrorCode.UNAUTHORIZED,
                    "No autenticado: falta el token JWT o no es valido.");
        }
    }

    /**
     * Responde {@code 403 FORBIDDEN} en formato {@code ApiError} cuando el
     * usuario autenticado no tiene el rol requerido (p. ej. un {@code USER}
     * sobre {@code /api/admin/**}).
     */
    private static final class ApiErrorAccessDeniedHandler implements AccessDeniedHandler {

        private final ApiErrorWriter apiErrorWriter;

        private ApiErrorAccessDeniedHandler(ApiErrorWriter apiErrorWriter) {
            this.apiErrorWriter = apiErrorWriter;
        }

        @Override
        public void handle(HttpServletRequest request, HttpServletResponse response,
                AccessDeniedException accessDeniedException) throws IOException {
            apiErrorWriter.write(response, ErrorCode.FORBIDDEN.getStatus(), ErrorCode.FORBIDDEN,
                    "Acceso denegado: falta un rol requerido.");
        }
    }
}
