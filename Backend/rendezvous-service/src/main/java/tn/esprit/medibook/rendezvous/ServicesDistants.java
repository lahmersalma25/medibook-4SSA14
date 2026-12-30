package tn.esprit.medibook.rendezvous;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.*;
import feign.FeignException;
import java.time.Duration;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Component
class ServicesDistants {
    private final UtilisateursApi utilisateurs;
    private final MedecinsApi medecins;
    private final CircuitBreaker comptes = CircuitBreaker.ofDefaults("utilisateurs");
    private final CircuitBreaker creneaux = CircuitBreaker.ofDefaults("medecins");
    private final Retry lecture = Retry.of("lecture", RetryConfig.custom()
            .maxAttempts(2).waitDuration(Duration.ofMillis(150))
            .retryOnException(e -> e instanceof FeignException f && (f.status()<0 || f.status()>=500)).build());

    ServicesDistants(UtilisateursApi utilisateurs, MedecinsApi medecins) {
        this.utilisateurs = utilisateurs;
        this.medecins = medecins;
    }

    private <T> T appeler(CircuitBreaker circuit, Supplier<T> action) {
        try {
            return circuit.executeSupplier(action);
        } catch (FeignException e) {
            if (e.status() == 404) throw new ResponseStatusException(NOT_FOUND);
            if (e.status() == 409 || e.status() == 400) throw new ResponseStatusException(CONFLICT);
            if (e.status() == 403) throw new ResponseStatusException(FORBIDDEN);
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, circuit.getName(), e);
        } catch (io.github.resilience4j.circuitbreaker.CallNotPermittedException e) {
            throw new ResponseStatusException(SERVICE_UNAVAILABLE, circuit.getName(), e);
        }
    }

    Dto.Demande verifier(Dto.Demande d) {
        if (d.patientId() == null) throw new ResponseStatusException(BAD_REQUEST);
        var compte = appeler(comptes, () -> lecture.executeSupplier(() -> utilisateurs.lire(d.patientId())));
        if (!d.patientId().equals(compte.id()) || !compte.actif() || !"PATIENT".equals(compte.role()))
            throw new ResponseStatusException(FORBIDDEN);
        var c = appeler(creneaux, () -> lecture.executeSupplier(() -> medecins.verifier(d.disponibiliteId())));
        if (!d.disponibiliteId().equals(c.disponibiliteId()) || !c.medecinActif() || !c.reservable()
                || !"LIBRE".equals(c.statut()) || d.medecinId()!=null && !d.medecinId().equals(c.medecinId()))
            throw new ResponseStatusException(CONFLICT, "Créneau indisponible");
        return new Dto.Demande(compte.id(), c.medecinId(), c.disponibiliteId(), c.date(),
                c.heureDebut(), c.heureFin(), d.motif());
    }

    Long monProfil() {
        Long id = appeler(creneaux, () -> lecture.executeSupplier(medecins::moi)).id();
        if (id == null) throw new ResponseStatusException(FORBIDDEN);
        return id;
    }

    void reserver(RendezVous r) {
        appeler(creneaux, () -> {
            medecins.changer(r.disponibiliteId, new MedecinsApi.Etat("RESERVEE", r.id));
            return true;
        });
    }

    void liberer(RendezVous r) {
        appeler(creneaux, () -> {
            var actuel = medecins.consulter(r.disponibiliteId);
            if (r.id.equals(actuel.rendezVousId()))
                medecins.changer(r.disponibiliteId, new MedecinsApi.Etat("LIBRE", null));
            return true;
        });
    }
}
