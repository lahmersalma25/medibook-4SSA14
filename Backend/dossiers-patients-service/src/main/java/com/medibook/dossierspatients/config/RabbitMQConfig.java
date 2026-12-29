package com.medibook.dossierspatients.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Topologie RabbitMQ du service : exchanges, queue consommée, DLQ et conversion JSON. */
@Configuration
public class RabbitMQConfig {

    @Value("${medibook.rabbitmq.rendezvous-exchange:medibook.rendezvous.exchange}")
    private String rendezvousExchange;
    @Value("${medibook.rabbitmq.rendezvous-termine-routing-key:rendezvous.termine}")
    private String rendezvousTermineRoutingKey;
    @Value("${medibook.rabbitmq.rendezvous-termine-queue:dossiers-patients.rendezvous-termine.queue}")
    private String rendezvousTermineQueue;
    @Value("${medibook.rabbitmq.dossiers-exchange:medibook.dossiers.exchange}")
    private String dossiersExchange;
    @Value("${medibook.rabbitmq.dead-letter-exchange:dossiers-patients.dlx}")
    private String deadLetterExchange;
    @Value("${medibook.rabbitmq.dead-letter-queue:dossiers-patients.dlq}")
    private String deadLetterQueue;

    /** Exchange de rendezvous-service, déclaré à l'identique pour pouvoir y lier notre queue. */
    @Bean
    TopicExchange rendezvousExchange() {
        return new TopicExchange(rendezvousExchange, true, false);
    }

    /** Exchange où ce service publie ses événements (consommés par analytique-service). */
    @Bean
    TopicExchange dossiersExchange() {
        return new TopicExchange(dossiersExchange, true, false);
    }

    @Bean
    Queue rendezvousTermineQueue() {
        return QueueBuilder.durable(rendezvousTermineQueue)
                .withArgument("x-dead-letter-exchange", deadLetterExchange)
                .withArgument("x-dead-letter-routing-key", rendezvousTermineQueue)
                .build();
    }

    @Bean
    Binding rendezvousTermineBinding() {
        return BindingBuilder.bind(rendezvousTermineQueue()).to(rendezvousExchange()).with(rendezvousTermineRoutingKey);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(deadLetterExchange, true, false);
    }

    @Bean
    Queue deadLetterQueue() {
        return QueueBuilder.durable(deadLetterQueue).build();
    }

    @Bean
    Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(rendezvousTermineQueue);
    }

    /**
     * JSON pour l'envoi et la réception. Le type est déduit du paramètre du listener
     * (indépendant des noms de classes Java des autres services).
     */
    @Bean
    MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(DefaultJackson2JavaTypeMapper.TypePrecedence.INFERRED);
        typeMapper.setTrustedPackages("com.medibook.dossierspatients.events");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
