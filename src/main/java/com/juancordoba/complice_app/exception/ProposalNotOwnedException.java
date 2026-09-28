package com.juancordoba.complice_app.exception;

public class ProposalNotOwnedException extends RuntimeException {

    public ProposalNotOwnedException(String message) {
        super(message);
    }
}
