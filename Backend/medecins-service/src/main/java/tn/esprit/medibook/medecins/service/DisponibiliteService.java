package tn.esprit.medibook.medecins.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.medibook.medecins.config.MedibookProperties;
import tn.esprit.medibook.medecins.domain.Disponibilite;
import tn.esprit.medibook.medecins.domain.Medecin;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;
import tn.esprit.medibook.medecins.dto.*;
import tn.esprit.medibook.medecins.exception.AccesRefuseException;
import tn.esprit.medibook.medecins.exception.ConflitException;
import tn.esprit.medibook.medecins.exception.RegleMetierException;
import tn.esprit.medibook.medecins.exception.RessourceIntrouvableException;
import tn.esprit.medibook.medecins.mapper.MedecinMapper;
import tn.esprit.medibook.medecins.messaging.DisponibiliteEvenement;
import tn.esprit.medibook.medecins.messaging.EvenementSortant;
import tn.esprit.medibook.medecins.messaging.RendezVousEvenement;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.security.UtilisateurCourant;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static tn.esprit.medibook.medecins.domain.StatutDisponibilite.*;

/**
 * Gestion des créneaux (cas d'utilisation « Gérer disponibilités » et « Consulter disponibilités »)
 * et point d'intégration avec le microservice Rendez-vous (synchrone et asynchrone).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class DisponibiliteService {

    private final DisponibiliteRepository disponibiliteRepository;
    private final MedecinService medecinService;
    private final UtilisateurCourant utilisateurCourant;
    private final ApplicationEventPublisher evenements;
    private final MedibookProperties proprietes;
    private final Clock clock;

    // ------------------------------------------------------------------ consultation

    @Transactional(readOnly = true)
    public List<DisponibiliteResponse> lister(Long medecinId, LocalDate date, LocalDate du, LocalDate au,
                                              StatutDisponibilite statut) {
        Medecin medecin = medecinService.charger(medecinId);
        if (!medecin.isActif() && !utilisateurCourant.estAdmin() && !medecinService.estProprietaire(medecin)) {
            throw new RessourceIntrouvableException("Médecin", medecinId);
        }
        LocalDate debut = date != null ? date : (du != null ? du : aujourdhui());
        LocalDate fin = date != null ? date : (au != null ? au : debut.plusDays(30));
        verifierPeriode(debut, fin);
        boolean voitLesRendezVous = peutVoirLesRendezVous(medecin);
        return disponibiliteRepository.rechercher(medecinId, debut, fin, statut).stream()
                .map(d -> vue(d, voitLesRendezVous)).toList();
    }

    @Transactional(readOnly = true)
    public DisponibiliteResponse obtenir(Long id) {
        Disponibilite d = charger(id);
        return vue(d, peutVoirLesRendezVous(d.getMedecin()));
    }

    /**
     * Minimisation des données : l'identifiant du rendez-vous qui occupe un créneau ne concerne que le médecin
     * propriétaire, l'administrateur et le service Rendez-vous ; un patient voit seulement que le créneau est pris.
     */
    private boolean peutVoirLesRendezVous(Medecin medecin) {
        return utilisateurCourant.estAdmin() || utilisateurCourant.estService() || medecinService.estProprietaire(medecin);
    }

    private static DisponibiliteResponse vue(Disponibilite d, boolean complete) {
        DisponibiliteResponse r = MedecinMapper.toResponse(d);
        return complete ? r : new DisponibiliteResponse(r.id(), r.medecinId(), r.date(), r.heureDebut(), r.heureFin(),
                r.statut(), null, null);
    }

    /** Appelé par Rendez-vous (OpenFeign) avant d'enregistrer une réservation. */
    @Transactional(readOnly = true)
    public VerificationDisponibiliteResponse verifier(Long id) {
        return MedecinMapper.toVerification(charger(id));
    }

    // ------------------------------------------------------------------ gestion par le médecin

    public DisponibiliteResponse creer(Long medecinId, DisponibiliteRequest req) {
        Medecin medecin = medecinGerable(medecinId);
        verifierHoraire(req.date(), req.heureDebut(), req.heureFin());
        verifierAucunChevauchement(medecinId, req.date(), req.heureDebut(), req.heureFin(), null);
        Disponibilite d = Disponibilite.builder().medecin(medecin).date(req.date())
                .heureDebut(req.heureDebut()).heureFin(req.heureFin()).motif(req.motif()).statut(LIBRE).build();
        return MedecinMapper.toResponse(disponibiliteRepository.save(d));
    }

    /**
     * Génère un planning : la plage [heureDebut, heureFin[ de chaque jour retenu est découpée en créneaux
     * de dureeMinutes. Les créneaux qui chevauchent un créneau existant sont ignorés.
     */
    public List<DisponibiliteResponse> creerLot(Long medecinId, CreneauxLotRequest req) {
        Medecin medecin = medecinGerable(medecinId);
        verifierPeriode(req.du(), req.au());
        if (!req.heureFin().isAfter(req.heureDebut())) {
            throw new RegleMetierException("heureFin doit être postérieure à heureDebut");
        }
        int duree = req.dureeMinutes() != null ? req.dureeMinutes() : medecin.getDureeConsultationMinutes();
        List<Disponibilite> nouveaux = new ArrayList<>();
        for (LocalDate jour = req.du(); !jour.isAfter(req.au()); jour = jour.plusDays(1)) {
            if (req.joursSemaine() != null && !req.joursSemaine().isEmpty() && !req.joursSemaine().contains(jour.getDayOfWeek())) {
                continue;
            }
            List<Disponibilite> existants = disponibiliteRepository.findByMedecinIdAndDate(medecinId, jour);
            LocalTime debut = req.heureDebut();
            while (!debut.plusMinutes(duree).isAfter(req.heureFin()) && debut.plusMinutes(duree).isAfter(debut)) {
                LocalTime fin = debut.plusMinutes(duree);
                final LocalDate j = jour;
                final LocalTime dDebut = debut;
                boolean libre = existants.stream().noneMatch(e -> e.chevauche(j, dDebut, fin));
                if (libre && !LocalDateTime.of(jour, debut).isBefore(maintenant())) {
                    nouveaux.add(Disponibilite.builder().medecin(medecin).date(jour)
                            .heureDebut(debut).heureFin(fin).statut(LIBRE).build());
                }
                debut = fin;
            }
            if (nouveaux.size() > proprietes.getDisponibilites().getCreneauxMaxParLot()) {
                throw new RegleMetierException("Un lot ne peut pas dépasser "
                        + proprietes.getDisponibilites().getCreneauxMaxParLot() + " créneaux");
            }
        }
        if (nouveaux.isEmpty()) {
            throw new ConflitException("Aucun créneau créé : la période est déjà couverte ou entièrement passée");
        }
        return disponibiliteRepository.saveAll(nouveaux).stream().map(MedecinMapper::toResponse).toList();
    }

    /** PUT : modification des horaires d'un créneau non réservé. */
    public DisponibiliteResponse modifier(Long id, DisponibiliteRequest req) {
        Disponibilite d = charger(id);
        medecinService.verifierProprietaireOuAdmin(d.getMedecin());
        if (d.getStatut() == RESERVEE) {
            throw new ConflitException("Le créneau " + id + " est réservé : bloquez-le plutôt que de le modifier");
        }
        verifierHoraire(req.date(), req.heureDebut(), req.heureFin());
        verifierAucunChevauchement(d.getMedecin().getId(), req.date(), req.heureDebut(), req.heureFin(), id);
        d.setDate(req.date());
        d.setHeureDebut(req.heureDebut());
        d.setHeureFin(req.heureFin());
        d.setMotif(req.motif());
        disponibiliteRepository.flush();
        return MedecinMapper.toResponse(d);
    }

    public void supprimer(Long id) {
        Disponibilite d = charger(id);
        medecinService.verifierProprietaireOuAdmin(d.getMedecin());
        if (d.getStatut() == RESERVEE) {
            throw new ConflitException("Le créneau " + id + " est réservé (rendez-vous " + d.getRendezVousId()
                    + ") : il ne peut pas être supprimé");
        }
        disponibiliteRepository.delete(d);
    }

    // ------------------------------------------------------------------ changement de statut

    /**
     * PATCH /api/disponibilites/{id}/statut. Les transitions autorisées dépendent du rôle :
     * réserver / libérer un créneau réservé = Rendez-vous (rôle SERVICE) ou ADMIN ;
     * bloquer / débloquer = médecin propriétaire ou ADMIN.
     */
    public DisponibiliteResponse changerStatut(Long id, ChangementStatutRequest req) {
        Disponibilite d = charger(id);
        switch (req.statut()) {
            case RESERVEE -> reserver(d, req.rendezVousId());
            case LIBRE -> liberer(d);
            case BLOQUEE -> bloquer(d, req.motif());
        }
        disponibiliteRepository.flush(); // déclenche le contrôle du verrou optimiste dans la transaction
        return MedecinMapper.toResponse(d);
    }

    private void reserver(Disponibilite d, Long rendezVousId) {
        exigerServiceOuAdmin("réserver un créneau");
        if (rendezVousId == null) {
            throw new RegleMetierException("rendezVousId est obligatoire pour réserver un créneau");
        }
        if (d.getStatut() == RESERVEE && rendezVousId.equals(d.getRendezVousId())) {
            return; // idempotent : même réservation rejouée
        }
        if (d.getStatut() != LIBRE) {
            throw new ConflitException("Le créneau " + d.getId() + " n'est pas disponible (statut " + d.getStatut() + ")");
        }
        if (!d.getMedecin().isActif()) {
            throw new ConflitException("Le médecin " + d.getMedecin().getId() + " n'accepte plus de rendez-vous");
        }
        if (LocalDateTime.of(d.getDate(), d.getHeureDebut()).isBefore(maintenant())) {
            throw new RegleMetierException("Le créneau " + d.getId() + " est déjà passé");
        }
        d.setStatut(RESERVEE);
        d.setRendezVousId(rendezVousId);
        publier("disponibilite.reservee", d, rendezVousId);
    }

    private void liberer(Disponibilite d) {
        switch (d.getStatut()) {
            case LIBRE -> { /* idempotent */ }
            case RESERVEE -> {
                exigerServiceOuAdmin("libérer un créneau réservé");
                Long rdv = d.getRendezVousId();
                d.setStatut(LIBRE);
                d.setRendezVousId(null);
                publier("disponibilite.liberee", d, rdv);
            }
            case BLOQUEE -> {
                medecinService.verifierProprietaireOuAdmin(d.getMedecin());
                d.setStatut(LIBRE);
                d.setMotif(null);
                publier("disponibilite.liberee", d, null);
            }
        }
    }

    private void bloquer(Disponibilite d, String motif) {
        medecinService.verifierProprietaireOuAdmin(d.getMedecin());
        if (d.getStatut() == BLOQUEE) {
            return;
        }
        Long rdvAnnule = d.getRendezVousId();
        boolean etaitReserve = d.getStatut() == RESERVEE;
        d.setStatut(BLOQUEE);
        d.setRendezVousId(null);
        d.setMotif(motif);
        if (etaitReserve) {
            // Le RDV existant doit être annulé par Rendez-vous et le patient prévenu par Notifications.
            publier("disponibilite.annulee", d, rdvAnnule);
        }
    }

    // ------------------------------------------------------------------ événements reçus de Rendez-vous

    /** Traitement idempotent des événements rendezvous.cree / rendezvous.annule (consumer RabbitMQ). */
    public void appliquerEvenementRendezVous(String routingKey, RendezVousEvenement e) {
        String type = (routingKey != null ? routingKey : String.valueOf(e.type())).toLowerCase(Locale.ROOT);
        if (type.endsWith("annule")) {
            List<Disponibilite> creneaux = e.disponibiliteId() != null
                    ? disponibiliteRepository.findById(e.disponibiliteId()).map(List::of).orElse(List.of())
                    : disponibiliteRepository.findByRendezVousId(e.rendezVousId());
            creneaux.stream()
                    .filter(d -> d.getStatut() == RESERVEE && Objects.equals(d.getRendezVousId(), e.rendezVousId()))
                    .forEach(d -> {
                        d.setStatut(LIBRE);
                        d.setRendezVousId(null);
                        publier("disponibilite.liberee", d, e.rendezVousId());
                        log.info("Créneau {} libéré suite à l'annulation du rendez-vous {}", d.getId(), e.rendezVousId());
                    });
        } else if (type.endsWith("cree")) {
            if (e.disponibiliteId() == null) {
                log.warn("Événement {} sans disponibiliteId ignoré", routingKey);
                return;
            }
            disponibiliteRepository.findById(e.disponibiliteId()).ifPresentOrElse(d -> {
                if (d.getStatut() == LIBRE) {
                    d.setStatut(RESERVEE);
                    d.setRendezVousId(e.rendezVousId());
                    publier("disponibilite.reservee", d, e.rendezVousId());
                } else if (!(d.getStatut() == RESERVEE && Objects.equals(d.getRendezVousId(), e.rendezVousId()))) {
                    log.warn("Conflit : le rendez-vous {} vise le créneau {} déjà {}", e.rendezVousId(), d.getId(), d.getStatut());
                    publier("disponibilite.conflit", d, e.rendezVousId());
                }
            }, () -> log.warn("Événement {} : créneau {} inexistant", routingKey, e.disponibiliteId()));
        } else {
            log.debug("Événement {} ignoré", routingKey);
        }
    }

    // ------------------------------------------------------------------ outils

    private Disponibilite charger(Long id) {
        return disponibiliteRepository.findWithMedecinById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Disponibilité", id));
    }

    private Medecin medecinGerable(Long medecinId) {
        Medecin medecin = medecinService.charger(medecinId);
        medecinService.verifierProprietaireOuAdmin(medecin);
        if (!medecin.isActif()) {
            throw new ConflitException("Le médecin " + medecinId + " est désactivé : impossible d'ajouter des créneaux");
        }
        return medecin;
    }

    private void verifierHoraire(LocalDate date, LocalTime debut, LocalTime fin) {
        if (!fin.isAfter(debut)) {
            throw new RegleMetierException("heureFin doit être postérieure à heureDebut");
        }
        if (ChronoUnit.MINUTES.between(debut, fin) < 5) {
            throw new RegleMetierException("Un créneau dure au moins 5 minutes");
        }
        if (LocalDateTime.of(date, debut).isBefore(maintenant())) {
            throw new RegleMetierException("Impossible de créer un créneau dans le passé");
        }
    }

    private void verifierPeriode(LocalDate du, LocalDate au) {
        if (au.isBefore(du)) {
            throw new RegleMetierException("La date de fin de période précède la date de début");
        }
        int max = proprietes.getDisponibilites().getPeriodeMaxJours();
        if (ChronoUnit.DAYS.between(du, au) > max) {
            throw new RegleMetierException("La période demandée ne peut pas dépasser " + max + " jours");
        }
    }

    private void verifierAucunChevauchement(Long medecinId, LocalDate date, LocalTime debut, LocalTime fin, Long idExclu) {
        disponibiliteRepository.findByMedecinIdAndDate(medecinId, date).stream()
                .filter(d -> !d.getId().equals(idExclu))
                .filter(d -> d.chevauche(date, debut, fin))
                .findFirst()
                .ifPresent(d -> {
                    throw new ConflitException("Ce créneau chevauche le créneau " + d.getId() + " ("
                            + d.getHeureDebut() + "-" + d.getHeureFin() + ")");
                });
    }

    private void exigerServiceOuAdmin(String action) {
        if (!utilisateurCourant.estService() && !utilisateurCourant.estAdmin()) {
            throw new AccesRefuseException("Seul le service Rendez-vous (ou un administrateur) peut " + action);
        }
    }

    private void publier(String type, Disponibilite d, Long rendezVousId) {
        evenements.publishEvent(new EvenementSortant(type, new DisponibiliteEvenement(type, d.getId(),
                d.getMedecin().getId(), d.getDate(), d.getHeureDebut(), d.getHeureFin(), d.getStatut().name(),
                rendezVousId, d.getMotif(), Instant.now(clock))));
    }

    private LocalDate aujourdhui() {
        return LocalDate.now(clock);
    }

    private LocalDateTime maintenant() {
        return LocalDateTime.now(clock);
    }
}
