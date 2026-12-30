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
            if (e.status() == 404) throw new ResponseStatusException(NOT_FOUND, "Élément introuvable dans " + nom(circuit));
            if (e.status() == 409 || e.status() == 400) throw new ResponseStatusException(CONFLICT, "Opération refusée par " + nom(circuit));
            if (e.status() == 403) throw new ResponseStatusException(FORBIDDEN, "Accès refusé par " + nom(circuit));
            throw indisponible(circuit, e);
        } catch (io.github.resilience4j.circuitbreaker.CallNotPermittedException e) {
            throw indisponible(circuit, e);
        }
    }
    private static String nom(CircuitBreaker circuit) {
        return circuit.getName() + "-service";
    }
    private static ResponseStatusException indisponible(CircuitBreaker circuit, Exception cause) {
        return new ResponseStatusException(SERVICE_UNAVAILABLE, nom(circuit) + " est indisponible, réessayez dans quelques instants", cause);
    }

    /** Le patient doit être actif et le créneau libre ; médecin et horaires viennent toujours de medecins-service. */
    Dto.Reservation verifier(Dto.Demande d) {
        if (d.patientId() == null) throw new ResponseStatusException(BAD_REQUEST, "patientId est obligatoire pour un administrateur");
        var compte = appeler(comptes, () -> lecture.executeSupplier(() -> utilisateurs.lire(d.patientId())));
        if (!d.patientId().equals(compte.id()) || !compte.actif() || !"PATIENT".equals(compte.role()))
            throw new ResponseStatusException(FORBIDDEN, "Ce compte n'est pas un patient actif");
        var c = appeler(creneaux, () -> lecture.executeSupplier(() -> medecins.verifier(d.disponibiliteId())));
        if (!d.disponibiliteId().equals(c.disponibiliteId()) || !c.medecinActif() || !c.reservable()
                || !"LIBRE".equals(c.statut()))
            throw new ResponseStatusException(CONFLICT, "Ce créneau n'est plus disponible");
        return new Dto.Reservation(compte.id(), compte.prenom() + " " + compte.nom(), c.medecinId(), c.disponibiliteId(),
                c.date(), c.heureDebut(), c.heureFin());
    }

    Long monProfil() {
        Long id = appeler(creneaux, () -> lecture.executeSupplier(medecins::moi)).id();
        if (id == null) throw new ResponseStatusException(FORBIDDEN, "Aucun profil médecin pour ce compte");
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
