package tn.esprit.medibook.medecins.messaging;

import io.micrometer.context.ContextExecutorService;
import io.micrometer.context.ContextSnapshotFactory;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.medibook.medecins.config.CorrelationId;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * PRODUCER RabbitMQ.
 * L'envoi a lieu APRÈS le commit : on n'annonce jamais un fait qui aurait été annulé par un rollback.
 * Si le broker est indisponible, l'opération métier reste valide (elle est déjà commitée) : l'erreur est
 * journalisée (amélioration possible : pattern Transactional Outbox pour une livraison garantie).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EvenementPublisher {

    private final RabbitTemplate rabbitTemplate;

    /**
     * Envoi en arrière-plan, dans l'ordre : sans RabbitMQ, la connexion met plusieurs secondes à échouer et
     * l'appelant ne doit pas les attendre. La trace et l'identifiant de corrélation sont conservés.
     */
    private final ExecutorService envoi = ContextExecutorService.wrap(Executors.newSingleThreadExecutor(),
            () -> ContextSnapshotFactory.builder().build().captureAll());

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publier(EvenementSortant evenement) {
        String correlation = MDC.get(CorrelationId.MDC_KEY);
        envoi.execute(() -> envoyer(evenement, correlation));
    }

    private void envoyer(EvenementSortant evenement, String correlation) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_MEDECINS, evenement.routingKey(), evenement.contenu(),
                    message -> {
                        message.getMessageProperties().setMessageId(UUID.randomUUID().toString());
                        message.getMessageProperties().setAppId("medecins-service");
                        if (correlation != null) {
                            message.getMessageProperties().setHeader(CorrelationId.AMQP_HEADER, correlation);
                        }
                        return message;
                    });
            log.info("Événement publié [{}] sur {}", evenement.routingKey(), RabbitConfig.EXCHANGE_MEDECINS);
        } catch (AmqpException e) {
            log.error("Publication de l'événement [{}] impossible (broker indisponible) : {}",
                    evenement.routingKey(), e.getMessage());
        }
    }

    /** À l'arrêt du service, les messages déjà acceptés partent avant la fermeture de la connexion. */
    @PreDestroy
    void arreter() throws InterruptedException {
        envoi.shutdown();
        envoi.awaitTermination(5, TimeUnit.SECONDS);
    }
}
