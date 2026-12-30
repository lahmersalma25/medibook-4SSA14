package tn.esprit.medibook.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/** Route et droits du microservice partagé Analytique (instance absente : le repli 503 prouve le routage). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "eureka.client.enabled=false", "spring.cloud.config.enabled=false", "management.tracing.enabled=false",
        "spring.cloud.discovery.client.simple.instances.analytique-service[0].uri=http://localhost:1"})
class GatewayAnalytiqueTest {

    static final String URI = "/api/analytique/indicateurs";

    @Test
    void reserveAAdmin(@Autowired ApplicationContext context) {
        WebTestClient client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient()
                .responseTimeout(Duration.ofSeconds(20)).build();
        client.get().uri(URI).exchange().expectStatus().isUnauthorized();
        for (String role : new String[]{"PATIENT", "MEDECIN"}) {
            client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role)))
                    .get().uri(URI).exchange().expectStatus().isForbidden();
        }
        client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .get().uri(URI).exchange().expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.degraded").isEqualTo(true);
    }
}
