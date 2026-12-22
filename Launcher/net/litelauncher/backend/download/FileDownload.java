package net.litelauncher.backend.download;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.TaskMonitor;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

/** Downloads one file next to its place, verifies it and only then moves it there. */
final class FileDownload {

    private static final int ATTEMPTS = 3;
    /* Time to get the response headers; the body has no limit as long as it keeps coming. */
    private static final int RESPONSE_TIMEOUT_SECONDS = 15;

    private final DownloadFile file;
    private final Path temp;
    private final DownloadProgress progress;
    private final TaskMonitor monitor;

    private long attemptBytes;
    private boolean sizeKnown;

    FileDownload(DownloadFile file, DownloadProgress progress, TaskMonitor monitor) {
        this.file = file;
        this.temp = temporaryFile(file.path());
        this.progress = progress;
        this.monitor = monitor;
        this.sizeKnown = file.size() > 0;
    }

    /** Where an unfinished download is kept. */
    static Path temporaryFile(Path target) {
        return target.resolveSibling(target.getFileName() + ".litelauncher-download");
    }

    void run() throws DownloadException {
        for (int attempt = 1; ; attempt++) {
            try {
                tryDownload();
                progress.fileCompleted(file);
                return;
            } catch (IOException | InterruptedException | IllegalArgumentException exception) {
                progress.discard(attemptBytes);
                if (exception instanceof InterruptedException || exception.getCause() instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                monitor.checkCancelled();
                LauncherLog.error("Download attempt " + attempt + "/" + ATTEMPTS + " failed: "
                        + file + " <- " + file.url(), exception);
                if (attempt == ATTEMPTS) {
                    throw new DownloadException("Unable to download " + file, exception);
                }
                pause(attempt);
            } finally {
                FileUtils.deleteQuietly(temp);
            }
        }
    }

    private void tryDownload() throws IOException, InterruptedException {
        attemptBytes = 0;
        monitor.checkCancelled();
        Files.createDirectories(file.path().getParent());

        HttpRequest request = Http.request(file.url(), RESPONSE_TIMEOUT_SECONDS).build();
        HttpResponse<InputStream> response = Http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            Http.requireSuccess(response);
            countUnknownSize(response);
            receive(body);
        }
        verify();
        FileUtils.moveReplacing(temp, file.path());
    }

    private void countUnknownSize(HttpResponse<?> response) {
        if (sizeKnown) {
            return;
        }
        sizeKnown = true;
        progress.sizeDiscovered(response.headers().firstValueAsLong("Content-Length").orElse(0));
    }

    private void receive(InputStream body) throws IOException {
        try (StallGuard guard = new StallGuard(body);
             OutputStream output = Files.newOutputStream(temp)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = guard.read(buffer)) >= 0) {
                monitor.checkCancelled();
                output.write(buffer, 0, read);
                attemptBytes += read;
                progress.received(file, read);
            }
        }
    }

    private void verify() throws IOException {
        if (file.size() > 0 && Files.size(temp) != file.size()) {
            throw new DownloadException("Downloaded file has an unexpected size: " + file);
        }
        if (!file.sha1().isBlank() && !file.sha1().equalsIgnoreCase(FileUtils.sha1(temp, monitor))) {
            throw new DownloadException("Downloaded file has an invalid SHA-1: " + file);
        }
    }

    private void pause(int attempt) {
        try {
            Thread.sleep(500L * attempt);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            monitor.checkCancelled();
        }
    }
}
