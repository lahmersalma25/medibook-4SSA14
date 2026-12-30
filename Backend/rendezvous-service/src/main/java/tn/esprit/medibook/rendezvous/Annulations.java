package tn.esprit.medibook.rendezvous;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.LocalDateTime;
import org.springframework.amqp.rabbit.annotation.*;
import org.springframework.stereotype.Component;

@Component
class Annulations {
    private final ObjectMapper json;
    private final RendezVousService service;
    private final RendezVousRepository depot;

    Annulations(ObjectMapper json, RendezVousService service, RendezVousRepository depot) {
        this.json = json;
        this.service = service;
        this.depot = depot;
    }

    @RabbitListener(bindings=@QueueBinding(value=@Queue(value="rendezvous.disponibilites", durable="true"),
            exchange=@Exchange(value="medibook.medecins.exchange", type="topic"),
            key={"disponibilite.annulee","disponibilite.conflit"}))
    void indisponible(org.springframework.amqp.core.Message message) throws IOException {
        var evt = json.readTree(message.getBody());
        long id = evt.path("rendezVousId").asLong();
        depot.findById(id).filter(r -> r.disponibiliteId.equals(evt.path("disponibiliteId").asLong(r.disponibiliteId)))
                .ifPresent(r -> service.annulerSiActif(r.id, false));
    }

    @RabbitListener(bindings=@QueueBinding(value=@Queue(value="rendezvous.utilisateur-ferme", durable="true"),
            exchange=@Exchange(value="medibook.utilisateurs.exchange", type="topic"), key="utilisateur.ferme"))
    void fermeture(org.springframework.amqp.core.Message message) throws IOException {
        var evt = json.readTree(message.getBody());
        if (!"PATIENT".equals(evt.path("role").asText())) return;
        long patient = evt.path("utilisateurId").asLong();
        depot.findAll().stream().filter(r -> r.patientId.equals(patient))
                .filter(r -> r.date.atTime(r.heureDebut).isAfter(LocalDateTime.now()))
                .forEach(r -> service.annulerSiActif(r.id, true));
    }
}
