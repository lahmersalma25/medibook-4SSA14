package com.medibook.dossierspatients.security;

import com.medibook.dossierspatients.clients.MedecinClient;
import com.medibook.dossierspatients.clients.RendezVousClient;
import com.medibook.dossierspatients.clients.UtilisateurClient;
import com.medibook.dossierspatients.entities.Consultation;
import com.medibook.dossierspatients.entities.DossierPatient;
import com.medibook.dossierspatients.repositories.ConsultationRepository;
import com.medibook.dossierspatients.repositories.DossierPatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * règles d'accès par rôle.
 * TEST SIMULÉ : les jetons sont fabriqués par spring-security-test (aucun Keycloak réel).
 * Le test réel avec Keycloak est décrit dans Documentation/securite-keycloak.md.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecuriteApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private DossierPatientRepository dossierRepository;
    @Autowired private ConsultationRepository consultationRepository;

    @MockitoBean private UtilisateurClient utilisateurClient;
    @MockitoBean private MedecinClient medecinClient;
    @MockitoBean private RendezVousClient rendezVousClient;

    private Long dossierPatient501;
    private Long dossierPatient502;
    private Long consultationPatient501;
    private Long consultationPatient502;

    @BeforeEach
    void donneesFictives() {
        DossierPatient d1 = dossierRepository.save(DossierPatient.builder().patientId(501L).groupeSanguin("A+").build());
        DossierPatient d2 = dossierRepository.save(DossierPatient.builder().patientId(502L).groupeSanguin("B-").build());
        dossierPatient501 = d1.getId();
        dossierPatient502 = d2.getId();
        consultationPatient501 = consultationRepository.save(consultation(d1)).getId();
        consultationPatient502 = consultationRepository.save(consultation(d2)).getId();
    }

    private Consultation consultation(DossierPatient d) {
        return Consultation.builder().dossierPatient(d).medecinId(205L)
                .dateConsultation(LocalDateTime.of(2026, 12, 1, 9, 0)).motif("Contrôle (fictif)").build();
    }

    private static JwtRequestPostProcessor jeton(String role, Long utilisateurId) {
        return jwt().jwt(j -> {
                    j.claim("realm_access", Map.of("roles", List.of(role)));
                    if (utilisateurId != null) {
                        j.claim("utilisateur_id", utilisateurId);
                    }
                })
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void sansJeton_401() throws Exception {
        mvc.perform(get("/api/dossiers-patients")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dossiers-patients/{id}", dossierPatient501)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/consultations/{id}", consultationPatient501)).andExpect(status().isUnauthorized());
    }

    @Test
    void medecin_accesComplet() throws Exception {
        mvc.perform(get("/api/dossiers-patients").with(jeton("MEDECIN", 205L))).andExpect(status().isOk());
        mvc.perform(get("/api/dossiers-patients/{id}", dossierPatient502).with(jeton("MEDECIN", 205L)))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/dossiers-patients/{id}", dossierPatient501).with(jeton("MEDECIN", 205L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"allergies\":\"Aucune (fictif)\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void patient_litSeulementSonDossier() throws Exception {
        var patient = jeton("PATIENT", 501L);
        mvc.perform(get("/api/dossiers-patients/{id}", dossierPatient501).with(patient))
                .andExpect(status().isOk()).andExpect(jsonPath("$.patientId").value(501));
        mvc.perform(get("/api/dossiers-patients/patient/{pid}", 501).with(patient)).andExpect(status().isOk());
        mvc.perform(get("/api/dossiers-patients/{id}/consultations", dossierPatient501).with(patient))
                .andExpect(status().isOk());
        mvc.perform(get("/api/consultations/{id}", consultationPatient501).with(patient)).andExpect(status().isOk());

        // Dossier et consultation d'un autre patient : refusés
        mvc.perform(get("/api/dossiers-patients/{id}", dossierPatient502).with(patient)).andExpect(status().isForbidden());
        mvc.perform(get("/api/dossiers-patients/patient/{pid}", 502).with(patient)).andExpect(status().isForbidden());
        mvc.perform(get("/api/dossiers-patients/{id}/consultations", dossierPatient502).with(patient))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/consultations/{id}", consultationPatient502).with(patient)).andExpect(status().isForbidden());
    }

    @Test
    void patient_nePeutNiListerNiModifier() throws Exception {
        var patient = jeton("PATIENT", 501L);
        mvc.perform(get("/api/dossiers-patients").with(patient)).andExpect(status().isForbidden());
        mvc.perform(post("/api/dossiers-patients").with(patient)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"patientId\":501}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/dossiers-patients/{id}", dossierPatient501).with(patient)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"allergies\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void patientSansIdentifiantDansLeJeton_refuse() throws Exception {
        mvc.perform(get("/api/dossiers-patients/{id}", dossierPatient501).with(jeton("PATIENT", null)))
                .andExpect(status().isForbidden());
    }

    @Test
    void dossierInexistant_pourUnPatient_403EtPas404() throws Exception {
        mvc.perform(get("/api/dossiers-patients/{id}", 999999).with(jeton("PATIENT", 501L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_superviseur_sansAccesAuxDonneesMedicales() throws Exception {
        var admin = jeton("ADMIN", 1L);
        mvc.perform(get("/api/dossiers-patients").with(admin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/dossiers-patients/{id}", dossierPatient501).with(admin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/consultations/{id}", consultationPatient501).with(admin)).andExpect(status().isForbidden());
        mvc.perform(get("/actuator/metrics").with(admin)).andExpect(status().isOk());
    }

    @Test
    void actuator_santePublique_metriquesReserveesAdmin() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/info")).andExpect(status().isOk());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics").with(jeton("MEDECIN", 205L))).andExpect(status().isForbidden());
    }

    @Test
    void documentationOpenApi_accessible() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.keycloak.scheme").value("bearer"));
    }

    @Test
    void swagger_decritLesCodesDeRetour() throws Exception {
        String ajout = "$.paths['/api/dossiers-patients/{id}/consultations'].post.responses";
        String lecture = "$.paths['/api/dossiers-patients/{id}'].get.responses";
        var doc = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        for (String code : List.of("201", "400", "401", "403", "404", "409", "503", "504")) {
            doc.andExpect(jsonPath(ajout + "['" + code + "']").exists());
        }
        for (String code : List.of("200", "401", "403", "404")) {
            doc.andExpect(jsonPath(lecture + "['" + code + "']").exists());
        }
    }

    @Test
    void swagger_decritParametresReponsesEtRoles() throws Exception {
        String lecture = "$.paths['/api/dossiers-patients/{id}'].get";
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath(lecture + ".description").value("Rôles : MEDECIN, ou le PATIENT concerné."))
                .andExpect(jsonPath(lecture + ".parameters[0].description").value("Identifiant du dossier"))
                .andExpect(jsonPath(lecture + ".responses['200'].content['application/json']").exists())
                .andExpect(jsonPath("$.components.schemas.ConsultationRequestDto.example.medecinId").value(1))
                .andExpect(jsonPath("$.components.schemas.ConsultationResponseDto.properties.motif.description").exists());
    }
}
