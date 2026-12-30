package tn.esprit.medibook.utilisateurs;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
@OpenAPIDefinition(info = @Info(title = "MediBook - Utilisateurs Service", version = "1.0.0",
        description = "Comptes, profils et rôles de la plateforme MediBook, synchronisés avec Keycloak (module AWD - ESPRIT).",
        contact = @Contact(name = "Khalil Ben Othmen")),
        servers = @Server(url = "/", description = "Serveur courant (direct ou via l'API Gateway)"),
        security = @SecurityRequirement(name = "jwt"))
@SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SecurityConfig {

    @Bean
    SecurityFilterChain securite(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter convertisseur = new JwtAuthenticationConverter();
        convertisseur.setJwtGrantedAuthoritiesConverter(jwt -> rolesDe(jwt).stream()
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .collect(java.util.stream.Collectors.toList()));
        return http
                .csrf(AbstractHttpConfigurer::disable) // API sans cookie : le jeton est dans l'en-tête
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/auth/**", "/actuator/health/**", "/actuator/prometheus", "/v3/api-docs/**", "/swagger-ui/**",
                                "/swagger-ui.html", "/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(convertisseur)))
                .build();
    }

    /** Keycloak place les rôles dans realm_access.roles. */
    static List<String> rolesDe(Jwt jwt) {
        Map<String, Object> acces = jwt.getClaimAsMap("realm_access");
        return acces != null && acces.get("roles") instanceof List<?> roles
                ? roles.stream().map(String::valueOf).toList() : List.of();
    }
}
