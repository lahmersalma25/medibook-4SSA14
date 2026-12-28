package tn.esprit.medibook.medecins.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import tn.esprit.medibook.medecins.domain.Medecin;

import java.util.Optional;

public interface MedecinRepository extends JpaRepository<Medecin, Long>, JpaSpecificationExecutor<Medecin> {

    @EntityGraph(attributePaths = "specialite")
    Optional<Medecin> findWithSpecialiteById(Long id);

    @EntityGraph(attributePaths = "specialite")
    Optional<Medecin> findByUtilisateurId(String utilisateurId);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByUtilisateurId(String utilisateurId);

    boolean existsByUtilisateurIdAndIdNot(String utilisateurId, Long id);

    boolean existsBySpecialiteId(Long specialiteId);

    long countByActifTrue();
}
