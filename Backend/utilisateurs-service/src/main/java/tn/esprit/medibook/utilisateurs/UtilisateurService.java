package tn.esprit.medibook.utilisateurs;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Règles métier des comptes. */
@Service
public class UtilisateurService {

    private final UtilisateurRepository repository;
    private final EvenementPublisher evenements;

    public UtilisateurService(UtilisateurRepository repository, EvenementPublisher evenements) {
        this.repository = repository;
        this.evenements = evenements;
    }

    public Utilisateur creer(Dto.Creation c) {
        if (repository.existsByEmailIgnoreCase(c.email())) {
            throw emailDejaUtilise();
        }
        Utilisateur u = new Utilisateur(repository.prochainId(), c.nom(), c.prenom(), c.email().toLowerCase(),
                c.telephone(), c.role());
        try {
            return repository.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            throw emailDejaUtilise(); // deux créations simultanées : l'index unique tranche
        }
    }

    public Page<Utilisateur> rechercher(Role role, Boolean actif, String recherche, Pageable page) {
        return repository.rechercher(role, actif, recherche, page);
    }

    public Utilisateur trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
    }

    public Utilisateur modifier(Long id, Dto.Modification m) {
        Utilisateur u = trouver(id);
        u.modifierProfil(m.nom(), m.prenom(), m.telephone());
        return repository.saveAndFlush(u);
    }

    public Utilisateur changerStatut(Long id, boolean actif) {
        Utilisateur u = trouver(id);
        u.setActif(actif);
        u = repository.saveAndFlush(u);
        if (!actif) {
            evenements.compteFerme(u);
        }
        return u;
    }

    public Utilisateur changerRole(Long id, Role role) {
        Utilisateur u = trouver(id);
        u.setRole(role);
        return repository.saveAndFlush(u);
    }

    public void supprimer(Long id) {
        Utilisateur u = trouver(id);
        repository.delete(u);
        evenements.compteFerme(u);
    }

    private static ResponseStatusException emailDejaUtilise() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
    }
}
