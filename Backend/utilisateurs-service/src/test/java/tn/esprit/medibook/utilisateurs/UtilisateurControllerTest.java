package tn.esprit.medibook.utilisateurs;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Contrat JSON lu par medecins-service et dossiers-patients-service via OpenFeign. */
@WebMvcTest(controllers = UtilisateurController.class, properties = "spring.cloud.config.enabled=false")
class UtilisateurControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean UtilisateurService service;

    @Test
    void leContratDesAutresServicesEstRespecte() throws Exception {
        when(service.trouver(501L)).thenReturn(
                new Utilisateur(501L, "Mansour", "Lina", "patient1@medibook.tn", null, Role.PATIENT));
        mvc.perform(get("/api/utilisateurs/501")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(501))
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.roles[0]").value("PATIENT"))
                .andExpect(jsonPath("$.actif").value(true));
    }

    @Test
    void uneCreationIncompleteEstRefusee() throws Exception {
        mvc.perform(post("/api/utilisateurs").contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"A\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erreurs.email").exists());
    }
}
