package tn.esprit.medibook.rendezvous;

import java.util.Set;

public enum Statut {
    EN_ATTENTE, CONFIRME, REFUSE, ANNULE, TERMINE;

    /** Un rendez-vous actif occupe le créneau du médecin. */
    static final Set<Statut> ACTIFS = Set.of(EN_ATTENTE, CONFIRME);

    public boolean estActif() {
        return ACTIFS.contains(this);
    }

    public boolean peutDevenir(Statut suivant) {
        return switch (this) {
            case EN_ATTENTE -> Set.of(CONFIRME, REFUSE, ANNULE).contains(suivant);
            case CONFIRME -> Set.of(ANNULE, TERMINE).contains(suivant);
            case REFUSE, ANNULE, TERMINE -> false;
        };
    }
}
