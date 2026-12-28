package tn.esprit.medibook.medecins.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Créneau de consultation proposé par un médecin.
 * <p>
 * Contrôle d'unicité (anti double réservation) à trois niveaux :
 * contrainte unique (medecin, date, heure_debut), vérification de chevauchement dans le service,
 * et verrou optimiste ({@link Version}) lors du passage LIBRE -> RESERVEE.
 */
@Entity
@Table(name = "disponibilite",
        uniqueConstraints = @UniqueConstraint(name = "uk_disponibilite_medecin_date_debut",
                columnNames = {"medecin_id", "date_creneau", "heure_debut"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Disponibilite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medecin_id", nullable = false)
    private Medecin medecin;

    @Column(name = "date_creneau", nullable = false)
    private LocalDate date;

    @Column(name = "heure_debut", nullable = false)
    private LocalTime heureDebut;

    @Column(name = "heure_fin", nullable = false)
    private LocalTime heureFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutDisponibilite statut = StatutDisponibilite.LIBRE;

    /** Rendez-vous (microservice Rendez-vous) qui occupe ce créneau, si RESERVEE. */
    @Column(name = "rendez_vous_id")
    private Long rendezVousId;

    @Column(length = 255)
    private String motif;

    @CreationTimestamp
    @Column(name = "date_creation", nullable = false, updatable = false)
    private LocalDateTime dateCreation;

    @UpdateTimestamp
    @Column(name = "date_modification")
    private LocalDateTime dateModification;

    @Version
    private Long version;

    public boolean chevauche(LocalDate autreDate, LocalTime debut, LocalTime fin) {
        return date.equals(autreDate) && heureDebut.isBefore(fin) && debut.isBefore(heureFin);
    }
}
