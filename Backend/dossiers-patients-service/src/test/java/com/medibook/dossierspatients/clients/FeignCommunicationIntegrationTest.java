package com.medibook.dossierspatients.clients;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TEST DE COMMUNICATION SIMULÉE : les vrais clients Feign (HTTP + Spring Cloud LoadBalancer + timeouts)
 * appellent un faux serveur HTTP local. La réponse de medecins-service reprend le format du code réel de Salma ;
 * celles de utilisateurs-service et rendezvous-service restent des contrats attendus.
 * Le test réel avec medecins-service est dans Documentation/tests-integration.
 */
@SpringBootTest(properties = {
        "spring.cloud.openfeign.client.config.default.connect-timeout=1000",
        "spring.cloud.openfeign.client.config.default.read-timeout=1000"
})
@AutoConfigureMockMvc
// ces tests vérifient le métier, ils sont exécutés en tant que médecin (la sécurité est testée dans SecuriteApiTest)
@WithMockUser(roles = "MEDECIN")
@Transactional
class FeignCommunicationIntegrationTest {

    private static HttpServer stub;

    /** Dernier en-tête Authorization reçu par le faux service distant. */
    private static volatile String dernierAuthorization;

    /** Réponses du faux serveur : chemin -> JSON (absent = 404). */
    private static final Map<String, String> REPONSES = Map.of(
            "/api/utilisateurs/101", "{\"id\":101,\"nom\":\"Patient Fictif\",\"role\":\"PATIENT\"}",
            "/api/utilisateurs/102", "{\"id\":102,\"role\":\"MEDECIN\"}",
            "/api/medecins/205", "{\"id\":205,\"utilisateurId\":null,\"nom\":\"Fictif\",\"prenom\":\"Docteur\",\"specialite\":{\"id\":2,\"libelle\":\"Cardiologie\",\"description\":null},\"ville\":\"Tunis\",\"actif\":true}",
            "/api/medecins/206", "{\"id\":206,\"utilisateurId\":null,\"nom\":\"Autre\",\"prenom\":\"Docteur\",\"specialite\":{\"id\":4,\"libelle\":\"Pédiatrie\",\"description\":null},\"ville\":\"Tunis\",\"actif\":true}",
            "/api/rendezvous/5001", "{\"id\":5001,\"patientId\":101,\"medecinId\":205,\"statut\":\"CONFIRME\"}",
            "/api/rendezvous/5002", "{\"id\":5002,\"patientId\":103,\"medecinId\":205,\"statut\":\"CONFIRME\"}",
            "/api/rendezvous/5003", "{\"id\":5003,\"patientId\":101,\"medecinId\":205,\"statut\":\"ANNULE\"}"
    );

    @DynamicPropertySource
    static void servicesDistants(DynamicPropertyRegistry registry) throws IOException {
        stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stub.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            dernierAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
            if (path.equals("/api/medecins/777")) {          // médecin lent -> timeout
                try { Thread.sleep(2500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }
            String json = REPONSES.get(path);
            byte[] body = (json != null ? json : "{\"message\":\"introuvable\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(json != null ? 200 : 404, body.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
        });
        // Plusieurs threads : la réponse lente (timeout) ne bloque pas les tests suivants
        stub.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        stub.start();
        String url = "http://127.0.0.1:" + stub.getAddress().getPort();
        // Découverte "simple" à la place d'Eureka : mêmes noms de services
        registry.add("spring.cloud.discovery.client.simple.instances.utilisateurs-service[0].uri", () -> url);
        registry.add("spring.cloud.discovery.client.simple.instances.medecins-service[0].uri", () -> url);
        registry.add("spring.cloud.discovery.client.simple.instances.rendezvous-service[0].uri", () -> url);
    }

    @AfterAll
    static void arreter() {
        stub.stop(0);
    }

    @Autowired
    private MockMvc mvc;

    private ResultActions creerDossier(long patientId) throws Exception {
        return mvc.perform(post("/api/dossiers-patients").contentType(MediaType.APPLICATION_JSON)
                .content("{\"patientId\": " + patientId + ", \"groupeSanguin\": \"O+\"}"));
    }

    private long dossierPatient101() throws Exception {
        String json = creerDossier(101).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions ajouterConsultation(long dossierId, long medecinId, Long rendezVousId) throws Exception {
        return mvc.perform(post("/api/dossiers-patients/{id}/consultations", dossierId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"medecinId": %d, "rendezVousId": %s, "dateConsultation": "2026-12-10T10:30:00",
                         "motif": "Contrôle (fictif)"}""".formatted(medecinId, rendezVousId)));
    }

    @Test
    void jetonUtilisateur_relayeAuxServicesDistants() throws Exception {
        mvc.perform(post("/api/dossiers-patients")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .jwt().jwt(j -> j.tokenValue("jeton-fictif-medecin"))
                                .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_MEDECIN")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"patientId\": 101}"))
                .andExpect(status().isCreated());
        org.assertj.core.api.Assertions.assertThat(dernierAuthorization).isEqualTo("Bearer jeton-fictif-medecin");
    }

    @Test
    void dossier_patientExistant_201() throws Exception {
        creerDossier(101).andExpect(status().isCreated()).andExpect(jsonPath("$.patientId").value(101));
    }

    @Test
    void dossier_patientInexistant_404() throws Exception {
        creerDossier(404404).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("utilisateurs-service")));
    }

    @Test
    void dossier_utilisateurNonPatient_400() throws Exception {
        creerDossier(102).andExpect(status().isBadRequest());
    }

    @Test
    void dossier_enDouble_409() throws Exception {
        dossierPatient101();
        creerDossier(101).andExpect(status().isConflict());
    }

    @Test
    void consultation_medecinEtRendezVousValides_201() throws Exception {
        ajouterConsultation(dossierPatient101(), 205, 5001L).andExpect(status().isCreated());
    }

    @Test
    void consultation_medecinValideSansRendezVous_201() throws Exception {
        ajouterConsultation(dossierPatient101(), 205, null).andExpect(status().isCreated());
    }

    @Test
    void consultation_medecinInexistant_404() throws Exception {
        ajouterConsultation(dossierPatient101(), 999, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("medecins-service")));
    }

    @Test
    void consultation_rendezVousInexistant_404() throws Exception {
        ajouterConsultation(dossierPatient101(), 205, 9999L).andExpect(status().isNotFound());
    }

    @Test
    void consultation_rendezVousDUnAutrePatient_400() throws Exception {
        ajouterConsultation(dossierPatient101(), 205, 5002L).andExpect(status().isBadRequest());
    }

    @Test
    void consultation_medecinDifferentDuRendezVous_400() throws Exception {
        ajouterConsultation(dossierPatient101(), 206, 5001L).andExpect(status().isBadRequest());
    }

    @Test
    void consultation_statutRendezVousNonAutorise_409() throws Exception {
        ajouterConsultation(dossierPatient101(), 205, 5003L).andExpect(status().isConflict());
    }

    @Test
    void consultation_medecinsServiceTropLent_504() throws Exception {
        ajouterConsultation(dossierPatient101(), 777, null).andExpect(status().isGatewayTimeout());
    }
}
