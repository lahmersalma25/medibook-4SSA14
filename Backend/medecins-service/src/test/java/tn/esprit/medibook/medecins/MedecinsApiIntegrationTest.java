package tn.esprit.medibook.medecins;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.medibook.medecins.messaging.DisponibiliteEvenement;
import tn.esprit.medibook.medecins.messaging.MedecinEvenement;
import tn.esprit.medibook.medecins.messaging.RabbitConfig;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.repository.MedecinRepository;
import tn.esprit.medibook.medecins.support.IntegrationTest;
import tn.esprit.medibook.medecins.support.Jetons;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static tn.esprit.medibook.medecins.support.Jetons.*;

/**
 * Tests d'intégration de l'API REST sur un vrai PostgreSQL (migrations Flyway incluses) :
 * contrat HTTP (codes 200/201/204/400/401/403/404/409), sécurité par rôle et propriété,
 * règles anti double réservation et publication des événements après commit.
 */
@AutoConfigureMockMvc
class MedecinsApiIntegrationTest extends IntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    MedecinRepository medecinRepository;
    @Autowired
    DisponibiliteRepository disponibiliteRepository;
    @MockitoBean
    RabbitTemplate rabbitTemplate;

    private final LocalDate demain = LocalDate.now().plusDays(1);

    @BeforeEach
    void nettoyer() {
        disponibiliteRepository.deleteAll();
        medecinRepository.deleteAll();
    }

    // ------------------------------------------------------------------ sécurité

    @Test
    @DisplayName("401 sans jeton, au format Problem Details")
    void sansJeton() throws Exception {
        mvc.perform(get("/api/medecins"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(header().exists("X-Correlation-Id"));
    }

    @Test
    @DisplayName("403 : un patient ne peut pas créer de médecin")
    void patientNePeutPasCreerMedecin() throws Exception {
        envoyer(post("/api/medecins"), patient(), medecinJson("a@medibook.tn", null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    @Test
    @DisplayName("Endpoints publics : health et contrat OpenAPI")
    void endpointsPublics() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.planning.status").value("UP"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/medecins/{medecinId}/disponibilites']").exists())
                .andExpect(jsonPath("$.paths['/api/disponibilites/{id}/statut'].patch").exists());
    }

    @Test
    @DisplayName("OpenAPI : chaque endpoint documente son succès, le 401, le 403 et le format des erreurs")
    void codesDeRetourDocumentes() throws Exception {
        JsonNode contrat = json.readTree(mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsByteArray());
        assertThat(contrat.at("/components/schemas/ProblemDetail/properties").has("detail")).isTrue();
        contrat.get("paths").properties().forEach(chemin -> chemin.getValue().properties().forEach(operation -> {
            String nom = operation.getKey() + " " + chemin.getKey();
            JsonNode reponses = operation.getValue().get("responses");
            assertThat(reponses.properties()).as(nom).anyMatch(r -> r.getKey().startsWith("2"));
            assertThat(reponses.has("401")).as(nom).isTrue();
            assertThat(reponses.has("403") || operation.getKey().equals("get")).as(nom).isTrue();
            assertThat(reponses.get("401").get("content").has("application/problem+json")).as(nom).isTrue();
        }));
    }

    // ------------------------------------------------------------------ médecins

    @Test
    @DisplayName("POST 201 + Location, GET 200, doublon 409, validation 400, inconnu 404")
    void cycleDeVieMedecin() throws Exception {
        String location = envoyer(post("/api/medecins"), admin(), medecinJson("Amira.BenSalah@medibook.tn", SUB_MEDECIN))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/medecins/")))
                .andExpect(jsonPath("$.email").value("amira.bensalah@medibook.tn"))
                .andExpect(jsonPath("$.specialite.libelle").value("Cardiologie"))
                .andExpect(jsonPath("$.actif").value(true))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location).with(patient())).andExpect(status().isOk())
                .andExpect(jsonPath("$.nom").value("Ben Salah"));

        envoyer(post("/api/medecins"), admin(), medecinJson("amira.bensalah@medibook.tn", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("email")));

        envoyer(post("/api/medecins"), admin(), Map.of("nom", "", "email", "pas-un-email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.email").exists())
                .andExpect(jsonPath("$.erreurs.specialiteId").exists());

        mvc.perform(get("/api/medecins/999999").with(patient()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://medibook.tn/problemes/ressource-introuvable"));

        verify(rabbitTemplate, timeout(5000)).convertAndSend(eq(RabbitConfig.EXCHANGE_MEDECINS), eq("medecin.cree"),
                any(MedecinEvenement.class), any(MessagePostProcessor.class));
    }

    @Test
    @DisplayName("Recherche paginée : filtres spécialité, ville, nom, disponibleLe ; inactifs masqués")
    void recherche() throws Exception {
        long cardio = creerMedecin("c1@medibook.tn", SUB_MEDECIN, 2L, "Tunis");
        long derm = creerMedecin("d1@medibook.tn", SUB_AUTRE_MEDECIN, 3L, "Sousse");
        creerCreneau(cardio, medecin(), demain, "09:00", "09:30");

        mvc.perform(get("/api/medecins").param("specialiteId", "2").with(patient()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.page.totalElements").value(1));
        mvc.perform(get("/api/medecins").param("ville", "sousse").with(patient()))
                .andExpect(jsonPath("$.content[0].id").value(derm));
        mvc.perform(get("/api/medecins").param("disponibleLe", demain.toString()).with(patient()))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(cardio));
        mvc.perform(get("/api/medecins").param("sort", "inexistant").with(patient()))
                .andExpect(status().isBadRequest());

        envoyer(patch("/api/medecins/" + derm + "/statut"), admin(), Map.of("actif", false)).andExpect(status().isOk());
        mvc.perform(get("/api/medecins").with(patient())).andExpect(jsonPath("$.content", hasSize(1)));
        mvc.perform(get("/api/medecins/" + derm).with(patient())).andExpect(status().isNotFound());
        mvc.perform(get("/api/medecins").param("inclureInactifs", "true").with(admin()))
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    @DisplayName("Un médecin modifie son profil mais pas celui d'un autre ; /moi renvoie son profil")
    void proprieteDuProfil() throws Exception {
        long id = creerMedecin("p@medibook.tn", SUB_MEDECIN, 2L, "Tunis");
        Map<String, Object> modif = medecinJson("p@medibook.tn", SUB_MEDECIN);
        modif.put("ville", "Bizerte");
        envoyer(put("/api/medecins/" + id), medecin(), modif).andExpect(status().isOk())
                .andExpect(jsonPath("$.ville").value("Bizerte"));
        envoyer(put("/api/medecins/" + id), autreMedecin(), modif).andExpect(status().isForbidden());
        mvc.perform(get("/api/medecins/moi").with(medecin())).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    // ------------------------------------------------------------------ disponibilités

    @Test
    @DisplayName("Créneaux : création, chevauchement 409, propriétaire uniquement, lot, consultation")
    void gestionDesCreneaux() throws Exception {
        long id = creerMedecin("g@medibook.tn", SUB_MEDECIN, 1L, "Tunis");

        creerCreneau(id, medecin(), demain, "09:00", "09:30");
        envoyer(post("/api/medecins/" + id + "/disponibilites"), medecin(), creneau(demain, "09:15", "09:45"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("chevauche")));
        envoyer(post("/api/medecins/" + id + "/disponibilites"), autreMedecin(), creneau(demain, "10:00", "10:30"))
                .andExpect(status().isForbidden());
        envoyer(post("/api/medecins/" + id + "/disponibilites"), patient(), creneau(demain, "10:00", "10:30"))
                .andExpect(status().isForbidden());
        envoyer(post("/api/medecins/" + id + "/disponibilites"), medecin(), creneau(demain, "11:00", "10:30"))
                .andExpect(status().isBadRequest());
        envoyer(post("/api/medecins/" + id + "/disponibilites"), medecin(), creneau(LocalDate.now().minusDays(1), "10:00", "10:30"))
                .andExpect(status().isBadRequest());

        // planning : 09:00-12:00 en créneaux de 30 min sur 2 jours -> 6 + 5 (09:00 déjà pris le 1er jour)
        envoyer(post("/api/medecins/" + id + "/disponibilites/lot"), medecin(), Map.of(
                "du", demain.toString(), "au", demain.plusDays(1).toString(),
                "heureDebut", "09:00", "heureFin", "12:00", "dureeMinutes", 30))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(11)));

        mvc.perform(get("/api/medecins/" + id + "/disponibilites").param("date", demain.toString()).with(patient()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].heureDebut").value("09:00:00"))
                .andExpect(jsonPath("$[0].statut").value("LIBRE"));
        mvc.perform(get("/api/medecins/" + id + "/disponibilites")
                        .param("du", demain.toString()).param("au", demain.plusDays(200).toString()).with(patient()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Réservation : seul le service Rendez-vous réserve ; double réservation 409 ; idempotence ; événements")
    void reservationEtAntiDoubleReservation() throws Exception {
        long medecinId = creerMedecin("r@medibook.tn", SUB_MEDECIN, 1L, "Tunis");
        long creneau = creerCreneau(medecinId, medecin(), demain, "14:00", "14:30");
        String url = "/api/disponibilites/" + creneau + "/statut";

        mvc.perform(get("/api/disponibilites/" + creneau + "/verification").with(serviceRendezVous()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reservable").value(true));

        envoyer(patch(url), patient(), Map.of("statut", "RESERVEE", "rendezVousId", 1)).andExpect(status().isForbidden());
        envoyer(patch(url), serviceRendezVous(), Map.of("statut", "RESERVEE")).andExpect(status().isBadRequest());
        envoyer(patch(url), serviceRendezVous(), Map.of("statut", "RESERVEE", "rendezVousId", 42))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("RESERVEE"))
                .andExpect(jsonPath("$.rendezVousId").value(42));
        // même requête rejouée (retry réseau) : idempotent
        envoyer(patch(url), serviceRendezVous(), Map.of("statut", "RESERVEE", "rendezVousId", 42)).andExpect(status().isOk());
        // un second patient sur le même créneau : conflit de réservation
        envoyer(patch(url), serviceRendezVous(), Map.of("statut", "RESERVEE", "rendezVousId", 43))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/disponibilites/" + creneau + "/verification").with(serviceRendezVous()))
                .andExpect(jsonPath("$.reservable").value(false));
        mvc.perform(delete("/api/disponibilites/" + creneau).with(medecin())).andExpect(status().isConflict());
        envoyer(put("/api/disponibilites/" + creneau), medecin(), creneau(demain, "15:00", "15:30"))
                .andExpect(status().isConflict());
        envoyer(patch(url), medecin(), Map.of("statut", "LIBRE")).andExpect(status().isForbidden());

        // le médecin devient indisponible : le créneau réservé est bloqué -> événement disponibilite.annulee
        envoyer(patch(url), medecin(), Map.of("statut", "BLOQUEE", "motif", "Urgence"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("BLOQUEE"))
                .andExpect(jsonPath("$.rendezVousId").doesNotExist());

        ArgumentCaptor<Object> evenements = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, timeout(5000).atLeast(2)).convertAndSend(eq(RabbitConfig.EXCHANGE_MEDECINS), startsWith("disponibilite."),
                evenements.capture(), any(MessagePostProcessor.class));
        assertThat(evenements.getAllValues()).extracting(e -> ((DisponibiliteEvenement) e).type())
                .containsExactly("disponibilite.reservee", "disponibilite.annulee");
        DisponibiliteEvenement annulee = (DisponibiliteEvenement) evenements.getAllValues().get(1);
        assertThat(annulee.rendezVousId()).isEqualTo(42L);

        envoyer(patch(url), medecin(), Map.of("statut", "LIBRE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("LIBRE"));
        mvc.perform(delete("/api/disponibilites/" + creneau).with(medecin())).andExpect(status().isNoContent());
        mvc.perform(get("/api/disponibilites/" + creneau).with(patient())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Un médecin désactivé n'est plus réservable ; suppression bloquée s'il a des RDV à venir")
    void medecinDesactiveEtSuppression() throws Exception {
        long medecinId = creerMedecin("x@medibook.tn", SUB_MEDECIN, 1L, "Tunis");
        long creneau = creerCreneau(medecinId, medecin(), demain, "08:00", "08:30");
        envoyer(patch("/api/disponibilites/" + creneau + "/statut"), serviceRendezVous(),
                Map.of("statut", "RESERVEE", "rendezVousId", 7)).andExpect(status().isOk());

        mvc.perform(delete("/api/medecins/" + medecinId).with(admin())).andExpect(status().isConflict());

        long autre = creerMedecin("y@medibook.tn", SUB_AUTRE_MEDECIN, 1L, "Tunis");
        long creneauAutre = creerCreneau(autre, autreMedecin(), demain, "08:00", "08:30");
        envoyer(patch("/api/medecins/" + autre + "/statut"), admin(), Map.of("actif", false)).andExpect(status().isOk());
        envoyer(patch("/api/disponibilites/" + creneauAutre + "/statut"), serviceRendezVous(),
                Map.of("statut", "RESERVEE", "rendezVousId", 8)).andExpect(status().isConflict());
        mvc.perform(delete("/api/medecins/" + autre).with(admin())).andExpect(status().isNoContent());
        assertThat(disponibiliteRepository.findById(creneauAutre)).isEmpty();
    }

    @Test
    @DisplayName("Spécialités : lecture pour tous, écriture ADMIN, suppression refusée si utilisée")
    void specialites() throws Exception {
        mvc.perform(get("/api/specialites").with(patient())).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(8))));
        String libelle = "Neurologie-" + UUID.randomUUID().toString().substring(0, 6);
        envoyer(post("/api/specialites"), medecin(), Map.of("libelle", libelle)).andExpect(status().isForbidden());
        String location = envoyer(post("/api/specialites"), admin(), Map.of("libelle", libelle))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        envoyer(post("/api/specialites"), admin(), Map.of("libelle", libelle.toUpperCase())).andExpect(status().isConflict());
        mvc.perform(delete(location).with(admin())).andExpect(status().isNoContent());

        creerMedecin("s@medibook.tn", null, 2L, "Tunis");
        mvc.perform(delete("/api/specialites/2").with(admin())).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Concurrence : 8 réservations simultanées du même créneau -> une seule réussit, les autres 409")
    void reservationsConcurrentes() throws Exception {
        long medecinId = creerMedecin("c@medibook.tn", SUB_MEDECIN, 1L, "Tunis");
        long creneau = creerCreneau(medecinId, medecin(), demain, "16:00", "16:30");
        int n = 8;
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(n);
        java.util.concurrent.CountDownLatch depart = new java.util.concurrent.CountDownLatch(1);
        java.util.List<java.util.concurrent.Future<Integer>> reponses = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            long rdv = 2000 + i;
            reponses.add(pool.submit(() -> {
                depart.await();
                return envoyer(patch("/api/disponibilites/" + creneau + "/statut"), serviceRendezVous(),
                        Map.of("statut", "RESERVEE", "rendezVousId", rdv)).andReturn().getResponse().getStatus();
            }));
        }
        depart.countDown();
        java.util.List<Integer> codes = new java.util.ArrayList<>();
        for (var r : reponses) {
            codes.add(r.get(30, java.util.concurrent.TimeUnit.SECONDS));
        }
        pool.shutdown();
        assertThat(codes).containsOnly(200, 409);
        assertThat(codes).filteredOn(c -> c == 200).hasSize(1);
        assertThat(disponibiliteRepository.findById(creneau).orElseThrow().getRendezVousId()).isBetween(2000L, 2000L + n);
    }

    @Test
    @DisplayName("Minimisation : le patient ne voit pas l'identifiant du rendez-vous ; ETag et 304 Not Modified")
    void minimisationEtCacheHttp() throws Exception {
        long medecinId = creerMedecin("m@medibook.tn", SUB_MEDECIN, 1L, "Tunis");
        long creneau = creerCreneau(medecinId, medecin(), demain, "17:00", "17:30");
        envoyer(patch("/api/disponibilites/" + creneau + "/statut"), serviceRendezVous(),
                Map.of("statut", "RESERVEE", "rendezVousId", 77)).andExpect(status().isOk());

        mvc.perform(get("/api/disponibilites/" + creneau).with(patient()))
                .andExpect(jsonPath("$.statut").value("RESERVEE"))
                .andExpect(jsonPath("$.rendezVousId").doesNotExist());
        mvc.perform(get("/api/medecins/" + medecinId + "/disponibilites").param("date", demain.toString()).with(patient()))
                .andExpect(jsonPath("$[0].rendezVousId").doesNotExist());
        mvc.perform(get("/api/disponibilites/" + creneau).with(medecin()))
                .andExpect(jsonPath("$.rendezVousId").value(77));

        String etag = mvc.perform(get("/api/specialites").with(patient()))
                .andExpect(status().isOk()).andExpect(header().exists("ETag"))
                .andReturn().getResponse().getHeader("ETag");
        mvc.perform(get("/api/specialites").with(patient()).header("If-None-Match", etag))
                .andExpect(status().isNotModified());
    }

    // ------------------------------------------------------------------ outils

    private ResultActions envoyer(MockHttpServletRequestBuilder req, RequestPostProcessor jeton, Object corps) throws Exception {
        return mvc.perform(req.with(jeton).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corps)));
    }

    private long creerMedecin(String email, String utilisateurId, long specialiteId, String ville) throws Exception {
        Map<String, Object> corps = medecinJson(email, utilisateurId);
        corps.put("specialiteId", specialiteId);
        corps.put("ville", ville);
        String reponse = envoyer(post("/api/medecins"), admin(), corps).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(reponse).get("id").asLong();
    }

    private long creerCreneau(long medecinId, RequestPostProcessor jeton, LocalDate date, String debut, String fin) throws Exception {
        String reponse = envoyer(post("/api/medecins/" + medecinId + "/disponibilites"), jeton, creneau(date, debut, fin))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/disponibilites/")))
                .andReturn().getResponse().getContentAsString();
        JsonNode n = json.readTree(reponse);
        return n.get("id").asLong();
    }

    private static Map<String, Object> creneau(LocalDate date, String debut, String fin) {
        return Map.of("date", date.toString(), "heureDebut", debut, "heureFin", fin);
    }

    private static Map<String, Object> medecinJson(String email, String utilisateurId) {
        Map<String, Object> m = new java.util.HashMap<>();
        m.put("nom", "Ben Salah");
        m.put("prenom", "Amira");
        m.put("email", email);
        m.put("telephone", "+216 71 000 000");
        m.put("specialiteId", 2);
        m.put("ville", "Tunis");
        m.put("tarifConsultation", 60);
        m.put("dureeConsultationMinutes", 30);
        if (utilisateurId != null) {
            m.put("utilisateurId", utilisateurId);
        }
        return m;
    }

    @SuppressWarnings("unused")
    private static RequestPostProcessor jeton(String sub, String... roles) {
        return Jetons.jeton(sub, roles);
    }
}
