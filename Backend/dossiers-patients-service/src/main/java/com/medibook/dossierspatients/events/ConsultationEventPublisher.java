package com.medibook.dossierspatients.events;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producer RabbitMQ : publie ConsultationAjoutee APRÈS le commit en base
 * (jamais d'événement pour une consultation annulée par un rollback).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConsultationEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${medibook.rabbitmq.dossiers-exchange:medibook.dossiers.exchange}")
    private String dossiersExchange;
    @Value("${medibook.rabbitmq.consultation-ajoutee-routing-key:consultation.ajoutee}")
    private String routingKey;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publier(ConsultationAjouteeEvent event) {
        try {
            rabbitTemplate.convertAndSend(dossiersExchange, routingKey, event, message -> {
                message.getMessageProperties().setMessageId(event.eventId());
                return message;
            });
            log.info("Événement {} publié (consultation {}, eventId={})",
                    routingKey, event.consultationId(), event.eventId());
        } catch (AmqpException ex) {
            // La consultation est déjà enregistrée : l'indisponibilité de RabbitMQ ne l'annule pas
            log.warn("Publication de l'événement {} impossible (consultation {}) : {}",
                    routingKey, event.consultationId(), ex.getMessage());
        }
    }
}
