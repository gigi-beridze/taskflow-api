package com.taskmanager.exception;

/**
 * Thrown when a request breaks a business rule -> HTTP 400.
 * Examples: duplicate email, user is not a member of the project.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
