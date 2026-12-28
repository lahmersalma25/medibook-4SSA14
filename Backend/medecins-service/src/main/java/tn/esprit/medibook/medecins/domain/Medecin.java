package tn.esprit.medibook.medecins.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Profil professionnel d'un praticien.
 * <p>
 * Le compte (identifiants, rôles) appartient au microservice Utilisateurs / Keycloak :
 * on ne conserve ici que son identifiant {@code utilisateurId} (pas de clé étrangère inter-bases).
 */
@Entity
@Table(name = "medecin")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Medecin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant du compte (subject Keycloak) géré par le microservice Utilisateurs. */
    @Column(name = "utilisateur_id", unique = true, length = 64)
    private String utilisateurId;

    @Column(nullable = false, length = 80)
    private String nom;

    @Column(nullable = false, length = 80)
    private String prenom;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(length = 30)
    private String telephone;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialite_id", nullable = false)
    private Specialite specialite;

    @Column(name = "adresse_cabinet", length = 255)
    private String adresseCabinet;

    @Column(nullable = false, length = 80)
    private String ville;

    @Column(name = "tarif_consultation", precision = 10, scale = 2)
    private BigDecimal tarifConsultation;

    @Column(name = "duree_consultation_minutes", nullable = false)
    private Integer dureeConsultationMinutes;

    @Column(length = 1000)
    private String biographie;

    @Column(nullable = false)
    @Builder.Default
    private boolean actif = true;

    @CreationTimestamp
    @Column(name = "date_creation", nullable = false, updatable = false)
    private LocalDateTime dateCreation;

    @UpdateTimestamp
    @Column(name = "date_modification")
    private LocalDateTime dateModification;

    @Version
    private Long version;
}
