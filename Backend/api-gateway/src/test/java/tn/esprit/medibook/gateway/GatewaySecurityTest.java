package tn.esprit.medibook.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/** Règles de la Gateway : 401 sans jeton, 403 si rôle insuffisant, routage sinon (ici vers une instance absente). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "eureka.client.enabled=false", "spring.cloud.config.enabled=false", "management.tracing.enabled=false",
        "medibook.loadbalancer.random=true",
        "spring.cloud.discovery.client.simple.instances.medecins-service[0].uri=http://localhost:1"})
class GatewaySecurityTest {

    WebTestClient client;

    @Autowired
    void init(ApplicationContext context) {
        client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient().build();
    }

    @Test
    void sansJeton_401() {
        client.get().uri("/api/medecins").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void patientQuiCreeUnMedecin_403() {
        client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_PATIENT")))
                .post().uri("/api/medecins").exchange().expectStatus().isForbidden();
    }

    @Test
    void patientAutorise_routeVersLeService_repli503SiIndisponible() {
        client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_PATIENT")))
                .get().uri("/api/medecins").exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().exists("X-Correlation-Id")
                .expectBody().jsonPath("$.degraded").isEqualTo(true);
    }

    @Test
    void healthPublic() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void conversionDesRolesKeycloak() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("u")
                .claim("realm_access", Map.of("roles", List.of("patient")))
                .claim("resource_access", Map.of("api-gateway", Map.of("roles", List.of("admin")))).build();
        assertThat(SecurityConfig.roles(jwt)).containsExactlyInAnyOrder("patient", "admin");
    }
}
