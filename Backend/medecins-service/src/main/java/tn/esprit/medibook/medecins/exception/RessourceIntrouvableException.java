package tn.esprit.medibook.medecins.exception;

/** 404 Not Found. */
public class RessourceIntrouvableException extends RuntimeException {
    public RessourceIntrouvableException(String ressource, Object id) {
        super(ressource + " " + id + " introuvable");
    }
}
