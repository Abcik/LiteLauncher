package net.litelauncher.backend.download;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One file to have on disk.
 *
 * @param sha1  empty when unknown
 * @param size  zero when unknown
 * @param label what the user sees while it is being downloaded
 */
public record DownloadFile(String url, Path path, String sha1, long size, String label) {

    /** Compares only sizes: hashing thousands of assets on every launch would take too long. */
    public boolean isPresent() {
        try {
            return Files.isRegularFile(path) && (size <= 0 || Files.size(path) == size);
        } catch (IOException _) {
            return false;
        }
    }

    @Override
    public String toString() {
        return label + " (" + path.getFileName() + ")";
    }
}
