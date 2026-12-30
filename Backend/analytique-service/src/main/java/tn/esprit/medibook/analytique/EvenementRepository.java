package tn.esprit.medibook.analytique;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface EvenementRepository extends JpaRepository<Evenement, String> {
    List<Evenement> findBySurvenuLeGreaterThanEqual(LocalDateTime debut);
}
