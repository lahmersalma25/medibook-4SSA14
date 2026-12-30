package tn.esprit.medibook.medecins;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.esprit.medibook.medecins.messaging.EvenementPublisher;
import tn.esprit.medibook.medecins.messaging.EvenementSortant;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** RabbitMQ arrêté : la réservation d'un créneau ne doit ni attendre la connexion, ni échouer. */
class EvenementPublisherTest {

    @Test
    void unBrokerInjoignableNeBloquePasLAppelant() {
        CountDownLatch connexionBloquee = new CountDownLatch(1);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        doAnswer(i -> {
            connexionBloquee.await();
            throw new AmqpConnectException(new java.net.ConnectException("Connection refused"));
        }).doNothing().when(rabbit).convertAndSend(anyString(), anyString(), any(Object.class), any(MessagePostProcessor.class));
        EvenementPublisher publisher = new EvenementPublisher(rabbit);

        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            publisher.publier(new EvenementSortant("disponibilite.reservee", Map.of("id", 1)));
            publisher.publier(new EvenementSortant("disponibilite.liberee", Map.of("id", 1)));
        });

        // L'échec du premier envoi est journalisé et n'empêche pas le suivant.
        connexionBloquee.countDown();
        verify(rabbit, timeout(5000)).convertAndSend(anyString(), eq("disponibilite.liberee"), any(Object.class),
                any(MessagePostProcessor.class));
    }
}
