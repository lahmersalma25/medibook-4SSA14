package tn.esprit.medibook.analytique;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Fait reçu d'un autre service. Ni patient, ni motif, ni donnée médicale : seulement de quoi compter. */
@Entity
@Table(name = "evenements")
class Evenement {

    static final String RDV_CREE = "rendezvous.cree";
    static final String RDV_ANNULE = "rendezvous.annule";
    static final String RDV_TERMINE = "rendezvous.termine";
    static final String CONSULTATION = "consultation.ajoutee";

    /** Identifiant donné par l'émetteur : un message livré deux fois n'est compté qu'une fois. */
    @Id
    @Column(name = "event_id", length = 64)
    private String eventId;
    @Column(nullable = false, length = 40)
    private String type;
    /** Numéro du rendez-vous ou de la consultation, selon le type. */
    @Column(name = "reference_id", nullable = false)
    private Long referenceId;
    @Column(name = "medecin_id", nullable = false)
    private Long medecinId;
    /** Date du rendez-vous ou de la consultation. */
    @Column(name = "date_acte", nullable = false)
    private LocalDateTime dateActe;
    @Column(name = "survenu_le", nullable = false)
    private LocalDateTime survenuLe;

    protected Evenement() {
    }

    Evenement(String eventId, String type, Long referenceId, Long medecinId, LocalDateTime dateActe, LocalDateTime survenuLe) {
        this.eventId = eventId;
        this.type = type;
        this.referenceId = referenceId;
        this.medecinId = medecinId;
        this.dateActe = dateActe;
        this.survenuLe = survenuLe;
    }

    String getType() { return type; }

    Long getReferenceId() { return referenceId; }

    Long getMedecinId() { return medecinId; }

    LocalDateTime getDateActe() { return dateActe; }
}
