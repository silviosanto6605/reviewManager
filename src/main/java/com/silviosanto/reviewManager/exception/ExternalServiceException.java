package com.silviosanto.reviewManager.exception;

import org.springframework.http.HttpStatus;

/** Errore di un servizio esterno, con un messaggio già adatto all'utente. */
public class ExternalServiceException extends RuntimeException {

    private final HttpStatus status;

    public ExternalServiceException(HttpStatus status, String message) {
        this(status, message, null);
    }

    public ExternalServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
