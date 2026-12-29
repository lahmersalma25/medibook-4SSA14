package tn.esprit.medibook.utilisateurs;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByKeycloakId(UUID keycloakId);

    /** Réservé avant la création, car Keycloak doit connaître ce numéro. */
    @Query(value = "select nextval('utilisateurs_id_seq')", nativeQuery = true)
    Long prochainId();

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            select u from Utilisateur u
            where (:role is null or u.role = :role)
              and (:actif is null or u.actif = :actif)
              and lower(concat(u.nom, ' ', u.prenom, ' ', u.email)) like lower(concat('%', :recherche, '%'))
            """)
    Page<Utilisateur> rechercher(Role role, Boolean actif, String recherche, Pageable page);
}
