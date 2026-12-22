package net.litelauncher.backend.download;

import net.litelauncher.backend.common.TaskMonitor;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Bytes and files counted by all download workers together. */
final class DownloadProgress {

    private static final long REPORT_INTERVAL_NANOS = 75_000_000;

    private final TaskMonitor monitor;
    private final int totalFiles;
    private final AtomicInteger doneFiles = new AtomicInteger();
    private final AtomicLong totalBytes;
    private final AtomicLong doneBytes = new AtomicLong();
    private final AtomicLong lastReport = new AtomicLong(System.nanoTime() - REPORT_INTERVAL_NANOS);

    DownloadProgress(Collection<DownloadFile> files, TaskMonitor monitor) {
        this.monitor = monitor;
        this.totalFiles = files.size();
        this.totalBytes = new AtomicLong(files.stream().mapToLong(DownloadFile::size).sum());
    }

    void fileAlreadyPresent(DownloadFile file) {
        doneFiles.incrementAndGet();
        doneBytes.addAndGet(file.size());
    }

    void fileCompleted(DownloadFile file) {
        doneFiles.incrementAndGet();
        report(file.label());
    }

    /** A server told the size of a file that was planned without one. */
    void sizeDiscovered(long bytes) {
        totalBytes.addAndGet(bytes);
    }

    void received(DownloadFile file, int bytes) {
        doneBytes.addAndGet(bytes);
        reportSometimes(file.label());
    }

    /** A failed attempt starts over, so its bytes do not count. */
    void discard(long bytes) {
        doneBytes.addAndGet(-bytes);
    }

    void reportSometimes(String action) {
        long now = System.nanoTime();
        long last = lastReport.get();
        if (now - last >= REPORT_INTERVAL_NANOS && lastReport.compareAndSet(last, now)) {
            report(action);
        }
    }

    void report(String action) {
        double value = Math.clamp(fraction(), 0.0, 1.0);
        String details = doneFiles.get() + "/" + totalFiles;
        monitor.report(value, action + "... " + Math.round(value * 100) + "%", details);
    }

    private double fraction() {
        long total = totalBytes.get();
        return total > 0
                ? doneBytes.get() / (double) total
                : doneFiles.get() / (double) totalFiles;
    }
}
