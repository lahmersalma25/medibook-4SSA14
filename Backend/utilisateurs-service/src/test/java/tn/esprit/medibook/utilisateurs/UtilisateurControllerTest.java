package tn.esprit.medibook.utilisateurs;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Règles d'accès et contrat JSON lu par medecins-service et dossiers-patients-service. */
@WebMvcTest(controllers = {UtilisateurController.class, AuthController.class}, properties = "spring.cloud.config.enabled=false")
@Import(SecurityConfig.class)
class UtilisateurControllerTest {

    private static final UUID LINA = UUID.randomUUID();

    @Autowired MockMvc mvc;
    @MockitoBean UtilisateurService service;
    @MockitoBean KeycloakClient keycloak;
    @MockitoBean JwtDecoder jwtDecoder;

    @BeforeEach
    void preparer() {
        Utilisateur lina = new Utilisateur(501L, LINA, "Mansour", "Lina", "patient1@medibook.tn", null, Role.PATIENT);
        when(service.trouver("501")).thenReturn(lina);
        when(service.trouver(LINA.toString())).thenReturn(lina);
    }

    private static RequestPostProcessor connecte(UUID sub, String role) {
        return jwt().jwt(j -> j.subject(sub.toString())).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void leContratDesAutresServicesEstRespecte() throws Exception {
        for (String id : new String[] {"501", LINA.toString()}) {
            mvc.perform(get("/api/utilisateurs/" + id).with(connecte(UUID.randomUUID(), "MEDECIN")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(501))
                    .andExpect(jsonPath("$.keycloakId").value(LINA.toString()))
                    .andExpect(jsonPath("$.role").value("PATIENT"))
                    .andExpect(jsonPath("$.roles[0]").value("PATIENT"))
                    .andExpect(jsonPath("$.actif").value(true));
        }
    }

    @Test
    void unPatientNeVoitQueSonCompte() throws Exception {
        mvc.perform(get("/api/utilisateurs/501").with(connecte(LINA, "PATIENT"))).andExpect(status().isOk());
        mvc.perform(get("/api/utilisateurs/502").with(connecte(LINA, "PATIENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/utilisateurs").with(connecte(LINA, "PATIENT"))).andExpect(status().isForbidden());
    }

    @Test
    void sansJetonSeuleLAuthentificationEstOuverte() throws Exception {
        mvc.perform(get("/api/utilisateurs/501")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/inscription").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
