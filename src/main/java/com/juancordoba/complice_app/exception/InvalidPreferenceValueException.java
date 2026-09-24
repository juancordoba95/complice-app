package com.juancordoba.complice_app.exception;

public class InvalidPreferenceValueException extends RuntimeException {

    public InvalidPreferenceValueException(String message) {
        super(message);
    }
}