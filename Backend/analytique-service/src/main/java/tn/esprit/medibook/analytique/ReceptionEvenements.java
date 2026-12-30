package tn.esprit.medibook.analytique;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Set;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Reçoit les messages et n'en garde que les champs utiles : l'identifiant du patient n'est jamais enregistré. */
@Component
class ReceptionEvenements {

    private static final Set<String> RENDEZVOUS = Set.of(Evenement.RDV_CREE, Evenement.RDV_ANNULE, Evenement.RDV_TERMINE);

    private final ObjectMapper json;
    private final EvenementRepository depot;

    ReceptionEvenements(ObjectMapper json, EvenementRepository depot) {
        this.json = json;
        this.depot = depot;
    }

    @RabbitListener(queues = RabbitConfig.FILE)
    void recevoir(Message message) {
        String type = message.getMessageProperties().getReceivedRoutingKey();
        boolean rendezVous = RENDEZVOUS.contains(type);
        if (!rendezVous && !Evenement.CONSULTATION.equals(type)) return;
        Evenement evenement;
        try {
            JsonNode corps = json.readTree(message.getBody());
            evenement = new Evenement(texte(corps, "eventId"), type,
                    nombre(corps, rendezVous ? "rendezVousId" : "consultationId"), nombre(corps, "medecinId"),
                    LocalDateTime.parse(texte(corps, rendezVous ? "dateRendezVous" : "dateConsultation")),
                    LocalDateTime.parse(texte(corps, "occurredAt")));
        } catch (IOException | IllegalArgumentException | DateTimeParseException e) {
            // message illisible : le relire ne changera rien, il part directement dans la DLQ
            throw new AmqpRejectAndDontRequeueException("Message invalide (" + type + ")", e);
        }
        // l'eventId est la clé : un doublon réécrit la même ligne et n'est donc pas compté deux fois
        depot.save(evenement);
    }

    private static String texte(JsonNode corps, String champ) {
        String valeur = corps == null ? null : corps.path(champ).asText(null);
        if (valeur == null || valeur.isBlank()) throw new IllegalArgumentException(champ + " manquant");
        return valeur;
    }

    private static Long nombre(JsonNode corps, String champ) {
        if (!corps.path(champ).canConvertToLong()) throw new IllegalArgumentException(champ + " manquant");
        return corps.path(champ).longValue();
    }
}
