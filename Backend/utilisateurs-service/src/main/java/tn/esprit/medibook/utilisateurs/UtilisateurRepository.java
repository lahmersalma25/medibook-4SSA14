package tn.esprit.medibook.utilisateurs;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Repository;

/** Stockage en mémoire, le temps de définir l'API. Remplacé par PostgreSQL au chapitre 3. */
@Repository
public class UtilisateurRepository {

    private final Map<Long, Utilisateur> comptes = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(1000);

    public Long prochainId() {
        return sequence.getAndIncrement();
    }

    public boolean existsByEmailIgnoreCase(String email) {
        return comptes.values().stream().anyMatch(u -> u.getEmail().equalsIgnoreCase(email));
    }

    public Optional<Utilisateur> findById(Long id) {
        return Optional.ofNullable(comptes.get(id));
    }

    public List<Utilisateur> rechercher(Role role, Boolean actif, String recherche) {
        return comptes.values().stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> actif == null || u.isActif() == actif)
                .filter(u -> (u.getNom() + " " + u.getPrenom() + " " + u.getEmail()).toLowerCase()
                        .contains(recherche.toLowerCase()))
                .sorted(Comparator.comparing(Utilisateur::getNom))
                .toList();
    }

    public Utilisateur saveAndFlush(Utilisateur u) {
        comptes.put(u.getId(), u);
        return u;
    }

    public void delete(Utilisateur u) {
        comptes.remove(u.getId());
    }
}
