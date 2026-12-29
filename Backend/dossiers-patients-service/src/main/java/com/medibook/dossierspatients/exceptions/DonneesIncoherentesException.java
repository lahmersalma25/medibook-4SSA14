package com.medibook.dossierspatients.exceptions;

/** Données valides en format mais incohérentes avec les autres microservices (400). */
public class DonneesIncoherentesException extends RuntimeException {

    public DonneesIncoherentesException(String message) {
        super(message);
    }
}
