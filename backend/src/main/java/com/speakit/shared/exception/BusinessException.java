package com.speakit.shared.exception;

/**
 * Domain/validation exception intentionally thrown by services and controllers
 * to communicate actionable 4xx business errors without exposing unexpected runtime faults.
 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
