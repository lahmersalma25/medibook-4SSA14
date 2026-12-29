package tn.esprit.medibook.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/** Route du microservice Utilisateurs (instance absente : le repli 503 prouve le routage). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "eureka.client.enabled=false", "spring.cloud.config.enabled=false", "management.tracing.enabled=false",
        "spring.cloud.discovery.client.simple.instances.utilisateurs-service[0].uri=http://localhost:1"})
class GatewayUtilisateursTest {

    @Test
    void routeVersLeService_repli503SiIndisponible(@Autowired ApplicationContext context) {
        WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient()
                .responseTimeout(Duration.ofSeconds(20)).build().mutateWith(mockUser())
                .get().uri("/api/utilisateurs/501").exchange().expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.degraded").isEqualTo(true);
    }
}
