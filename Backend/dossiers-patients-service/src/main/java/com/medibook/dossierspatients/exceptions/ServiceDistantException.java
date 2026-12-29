package com.medibook.dossierspatients.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Microservice distant indisponible (503) ou trop lent (504). */
@Getter
public class ServiceDistantException extends RuntimeException {

    private final HttpStatus status;

    public ServiceDistantException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }
}
