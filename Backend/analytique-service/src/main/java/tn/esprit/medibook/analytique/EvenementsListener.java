package tn.esprit.medibook.analytique;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import tn.esprit.medibook.analytique.Indicateurs.Statut;

/** Consommateur RabbitMQ : les autres services publient sans connaître ni attendre l'analytique. */
@Component
class EvenementsListener {

    static final String FILE_RENDEZVOUS = "analytique.rendezvous.queue";
    static final String FILE_CONSULTATIONS = "analytique.consultation-ajoutee.queue";
    static final String DLX = "analytique.dlx";
    static final String DLQ = "analytique.dlq";

    /** Le patientId du message n'est volontairement pas lu : l'analytique ne garde aucune donnée de patient. */
    record RendezVousEvenement(Long rendezVousId, Long medecinId, LocalDateTime dateRendezVous, Statut statut,
                               LocalDateTime occurredAt) {}

    record ConsultationEvenement(Long consultationId, Long medecinId, LocalDateTime dateConsultation, boolean avecRendezVous) {}

    private final IndicateursRepository depot;

    EvenementsListener(IndicateursRepository depot) {
        this.depot = depot;
    }

    @RabbitListener(queues = FILE_RENDEZVOUS)
    void rendezVous(RendezVousEvenement e) {
        exiger(e.rendezVousId(), e.medecinId(), e.dateRendezVous(), e.statut(), e.occurredAt());
        depot.projeterRendezVous(e.rendezVousId(), e.medecinId(), e.dateRendezVous(), e.statut(), e.occurredAt());
    }

    @RabbitListener(queues = FILE_CONSULTATIONS)
    void consultation(ConsultationEvenement e) {
        exiger(e.consultationId(), e.medecinId(), e.dateConsultation());
        depot.projeterConsultation(e.consultationId(), e.medecinId(), e.dateConsultation().toLocalDate(), e.avecRendezVous());
    }

    /** Un message incomplet ne le sera pas plus au prochain essai : il part directement dans la DLQ. */
    private static void exiger(Object... champs) {
        for (Object champ : champs) {
            if (champ == null) {
                throw new AmqpRejectAndDontRequeueException("Événement incomplet");
            }
        }
    }

    @Configuration
    static class Topologie {

        @Bean
        Declarables files() {
            TopicExchange rendezVous = new TopicExchange("medibook.rendezvous.exchange");
            TopicExchange dossiers = new TopicExchange("medibook.dossiers.exchange");
            DirectExchange dlx = new DirectExchange(DLX);
            Queue dlq = new Queue(DLQ);
            Queue fileRendezVous = file(FILE_RENDEZVOUS);
            Queue fileConsultations = file(FILE_CONSULTATIONS);
            return new Declarables(rendezVous, dossiers, dlx, dlq, fileRendezVous, fileConsultations,
                    BindingBuilder.bind(fileRendezVous).to(rendezVous).with("rendezvous.*"),
                    BindingBuilder.bind(fileConsultations).to(dossiers).with("consultation.ajoutee"),
                    BindingBuilder.bind(dlq).to(dlx).with(DLQ));
        }

        private static Queue file(String nom) {
            return QueueBuilder.durable(nom).deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
        }

        /** Le type cible vient de la méthode qui écoute, pas de la classe Java de l'émetteur. */
        @Bean
        Jackson2JsonMessageConverter convertisseurJson(ObjectMapper mapper) {
            Jackson2JsonMessageConverter json = new Jackson2JsonMessageConverter(mapper);
            json.setAlwaysConvertToInferredType(true);
            return json;
        }
    }
}
