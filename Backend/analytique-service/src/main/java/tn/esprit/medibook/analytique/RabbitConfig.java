package tn.esprit.medibook.analytique;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Une seule file, branchée sur les exchanges de rendezvous-service et de dossiers-patients-service. */
@Configuration
class RabbitConfig {

    static final String FILE = "analytique.evenements.queue";
    static final String DLX = "analytique.dlx";
    static final String DLQ = "analytique.dlq";

    @Bean
    Declarables topologie() {
        TopicExchange rendezvous = new TopicExchange("medibook.rendezvous.exchange");
        TopicExchange dossiers = new TopicExchange("medibook.dossiers.exchange");
        DirectExchange rebut = new DirectExchange(DLX);
        Queue file = QueueBuilder.durable(FILE).deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
        Queue echecs = QueueBuilder.durable(DLQ).build();
        return new Declarables(rendezvous, dossiers, rebut, file, echecs,
                BindingBuilder.bind(file).to(rendezvous).with("rendezvous.*"),
                BindingBuilder.bind(file).to(dossiers).with(Evenement.CONSULTATION),
                BindingBuilder.bind(echecs).to(rebut).with(DLQ));
    }
}
