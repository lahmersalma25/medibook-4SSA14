package com.medibook.dossierspatients.repositories;

import com.medibook.dossierspatients.entities.Consultation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {

    List<Consultation> findByDossierPatientIdOrderByDateConsultationDesc(Long dossierPatientId);

    boolean existsByRendezVousId(Long rendezVousId);

    boolean existsByRendezVousIdAndIdNot(Long rendezVousId, Long id);

    boolean existsByIdAndDossierPatientPatientId(Long id, Long patientId);
}
