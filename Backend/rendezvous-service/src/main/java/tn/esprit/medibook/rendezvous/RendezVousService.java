package tn.esprit.medibook.rendezvous;

import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@Service
class RendezVousService {
    private final RendezVousRepository depot;

    private final ServicesDistants distant;

    private final Evenements evenements;

    RendezVousService(RendezVousRepository depot, ServicesDistants distant, Evenements evenements) {
        this.evenements = evenements;
        this.distant = distant;
        this.depot = depot;
    }

    RendezVous lire(Long id) {
        return depot.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }

    List<RendezVous> liste(Long patient, Long medecin, Statut statut, LocalDate date, int page, int taille) {
        if (page < 0 || taille < 1 || taille > 100) throw new ResponseStatusException(BAD_REQUEST);
        return depot.findAll().stream()
                .filter(r -> patient == null || patient.equals(r.patientId))
                .filter(r -> medecin == null || medecin.equals(r.medecinId))
                .filter(r -> statut == null || statut == r.statut)
                .filter(r -> date == null || date.equals(r.date))
                .sorted(Comparator.comparing(r -> r.id))
                .skip((long) page * taille).limit(taille).toList();
    }

    RendezVous creer(Dto.Demande demande) {
        Dto.Demande d = distant.verifier(demande);
        if (d.patientId() == null || d.medecinId() == null || d.date() == null ||
                d.heureDebut() == null || d.heureFin() == null || !d.heureFin().isAfter(d.heureDebut())
                || !d.date().atTime(d.heureDebut()).isAfter(LocalDateTime.now()))
            throw new ResponseStatusException(BAD_REQUEST, "Patient, médecin ou horaires invalides");
        if (depot.findAll().stream().anyMatch(r -> r.disponibiliteId.equals(d.disponibiliteId()) && r.statut.estActif()))
            throw new ResponseStatusException(CONFLICT, "Créneau déjà pris");
        RendezVous r = new RendezVous();
        r.patientId = d.patientId();
        r.medecinId = d.medecinId();
        r.disponibiliteId = d.disponibiliteId();
        r.date = d.date();
        r.heureDebut = d.heureDebut();
        r.heureFin = d.heureFin();
        r.motif = d.motif();
        depot.saveAndFlush(r);
        try {
            distant.reserver(r);
        } catch (ResponseStatusException erreur) {
            try {
                if (erreur.getStatusCode().value() == 503) distant.liberer(r);
            } catch (ResponseStatusException compensation) {
                erreur.addSuppressed(compensation);
            }
            depot.delete(r);
            throw erreur;
        }
        evenements.publier(r, "cree");
        return r;
    }

    synchronized RendezVous modifier(Long id, Dto.Modification d) {
        RendezVous r = lire(id);
        if (!r.statut.estActif() || !r.version.equals(d.version())) throw new ResponseStatusException(CONFLICT);
        r.motif = d.motif();
        return depot.saveAndFlush(r);
    }

    synchronized RendezVous changer(Long id, Statut statut) {
        RendezVous r = lire(id);
        if (!r.statut.peutDevenir(statut) || (statut == Statut.TERMINE && r.date.atTime(r.heureDebut).isAfter(LocalDateTime.now())))
            throw new ResponseStatusException(CONFLICT, "Transition impossible");
        if (statut == Statut.REFUSE || statut == Statut.ANNULE) distant.liberer(r);
        r.statut = statut;
        RendezVous resultat = depot.saveAndFlush(r);
        if (statut == Statut.TERMINE) evenements.publier(resultat, "termine");
        if (statut == Statut.REFUSE || statut == Statut.ANNULE) evenements.publier(resultat, "annule");
        return resultat;
    }

    synchronized void annulerSiActif(Long id, boolean liberer) {
        depot.findById(id).filter(r -> r.statut.estActif()).ifPresent(r -> {
            if (liberer) distant.liberer(r);
            r.statut = Statut.ANNULE;
            evenements.publier(depot.saveAndFlush(r), "annule");
        });
    }

    synchronized void supprimer(Long id) {
        RendezVous r = lire(id);
        if (r.statut.estActif()) throw new ResponseStatusException(CONFLICT, "Annuler avant suppression");
        depot.delete(r);
    }
}
