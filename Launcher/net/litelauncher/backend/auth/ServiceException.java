package net.litelauncher.backend.auth;

import java.io.IOException;

/** An account service answered with an error. */
final class ServiceException extends IOException {

    private static final int UNAUTHORIZED = 401;
    private static final int NOT_FOUND = 404;

    private final int status;
    private final String error;

    /** @param error a short name of the error, empty when the service did not give it */
    ServiceException(String message, int status, String error) {
        super(message);
        this.status = status;
        this.error = error;
    }

    String error() {
        return error;
    }

    boolean isTokenRejected() {
        return status == UNAUTHORIZED;
    }

    boolean isNotFound() {
        return status == NOT_FOUND;
    }
}
