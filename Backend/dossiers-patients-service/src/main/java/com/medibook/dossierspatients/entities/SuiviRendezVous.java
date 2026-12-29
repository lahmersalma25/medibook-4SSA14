package com.medibook.dossierspatients.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Suivi médical préparé à la réception de l'événement "rendez-vous terminé".
 * Ne duplique pas le rendez-vous : seuls les identifiants sont conservés.
 * L'unicité de rendezVousId garantit qu'un événement reçu deux fois n'est traité qu'une fois.
 */
@Entity
@Table(name = "suivis_rendez_vous")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuiviRendezVous {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rendez_vous_id", nullable = false, unique = true)
    private Long rendezVousId;

    @Column(name = "event_id", length = 64)
    private String eventId;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "medecin_id")
    private Long medecinId;

    /** Null si le patient n'a pas encore de dossier (statut DOSSIER_ABSENT). */
    @Column(name = "dossier_patient_id")
    private Long dossierPatientId;

    @Column(name = "date_rendez_vous")
    private LocalDateTime dateRendezVous;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutSuivi statut;

    @Column(name = "date_reception", nullable = false)
    private LocalDateTime dateReception;
}
