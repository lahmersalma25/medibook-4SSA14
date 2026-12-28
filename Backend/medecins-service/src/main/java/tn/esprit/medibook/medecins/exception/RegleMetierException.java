package tn.esprit.medibook.medecins.exception;

/** 400 Bad Request : la requête est bien formée mais viole une règle métier. */
public class RegleMetierException extends RuntimeException {
    public RegleMetierException(String message) {
        super(message);
    }
}
