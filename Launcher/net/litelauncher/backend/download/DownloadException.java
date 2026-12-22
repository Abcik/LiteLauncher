package net.litelauncher.backend.download;

import java.io.IOException;

/** Tells "the files could not be fetched" from every other I/O problem, for a proper message to the user. */
public final class DownloadException extends IOException {

    public DownloadException(String message) {
        super(message);
    }

    public DownloadException(String message, Throwable cause) {
        super(message, cause);
    }
}
