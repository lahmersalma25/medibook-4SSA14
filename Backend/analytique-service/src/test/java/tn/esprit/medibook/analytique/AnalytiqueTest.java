package tn.esprit.medibook.analytique;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.junit.jupiter.api.*;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

/** Messages simulés (sans RabbitMQ) et base H2. L'échange réel est vérifié sur Docker par analytique.mjs. */
@SpringBootTest
@AutoConfigureMockMvc
class AnalytiqueTest {

    static final String API = "/api/analytique/indicateurs";
    /** Un lundi à 9 h. */
    static final LocalDateTime LUNDI = LocalDateTime.of(2027, 1, 11, 9, 0);

    @Autowired ReceptionEvenements reception;
    @Autowired AnalytiqueService service;
    @Autowired EvenementRepository depot;
    @Autowired MockMvc mvc;

    @BeforeEach
    void vider() {
        depot.deleteAll();
    }

    private void recevoir(String cle, String corps) {
        MessageProperties p = new MessageProperties();
        p.setReceivedRoutingKey(cle);
        reception.recevoir(new Message(corps.getBytes(StandardCharsets.UTF_8), p));
    }

    private void rendezVous(String action, long id, long medecin, LocalDateTime date) {
        recevoir("rendezvous." + action, """
                {"eventId":"%s-%d","rendezVousId":%d,"medecinId":%d,"patientId":501,"dateRendezVous":"%s","occurredAt":"%s"}
                """.formatted(action, id, id, medecin, date, LocalDateTime.now()));
    }

    @Test
    void compteUnRendezVousUneSeuleFois_etIgnoreLesDoublons() {
        rendezVous("cree", 1, 7, LUNDI);
        rendezVous("cree", 1, 7, LUNDI);
        rendezVous("termine", 1, 7, LUNDI);
        rendezVous("cree", 2, 8, LUNDI.plusDays(1));
        rendezVous("annule", 2, 8, LUNDI.plusDays(1));
        recevoir("consultation.ajoutee", """
                {"eventId":"c1","type":"CONSULTATION_AJOUTEE","consultationId":42,"medecinId":7,"avecRendezVous":true,
                 "dateConsultation":"2027-01-11T09:30:00","occurredAt":"%s"}
                """.formatted(LocalDateTime.now()));

        var i = service.indicateurs(30);
        assertThat(i.rendezVous()).isEqualTo(2);
        assertThat(i.termines()).isEqualTo(1);
        assertThat(i.tauxAnnulation()).isEqualTo(50.0);
        assertThat(i.consultations()).isEqualTo(1);
        assertThat(i.jourSemaine().get(0)).isEqualTo(new Dto.Repartition("Lundi", 1));
        assertThat(i.jourSemaine().get(1).nombre()).as("un rendez-vous annulé n'occupe plus le mardi").isZero();
        assertThat(i.medecins()).extracting(Dto.ParMedecin::medecinId).containsExactly(7L, 8L);
    }

    @Test
    void messageIncomplet_partEnDlqSansRelecture() {
        assertThatThrownBy(() -> recevoir("rendezvous.cree", "{\"eventId\":\"x\"}"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> recevoir("rendezvous.cree", "pas du json"))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThat(depot.count()).isZero();
    }

    @Test
    void aucuneDonneeDePatientConservee() {
        assertThat(Arrays.stream(Evenement.class.getDeclaredFields()).map(f -> f.getName().toLowerCase()))
                .noneMatch(n -> n.contains("patient") || n.contains("motif") || n.contains("diagnostic"));
    }

    @Test
    void conseille_seulementAvecAssezDeDonnees() {
        rendezVous("cree", 1, 7, LUNDI);
        rendezVous("annule", 1, 7, LUNDI);
        assertThat(service.recommandations(30)).singleElement()
                .satisfies(r -> assertThat(r.titre()).isEqualTo("Pas assez de données"));

        for (int n = 2; n <= 8; n++) rendezVous("cree", n, 7, LUNDI.plusHours(n));
        for (int n = 2; n <= 3; n++) rendezVous("annule", n, 7, LUNDI.plusHours(n));
        rendezVous("cree", 9, 8, LUNDI.plusDays(2));
        assertThat(service.recommandations(30)).extracting(Dto.Recommandation::titre).containsExactly(
                "Beaucoup d'annulations", "Activité concentrée sur un médecin", "Ouvrir plus de créneaux le lundi");
    }

    @Test
    void reserveAAdministrateur() throws Exception {
        mvc.perform(get(API)).andExpect(status().isUnauthorized());
        mvc.perform(get(API).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MEDECIN")))).andExpect(status().isForbidden());
        var admin = jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mvc.perform(get(API).with(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.jours").value(30));
        mvc.perform(get(API).param("jours", "0").with(admin)).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/analytique/recommandations'].get.responses['403']").exists());
    }
}
