package com.medibook.dossierspatients.clients;

import com.medibook.dossierspatients.exceptions.ServiceDistantException;
import com.medibook.dossierspatients.services.VerificationDistanteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Indisponibilité des services distants (vrais clients Feign, aucun faux serveur) :
 * - utilisateurs-service déclaré sur un port fermé -> connexion refusée -> 503 ;
 * - medecins-service sans aucune instance (cas "non enregistré dans Eureka") -> 503.
 */
@SpringBootTest(properties = {
        "spring.cloud.discovery.client.simple.instances.utilisateurs-service[0].uri=http://127.0.0.1:1"
})
@AutoConfigureMockMvc
// ces tests vérifient le métier, ils sont exécutés en tant que médecin (la sécurité est testée dans SecuriteApiTest)
@WithMockUser(roles = "MEDECIN")
@Transactional
class FeignServiceIndisponibleTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private VerificationDistanteService verificationDistante;

    @Test
    void utilisateursServiceInjoignable_503_etAucunDossierCree() throws Exception {
        mvc.perform(post("/api/dossiers-patients").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": 8801}"))
                .andExpect(status().isServiceUnavailable());
        // Aucun dossier enregistré : pas de donnée inventée
        mvc.perform(get("/api/dossiers-patients/patient/{id}", 8801)).andExpect(status().isNotFound());
    }

    @Test
    void medecinsServiceSansInstance_503() {
        ServiceDistantException ex = assertThrows(ServiceDistantException.class,
                () -> verificationDistante.verifierMedecin(205L));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }
}
