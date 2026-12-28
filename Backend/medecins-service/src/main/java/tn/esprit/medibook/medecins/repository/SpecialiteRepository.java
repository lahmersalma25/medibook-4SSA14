package tn.esprit.medibook.medecins.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.medibook.medecins.domain.Specialite;

public interface SpecialiteRepository extends JpaRepository<Specialite, Long> {

    boolean existsByLibelleIgnoreCase(String libelle);

    boolean existsByLibelleIgnoreCaseAndIdNot(String libelle, Long id);
}
