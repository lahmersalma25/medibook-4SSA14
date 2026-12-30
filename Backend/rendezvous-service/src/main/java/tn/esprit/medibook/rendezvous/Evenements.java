package tn.esprit.medibook.rendezvous;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.*;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.*;

@Entity
class Publication {
    @Id String id;
    String cle;
    @Column(length=2000) String contenu;
    LocalDateTime creation;
}

interface Publications extends JpaRepository<Publication,String> {
    java.util.List<Publication> findTop50ByOrderByCreationAsc();
}

@Component
@EnableScheduling
class Evenements {
    static final String EXCHANGE = "medibook.rendezvous.exchange";
    private final Publications file;
    private final RabbitTemplate rabbit;
    private final ObjectMapper json;

    Evenements(Publications file, RabbitTemplate rabbit, ObjectMapper json) {
        this.file = file;
        this.rabbit = rabbit;
        this.json = json;
    }

    @Bean TopicExchange rendezVousExchange() { return new TopicExchange(EXCHANGE); }

    record MessageRdv(String eventId, String type, Long rendezVousId, Long disponibiliteId,
                      Long medecinId, Long patientId, LocalDateTime dateRendezVous,
                      Statut statut, LocalDateTime occurredAt) {}

    void publier(RendezVous r, String action) {
        Publication p = new Publication();
        p.id = UUID.randomUUID().toString();
        p.cle = "rendezvous." + action;
        p.creation = LocalDateTime.now();
        var message = new MessageRdv(p.id, p.cle, r.id, r.disponibiliteId, r.medecinId,
                r.patientId, r.date.atTime(r.heureDebut), r.statut, p.creation);
        p.contenu = json.valueToTree(message).toString();
        file.save(p);
    }

    @Scheduled(fixedDelayString="${rdv.delai:3000}", initialDelay=3000)
    void envoyer() {
        for (Publication p : file.findTop50ByOrderByCreationAsc()) {
            var message = MessageBuilder.withBody(p.contenu.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON).setMessageId(p.id).build();
            rabbit.invoke(operations -> {
                operations.send(EXCHANGE, p.cle, message);
                operations.waitForConfirmsOrDie(5000);
                return true;
            });
            file.delete(p);
        }
    }
}
