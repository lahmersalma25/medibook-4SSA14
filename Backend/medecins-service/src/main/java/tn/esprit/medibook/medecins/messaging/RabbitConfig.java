package tn.esprit.medibook.medecins.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ du microservice.
 * <pre>
 * PRODUCER : medecins-service --(medecin.*, disponibilite.*)--> [medibook.medecins.exchange (topic)] --> Rendez-vous, Notifications, Analytique
 * CONSUMER : Rendez-vous --(rendezvous.cree / rendezvous.annule)--> [medibook.rendezvous.exchange (topic)]
 *            --> [medecins-service.rendezvous.queue] --> medecins-service
 *            messages en échec après 3 tentatives --> [medibook.medecins.dlx] --> [medecins-service.rendezvous.dlq]
 * </pre>
 * Règle du cours : c'est le consumer qui déclare SA queue ; le producer publie toujours vers un exchange.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE_MEDECINS = "medibook.medecins.exchange";
    public static final String EXCHANGE_RENDEZVOUS = "medibook.rendezvous.exchange";
    public static final String QUEUE_RENDEZVOUS = "medecins-service.rendezvous.queue";
    public static final String DLX = "medibook.medecins.dlx";
    public static final String DLQ_RENDEZVOUS = "medecins-service.rendezvous.dlq";

    public static final String RK_RENDEZVOUS_CREE = "rendezvous.cree";
    public static final String RK_RENDEZVOUS_ANNULE = "rendezvous.annule";

    @Bean
    TopicExchange medecinsExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE_MEDECINS).durable(true).build();
    }

    @Bean
    TopicExchange rendezVousExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE_RENDEZVOUS).durable(true).build();
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(DLX).durable(true).build();
    }

    /**
     * @param deadLetter arguments x-dead-letter-* propres à RabbitMQ ; désactivables pour un broker AMQP
     *                   qui ne les supporte pas (broker embarqué des tests).
     */
    @Bean
    Queue rendezVousQueue(@Value("${medibook.messaging.dead-letter-queue:true}") boolean deadLetter) {
        QueueBuilder builder = QueueBuilder.durable(QUEUE_RENDEZVOUS);
        if (deadLetter) {
            builder.deadLetterExchange(DLX).deadLetterRoutingKey(DLQ_RENDEZVOUS);
        }
        return builder.build();
    }

    @Bean
    Queue rendezVousDeadLetterQueue() {
        return QueueBuilder.durable(DLQ_RENDEZVOUS).build();
    }

    @Bean
    Binding bindingRendezVousCree(Queue rendezVousQueue, TopicExchange rendezVousExchange) {
        return BindingBuilder.bind(rendezVousQueue).to(rendezVousExchange).with(RK_RENDEZVOUS_CREE);
    }

    @Bean
    Binding bindingRendezVousAnnule(Queue rendezVousQueue, TopicExchange rendezVousExchange) {
        return BindingBuilder.bind(rendezVousQueue).to(rendezVousExchange).with(RK_RENDEZVOUS_ANNULE);
    }

    @Bean
    Binding bindingDeadLetter(Queue rendezVousDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(rendezVousDeadLetterQueue).to(deadLetterExchange).with(DLQ_RENDEZVOUS);
    }

    /**
     * Messages en JSON. Le type cible est déduit de la signature du listener (et non de l'en-tête __TypeId__)
     * pour ne pas dépendre des classes Java d'un autre microservice.
     */
    @Bean
    MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
