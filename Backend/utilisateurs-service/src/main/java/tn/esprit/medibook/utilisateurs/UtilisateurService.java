package tn.esprit.medibook.utilisateurs;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Règles métier des comptes. */
@Service
public class UtilisateurService {

    private final UtilisateurRepository repository;

    public UtilisateurService(UtilisateurRepository repository) {
        this.repository = repository;
    }

    public Utilisateur creer(Dto.Creation c) {
        if (repository.existsByEmailIgnoreCase(c.email())) {
            throw emailDejaUtilise();
        }
        Utilisateur u = new Utilisateur(repository.prochainId(), c.nom(), c.prenom(), c.email().toLowerCase(),
                c.telephone(), c.role());
        return repository.saveAndFlush(u);
    }

    public List<Utilisateur> rechercher(Role role, Boolean actif, String recherche) {
        return repository.rechercher(role, actif, recherche);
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
        return repository.saveAndFlush(u);
    }

    public Utilisateur changerRole(Long id, Role role) {
        Utilisateur u = trouver(id);
        u.setRole(role);
        return repository.saveAndFlush(u);
    }

    public void supprimer(Long id) {
        repository.delete(trouver(id));
    }

    private static ResponseStatusException emailDejaUtilise() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Cet email est déjà utilisé");
    }
}
