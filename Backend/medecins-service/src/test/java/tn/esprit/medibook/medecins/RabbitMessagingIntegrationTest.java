package tn.esprit.medibook.medecins;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.esprit.medibook.medecins.domain.*;
import tn.esprit.medibook.medecins.messaging.RabbitConfig;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.repository.MedecinRepository;
import tn.esprit.medibook.medecins.repository.SpecialiteRepository;
import tn.esprit.medibook.medecins.support.EmbeddedAmqpBroker;
import tn.esprit.medibook.medecins.support.IntegrationTest;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Communication asynchrone de bout en bout sur un vrai broker AMQP 0-9-1 :
 * Rendez-vous (simulé) publie -> exchange -> queue -> listener -> mise à jour du créneau
 * -> publication de l'événement disponibilite.* -> réception par un consumer de test.
 */
class RabbitMessagingIntegrationTest extends IntegrationTest {

    private static final String QUEUE_OBSERVATEUR = "test.observateur.disponibilites";

    @DynamicPropertySource
    static void broker(DynamicPropertyRegistry registry) {
        registry.add("spring.rabbitmq.port", EmbeddedAmqpBroker::port);
        registry.add("spring.rabbitmq.host", () -> "localhost");
        registry.add("spring.rabbitmq.listener.simple.auto-startup", () -> "true");
        // Qpid ne connaît pas les arguments x-dead-letter-* de RabbitMQ (vérifiés avec le vrai RabbitMQ sous Docker)
        registry.add("medibook.messaging.dead-letter-queue", () -> "false");
    }

    @Autowired
    RabbitTemplate rabbitTemplate;
    @Autowired
    RabbitAdmin rabbitAdmin;
    @Autowired
    RabbitListenerEndpointRegistry registry;
    @Autowired
    MedecinRepository medecinRepository;
    @Autowired
    SpecialiteRepository specialiteRepository;
    @Autowired
    DisponibiliteRepository disponibiliteRepository;
    @Autowired
    ObjectMapper json;

    private Disponibilite creneau;

    @BeforeEach
    void preparer() {
        disponibiliteRepository.deleteAll();
        medecinRepository.deleteAll();
        Medecin m = medecinRepository.save(Medecin.builder().nom("Async").prenom("Test").email("async@medibook.tn")
                .specialite(specialiteRepository.findById(1L).orElseThrow()).ville("Tunis")
                .dureeConsultationMinutes(30).actif(true).build());
        creneau = disponibiliteRepository.save(Disponibilite.builder().medecin(m).date(LocalDate.now().plusDays(2))
                .heureDebut(LocalTime.of(10, 0)).heureFin(LocalTime.of(10, 30)).build());

        Queue observateur = new Queue(QUEUE_OBSERVATEUR, false, false, false);
        rabbitAdmin.declareQueue(observateur);
        rabbitAdmin.declareBinding(BindingBuilder.bind(observateur)
                .to(new TopicExchange(RabbitConfig.EXCHANGE_MEDECINS)).with("disponibilite.#"));
        rabbitAdmin.purgeQueue(QUEUE_OBSERVATEUR, false);
        registry.getListenerContainers().forEach(c -> assertThat(c.isRunning()).isTrue());
    }

    @Test
    void rendezVousCreePuisAnnule_metAJourLeCreneauEtPublieLesEvenements() throws Exception {
        // 1) Rendez-vous publie "rendezvous.cree" (JSON produit par un autre microservice, sans __TypeId__ Java)
        publierCommeRendezVous(RabbitConfig.RK_RENDEZVOUS_CREE,
                Map.of("type", "CREE", "rendezVousId", 501, "disponibiliteId", creneau.getId(), "patientId", "p-1",
                        "champInconnu", "ignoré"));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            Disponibilite d = disponibiliteRepository.findById(creneau.getId()).orElseThrow();
            assertThat(d.getStatut()).isEqualTo(StatutDisponibilite.RESERVEE);
            assertThat(d.getRendezVousId()).isEqualTo(501L);
        });
        JsonNode reservee = recevoirEvenement();
        assertThat(reservee.get("type").asText()).isEqualTo("disponibilite.reservee");
        assertThat(reservee.get("rendezVousId").asLong()).isEqualTo(501L);

        // 2) message dupliqué : traitement idempotent, aucun nouvel événement
        publierCommeRendezVous(RabbitConfig.RK_RENDEZVOUS_CREE,
                Map.of("rendezVousId", 501, "disponibiliteId", creneau.getId()));

        // 3) un autre rendez-vous vise le même créneau : conflit signalé (compensation côté Rendez-vous)
        publierCommeRendezVous(RabbitConfig.RK_RENDEZVOUS_CREE,
                Map.of("rendezVousId", 502, "disponibiliteId", creneau.getId()));
        assertThat(recevoirEvenement().get("type").asText()).isEqualTo("disponibilite.conflit");

        // 4) annulation du rendez-vous : le créneau redevient LIBRE
        publierCommeRendezVous(RabbitConfig.RK_RENDEZVOUS_ANNULE, Map.of("rendezVousId", 501));
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(disponibiliteRepository.findById(creneau.getId()).orElseThrow().getStatut())
                        .isEqualTo(StatutDisponibilite.LIBRE));
        assertThat(recevoirEvenement().get("type").asText()).isEqualTo("disponibilite.liberee");
    }

    @Test
    void messageIllisible_estRejeteSansBloquerLaFile() throws Exception {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        rabbitTemplate.send(RabbitConfig.EXCHANGE_RENDEZVOUS, RabbitConfig.RK_RENDEZVOUS_CREE,
                new Message("{ pas du json".getBytes(StandardCharsets.UTF_8), props));

        // le message empoisonné est rejeté (pas de boucle de re-livraison) : le message suivant est bien traité
        publierCommeRendezVous(RabbitConfig.RK_RENDEZVOUS_CREE,
                Map.of("rendezVousId", 900, "disponibiliteId", creneau.getId()));
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(disponibiliteRepository.findById(creneau.getId()).orElseThrow().getRendezVousId())
                        .isEqualTo(900L));
    }

    private void publierCommeRendezVous(String routingKey, Map<String, Object> contenu) throws Exception {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setHeader("x-correlation-id", "test-correlation");
        rabbitTemplate.send(RabbitConfig.EXCHANGE_RENDEZVOUS, routingKey,
                new Message(json.writeValueAsBytes(contenu), props));
    }

    private JsonNode recevoirEvenement() throws Exception {
        Message m = rabbitTemplate.receive(QUEUE_OBSERVATEUR, 15_000);
        assertThat(m).as("événement publié sur " + RabbitConfig.EXCHANGE_MEDECINS).isNotNull();
        assertThat(m.getMessageProperties().getAppId()).isEqualTo("medecins-service");
        return json.readTree(m.getBody());
    }
}
