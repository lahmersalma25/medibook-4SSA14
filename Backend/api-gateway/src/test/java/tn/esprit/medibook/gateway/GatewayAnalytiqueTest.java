package tn.esprit.medibook.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/** Microservice partagé : route vers Eureka, rôles autorisés et repli (instance absente : 503). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "eureka.client.enabled=false", "spring.cloud.config.enabled=false", "management.tracing.enabled=false",
        "spring.cloud.discovery.client.simple.instances.analytique-service[0].uri=http://localhost:1"})
class GatewayAnalytiqueTest {

    private static final String GRAPHQL = "/api/analytique/graphql";

    @Autowired
    private ApplicationContext context;
    private WebTestClient client;

    @BeforeEach
    void init() {
        client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient()
                .responseTimeout(Duration.ofSeconds(20)).build();
    }

    private WebTestClient.ResponseSpec appel(String role) {
        return client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role)))
                .post().uri(GRAPHQL).exchange();
    }

    @Test
    void indicateursReservesAuxMedecinsEtAdministrateurs() {
        client.post().uri(GRAPHQL).exchange().expectStatus().isUnauthorized();
        appel("PATIENT").expectStatus().isForbidden();
        appel("MEDECIN").expectStatus().isEqualTo(503);
        appel("ADMIN").expectStatus().isEqualTo(503).expectBody().jsonPath("$.degraded").isEqualTo(true);
    }
}
