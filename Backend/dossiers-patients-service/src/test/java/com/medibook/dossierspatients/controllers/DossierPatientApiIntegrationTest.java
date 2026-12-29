package com.medibook.dossierspatients.controllers;

import com.jayway.jsonpath.JsonPath;
import com.medibook.dossierspatients.clients.MedecinClient;
import com.medibook.dossierspatients.clients.RendezVousClient;
import com.medibook.dossierspatients.clients.UtilisateurClient;
import com.medibook.dossierspatients.clients.dto.MedecinDto;
import com.medibook.dossierspatients.clients.dto.RendezVousDto;
import com.medibook.dossierspatients.clients.dto.UtilisateurDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration REST (H2 en mémoire, données fictives).
 * TESTS ISOLÉS : les clients Feign sont simulés par Mockito (les vrais appels HTTP sont testés
 * dans FeignCommunicationIntegrationTest).
 */
@SpringBootTest
@AutoConfigureMockMvc
// ces tests vérifient le métier, ils sont exécutés en tant que médecin (la sécurité est testée dans SecuriteApiTest)
@WithMockUser(roles = "MEDECIN")
@Transactional
class DossierPatientApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UtilisateurClient utilisateurClient;
    @MockitoBean
    private MedecinClient medecinClient;
    @MockitoBean
    private RendezVousClient rendezVousClient;

    @BeforeEach
    void servicesDistantsSimules() {
        when(utilisateurClient.getUtilisateurById(anyLong()))
                .thenAnswer(inv -> new UtilisateurDto(inv.getArgument(0), "PATIENT"));
        when(medecinClient.getMedecinById(anyLong()))
                .thenAnswer(inv -> new MedecinDto(inv.getArgument(0), "Fictif", "Medecin", new MedecinDto.Specialite(2L, "Généraliste")));
        // Rendez-vous fictif appartenant au patient 9004 et au médecin 205
        when(rendezVousClient.getRendezVousById(anyLong()))
                .thenAnswer(inv -> new RendezVousDto(inv.getArgument(0), 9004L, 205L, "CONFIRME"));
    }

    private long createDossier(long patientId) throws Exception {
        String body = """
                {"patientId": %d, "groupeSanguin": "O+", "allergies": "Pollen (fictif)",
                 "antecedentsMedicaux": "Aucun (fictif)"}""".formatted(patientId);
        String json = mvc.perform(post("/api/dossiers-patients")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.patientId").value(patientId))
                .andExpect(jsonPath("$.dateCreation").exists())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private String consultationJson(Long rendezVousId, String diagnostic) {
        return """
                {"medecinId": 205, "rendezVousId": %s, "dateConsultation": "2026-12-10T10:30:00",
                 "motif": "Contrôle (fictif)", "diagnostic": "%s", "traitement": "Repos",
                 "observations": "RAS"}""".formatted(rendezVousId, diagnostic);
    }

    @Test
    void creerEtConsulterDossier() throws Exception {
        long id = createDossier(9001);
        mvc.perform(get("/api/dossiers-patients/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupeSanguin").value("O+"));
        mvc.perform(get("/api/dossiers-patients/patient/{pid}", 9001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        mvc.perform(get("/api/dossiers-patients"))
                .andExpect(status().isOk());
    }

    @Test
    void dossierEnDoublePourMemePatient_409() throws Exception {
        createDossier(9002);
        mvc.perform(post("/api/dossiers-patients").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": 9002}"))
                .andExpect(status().isConflict());
    }

    @Test
    void donneesInvalides_400() throws Exception {
        mvc.perform(post("/api/dossiers-patients").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": -1, \"groupeSanguin\": \"Z+\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.patientId").exists())
                .andExpect(jsonPath("$.validationErrors.groupeSanguin").exists());
        mvc.perform(post("/api/dossiers-patients").contentType(MediaType.APPLICATION_JSON)
                        .content("{json invalide"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ressourceIntrouvable_404() throws Exception {
        mvc.perform(get("/api/dossiers-patients/{id}", 999999)).andExpect(status().isNotFound());
        mvc.perform(get("/api/dossiers-patients/patient/{pid}", 999999)).andExpect(status().isNotFound());
        mvc.perform(get("/api/consultations/{id}", 999999)).andExpect(status().isNotFound());
        mvc.perform(get("/api/inexistant")).andExpect(status().isNotFound());
    }

    @Test
    void modifierDossier_putEtPatch() throws Exception {
        long id = createDossier(9003);
        mvc.perform(put("/api/dossiers-patients/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": 9003, \"groupeSanguin\": \"AB-\", \"allergies\": \"Aucune\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupeSanguin").value("AB-"));
        mvc.perform(patch("/api/dossiers-patients/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"allergies\": \"Pénicilline (fictif)\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allergies").value("Pénicilline (fictif)"))
                .andExpect(jsonPath("$.groupeSanguin").value("AB-"));
        // le patientId d'un dossier ne peut pas être changé
        mvc.perform(put("/api/dossiers-patients/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": 9999}"))
                .andExpect(status().isConflict());
    }

    @Test
    void cycleDeVieConsultation() throws Exception {
        long dossierId = createDossier(9004);
        String json = mvc.perform(post("/api/dossiers-patients/{id}/consultations", dossierId)
                        .contentType(MediaType.APPLICATION_JSON).content(consultationJson(7001L, "Rhume")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dossierPatientId").value(dossierId))
                .andReturn().getResponse().getContentAsString();
        long consultationId = ((Number) JsonPath.read(json, "$.id")).longValue();

        // même rendez-vous => conflit
        mvc.perform(post("/api/dossiers-patients/{id}/consultations", dossierId)
                        .contentType(MediaType.APPLICATION_JSON).content(consultationJson(7001L, "Doublon")))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/dossiers-patients/{id}/consultations", dossierId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(put("/api/consultations/{id}", consultationId).contentType(MediaType.APPLICATION_JSON)
                        .content(consultationJson(7001L, "Angine")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostic").value("Angine"));

        mvc.perform(get("/api/consultations/{id}", consultationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostic").value("Angine"));

        mvc.perform(delete("/api/consultations/{id}", consultationId)).andExpect(status().isNoContent());
        mvc.perform(get("/api/consultations/{id}", consultationId)).andExpect(status().isNotFound());
    }

    @Test
    void consultationSurDossierInexistant_404() throws Exception {
        mvc.perform(post("/api/dossiers-patients/{id}/consultations", 999999)
                        .contentType(MediaType.APPLICATION_JSON).content(consultationJson(null, "x")))
                .andExpect(status().isNotFound());
    }

    @Test
    void pasDeSuppressionDeDossier_405() throws Exception {
        long id = createDossier(9005);
        mvc.perform(delete("/api/dossiers-patients/{id}", id)).andExpect(status().isMethodNotAllowed());
    }
}
