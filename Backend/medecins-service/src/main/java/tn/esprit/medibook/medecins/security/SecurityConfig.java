package tn.esprit.medibook.medecins.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.net.URI;

/**
 * Deuxième niveau de contrôle (le premier est l'API Gateway) :
 * le microservice revalide lui-même le JWT Keycloak (signature via JWKS, issuer, expiration)
 * puis applique des règles fines par méthode avec {@code @PreAuthorize}.
 * L'API est sans état (stateless) : aucune session HTTP, le jeton accompagne chaque requête.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/actuator/**").hasRole(Roles.ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(entryPoint(mapper)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint(mapper))
                        .accessDeniedHandler(accessDeniedHandler(mapper)));
        return http.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());
        converter.setPrincipalClaimName("sub");
        return converter;
    }

    /** 401 : jeton absent, expiré ou invalide (format Problem Details). */
    private AuthenticationEntryPoint entryPoint(ObjectMapper mapper) {
        return (request, response, e) -> {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                    "Authentification requise : jeton Bearer absent, expiré ou invalide");
            pd.setTitle("Unauthorized");
            pd.setInstance(URI.create(request.getRequestURI()));
            response.setStatus(401);
            response.setHeader("WWW-Authenticate", "Bearer");
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            mapper.writeValue(response.getOutputStream(), pd);
        };
    }

    /** 403 : authentifié mais rôle insuffisant (format Problem Details). */
    private AccessDeniedHandler accessDeniedHandler(ObjectMapper mapper) {
        return (request, response, e) -> {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Accès refusé pour votre rôle");
            pd.setTitle("Forbidden");
            pd.setInstance(URI.create(request.getRequestURI()));
            response.setStatus(403);
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            mapper.writeValue(response.getOutputStream(), pd);
        };
    }
}
