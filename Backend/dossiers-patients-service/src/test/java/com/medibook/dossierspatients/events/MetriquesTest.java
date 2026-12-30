package com.medibook.dossierspatients.events;

import com.medibook.dossierspatients.clients.MedecinClient;
import com.medibook.dossierspatients.clients.RendezVousClient;
import com.medibook.dossierspatients.clients.UtilisateurClient;
import com.medibook.dossierspatients.clients.dto.MedecinDto;
import com.medibook.dossierspatients.entities.DossierPatient;
import com.medibook.dossierspatients.repositories.DossierPatientRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Métriques lues par Prometheus : accès au endpoint et compteur métier (sans Prometheus réel). */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureObservability(tracing = false)
class MetriquesTest {

    @Autowired private MockMvc mvc;
    @Autowired private MeterRegistry registry;
    @Autowired private DossierPatientRepository dossierRepository;

    @MockitoBean private RabbitTemplate rabbitTemplate;
    @MockitoBean private UtilisateurClient utilisateurClient;
    @MockitoBean private MedecinClient medecinClient;
    @MockitoBean private RendezVousClient rendezVousClient;

    @Test
    void prometheusLisible_sansJeton_autresMetriquesProtegees() throws Exception {
        mvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("medibook_consultations_ajoutees_total")));
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "MEDECIN")
    void consultationAjoutee_compteurAugmente_refusNonCompte() throws Exception {
        when(medecinClient.getMedecinById(anyLong()))
                .thenReturn(new MedecinDto(1L, "Fictif", "Docteur", new MedecinDto.Specialite(2L, "Généraliste")));
        Long dossier = dossierRepository.save(DossierPatient.builder().patientId(71001L).build()).getId();
        double avant = compteur();

        String valide = "{\"medecinId\":1,\"dateConsultation\":\"2026-12-10T10:30:00\",\"motif\":\"Contrôle (fictif)\"}";
        mvc.perform(post("/api/dossiers-patients/{id}/consultations", dossier)
                .contentType(MediaType.APPLICATION_JSON).content(valide)).andExpect(status().isCreated());
        mvc.perform(post("/api/dossiers-patients/{id}/consultations", 999999)
                .contentType(MediaType.APPLICATION_JSON).content(valide)).andExpect(status().isNotFound());

        assertEquals(avant + 1, compteur());
    }

    private double compteur() {
        return registry.get("medibook.consultations.ajoutees").counter().count();
    }
}
