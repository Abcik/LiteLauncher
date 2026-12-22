package net.litelauncher.backend.auth;

import java.io.IOException;

/** The user signed in to a Microsoft account that does not own Minecraft: Java Edition. */
public final class NoLicenseException extends IOException {

    NoLicenseException(String message) {
        super(message);
    }

    NoLicenseException(String message, Throwable cause) {
        super(message, cause);
    }
}
