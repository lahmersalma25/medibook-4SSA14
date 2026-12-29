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

/** Route et règles par rôle du microservice Utilisateurs (instance absente : le repli 503 prouve le routage). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "eureka.client.enabled=false", "spring.cloud.config.enabled=false", "management.tracing.enabled=false",
        "spring.cloud.discovery.client.simple.instances.utilisateurs-service[0].uri=http://localhost:1"})
class GatewayUtilisateursTest {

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
    void sansJeton_seuleLAuthentificationEstPublique() {
        client.get().uri("/api/utilisateurs/501").exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/auth/inscription").exchange().expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.degraded").isEqualTo(true);
    }

    @Test
    void seulAdmin_administreLesComptes() {
        appel("PATIENT", HttpMethod.GET, "/api/utilisateurs").expectStatus().isForbidden();
        appel("MEDECIN", HttpMethod.POST, "/api/utilisateurs").expectStatus().isForbidden();
        appel("MEDECIN", HttpMethod.PATCH, "/api/utilisateurs/501/role").expectStatus().isForbidden();
        appel("PATIENT", HttpMethod.DELETE, "/api/utilisateurs/501").expectStatus().isForbidden();
        appel("ADMIN", HttpMethod.GET, "/api/utilisateurs").expectStatus().isEqualTo(503);
    }

    @Test
    void utilisateurConnecte_accedeASonProfil() {
        appel("PATIENT", HttpMethod.GET, "/api/utilisateurs/moi").expectStatus().isEqualTo(503);
        appel("MEDECIN", HttpMethod.GET, "/api/utilisateurs/501").expectStatus().isEqualTo(503);
    }
}
