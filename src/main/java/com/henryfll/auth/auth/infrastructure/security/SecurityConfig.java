package com.henryfll.auth.auth.infrastructure.security;

import static com.henryfll.auth.auth.infrastructure.security.AdminAuthoritiesConverter.permission;

import com.henryfll.auth.apps.application.port.in.ManageClientsUseCase;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

/**
 * API stateless protegida con bearer tokens (JWT RS256).
 *
 * <p>La administración ({@code /api/v1/admin/**}) exige un token emitido para {@code auth-admin}
 * con el permiso correspondiente (docs/ARCHITECTURE.md §7.3). El resto de endpoints de usuario
 * aceptan un token de cualquier aplicación.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

  private static final String ADMIN = "/api/v1/admin";
  private static final String[] PUBLIC = {
    "/.well-known/jwks.json",
    "/actuator/health",
    "/actuator/health/**",
    "/actuator/info",
    "/swagger-ui.html",
    "/swagger-ui/**",
    "/v3/api-docs",
    "/v3/api-docs.yaml",
    "/v3/api-docs/**",
    "/error"
  };

  @Bean
  ClientOriginsCorsConfigurationSource corsConfigurationSource(
      ManageClientsUseCase clients,
      Clock clock,
      @Value("${app.security.cors.origins-cache-ttl:30s}") Duration cacheTtl) {
    return new ClientOriginsCorsConfigurationSource(clients, cacheTtl, clock);
  }

  /**
   * Documentación (Swagger UI y contrato OpenAPI). Necesita una CSP que deje cargar sus propios
   * scripts y estilos; con la CSP estricta de la API el navegador la dejaría en blanco. Solo aplica
   * a estas rutas, que además no existen en producción salvo que se habilite OpenAPI.
   */
  @Bean
  @Order(1)
  SecurityFilterChain docsSecurityFilterChain(HttpSecurity http) throws Exception {
    http.securityMatcher("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**")
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .headers(h ->
            h.referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER))
                .contentSecurityPolicy(csp ->
                    csp.policyDirectives(
                        "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
                            + "img-src 'self' data:; font-src 'self' data:; connect-src 'self'; "
                            + "frame-ancestors 'none'")))
        .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
    return http.build();
  }

  @Bean
  @Order(2)
  SecurityFilterChain apiSecurityFilterChain(
      HttpSecurity http, JwtDecoder jwtDecoder, ClientOriginsCorsConfigurationSource cors)
      throws Exception {
    var entryPoint = SecurityProblemHandlers.entryPoint();
    var accessDenied = SecurityProblemHandlers.accessDeniedHandler();

    http.csrf(AbstractHttpConfigurer::disable)
        .cors(c -> c.configurationSource(cors))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .requestCache(AbstractHttpConfigurer::disable)
        .anonymous(Customizer.withDefaults())
        .headers(h ->
            h.referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER))
                .contentSecurityPolicy(
                    csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'")))
        .authorizeHttpRequests(auth ->
            auth.requestMatchers(HttpMethod.OPTIONS, "/**")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh")
                .permitAll()
                .requestMatchers(PUBLIC)
                .permitAll()
                // Accesos (más específico que /applications/**: va primero).
                .requestMatchers(
                    HttpMethod.GET,
                    ADMIN + "/applications/*/access",
                    ADMIN + "/applications/*/access/**",
                    ADMIN + "/users/*/access")
                .hasAuthority(permission("access:read"))
                .requestMatchers(
                    ADMIN + "/applications/*/access", ADMIN + "/applications/*/access/**")
                .hasAuthority(permission("access:write"))
                // Aplicaciones, clientes, roles y permisos.
                .requestMatchers(
                    HttpMethod.GET, ADMIN + "/applications", ADMIN + "/applications/**")
                .hasAuthority(permission("applications:read"))
                .requestMatchers(ADMIN + "/applications", ADMIN + "/applications/**")
                .hasAuthority(permission("applications:write"))
                // Usuarios.
                .requestMatchers(HttpMethod.GET, ADMIN + "/users", ADMIN + "/users/**")
                .hasAuthority(permission("users:read"))
                .requestMatchers(ADMIN + "/users", ADMIN + "/users/**")
                .hasAuthority(permission("users:write"))
                // Auditoría (solo lectura).
                .requestMatchers(HttpMethod.GET, ADMIN + "/audit-events")
                .hasAuthority(permission("audit:read"))
                // Cualquier otra ruta de administración: denegada por defecto.
                .requestMatchers(ADMIN + "/**")
                .denyAll()
                .anyRequest()
                .authenticated())
        .oauth2ResourceServer(oauth ->
            oauth
                .jwt(jwt ->
                    jwt.decoder(jwtDecoder)
                        .jwtAuthenticationConverter(new AdminAuthoritiesConverter()))
                .authenticationEntryPoint(entryPoint)
                .accessDeniedHandler(accessDenied))
        .exceptionHandling(
            e -> e.authenticationEntryPoint(entryPoint).accessDeniedHandler(accessDenied));
    return http.build();
  }
}
