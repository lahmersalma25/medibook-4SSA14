package tn.esprit.medibook.rendezvous;

import java.time.*;

public class RendezVous {
    public Long id;
    public Long patientId;
    public Long medecinId;
    public Long disponibiliteId;
    public LocalDate date;
    public LocalTime heureDebut;
    public LocalTime heureFin;
    public String motif;
    public Statut statut = Statut.EN_ATTENTE;
    public LocalDateTime dateCreation = LocalDateTime.now();
    public Long version;
}
