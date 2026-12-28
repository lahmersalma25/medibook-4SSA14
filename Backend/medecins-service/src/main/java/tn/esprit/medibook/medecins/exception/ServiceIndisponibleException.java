package tn.esprit.medibook.medecins.exception;

/** 503 Service Unavailable : un microservice appelé ne répond pas (circuit ouvert, timeout...). */
public class ServiceIndisponibleException extends RuntimeException {
    public ServiceIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
