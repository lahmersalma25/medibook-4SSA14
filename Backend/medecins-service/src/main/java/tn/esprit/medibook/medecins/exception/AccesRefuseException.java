package tn.esprit.medibook.medecins.exception;

/** 403 Forbidden : authentifié mais pas propriétaire de la ressource. */
public class AccesRefuseException extends RuntimeException {
    public AccesRefuseException(String message) {
        super(message);
    }
}
