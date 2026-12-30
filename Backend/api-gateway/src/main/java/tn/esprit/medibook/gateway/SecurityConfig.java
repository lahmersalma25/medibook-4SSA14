package tn.esprit.medibook.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.*;

/**
 * Premier niveau de contrôle (Keycloak) : la Gateway valide le JWT (signature JWKS, issuer, expiration)
 * avant tout routage et applique des règles simples par URL et par rôle.
 * Le même jeton est transmis tel quel aux microservices, qui refont leur propre vérification fine.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(ex -> ex
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/info", "/fallback/**").permitAll()
                        .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/webjars/**",
                                "/*/v3/api-docs").permitAll()
                        .pathMatchers("/eureka/**").permitAll()
                        // ---- règles par rôle sur le périmètre Médecins et Disponibilités
                        .pathMatchers(HttpMethod.GET, "/api/medecins/**", "/api/specialites/**", "/api/disponibilites/**")
                            .hasAnyRole("PATIENT", "MEDECIN", "ADMIN", "SERVICE")
                        .pathMatchers(HttpMethod.POST, "/api/specialites/**").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.PUT, "/api/specialites/**").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.DELETE, "/api/specialites/**", "/api/medecins/*").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.POST, "/api/medecins").hasRole("ADMIN")
                        .pathMatchers("/api/medecins/**", "/api/disponibilites/**").hasAnyRole("MEDECIN", "ADMIN", "SERVICE")
                        // ---- dossiers patients : ni ADMIN (superviseur) ni SERVICE n'accèdent aux données médicales ;
                        //      le service vérifie ensuite que le patient ne lit que son propre dossier
                        .pathMatchers(HttpMethod.GET, "/api/dossiers-patients/**", "/api/consultations/**")
                            .hasAnyRole("PATIENT", "MEDECIN")
                        .pathMatchers("/api/dossiers-patients/**", "/api/consultations/**").hasRole("MEDECIN")
                        // ---- utilisateurs : inscription et connexion publiques, administration réservée à ADMIN ;
                        //      le service vérifie ensuite qu'un patient ne lit et ne modifie que son compte
                        .pathMatchers(HttpMethod.POST, "/api/auth/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/utilisateurs").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.POST, "/api/utilisateurs/**").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.PATCH, "/api/utilisateurs/**").hasRole("ADMIN")
                        .pathMatchers(HttpMethod.DELETE, "/api/utilisateurs/**").hasRole("ADMIN")
                        // ---- analytique : indicateurs réservés à l'administration et aux médecins (chacun les siens)
                        .pathMatchers("/api/analytique/**").hasAnyRole("MEDECIN", "ADMIN")
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter())))
                .build();
    }

    /** Spring ne lit pas resource_access / realm_access tout seul : admin -> ROLE_ADMIN, etc. */
    @Bean
    Converter<Jwt, Mono<AbstractAuthenticationToken>> jwtConverter() {
        ReactiveJwtAuthenticationConverter converter = new ReactiveJwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> Flux.fromIterable(roles(jwt))
                .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r.toUpperCase(Locale.ROOT))));
        return converter;
    }

    static Set<String> roles(Jwt jwt) {
        Set<String> roles = new HashSet<>();
        Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        if (realm != null && realm.get("roles") instanceof Collection<?> r) {
            r.forEach(x -> roles.add(String.valueOf(x)));
        }
        Map<String, Object> resources = jwt.getClaimAsMap("resource_access");
        if (resources != null) {
            resources.values().forEach(c -> {
                if (c instanceof Map<?, ?> m && m.get("roles") instanceof Collection<?> r) {
                    r.forEach(x -> roles.add(String.valueOf(x)));
                }
            });
        }
        return roles;
    }

    /** CORS géré une seule fois, à l'entrée (front Angular). */
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${medibook.cors.origines:http://localhost:4200}") List<String> origines) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(origines);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id"));
        cors.setExposedHeaders(List.of("Location", "X-Correlation-Id"));
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
