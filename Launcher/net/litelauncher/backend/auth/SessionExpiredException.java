package net.litelauncher.backend.auth;

import java.io.IOException;

/** Microsoft does not recognize the saved account any more; only signing in again helps. */
public final class SessionExpiredException extends IOException {

    SessionExpiredException(String message) {
        super(message);
    }

    SessionExpiredException(String message, Throwable cause) {
        super(message, cause);
    }
}
