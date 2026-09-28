package com.juancordoba.complice_app.exception;

public class ProposalAlreadyExistsException extends RuntimeException {

    public ProposalAlreadyExistsException(String message) {
        super(message);
    }
}
