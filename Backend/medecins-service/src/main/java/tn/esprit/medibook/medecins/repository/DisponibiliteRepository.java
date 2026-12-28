package tn.esprit.medibook.medecins.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.medibook.medecins.domain.Disponibilite;
import tn.esprit.medibook.medecins.domain.StatutDisponibilite;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DisponibiliteRepository extends JpaRepository<Disponibilite, Long> {

    @EntityGraph(attributePaths = "medecin")
    Optional<Disponibilite> findWithMedecinById(Long id);

    @Query("""
            select d from Disponibilite d
            where d.medecin.id = :medecinId
              and d.date between :du and :au
              and (:statut is null or d.statut = :statut)
            order by d.date, d.heureDebut
            """)
    List<Disponibilite> rechercher(@Param("medecinId") Long medecinId,
                                   @Param("du") LocalDate du,
                                   @Param("au") LocalDate au,
                                   @Param("statut") StatutDisponibilite statut);

    List<Disponibilite> findByMedecinIdAndDate(Long medecinId, LocalDate date);

    List<Disponibilite> findByRendezVousId(Long rendezVousId);

    boolean existsByMedecinIdAndStatutAndDateGreaterThanEqual(Long medecinId, StatutDisponibilite statut, LocalDate date);

    long countByStatut(StatutDisponibilite statut);
}
