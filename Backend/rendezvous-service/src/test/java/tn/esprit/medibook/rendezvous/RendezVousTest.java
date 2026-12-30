package tn.esprit.medibook.rendezvous;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RendezVousTest {
    @org.springframework.test.context.bean.override.mockito.MockitoBean ServicesDistants distant;
    @org.springframework.test.context.bean.override.mockito.MockitoBean Evenements evenements;
    @Autowired MockMvc mvc;
    static final String API = "/api/rendezvous";
    static final String DEMANDE = """
        {"patientId":1,"medecinId":2,"disponibiliteId":3,"date":"2099-01-01",
         "heureDebut":"09:00","heureFin":"10:00","motif":"Contrôle"}
        """;

    @Test void reservationEtAnnulation() throws Exception {
        org.mockito.Mockito.when(distant.verifier(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(i -> i.getArgument(0));
        mvc.perform(post(API).contentType("application/json").content(DEMANDE))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
        mvc.perform(post(API).contentType("application/json").content(DEMANDE)).andExpect(status().isConflict());
        mvc.perform(get(API).param("patientId","1")).andExpect(jsonPath("$[0].medecinId").value(2));
        mvc.perform(get(API+"/1")).andExpect(jsonPath("$.patientId").value(1));
        mvc.perform(put(API+"/1").contentType("application/json").content("""
            {"motif":"Consultation","version":0}
            """)).andExpect(status().isOk());
        mvc.perform(patch(API+"/1/statut").contentType("application/json").content("""
            {"statut":"ANNULE"}
            """)).andExpect(status().isOk());
        mvc.perform(delete(API+"/1")).andExpect(status().isNoContent());
    }

    @Test void erreurs() throws Exception {
        mvc.perform(get(API+"/999")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(get(API).param("page","-1")).andExpect(status().isBadRequest());
        mvc.perform(post(API).contentType("application/json").content("{}")).andExpect(status().isBadRequest());
    }
}
