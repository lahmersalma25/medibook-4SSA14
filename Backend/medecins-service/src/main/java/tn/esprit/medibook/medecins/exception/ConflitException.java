package tn.esprit.medibook.medecins.exception;

/** 409 Conflict : doublon, créneau déjà réservé, chevauchement, suppression impossible... */
public class ConflitException extends RuntimeException {
    public ConflitException(String message) {
        super(message);
    }
}
