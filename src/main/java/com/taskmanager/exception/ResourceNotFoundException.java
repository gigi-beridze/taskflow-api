package com.taskmanager.exception;

/**
 * Thrown when an entity with the given id does not exist -> HTTP 404.
 * (Laravel analogy: findOrFail() throwing ModelNotFoundException.)
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, Long id) {
        super(resource + " with id " + id + " not found");
    }
}
