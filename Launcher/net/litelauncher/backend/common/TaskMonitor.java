package net.litelauncher.backend.common;

import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Progress and cancellation of one long operation.
 *
 * It is handed down through all the steps. A step sees its own progress as 0..1 and does not know
 * which part of the whole it is: the caller cuts that part out with {@link #section}.
 */
public final class TaskMonitor {

    @FunctionalInterface
    public interface Listener {
        void onProgress(double progress, String action, String details);
    }

    private final Listener listener;
    private final AtomicBoolean cancelled;
    private final double from;
    private final double to;

    public TaskMonitor(Listener listener) {
        this(listener, new AtomicBoolean(), 0.0, 1.0);
    }

    private TaskMonitor(Listener listener, AtomicBoolean cancelled, double from, double to) {
        this.listener = listener;
        this.cancelled = cancelled;
        this.from = from;
        this.to = to;
    }

    public TaskMonitor section(double start, double end) {
        return new TaskMonitor(listener, cancelled, scaled(start), scaled(end));
    }

    public void report(double progress, String action, String details) {
        listener.onProgress(scaled(progress), action, details);
    }

    public void cancel() {
        cancelled.set(true);
    }

    public boolean cancelled() {
        return cancelled.get() || Thread.currentThread().isInterrupted();
    }

    public void checkCancelled() {
        if (cancelled()) {
            throw new CancellationException("Operation cancelled.");
        }
    }

    private double scaled(double progress) {
        return from + (to - from) * progress;
    }
}
