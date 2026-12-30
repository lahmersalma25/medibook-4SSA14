package tn.esprit.medibook.rendezvous;

import java.util.Set;

public enum Statut {
    EN_ATTENTE, CONFIRME, REFUSE, ANNULE, TERMINE;

    /** Un rendez-vous actif occupe le créneau du médecin. */
    public boolean estActif() {
        return this == EN_ATTENTE || this == CONFIRME;
    }

    public boolean peutDevenir(Statut suivant) {
        return switch (this) {
            case EN_ATTENTE -> Set.of(CONFIRME, REFUSE, ANNULE).contains(suivant);
            case CONFIRME -> Set.of(ANNULE, TERMINE).contains(suivant);
            case REFUSE, ANNULE, TERMINE -> false;
        };
    }
}
