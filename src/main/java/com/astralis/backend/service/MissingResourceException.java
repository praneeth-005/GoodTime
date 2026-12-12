package com.astralis.backend.service;

public class MissingResourceException extends RuntimeException {
    public MissingResourceException(String message) { super(message); }
}
