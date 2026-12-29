package tn.esprit.medibook.utilisateurs;

import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Garde la base PostgreSQL et Keycloak cohérents.
 * Aucune transaction n'est ouverte pendant les appels HTTP vers Keycloak.
 */
@Service
public class UtilisateurService {

    private final UtilisateurRepository repository;
    private final KeycloakClient keycloak;
    private final EvenementPublisher evenements;

    public UtilisateurService(UtilisateurRepository repository, KeycloakClient keycloak,
                              EvenementPublisher evenements) {
        this.repository = repository;
        this.keycloak = keycloak;
        this.evenements = evenements;
    }

    /** L'inscription publique crée toujours un PATIENT : personne ne peut se donner un autre rôle. */
    public Utilisateur inscrire(Dto.Inscription i) {
        return creer(new Dto.Creation(i.nom(), i.prenom(), i.email(), i.telephone(), i.motDePasse(), Role.PATIENT));
    }

    public Utilisateur creer(Dto.Creation c) {
        if (repository.existsByEmailIgnoreCase(c.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
        }
        Long id = repository.prochainId();
        UUID compte = keycloak.creer(c, id);
        try {
            return repository.saveAndFlush(new Utilisateur(id, compte, c.nom(), c.prenom(),
                    c.email().toLowerCase(), c.telephone(), c.role()));
        } catch (RuntimeException e) {
            keycloak.supprimer(compte); // compensation : pas de compte Keycloak sans profil
            if (e instanceof DataIntegrityViolationException) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
            }
            throw e;
        }
    }

    public Page<Utilisateur> rechercher(Role role, Boolean actif, String recherche, Pageable page) {
        return repository.rechercher(role, actif, recherche, page);
    }

    /** Accepte les deux identifiants : numéro MediBook (dossiers patients) ou UUID Keycloak (médecins). */
    public Utilisateur trouver(String reference) {
        Optional<Utilisateur> u;
        try {
            u = reference.matches("\\d+") ? repository.findById(Long.valueOf(reference))
                    : repository.findByKeycloakId(UUID.fromString(reference));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identifiant invalide");
        }
        return u.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
    }

    public Utilisateur modifier(Utilisateur u, Dto.Modification m) {
        keycloak.modifier(u, m.nom(), m.prenom(), u.isActif());
        u.modifierProfil(m.nom(), m.prenom(), m.telephone());
        return repository.saveAndFlush(u);
    }

    public Utilisateur changerStatut(String reference, boolean actif, UUID demandeur) {
        Utilisateur u = trouver(reference);
        interdireSurSoiMeme(u, demandeur);
        keycloak.modifier(u, u.getNom(), u.getPrenom(), actif);
        u.setActif(actif);
        u = repository.saveAndFlush(u);
        if (!actif) {
            evenements.compteFerme(u);
        }
        return u;
    }

    public Utilisateur changerRole(String reference, Role role, UUID demandeur) {
        Utilisateur u = trouver(reference);
        interdireSurSoiMeme(u, demandeur);
        keycloak.definirRole(u.getKeycloakId(), role);
        keycloak.fermerSessions(u.getKeycloakId()); // l'ancien rôle ne doit pas survivre au prochain rafraîchissement
        u.setRole(role);
        return repository.saveAndFlush(u);
    }

    public void supprimer(String reference, UUID demandeur) {
        Utilisateur u = trouver(reference);
        interdireSurSoiMeme(u, demandeur);
        keycloak.supprimer(u.getKeycloakId());
        repository.delete(u);
        evenements.compteFerme(u);
    }

    /** Évite qu'un administrateur se bloque lui-même et laisse la plateforme sans accès. */
    private static void interdireSurSoiMeme(Utilisateur u, UUID demandeur) {
        if (u.getKeycloakId().equals(demandeur)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Action impossible sur votre propre compte");
        }
    }
}
