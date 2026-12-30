package tn.esprit.medibook.rendezvous;

import feign.RequestInterceptor;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.*;
import io.swagger.v3.oas.annotations.security.*;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import static org.springframework.http.HttpStatus.*;

@Configuration
@OpenAPIDefinition(info = @Info(title = "MediBook - Rendez-vous Service", version = "1.0.0",
        description = "Réservation, confirmation et annulation des rendez-vous de la plateforme MediBook (module AWD - ESPRIT).",
        contact = @Contact(name = "Fatma Ben Tarjem")),
        servers = @Server(url = "/", description = "Serveur courant (direct ou via l'API Gateway)"),
        security = @SecurityRequirement(name = "jwt"))
@SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class SecurityConfig {
    @Bean SecurityFilterChain securite(HttpSecurity http) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.requestMatchers("/actuator/health/**", "/actuator/prometheus", "/v3/api-docs/**", "/swagger-ui/**",
                                "/swagger-ui.html", "/error").permitAll()
                        .requestMatchers("/api/rendezvous/**").authenticated().anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> {})).build();
    }

    @Bean RequestInterceptor jeton(@Value("${rdv.token-url}") String url,
                                     @Value("${rdv.secret}") String secret) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1500);
        factory.setReadTimeout(3000);
        var client = RestClient.builder().requestFactory(factory).build();
        return requete -> {
            String token;
            if (requete.url().equals("/api/medecins/moi")) {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (!(auth instanceof JwtAuthenticationToken jwt)) throw new ResponseStatusException(FORBIDDEN);
                token = jwt.getToken().getTokenValue();
            } else {
                var formulaire = new LinkedMultiValueMap<String,String>();
                formulaire.add("grant_type","client_credentials");
                formulaire.add("client_id","rendezvous-service");
                formulaire.add("client_secret",secret);
                try {
                    var reponse = client.post().uri(url).body(formulaire).retrieve().body(Map.class);
                    if (reponse == null || !(reponse.get("access_token") instanceof String valeur))
                        throw new ResponseStatusException(SERVICE_UNAVAILABLE);
                    token = valeur;
                } catch (RestClientException e) {
                    throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Keycloak indisponible", e);
                }
            }
            requete.header("Authorization","Bearer " + token);
        };
    }
}
