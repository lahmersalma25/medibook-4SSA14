package tn.esprit.medibook.rendezvous;

import java.time.LocalDate;
import java.util.*;
import org.springframework.data.jpa.repository.*;

interface RendezVousRepository extends JpaRepository<RendezVous,Long>, JpaSpecificationExecutor<RendezVous> {
    boolean existsByDisponibiliteIdAndStatutIn(Long disponibiliteId, Collection<Statut> statuts);
    List<RendezVous> findByPatientIdAndStatutInAndDateGreaterThanEqual(Long patientId, Collection<Statut> statuts, LocalDate date);
}
