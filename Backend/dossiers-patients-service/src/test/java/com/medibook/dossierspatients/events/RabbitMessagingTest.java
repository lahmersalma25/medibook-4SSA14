package com.medibook.dossierspatients.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.medibook.dossierspatients.clients.MedecinClient;
import com.medibook.dossierspatients.clients.RendezVousClient;
import com.medibook.dossierspatients.clients.UtilisateurClient;
import com.medibook.dossierspatients.clients.dto.MedecinDto;
import com.medibook.dossierspatients.clients.dto.RendezVousDto;
import com.medibook.dossierspatients.clients.dto.UtilisateurDto;
import com.medibook.dossierspatients.entities.StatutSuivi;
import com.medibook.dossierspatients.repositories.SuiviRendezVousRepository;
import com.medibook.dossierspatients.services.SuiviRendezVousService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests ISOLÉS de la messagerie (sans broker) : logique du consumer, idempotence,
 * publication après commit et contenu du message. Les échanges réels avec RabbitMQ
 * sont vérifiés séparément sur le broker local.
 * Pas de @Transactional : on veut de vrais commits pour déclencher AFTER_COMMIT.
 */
@SpringBootTest
@AutoConfigureMockMvc
// ces tests vérifient le métier, ils sont exécutés en tant que médecin (la sécurité est testée dans SecuriteApiTest)
@WithMockUser(roles = "MEDECIN")
class RabbitMessagingTest {

    @Autowired private MockMvc mvc;
    @Autowired private SuiviRendezVousService suiviService;
    @Autowired private SuiviRendezVousRepository suiviRepository;
    @Autowired private MessageConverter messageConverter;
    @Autowired private ObjectMapper objectMapper;

    @MockitoBean private RabbitTemplate rabbitTemplate;
    @MockitoBean private UtilisateurClient utilisateurClient;
    @MockitoBean private MedecinClient medecinClient;
    @MockitoBean private RendezVousClient rendezVousClient;

    private static long seq = 61000;

    @BeforeEach
    void mocks() {
        when(utilisateurClient.getUtilisateurById(anyLong()))
                .thenAnswer(inv -> new UtilisateurDto(inv.getArgument(0), "PATIENT"));
        when(medecinClient.getMedecinById(anyLong()))
                .thenAnswer(inv -> new MedecinDto(inv.getArgument(0), "Fictif", "Docteur", new MedecinDto.Specialite(2L, "Généraliste")));
    }

    private long creerDossier(long patientId) throws Exception {
        String json = mvc.perform(post("/api/dossiers-patients").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\": " + patientId + "}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private RendezVousTermineEvent evenement(long rdvId, long patientId, String statut) {
        return new RendezVousTermineEvent(UUID.randomUUID().toString(), rdvId, patientId, 205L,
                LocalDateTime.of(2026, 12, 10, 10, 0), statut, LocalDateTime.now());
    }

    @Test
    void rendezVousTermine_creeUnSuiviADocumenter_etDoublonIgnore() throws Exception {
        long patient = ++seq, rdv = ++seq;
        long dossierId = creerDossier(patient);

        RendezVousTermineEvent event = evenement(rdv, patient, "TERMINE");
        assertTrue(suiviService.traiterRendezVousTermine(event));
        // Même événement livré une 2e fois (redelivery RabbitMQ) : ignoré
        assertFalse(suiviService.traiterRendezVousTermine(event));
        assertEquals(StatutSuivi.A_DOCUMENTER, suiviRepository.findByRendezVousId(rdv).orElseThrow().getStatut());

        mvc.perform(get("/api/dossiers-patients/{id}/suivis-rendez-vous", dossierId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].statut").value("A_DOCUMENTER"));
    }

    @Test
    void consultationAjouteePourLeRendezVous_passeLeSuiviADocumente() throws Exception {
        long patient = ++seq, rdv = ++seq;
        long dossierId = creerDossier(patient);
        suiviService.traiterRendezVousTermine(evenement(rdv, patient, "TERMINE"));
        when(rendezVousClient.getRendezVousById(rdv)).thenReturn(new RendezVousDto(rdv, patient, 205L, "TERMINE"));

        mvc.perform(post("/api/dossiers-patients/{id}/consultations", dossierId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medecinId\":205,\"rendezVousId\":" + rdv
                                + ",\"dateConsultation\":\"2026-12-10T10:30:00\",\"motif\":\"Suivi (fictif)\"}"))
                .andExpect(status().isCreated());

        assertEquals(StatutSuivi.DOCUMENTE, suiviRepository.findByRendezVousId(rdv).orElseThrow().getStatut());
    }

    @Test
    void patientSansDossier_puisCreationDuDossier_rattacheLeSuivi() throws Exception {
        long patient = ++seq, rdv = ++seq;
        suiviService.traiterRendezVousTermine(evenement(rdv, patient, "TERMINE"));
        assertEquals(StatutSuivi.DOSSIER_ABSENT, suiviRepository.findByRendezVousId(rdv).orElseThrow().getStatut());

        long dossierId = creerDossier(patient);
        var suivi = suiviRepository.findByRendezVousId(rdv).orElseThrow();
        assertEquals(StatutSuivi.A_DOCUMENTER, suivi.getStatut());
        assertEquals(dossierId, suivi.getDossierPatientId());
    }

    @Test
    void statutNonTermine_ignore_etEvenementIncomplet_rejeteVersDLQ() {
        long rdv = ++seq;
        assertFalse(suiviService.traiterRendezVousTermine(evenement(rdv, ++seq, "ANNULE")));
        assertFalse(suiviRepository.existsByRendezVousId(rdv));

        RendezVousTermineEvent incomplet = new RendezVousTermineEvent("x", null, null, null, null, "TERMINE", null);
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> suiviService.traiterRendezVousTermine(incomplet));
    }

    @Test
    void consultationAjoutee_publieeApresCommit_versExchangeDossiers() throws Exception {
        long dossierId = creerDossier(++seq);
        mvc.perform(post("/api/dossiers-patients/{id}/consultations", dossierId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medecinId\":205,\"dateConsultation\":\"2026-12-10T10:30:00\","
                                + "\"motif\":\"Motif fictif\",\"diagnostic\":\"DIAG-SECRET\",\"traitement\":\"TRAIT-SECRET\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, timeout(5000)).convertAndSend(eq("medibook.dossiers.exchange"), eq("consultation.ajoutee"),
                payload.capture(), any(org.springframework.amqp.core.MessagePostProcessor.class));
        ConsultationAjouteeEvent event = (ConsultationAjouteeEvent) payload.getValue();
        assertEquals(205L, event.medecinId());
        assertEquals(ConsultationAjouteeEvent.TYPE, event.type());
    }

    @Test
    void consultationRefusee_aucunEvenementPublie() throws Exception {
        long dossierId = creerDossier(++seq);
        when(medecinClient.getMedecinById(999L)).thenThrow(feign.FeignException.NotFound.class);
        mvc.perform(post("/api/dossiers-patients/{id}/consultations", dossierId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medecinId\":999,\"dateConsultation\":\"2026-12-10T10:30:00\",\"motif\":\"x\"}"))
                .andExpect(status().isNotFound());
        verify(rabbitTemplate, after(500).never()).convertAndSend(any(String.class), any(String.class), any(Object.class),
                any(org.springframework.amqp.core.MessagePostProcessor.class));
    }

    @Test
    void messageAnalytique_neContientAucuneDonneeMedicaleSensible() {
        ConsultationAjouteeEvent event = new ConsultationAjouteeEvent("e1", ConsultationAjouteeEvent.TYPE, 1L, 205L,
                true, LocalDateTime.of(2026, 12, 10, 10, 30), LocalDateTime.now());
        Message message = messageConverter.toMessage(event, new MessageProperties());
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        for (String interdit : new String[]{"diagnostic", "traitement", "observations", "motif", "patientId"}) {
            assertFalse(json.contains(interdit), "Champ sensible dans le message : " + interdit);
        }
        assertTrue(json.contains("\"medecinId\":205"));
    }

    @Test
    void messageJsonDeRendezVous_estConvertiSansEnTeteDeType() {
        // Message tel que publié par un autre service : JSON brut, sans __TypeId__ Java
        String json = "{\"eventId\":\"ev-1\",\"rendezVousId\":5001,\"patientId\":101,\"medecinId\":205,"
                + "\"dateRendezVous\":\"2026-12-10T10:00:00\",\"statut\":\"TERMINE\",\"champInconnu\":\"ok\"}";
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setInferredArgumentType(RendezVousTermineEvent.class);
        Object converted = messageConverter.fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), props));
        assertEquals(new RendezVousTermineEvent("ev-1", 5001L, 101L, 205L,
                LocalDateTime.of(2026, 12, 10, 10, 0), "TERMINE", null), converted);
    }
}
