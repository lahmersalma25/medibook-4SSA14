package com.medibook.dossierspatients.exceptions;

/** Règle métier non respectée, ex. statut de rendez-vous non compatible (409). */
public class ConflitMetierException extends RuntimeException {

    public ConflitMetierException(String message) {
        super(message);
    }
}
