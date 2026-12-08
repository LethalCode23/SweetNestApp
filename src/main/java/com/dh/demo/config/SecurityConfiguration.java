package com.dh.demo.config;

import com.dh.demo.common.ApiResponseCode;
import com.dh.demo.config.i18n.MessageService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfiguration {

    @Value("${app.cors.origins}")
    private String allowedOrigins;

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final AuthenticationProvider authenticationProvider;
    private final MessageService messageService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
                .authorizeHttpRequests(
                        auth -> auth
                                .requestMatchers("/api/auth/**").permitAll()
                                .requestMatchers("/h2-console/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/hotel/findByHotel/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/hotel/findDetailById/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/hotel/findById/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/hotel/suggestions").permitAll()
                                // calendario publico: dias sin unidades libres (solo fechas, sin datos de la reserva)
                                .requestMatchers(HttpMethod.GET, "/api/hotel/*/unavailable-dates").permitAll()
                                // HU #28: listado de resenas publico ("/*" no cubre /mine, que exige sesion)
                                .requestMatchers(HttpMethod.GET, "/api/reviews/hotel/*").permitAll()
                                // HU WhatsApp: numero de soporte publico (no exige sesion)
                                .requestMatchers(HttpMethod.GET, "/api/contact").permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/category/all").permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/hotel-types/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/api/hotel-unit/hotel/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/hotel-images/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/swagger-ui/**").permitAll()
                                .requestMatchers(HttpMethod.GET,"/v3/api-docs/**").permitAll()
                                .requestMatchers(HttpMethod.GET, "/swagger-ui.html").permitAll()
                                // catalogos: solo administrador
                                .requestMatchers(HttpMethod.POST,   "/api/hotel-types/**").hasAuthority("Administrador")
                                .requestMatchers(HttpMethod.PUT,    "/api/hotel-types/**").hasAuthority("Administrador")
                                .requestMatchers(HttpMethod.DELETE, "/api/hotel-types/**").hasAuthority("Administrador")
                                .requestMatchers(HttpMethod.POST,   "/api/hotel-unit/**").hasAuthority("Administrador")
                                .requestMatchers(HttpMethod.PUT,    "/api/hotel-unit/**").hasAuthority("Administrador")
                                .requestMatchers(HttpMethod.DELETE, "/api/hotel-unit/**").hasAuthority("Administrador")
                                // Sprint III - Fase 1: escritura de catalogos y hoteles, solo administrador
                                .requestMatchers(HttpMethod.POST,   "/api/category/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.PUT,    "/api/category/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.DELETE, "/api/category/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.POST,   "/api/hotel/save").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.PUT,    "/api/hotel/update/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.DELETE, "/api/hotel/delete/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.POST,   "/api/hotel-images/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.DELETE, "/api/hotel-images/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.POST,   "/api/feature/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.PUT,    "/api/feature/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.DELETE, "/api/feature/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.POST,   "/api/city/**", "/api/country/**", "/api/department/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.PUT,    "/api/city/**", "/api/country/**", "/api/department/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.DELETE, "/api/city/**", "/api/country/**", "/api/department/**").hasAuthority(SecurityUtils.ADMIN)
                                // usuarios, perfiles y permisos (RBAC): solo administrador.
                                // GET /api/profiles/{id}/modules queda autenticado (menu del login);
                                // RbacController valida que un no-admin solo lea su propio perfil.
                                .requestMatchers("/api/users/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers("/api/profile/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers("/api/module/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers("/api/PermissionProMod/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers("/api/PermissionProModPer/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers(HttpMethod.PATCH, "/api/profiles/**").hasAuthority(SecurityUtils.ADMIN)
                                .requestMatchers("/api/emails/**").hasAuthority(SecurityUtils.ADMIN)
                                // reservas: listado global es de administrador. Confirmar lo valida
                                // el service (admin o anfitrion del hotel, Fase 2); /incoming no necesita
                                // linea: anyRequest().authenticated() ya pide token (A9).
                                .requestMatchers(HttpMethod.GET, "/api/reservations").hasAuthority("Administrador")
                                .requestMatchers(HttpMethod.PATCH, "/api/reservations/*/confirm").authenticated()
                                .anyRequest().authenticated())
                .sessionManagement(
                        session -> session
                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Sin sesion -> 401 (el cliente debe loguearse). Con sesion pero sin
                // permiso -> 403. Ambos con cuerpo ApiResponse, igual que el resto de errores.
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeError(response, HttpStatus.UNAUTHORIZED,
                                        messageService.getMessage("security.unauthorized"),
                                        ApiResponseCode.AUTHENTICATION_REQUIRED))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeError(response, HttpStatus.FORBIDDEN,
                                        messageService.getMessage("security.forbidden"),
                                        ApiResponseCode.FORBIDDEN_OPERATION)))
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);


        return http.build();
    }

    /** Respuesta de error con el mismo formato que ApiResponse.error(...) (success, message, code). */
    private void writeError(HttpServletResponse response, HttpStatus status,
                            String message, ApiResponseCode code) throws IOException {

        String safeMessage = message.replace("\\", "\\\\").replace("\"", "\\\"");

        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(
                "{\"success\":false,\"message\":\"" + safeMessage + "\",\"code\":" + code.getCode() + "}");
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(List.of(allowedOrigins));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Cache-Control"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}