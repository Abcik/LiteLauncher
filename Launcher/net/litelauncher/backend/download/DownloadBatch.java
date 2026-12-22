package net.litelauncher.backend.download;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.TaskMonitor;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

/** The missing files of one download and the workers that take them one by one. */
final class DownloadBatch {

    private final Queue<DownloadFile> queue = new ConcurrentLinkedQueue<>();
    private final List<Thread> workers = new ArrayList<>();
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private final DownloadProgress progress;
    private final TaskMonitor monitor;

    DownloadBatch(DownloadProgress progress, TaskMonitor monitor) {
        this.progress = progress;
        this.monitor = monitor;
    }

    void add(DownloadFile file) {
        queue.add(file);
    }

    int size() {
        return queue.size();
    }

    /** Downloads everything or fails with the first problem; no worker is left behind either way. */
    void run() throws DownloadException {
        int count = Math.min(workerLimit(), queue.size());
        for (int i = 1; i <= count; i++) {
            workers.add(Thread.ofVirtual().name("download-worker-" + i).unstarted(this::work));
        }
        workers.forEach(Thread::start);
        joinWorkers();

        switch (failure.get()) {
            case null -> monitor.checkCancelled();
            case CancellationException cancelled -> throw cancelled;
            case DownloadException exception -> throw exception;
            case Throwable other -> throw new DownloadException("Unable to download files.", other);
        }
    }

    private void work() {
        try {
            DownloadFile file;
            while (failure.get() == null && (file = queue.poll()) != null) {
                new FileDownload(file, progress, monitor).run();
            }
        } catch (Throwable throwable) {
            // Interrupted workers fail as well, but only the first failure is the real one.
            if (failure.compareAndSet(null, throwable)) {
                interruptWorkers();
            }
        }
    }

    private void joinWorkers() {
        boolean interrupted = false;
        for (Thread worker : workers) {
            while (worker.isAlive()) {
                try {
                    worker.join();
                } catch (InterruptedException _) {
                    interrupted = true;
                    interruptWorkers();
                }
            }
        }
        if (interrupted) {
            LauncherLog.info("Download cancelled.");
            Thread.currentThread().interrupt();
        }
    }

    private void interruptWorkers() {
        for (Thread worker : workers) {
            if (worker != Thread.currentThread()) {
                worker.interrupt();
            }
        }
    }

    private static int workerLimit() {
        int cores = Runtime.getRuntime().availableProcessors();
        if (cores <= 2) {
            return 4;
        }
        return cores <= 4 ? 8 : 16;
    }
}
