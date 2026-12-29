package com.medibook.dossierspatients.events;

import com.medibook.dossierspatients.services.SuiviRendezVousService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Consumer RabbitMQ : rendez-vous terminés publiés par rendezvous-service. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RendezVousTermineConsumer {

    private final SuiviRendezVousService suiviService;

    @RabbitListener(queues = "${medibook.rabbitmq.rendezvous-termine-queue:dossiers-patients.rendezvous-termine.queue}")
    public void onRendezVousTermine(RendezVousTermineEvent event) {
        log.info("Événement reçu : rendez-vous {} terminé (eventId={})",
                event != null ? event.rendezVousId() : null, event != null ? event.eventId() : null);
        suiviService.traiterRendezVousTermine(event);
    }
}
