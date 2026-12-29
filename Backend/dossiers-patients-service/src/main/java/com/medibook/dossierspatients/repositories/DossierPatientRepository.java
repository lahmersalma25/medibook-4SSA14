package com.medibook.dossierspatients.repositories;

import com.medibook.dossierspatients.entities.DossierPatient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DossierPatientRepository extends JpaRepository<DossierPatient, Long> {

    Optional<DossierPatient> findByPatientId(Long patientId);

    boolean existsByPatientId(Long patientId);

    boolean existsByIdAndPatientId(Long id, Long patientId);
}
