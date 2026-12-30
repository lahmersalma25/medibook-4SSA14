package tn.esprit.medibook.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.time.Duration;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

/** Route et règles par rôle du microservice Dossiers patients (instance absente : le repli 503 prouve le routage). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "eureka.client.enabled=false", "spring.cloud.config.enabled=false", "management.tracing.enabled=false",
        "spring.cloud.discovery.client.simple.instances.dossiers-patients-service[0].uri=http://localhost:1"})
class GatewayDossiersPatientsTest {

    WebTestClient client;

    @Autowired
    void init(ApplicationContext context) {
        client = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).configureClient()
                .responseTimeout(Duration.ofSeconds(20)).build();
    }

    private WebTestClient.ResponseSpec appel(String role, HttpMethod methode, String uri) {
        return client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role)))
                .method(methode).uri(uri).exchange();
    }

    @Test
    void sansJeton_401() {
        client.get().uri("/api/dossiers-patients").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/consultations/1").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void admin_naPasAccesAuxDonneesMedicales_403() {
        appel("ADMIN", HttpMethod.GET, "/api/dossiers-patients").expectStatus().isForbidden();
        appel("ADMIN", HttpMethod.GET, "/api/consultations/1").expectStatus().isForbidden();
    }

    @Test
    void patient_neModifieRien_403() {
        appel("PATIENT", HttpMethod.POST, "/api/dossiers-patients").expectStatus().isForbidden();
        appel("PATIENT", HttpMethod.PATCH, "/api/dossiers-patients/1").expectStatus().isForbidden();
        appel("PATIENT", HttpMethod.DELETE, "/api/consultations/1").expectStatus().isForbidden();
    }

    @Test
    void roleAutorise_routeVersLeService_repli503SiIndisponible() {
        appel("MEDECIN", HttpMethod.GET, "/api/dossiers-patients").expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.degraded").isEqualTo(true)
                .jsonPath("$.detail").value(d -> org.assertj.core.api.Assertions.assertThat((String) d)
                        .contains("dossiers-patients-service"));
        appel("PATIENT", HttpMethod.GET, "/api/consultations/1").expectStatus().isEqualTo(503);
    }
}
