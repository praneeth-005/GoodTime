package com.goodtime.backend.service;

public class MissingResourceException extends RuntimeException {
    public MissingResourceException(String message) { super(message); }
}
