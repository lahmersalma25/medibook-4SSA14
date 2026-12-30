package tn.esprit.medibook.rendezvous;

import java.time.*;

import jakarta.persistence.*;

@Entity
@Table(name="rendezvous")
public class RendezVous {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    public Long id;
    public Long patientId;
    /** Copié à la réservation : l'agenda s'affiche même si utilisateurs-service est arrêté. */
    public String patientNom;
    public Long medecinId;
    public Long disponibiliteId;
    public LocalDate date;
    public LocalTime heureDebut;
    public LocalTime heureFin;
    @Column(length=500)
    public String motif;
    @Enumerated(EnumType.STRING)
    public Statut statut = Statut.EN_ATTENTE;
    public LocalDateTime dateCreation = LocalDateTime.now();
    @Version
    public Long version;
}
