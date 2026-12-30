package tn.esprit.medibook.rendezvous;

import jakarta.persistence.criteria.Predicate;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
class RendezVousService {
    private final RendezVousRepository depot;
    private final ServicesDistants distant;
    private final Evenements evenements;
    private final TransactionTemplate transaction;

    RendezVousService(RendezVousRepository depot, ServicesDistants distant, Evenements evenements,
                      TransactionTemplate transaction) {
        this.transaction = transaction;
        this.evenements = evenements;
        this.distant = distant;
        this.depot = depot;
    }

    record Filtre(Long patientId, Long medecinId, Statut statut, LocalDate date, LocalDate du, LocalDate au) {}

    RendezVous lire(Long id) {
        return depot.findById(id).orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Rendez-vous " + id + " introuvable"));
    }

    /** Filtres et pagination sont faits par PostgreSQL, grâce aux index sur patient_id et medecin_id. */
    Page<RendezVous> liste(Filtre f, int page, int taille) {
        Specification<RendezVous> criteres = (r, requete, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (f.patientId() != null) p.add(cb.equal(r.get("patientId"), f.patientId()));
            if (f.medecinId() != null) p.add(cb.equal(r.get("medecinId"), f.medecinId()));
            if (f.statut() != null) p.add(cb.equal(r.get("statut"), f.statut()));
            if (f.date() != null) p.add(cb.equal(r.get("date"), f.date()));
            if (f.du() != null) p.add(cb.greaterThanOrEqualTo(r.get("date"), f.du()));
            if (f.au() != null) p.add(cb.lessThanOrEqualTo(r.get("date"), f.au()));
            return cb.and(p.toArray(Predicate[]::new));
        };
        return depot.findAll(criteres, PageRequest.of(page, taille, Sort.by("date", "heureDebut", "id")));
    }

    RendezVous creer(Dto.Demande demande) {
        Dto.Reservation d = distant.verifier(demande);
        if (!d.date().atTime(d.heureDebut()).isAfter(LocalDateTime.now()))
            throw new ResponseStatusException(BAD_REQUEST, "Ce créneau est déjà passé");
        if (depot.existsByDisponibiliteIdAndStatutIn(d.disponibiliteId(), Statut.ACTIFS))
            throw new ResponseStatusException(CONFLICT, "Créneau déjà pris");
        RendezVous r = new RendezVous();
        r.patientId = d.patientId();
        r.patientNom = d.patientNom();
        r.medecinId = d.medecinId();
        r.disponibiliteId = d.disponibiliteId();
        r.date = d.date();
        r.heureDebut = d.heureDebut();
        r.heureFin = d.heureFin();
        r.motif = demande.motif();
        // L'index unique de PostgreSQL refuse la seconde de deux demandes simultanées (409).
        depot.saveAndFlush(r);
        try {
            distant.reserver(r);
        } catch (ResponseStatusException erreur) {
            // Compensation : après un délai dépassé, le créneau a pu être réservé quand même.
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
        if (!r.statut.estActif()) throw new ResponseStatusException(CONFLICT, "Un rendez-vous " + r.statut + " n'est plus modifiable");
        if (!r.version.equals(d.version())) throw new ResponseStatusException(CONFLICT, "Rendez-vous modifié entre-temps, rechargez-le");
        r.motif = d.motif();
        return depot.saveAndFlush(r);
    }

    synchronized RendezVous changer(Long id, Statut statut) {
        RendezVous r = lire(id);
        if (!r.statut.peutDevenir(statut))
            throw new ResponseStatusException(CONFLICT, "Transition impossible : " + r.statut + " vers " + statut);
        if (statut == Statut.TERMINE && r.date.atTime(r.heureDebut).isAfter(LocalDateTime.now()))
            throw new ResponseStatusException(CONFLICT, "Ce rendez-vous n'a pas encore commencé");
        if (statut == Statut.REFUSE || statut == Statut.ANNULE) distant.liberer(r);
        r.statut = statut;
        return enregistrer(r, switch (statut) {
            case TERMINE -> "termine";
            case CONFIRME -> "confirme";
            default -> "annule"; // refus ou annulation : le créneau redevient libre
        });
    }

    /** Le statut et l'événement à publier sont enregistrés ensemble ; les appels réseau restent hors transaction. */
    private RendezVous enregistrer(RendezVous r, String action) {
        return transaction.execute(t -> {
            RendezVous enregistre = depot.saveAndFlush(r);
            evenements.publier(enregistre, action);
            return enregistre;
        });
    }

    synchronized void annulerSiActif(Long id, boolean liberer) {
        depot.findById(id).filter(r -> r.statut.estActif()).ifPresent(r -> {
            if (liberer) distant.liberer(r);
            r.statut = Statut.ANNULE;
            enregistrer(r, "annule");
        });
    }

    /** Compte fermé : ses rendez-vous à venir sont annulés, les passés restent dans l'historique. */
    void annulerCeuxDuPatient(Long patientId) {
        depot.findByPatientIdAndStatutInAndDateGreaterThanEqual(patientId, Statut.ACTIFS, LocalDate.now()).stream()
                .filter(r -> r.date.atTime(r.heureDebut).isAfter(LocalDateTime.now()))
                .forEach(r -> annulerSiActif(r.id, true));
    }

    synchronized void supprimer(Long id) {
        RendezVous r = lire(id);
        if (r.statut.estActif()) throw new ResponseStatusException(CONFLICT, "Annulez le rendez-vous avant de le supprimer");
        depot.delete(r);
    }
}
