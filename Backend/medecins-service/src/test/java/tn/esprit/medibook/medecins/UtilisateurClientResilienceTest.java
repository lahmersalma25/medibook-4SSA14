package tn.esprit.medibook.medecins;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.cloud.contract.wiremock.AutoConfigureWireMock;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.medibook.medecins.client.UtilisateurVerificationService;
import tn.esprit.medibook.medecins.exception.ServiceIndisponibleException;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.repository.MedecinRepository;
import tn.esprit.medibook.medecins.support.IntegrationTest;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static tn.esprit.medibook.medecins.support.Jetons.admin;

/**
 * Communication synchrone OpenFeign vers le microservice Utilisateurs (simulé par WireMock) :
 * résolution du nom logique par le LoadBalancer, relais du jeton, timeout, retry, circuit breaker et repli 503.
 */
@AutoConfigureMockMvc
@AutoConfigureWireMock(port = 0)
@TestPropertySource(properties = {
        "medibook.utilisateurs.verification-active=true",
        "spring.cloud.openfeign.client.config.default.read-timeout=500"})
class UtilisateurClientResilienceTest extends IntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    UtilisateurVerificationService verification;
    @Autowired
    CircuitBreakerRegistry circuitBreakers;
    @Autowired
    MedecinRepository medecinRepository;
    @Autowired
    DisponibiliteRepository disponibiliteRepository;
    @MockitoBean
    RabbitTemplate rabbitTemplate;

    @BeforeEach
    void reinitialiser() {
        WireMock.reset();
        circuitBreakers.circuitBreaker(UtilisateurVerificationService.RESILIENCE_ID).reset();
        disponibiliteRepository.deleteAll();
        medecinRepository.deleteAll();
    }

    @Test
    void compteMedecinValide_profilCree_etJetonRelaye() throws Exception {
        stubFor(get("/api/utilisateurs/u-1").willReturn(okJson(
                "{\"id\":\"u-1\",\"email\":\"u1@medibook.tn\",\"roles\":[\"MEDECIN\"],\"actif\":true,\"telephone\":\"x\"}")));

        creerMedecin("u-1").andExpect(status().isCreated());

        verify(getRequestedFor(urlEqualTo("/api/utilisateurs/u-1"))
                .withHeader("Authorization", matching("Bearer .+")));
    }

    @Test
    void compteInexistantOuSansRoleMedecin_400() throws Exception {
        stubFor(get("/api/utilisateurs/inconnu").willReturn(notFound()));
        stubFor(get("/api/utilisateurs/patient").willReturn(okJson("{\"id\":\"patient\",\"roles\":[\"PATIENT\"]}")));

        creerMedecin("inconnu").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Le compte inconnu n'existe pas dans le service Utilisateurs"));
        creerMedecin("patient").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Le compte patient ne possède pas le rôle MEDECIN"));
        // un 404 est une réponse métier : ni retry ni échec comptabilisé par le circuit breaker
        verify(1, getRequestedFor(urlEqualTo("/api/utilisateurs/inconnu")));
    }

    @Test
    void serviceEnPanne_retryPuisRepli503() throws Exception {
        stubFor(get(urlPathMatching("/api/utilisateurs/.*")).willReturn(serverError()));

        creerMedecin("u-2").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("https://medibook.tn/problemes/service-indisponible"));

        verify(3, getRequestedFor(urlEqualTo("/api/utilisateurs/u-2")));
        assertThat(medecinRepository.count()).isZero();
    }

    @Test
    void timeout_estTraiteCommeUnePanneTransitoire() {
        stubFor(get("/api/utilisateurs/lent").willReturn(okJson("{\"id\":\"lent\"}").withFixedDelay(1500)));

        assertThatThrownBy(() -> verification.rechercher("lent")).isInstanceOf(ServiceIndisponibleException.class);
        verify(3, getRequestedFor(urlEqualTo("/api/utilisateurs/lent")));
    }

    @Test
    void echecsRepetes_ouvrentLeCircuit_quiCourtCircuiteLesAppels() {
        stubFor(get(urlPathMatching("/api/utilisateurs/.*")).willReturn(aResponse().withStatus(503)));

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> verification.rechercher("x")).isInstanceOf(ServiceIndisponibleException.class);
        }
        CircuitBreaker cb = circuitBreakers.circuitBreaker(UtilisateurVerificationService.RESILIENCE_ID);
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        int appelsAvant = findAll(getRequestedFor(urlPathMatching("/api/utilisateurs/.*"))).size();
        assertThatThrownBy(() -> verification.rechercher("x")).isInstanceOf(ServiceIndisponibleException.class);
        assertThat(findAll(getRequestedFor(urlPathMatching("/api/utilisateurs/.*")))).hasSize(appelsAvant);
    }

    private org.springframework.test.web.servlet.ResultActions creerMedecin(String utilisateurId) throws Exception {
        String corps = """
                {"utilisateurId":"%s","nom":"Feign","prenom":"Test","email":"%s@medibook.tn","specialiteId":1,
                 "ville":"Tunis","dureeConsultationMinutes":30}""".formatted(utilisateurId, utilisateurId);
        return mvc.perform(post("/api/medecins").with(admin()).contentType(MediaType.APPLICATION_JSON).content(corps));
    }
}
