package net.litelauncher.backend.download;

import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Closes a response that sends nothing for a while, so it can be retried. A slow but alive one is kept. */
final class StallGuard implements AutoCloseable {

    private static final long TIMEOUT_NANOS = Duration.ofSeconds(15).toNanos();
    private static final long CHECK_INTERVAL_MS = 2_000;
    private static final ScheduledThreadPoolExecutor TIMER = createTimer();

    private final InputStream input;
    private final ScheduledFuture<?> checks;
    private volatile long lastData = System.nanoTime();
    private volatile boolean stalled;

    StallGuard(InputStream input) {
        this.input = input;
        this.checks = TIMER.scheduleWithFixedDelay(this::check,
                CHECK_INTERVAL_MS, CHECK_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    int read(byte[] buffer) throws IOException {
        int read;
        try {
            read = input.read(buffer);
        } catch (IOException exception) {
            throw stalled ? stallException() : exception;
        }
        if (stalled) {
            throw stallException();
        }
        lastData = System.nanoTime();
        return read;
    }

    private void check() {
        if (System.nanoTime() - lastData < TIMEOUT_NANOS) {
            return;
        }
        stalled = true;
        try {
            input.close();
        } catch (IOException _) {
            // The reader is woken up either way.
        }
    }

    private static IOException stallException() {
        return new HttpTimeoutException("Download stalled: no data received.");
    }

    @Override
    public void close() {
        checks.cancel(false);
    }

    private static ScheduledThreadPoolExecutor createTimer() {
        var timer = new ScheduledThreadPoolExecutor(1,
                Thread.ofPlatform().daemon().name("download-timeouts").factory());
        timer.setRemoveOnCancelPolicy(true);
        return timer;
    }
}
