package tn.esprit.medibook.medecins.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import tn.esprit.medibook.medecins.config.CorrelationId;
import tn.esprit.medibook.medecins.service.DisponibiliteService;

/**
 * CONSUMER RabbitMQ : synchronise le statut des créneaux avec le cycle de vie des rendez-vous.
 * Traitement idempotent (un message peut être livré plusieurs fois). En cas d'échec répété
 * (3 tentatives), le message part dans la dead-letter queue au lieu d'être perdu ou rejoué à l'infini.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RendezVousEvenementListener {

    private final DisponibiliteService disponibiliteService;

    @RabbitListener(queues = RabbitConfig.QUEUE_RENDEZVOUS)
    public void recevoir(@Payload RendezVousEvenement evenement,
                         @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey,
                         @Header(name = CorrelationId.AMQP_HEADER, required = false) String correlation) {
        if (correlation != null) {
            MDC.put(CorrelationId.MDC_KEY, correlation);
        }
        try {
            log.info("Événement reçu [{}] : rendez-vous {} / créneau {}", routingKey,
                    evenement.rendezVousId(), evenement.disponibiliteId());
            disponibiliteService.appliquerEvenementRendezVous(routingKey, evenement);
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}
