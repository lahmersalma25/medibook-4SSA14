package tn.esprit.medibook.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tn.esprit.medibook.analytique.EvenementsListener.ConsultationEvenement;
import tn.esprit.medibook.analytique.EvenementsListener.RendezVousEvenement;
import tn.esprit.medibook.analytique.Indicateurs.Statut;
import tn.esprit.medibook.analytique.ServicesDistants.MedecinsClient;
import tn.esprit.medibook.analytique.ServicesDistants.RendezVousClient;

@SpringBootTest
@AutoConfigureMockMvc
class AnalytiqueTest {

    private static final LocalDate LUNDI = LocalDate.of(2027, 1, 4);
    private static final String PERIODE = "tableauDeBord(du: \"2027-01-04\", au: \"2027-01-10\")";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcClient jdbc;
    @Autowired EvenementsListener evenements;
    @MockitoBean MedecinsClient medecins;
    @MockitoBean RendezVousClient rendezVous;

    @BeforeEach
    void preparer() {
        jdbc.sql("DELETE FROM rendez_vous").update();
        jdbc.sql("DELETE FROM consultation").update();
        when(medecins.rechercher(anyInt(), anyBoolean())).thenReturn(new MedecinsClient.PageMedecins(List.of(
                new MedecinsClient.Medecin(1L, "Ben Salah", "Amira", new MedecinsClient.Specialite("Cardiologie")),
                new MedecinsClient.Medecin(2L, "Trabelsi", "Karim", null))));
        when(medecins.moi()).thenReturn(new MedecinsClient.Medecin(2L, "Trabelsi", "Karim", null));
    }

    private void evenement(long id, long medecin, LocalDate jour, int heure, Statut statut, int minute) {
        evenements.rendezVous(new RendezVousEvenement(id, medecin, jour.atTime(heure, 0), statut,
                LocalDateTime.of(2027, 1, 1, 8, minute)));
    }

    private MvcResult envoyer(String role, String requete) throws Exception {
        var http = post("/api/analytique/graphql").contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("query", requete)));
        if (role != null) {
            http = http.with(jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role)));
        }
        MvcResult r = mvc.perform(http).andReturn();
        return r.getRequest().isAsyncStarted() ? mvc.perform(asyncDispatch(r)).andReturn() : r;
    }

    private JsonNode graphql(String role, String requete) throws Exception {
        MvcResult r = envoyer(role, requete);
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        return json.readTree(r.getResponse().getContentAsByteArray());
    }

    @Test
    void accesReserve() throws Exception {
        String requete = "{ " + PERIODE + " { du } }";
        assertThat(envoyer(null, requete).getResponse().getStatus()).isEqualTo(401);
        assertThat(envoyer("PATIENT", requete).getResponse().getStatus()).isEqualTo(403);
        JsonNode refus = graphql("MEDECIN", "mutation { reprendreHistorique { rendezVous } }");
        assertThat(refus.at("/errors/0/extensions/classification").asText()).isEqualTo("FORBIDDEN");
        verifyNoInteractions(rendezVous);
    }

    @Test
    void evenementsRejouesOuEnRetard() throws Exception {
        evenement(1, 1, LUNDI, 9, Statut.EN_ATTENTE, 0);
        evenement(1, 1, LUNDI, 9, Statut.TERMINE, 10);
        evenement(1, 1, LUNDI, 9, Statut.TERMINE, 10);   // reçu deux fois
        evenement(1, 1, LUNDI, 9, Statut.CONFIRME, 5);   // arrivé en retard
        evenements.consultation(new ConsultationEvenement(7L, 1L, LUNDI.atTime(9, 30), true));
        evenements.consultation(new ConsultationEvenement(7L, 1L, LUNDI.atTime(9, 30), true));

        JsonNode t = graphql("ADMIN", "{ " + PERIODE + " { totaux { rendezVous termines confirmes consultations } } }")
                .at("/data/tableauDeBord/totaux");
        assertThat(t.toString()).isEqualTo("{\"rendezVous\":1,\"termines\":1,\"confirmes\":0,\"consultations\":1}");
        assertThatThrownBy(() -> evenements.rendezVous(new RendezVousEvenement(null, 1L, null, null, null)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void indicateursEtNomsEnUnSeulAppel() throws Exception {
        evenement(1, 1, LUNDI, 9, Statut.TERMINE, 0);
        evenement(2, 1, LUNDI, 9, Statut.ANNULE, 0);
        evenement(3, 2, LUNDI.plusDays(1), 14, Statut.CONFIRME, 0);
        evenement(4, 3, LUNDI.plusDays(30), 14, Statut.CONFIRME, 0); // hors période

        JsonNode t = graphql("ADMIN", "{ " + PERIODE + """
                 { parJour { jour maintenus perdus } affluence { jourSemaine heure demandes }
                   parMedecin { rendezVous tauxAnnulation praticien { id nom specialite } } } }""").at("/data/tableauDeBord");
        assertThat(t.at("/parJour")).hasSize(7);
        assertThat(t.at("/parJour/0").toString()).isEqualTo("{\"jour\":\"2027-01-04\",\"maintenus\":1,\"perdus\":1}");
        assertThat(t.at("/affluence/0").toString()).isEqualTo("{\"jourSemaine\":1,\"heure\":9,\"demandes\":2}");
        assertThat(t.at("/parMedecin")).hasSize(2);
        assertThat(t.at("/parMedecin/0/tauxAnnulation").asDouble()).isEqualTo(0.5);
        assertThat(t.at("/parMedecin/0/praticien/nom").asText()).isEqualTo("Dr Amira Ben Salah");
        verify(medecins, times(1)).rechercher(100, true);
    }

    @Test
    void champNonDemandeNonCalcule() throws Exception {
        evenement(1, 1, LUNDI, 9, Statut.TERMINE, 0);
        graphql("ADMIN", "{ " + PERIODE + " { totaux { rendezVous } } }");
        verifyNoInteractions(medecins);
    }

    @Test
    void unMedecinNeVoitQueSesChiffres() throws Exception {
        evenement(1, 1, LUNDI, 9, Statut.TERMINE, 0);
        evenement(2, 2, LUNDI, 10, Statut.CONFIRME, 0);
        assertThat(graphql("MEDECIN", "{ " + PERIODE + " { medecinId totaux { rendezVous confirmes } } }").at("/data/tableauDeBord").toString())
                .isEqualTo("{\"medecinId\":\"2\",\"totaux\":{\"rendezVous\":1,\"confirmes\":1}}");
        assertThat(graphql("MEDECIN", "{ tableauDeBord(medecinId: 1) { du } }").at("/errors/0/extensions/classification").asText())
                .isEqualTo("FORBIDDEN");
    }

    @Test
    void recommandations() throws Exception {
        LocalDate demain = LocalDate.now().plusDays(1);
        evenement(1, 1, demain, 9, Statut.EN_ATTENTE, 0);
        for (int i = 2; i <= 6; i++) {
            evenement(i, 2, demain, 9, i <= 3 ? Statut.ANNULE : Statut.TERMINE, 0);
        }
        evenements.consultation(new ConsultationEvenement(1L, 2L, demain.atTime(9, 30), true));
        JsonNode r = graphql("ADMIN", "{ tableauDeBord { recommandations { priorite sujet constat conseil praticien { nom } } } }")
                .at("/data/tableauDeBord/recommandations");
        assertThat(r.findValuesAsText("sujet")).containsExactly("CONFIRMATION", "ANNULATION", "COMPTE_RENDU", "AFFLUENCE");
        assertThat(r.at("/1/constat").asText()).isEqualTo("2 rendez-vous sur 5 annulés ou refusés");
        assertThat(r.at("/2/constat").asText()).startsWith("2 rendez-vous terminés");
        assertThat(r.at("/1/praticien/nom").asText()).isEqualTo("Dr Karim Trabelsi");
        assertThat(r.at("/3/praticien").isNull()).isTrue();
    }

    @Test
    void medecinsServiceArrete() throws Exception {
        evenement(1, 9, LUNDI, 9, Statut.TERMINE, 0);
        when(medecins.rechercher(anyInt(), anyBoolean())).thenThrow(mock(FeignException.ServiceUnavailable.class));
        when(medecins.moi()).thenThrow(mock(FeignException.ServiceUnavailable.class));
        JsonNode admin = graphql("ADMIN", "{ " + PERIODE + " { parMedecin { rendezVous praticien { nom } } } }");
        assertThat(admin.has("errors")).isFalse();
        assertThat(admin.at("/data/tableauDeBord/parMedecin/0/praticien/nom").asText()).isEqualTo("Médecin n° 9");
        assertThat(graphql("MEDECIN", "{ tableauDeBord { du } }").at("/errors/0/message").asText())
                .startsWith("medecins-service est indisponible");
    }

    @Test
    void repriseDeLHistoriqueAvecLeJetonDeLAdministrateur() throws Exception {
        when(rendezVous.lister(anyInt(), anyInt())).thenAnswer(i -> {
            assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
            int page = i.getArgument(0);
            return new RendezVousClient.PageRendezVous(List.of(new RendezVousClient.RendezVous(10L + page, 1L, LUNDI,
                    LocalTime.of(9, 0), Statut.TERMINE)), new RendezVousClient.Pagination(2));
        });
        assertThat(graphql("ADMIN", "mutation { reprendreHistorique { rendezVous } }").at("/data/reprendreHistorique/rendezVous").asInt())
                .isEqualTo(2);
        assertThat(graphql("ADMIN", "{ " + PERIODE + " { totaux { termines } } }").at("/data/tableauDeBord/totaux/termines").asInt())
                .isEqualTo(2);
    }

    @Test
    void periodeInvalide() throws Exception {
        assertThat(graphql("ADMIN", "{ tableauDeBord(du: \"2027-02-01\", au: \"2027-01-01\") { du } }").at("/errors/0/message").asText())
                .startsWith("Période invalide");
    }
}
