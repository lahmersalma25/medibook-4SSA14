package tn.esprit.medibook.utilisateurs;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

@Component
public class EvenementPublisher {

    static final String EXCHANGE = "medibook.utilisateurs.exchange";
    private static final Logger log = LoggerFactory.getLogger(EvenementPublisher.class);

    /** Envoi en arrière-plan, dans l'ordre : une panne de RabbitMQ ne ralentit pas l'utilisateur. */
    private final ExecutorService envoi = Executors.newSingleThreadExecutor();
    private final RabbitTemplate rabbit;

    public EvenementPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void compteFerme(Utilisateur u) {
        UtilisateurEvenement evenement = new UtilisateurEvenement(UUID.randomUUID(), u.getId(), u.getKeycloakId(),
                u.getRole(), Instant.now());
        envoi.execute(() -> {
            try {
                rabbit.convertAndSend(EXCHANGE, "utilisateur.ferme", evenement);
            } catch (AmqpException e) {
                log.error("Événement utilisateur.ferme non publié : {}", evenement, e);
            }
        });
    }

    @PreDestroy
    void arreter() {
        envoi.shutdown();
    }

    @Configuration
    static class Config {
        @Bean
        TopicExchange utilisateursExchange() {
            return new TopicExchange(EXCHANGE);
        }

        @Bean
        Jackson2JsonMessageConverter convertisseurJson(ObjectMapper mapper) {
            return new Jackson2JsonMessageConverter(mapper);
        }
    }
}
