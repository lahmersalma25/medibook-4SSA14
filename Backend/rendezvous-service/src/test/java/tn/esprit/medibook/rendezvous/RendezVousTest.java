package tn.esprit.medibook.rendezvous;

import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RendezVousTest {
    @org.springframework.test.context.bean.override.mockito.MockitoBean ServicesDistants distant;
    @org.springframework.test.context.bean.override.mockito.MockitoBean Evenements evenements;
    @Autowired MockMvc mvc;
    @Autowired RendezVousRepository depot;
    @Autowired RendezVousService service;
    static final String API = "/api/rendezvous";
    static final String DEMANDE = """
        {"disponibiliteId":3,"motif":"Contrôle"}
        """;

    private org.springframework.test.web.servlet.request.RequestPostProcessor role(String role, long id) {
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(j -> j.claim("realm_access", java.util.Map.of("roles", java.util.List.of(role)))
                        .claim("utilisateur_id", id));
    }

    @org.junit.jupiter.api.BeforeEach void baseVide() { depot.deleteAll(); }

    private void creneauLibre() {
        when(distant.verifier(any())).thenAnswer(i -> {
            Dto.Demande d = i.getArgument(0);
            return new Dto.Reservation(d.patientId(), "Lina Mansour", 2L, d.disponibiliteId(),
                    LocalDate.of(2099,1,1), LocalTime.of(9,0), LocalTime.of(10,0));
        });
        when(distant.monProfil()).thenReturn(2L);
    }

    private long reserver() throws Exception {
        String reponse = mvc.perform(post(API).with(role("PATIENT",1)).contentType("application/json").content(DEMANDE))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.patientNom").value("Lina Mansour")).andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(reponse, "$.id")).longValue();
    }

    private org.springframework.test.web.servlet.ResultActions changer(long id, String statut, String role) throws Exception {
        return mvc.perform(patch(API+"/"+id+"/statut").with(role(role,1)).contentType("application/json")
                .content("{\"statut\":\"" + statut + "\"}"));
    }

    @Test void medecinConfirmePuisAnnule() throws Exception {
        creneauLibre();
        long id = reserver();
        changer(id, "CONFIRME", "PATIENT").andExpect(status().isForbidden());
        changer(id, "CONFIRME", "MEDECIN").andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CONFIRME"));
        changer(id, "TERMINE", "MEDECIN").andExpect(status().isConflict()); // pas encore commencé
        changer(id, "ANNULE", "MEDECIN").andExpect(status().isOk());
        verify(distant).liberer(any());
        verify(evenements).publier(any(), eq("confirme"));
        verify(evenements).publier(any(), eq("annule"));
        changer(id, "CONFIRME", "MEDECIN").andExpect(status().isConflict()).andExpect(jsonPath("$.detail").exists());
    }

    @Test void autreMedecinRefuse() throws Exception {
        creneauLibre();
        long id = reserver();
        when(distant.monProfil()).thenReturn(7L);
        changer(id, "CONFIRME", "MEDECIN").andExpect(status().isForbidden());
        mvc.perform(get(API).with(role("MEDECIN",1))).andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(post(API).with(role("MEDECIN",1)).contentType("application/json").content(DEMANDE)).andExpect(status().isForbidden());
    }

    @Test void filtresEtPagination() throws Exception {
        for (int i = 1; i <= 3; i++) {
            RendezVous r = new RendezVous();
            r.patientId = 1L;
            r.medecinId = 2L;
            r.disponibiliteId = (long) i;
            r.date = LocalDate.of(2099, 1, 4 - i);
            r.heureDebut = LocalTime.of(9,0);
            r.heureFin = LocalTime.of(10,0);
            r.motif = "Contrôle";
            r.statut = i == 1 ? Statut.ANNULE : Statut.CONFIRME;
            depot.save(r);
        }
        mvc.perform(get(API).with(role("ADMIN",9)).param("taille","2")).andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3)).andExpect(jsonPath("$.content[0].date").value("2099-01-01"));
        mvc.perform(get(API).with(role("PATIENT",1)).param("statut","CONFIRME").param("du","2099-01-02"))
                .andExpect(jsonPath("$.content.length()").value(1)).andExpect(jsonPath("$.content[0].disponibiliteId").value(2));
        mvc.perform(get(API).with(role("ADMIN",9)).param("taille","1000")).andExpect(status().isBadRequest());
    }

    @Test void compteFerme() throws Exception {
        creneauLibre();
        long id = reserver();
        service.annulerCeuxDuPatient(4L);
        mvc.perform(get(API+"/"+id).with(role("ADMIN",9))).andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
        service.annulerCeuxDuPatient(1L);
        mvc.perform(get(API+"/"+id).with(role("ADMIN",9))).andExpect(jsonPath("$.statut").value("ANNULE"));
    }

    /** La documentation lue par le Swagger commun de la Gateway est publique et complète. */
    @Test void documentation() throws Exception {
        String doc = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.jwt.scheme").value("bearer"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        java.util.Map<String, java.util.Map<String, java.util.Map<String,Object>>> chemins = com.jayway.jsonpath.JsonPath.read(doc, "$.paths");
        int operations = 0;
        for (var chemin : chemins.values()) for (var operation : chemin.values()) {
            org.junit.jupiter.api.Assertions.assertNotNull(operation.get("summary"));
            org.junit.jupiter.api.Assertions.assertNotNull(operation.get("description"));
            org.junit.jupiter.api.Assertions.assertTrue(((java.util.Map<?,?>) operation.get("responses")).keySet().containsAll(java.util.List.of("401","403")));
            operations++;
        }
        org.junit.jupiter.api.Assertions.assertEquals(6, operations);
    }

    @Test void sansJeton() throws Exception {
        mvc.perform(get(API)).andExpect(status().isUnauthorized());
    }

    @Test void documentationLisibleSansJetonEtProtegeeParBearer() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.jwt.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/rendezvous'].post.responses['409'].content['application/problem+json']").exists())
                .andExpect(jsonPath("$.paths['/api/rendezvous/{id}/statut'].patch.responses['403']").exists());
    }

    @Test void reservationEtAnnulation() throws Exception {
        creneauLibre();
        long id = reserver();
        mvc.perform(post(API).with(role("PATIENT",1)).contentType("application/json").content(DEMANDE)).andExpect(status().isConflict());
        mvc.perform(get(API).with(role("PATIENT",1)).param("patientId","1")).andExpect(jsonPath("$.content[0].medecinId").value(2));
        mvc.perform(get(API+"/"+id).with(role("PATIENT",1))).andExpect(jsonPath("$.patientId").value(1));
        mvc.perform(get(API+"/"+id).with(role("PATIENT",4))).andExpect(status().isForbidden());
        mvc.perform(get(API).with(role("PATIENT",4)).param("patientId","1")).andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(put(API+"/"+id).with(role("ADMIN",9)).contentType("application/json").content("""
            {"motif":"Consultation","version":0}
            """)).andExpect(status().isOk());
        mvc.perform(patch(API+"/"+id+"/statut").with(role("PATIENT",1)).contentType("application/json").content("""
            {"statut":"ANNULE"}
            """)).andExpect(status().isOk());
        mvc.perform(delete(API+"/"+id).with(role("ADMIN",9))).andExpect(status().isNoContent());
    }

    @Test void erreurs() throws Exception {
        mvc.perform(get(API+"/999").with(role("ADMIN",9))).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(get(API).with(role("PATIENT",1)).param("page","-1")).andExpect(status().isBadRequest());
        mvc.perform(post(API).with(role("PATIENT",1)).contentType("application/json").content("{}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erreurs.motif").exists()).andExpect(jsonPath("$.erreurs.disponibiliteId").exists());
    }
}
