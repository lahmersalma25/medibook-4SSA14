package tn.esprit.medibook.analytique;

import feign.RequestInterceptor;
import graphql.analysis.MaxQueryDepthInstrumentation;
import graphql.execution.instrumentation.Instrumentation;
import graphql.scalars.ExtendedScalars;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.RuntimeWiringConfigurer;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
class SecurityConfig {

    @Bean
    SecurityFilterChain securite(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter convertisseur = new JwtAuthenticationConverter();
        convertisseur.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> acces = jwt.getClaimAsMap("realm_access"); // rôles de Keycloak
            return acces != null && acces.get("roles") instanceof List<?> roles
                    ? roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).collect(Collectors.toList()) : List.of();
        });
        return http
                .csrf(AbstractHttpConfigurer::disable) // API sans cookie : le jeton est dans l'en-tête
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health/**", "/actuator/prometheus", "/error").permitAll()
                        .requestMatchers("/api/analytique/**").hasAnyRole("ADMIN", "MEDECIN")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(convertisseur)))
                .build();
    }

    /** Le service appelé revérifie lui-même le jeton et les droits de l'utilisateur. */
    @Bean
    RequestInterceptor relaisDuJeton() {
        return requete -> {
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt) {
                requete.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.getToken().getTokenValue());
            }
        };
    }

    @Bean
    RuntimeWiringConfigurer scalaires() {
        return wiring -> wiring.scalar(ExtendedScalars.Date);
    }

    /** Refuse les requêtes imbriquées à l'excès, qui coûteraient cher au serveur. */
    @Bean
    Instrumentation profondeurMaximale() {
        return new MaxQueryDepthInstrumentation(15);
    }
}
