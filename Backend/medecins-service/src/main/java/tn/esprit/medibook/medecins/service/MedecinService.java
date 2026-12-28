package tn.esprit.medibook.medecins.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.medibook.medecins.client.UtilisateurDto;
import tn.esprit.medibook.medecins.client.UtilisateurVerificationService;
import tn.esprit.medibook.medecins.config.MedibookProperties;
import tn.esprit.medibook.medecins.domain.Medecin;
import tn.esprit.medibook.medecins.domain.Specialite;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;
import tn.esprit.medibook.medecins.dto.MedecinRequest;
import tn.esprit.medibook.medecins.dto.MedecinResponse;
import tn.esprit.medibook.medecins.exception.AccesRefuseException;
import tn.esprit.medibook.medecins.exception.ConflitException;
import tn.esprit.medibook.medecins.exception.RegleMetierException;
import tn.esprit.medibook.medecins.exception.RessourceIntrouvableException;
import tn.esprit.medibook.medecins.mapper.MedecinMapper;
import tn.esprit.medibook.medecins.messaging.EvenementSortant;
import tn.esprit.medibook.medecins.messaging.MedecinEvenement;
import tn.esprit.medibook.medecins.repository.DisponibiliteRepository;
import tn.esprit.medibook.medecins.repository.MedecinRepository;
import tn.esprit.medibook.medecins.security.Roles;
import tn.esprit.medibook.medecins.security.UtilisateurCourant;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

import static tn.esprit.medibook.medecins.repository.MedecinSpecifications.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MedecinService {

    private final MedecinRepository medecinRepository;
    private final DisponibiliteRepository disponibiliteRepository;
    private final SpecialiteService specialiteService;
    private final UtilisateurVerificationService utilisateurVerification;
    private final UtilisateurCourant utilisateurCourant;
    private final ApplicationEventPublisher evenements;
    private final MedibookProperties proprietes;

    /** Cas d'utilisation « Rechercher un praticien ». Les médecins inactifs ne sont visibles que par l'admin. */
    @Transactional(readOnly = true)
    public Page<MedecinResponse> rechercher(String nom, Long specialiteId, String ville, LocalDate disponibleLe,
                                            boolean inclureInactifs, Pageable pageable) {
        Specification<Medecin> spec = Specification.allOf(
                avecSpecialite(), nomContient(nom), specialite(specialiteId), ville(ville), disponibleLe(disponibleLe));
        if (!(inclureInactifs && utilisateurCourant.estAdmin())) {
            spec = spec.and(actifs());
        }
        return medecinRepository.findAll(spec, pageable).map(MedecinMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public MedecinResponse obtenir(Long id) {
        Medecin m = charger(id);
        if (!m.isActif() && !utilisateurCourant.estAdmin() && !estProprietaire(m)) {
            throw new RessourceIntrouvableException("Médecin", id);
        }
        return MedecinMapper.toResponse(m);
    }

    /** Profil du médecin connecté (lien JWT.sub = medecin.utilisateurId). */
    @Transactional(readOnly = true)
    public MedecinResponse profilConnecte() {
        String sub = utilisateurCourant.subject().orElseThrow(() -> new AccesRefuseException("Utilisateur non identifié"));
        return medecinRepository.findByUtilisateurId(sub).map(MedecinMapper::toResponse)
                .orElseThrow(() -> new RessourceIntrouvableException("Profil médecin du compte", sub));
    }

    public MedecinResponse creer(MedecinRequest req) {
        verifierUnicite(req, null);
        Specialite specialite = specialiteService.charger(req.specialiteId());
        verifierCompte(req.utilisateurId());
        Medecin m = new Medecin();
        MedecinMapper.copier(req, specialite, m);
        m.setActif(true);
        m = medecinRepository.save(m);
        publier("medecin.cree", m);
        log.info("Médecin {} créé ({})", m.getId(), m.getEmail());
        return MedecinMapper.toResponse(m);
    }

    /** PUT : remplacement complet. Un médecin peut modifier son propre profil, sauf le compte lié. */
    public MedecinResponse modifier(Long id, MedecinRequest req) {
        Medecin m = charger(id);
        verifierProprietaireOuAdmin(m);
        if (!utilisateurCourant.estAdmin() && !Objects.equals(normaliser(req.utilisateurId()), m.getUtilisateurId())) {
            throw new AccesRefuseException("Seul un administrateur peut changer le compte lié à un médecin");
        }
        verifierUnicite(req, id);
        if (!Objects.equals(normaliser(req.utilisateurId()), m.getUtilisateurId())) {
            verifierCompte(req.utilisateurId());
        }
        MedecinMapper.copier(req, specialiteService.charger(req.specialiteId()), m);
        medecinRepository.flush();
        publier("medecin.modifie", m);
        return MedecinMapper.toResponse(m);
    }

    /** PATCH /statut : un médecin désactivé disparaît de la recherche et ses créneaux ne sont plus réservables. */
    public MedecinResponse changerStatut(Long id, boolean actif) {
        Medecin m = charger(id);
        if (m.isActif() != actif) {
            m.setActif(actif);
            medecinRepository.flush();
            publier(actif ? "medecin.active" : "medecin.desactive", m);
        }
        return MedecinMapper.toResponse(m);
    }

    public void supprimer(Long id) {
        Medecin m = charger(id);
        if (disponibiliteRepository.existsByMedecinIdAndStatutAndDateGreaterThanEqual(id, StatutDisponibilite.RESERVEE,
                LocalDate.now())) {
            throw new ConflitException("Le médecin " + id + " a des rendez-vous à venir : "
                    + "désactivez-le (PATCH /statut) ou annulez d'abord ses rendez-vous");
        }
        publier("medecin.supprime", m);
        medecinRepository.delete(m);
    }

    // ------------------------------------------------------------------ outils

    Medecin charger(Long id) {
        return medecinRepository.findWithSpecialiteById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Médecin", id));
    }

    boolean estProprietaire(Medecin m) {
        return m.getUtilisateurId() != null
                && utilisateurCourant.subject().map(m.getUtilisateurId()::equals).orElse(false);
    }

    void verifierProprietaireOuAdmin(Medecin m) {
        if (!utilisateurCourant.estAdmin() && !estProprietaire(m)) {
            throw new AccesRefuseException("Vous ne pouvez gérer que votre propre profil et vos propres disponibilités");
        }
    }

    private void verifierUnicite(MedecinRequest req, Long idCourant) {
        String email = req.email().trim();
        boolean emailPris = idCourant == null
                ? medecinRepository.existsByEmailIgnoreCase(email)
                : medecinRepository.existsByEmailIgnoreCaseAndIdNot(email, idCourant);
        if (emailPris) {
            throw new ConflitException("Un médecin utilise déjà l'email " + email);
        }
        String utilisateurId = normaliser(req.utilisateurId());
        if (utilisateurId != null) {
            boolean comptePris = idCourant == null
                    ? medecinRepository.existsByUtilisateurId(utilisateurId)
                    : medecinRepository.existsByUtilisateurIdAndIdNot(utilisateurId, idCourant);
            if (comptePris) {
                throw new ConflitException("Le compte " + utilisateurId + " est déjà lié à un autre médecin");
            }
        }
    }

    /** Appel synchrone (OpenFeign) : le compte doit exister, être actif et porter le rôle MEDECIN. */
    private void verifierCompte(String utilisateurId) {
        String id = normaliser(utilisateurId);
        if (id == null || !proprietes.getUtilisateurs().isVerificationActive()) {
            return;
        }
        UtilisateurDto compte = utilisateurVerification.rechercher(id)
                .orElseThrow(() -> new RegleMetierException("Le compte " + id + " n'existe pas dans le service Utilisateurs"));
        if (!compte.estActif()) {
            throw new RegleMetierException("Le compte " + id + " est désactivé");
        }
        if (!compte.aLeRole(Roles.MEDECIN)) {
            throw new RegleMetierException("Le compte " + id + " ne possède pas le rôle MEDECIN");
        }
    }

    private void publier(String type, Medecin m) {
        evenements.publishEvent(new EvenementSortant(type, new MedecinEvenement(type, m.getId(), m.getUtilisateurId(),
                m.getNom(), m.getPrenom(), m.getEmail(), m.getSpecialite().getLibelle(), m.getVille(), m.isActif(),
                Instant.now())));
    }

    private static String normaliser(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
