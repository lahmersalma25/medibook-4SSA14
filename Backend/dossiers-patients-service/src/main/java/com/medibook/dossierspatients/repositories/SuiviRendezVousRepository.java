package com.medibook.dossierspatients.repositories;

import com.medibook.dossierspatients.entities.SuiviRendezVous;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SuiviRendezVousRepository extends JpaRepository<SuiviRendezVous, Long> {

    boolean existsByRendezVousId(Long rendezVousId);

    Optional<SuiviRendezVous> findByRendezVousId(Long rendezVousId);

    List<SuiviRendezVous> findByDossierPatientIdOrderByDateRendezVousDesc(Long dossierPatientId);

    List<SuiviRendezVous> findByPatientIdAndDossierPatientIdIsNull(Long patientId);
}
