package tn.esprit.medibook.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/** La route medecins-service applique la limite du profil : au-delà de la capacité, 429 Too Many Requests. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "eureka.client.enabled=false", "spring.cloud.config.enabled=false", "management.tracing.enabled=false",
        "spring.cloud.discovery.client.simple.instances.medecins-service[0].uri=http://localhost:1",
        "medibook.rate-limit.profils.PATIENT.capacite=2",
        "medibook.rate-limit.profils.PATIENT.recharge-par-seconde=0.01"})
class GatewayRateLimitTest {

    WebTestClient client;

    @Autowired
    void init(ApplicationContext context) {
        client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient().build();
    }

    private WebTestClient.ResponseSpec appel(String sub) {
        return client.mutateWith(mockJwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_PATIENT")))
                .get().uri("/api/specialites").exchange();
    }

    @Test
    void auDelaDeLaCapaciteDuProfil_429() {
        // les 2 premières passent le limiteur (puis repli 503 car aucune instance réelle n'écoute)
        appel("patient-a").expectStatus().isEqualTo(503).expectHeader().valueEquals("X-RateLimit-Remaining", "1");
        appel("patient-a").expectStatus().isEqualTo(503).expectHeader().valueEquals("X-RateLimit-Remaining", "0");
        appel("patient-a").expectStatus().isEqualTo(429)
                .expectHeader().exists("Retry-After")
                .expectHeader().valueEquals("X-RateLimit-Burst-Capacity", "2");
        // un autre patient garde son propre quota
        assertThat(appel("patient-b").returnResult(Void.class).getStatus().value()).isEqualTo(503);
    }
}
