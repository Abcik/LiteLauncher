package net.litelauncher.app;

import javax.swing.SwingUtilities;

/**
 * Runs work that may take a while, so that the window stays responsive.
 *
 * Errors nobody has caught get into the log, see {@link net.litelauncher.backend.LauncherLog#start}.
 */
final class Background {

    @FunctionalInterface
    interface Task {
        void run() throws InterruptedException;
    }

    private Background() {
    }

    static Thread run(String name, Task task) {
        return Thread.ofVirtual().name(name).start(() -> {
            try {
                task.run();
            } catch (InterruptedException _) {
                Thread.currentThread().interrupt();
            }
        });
    }

    /** @param onFinish called on the Swing thread in the end, even if the task has failed */
    static Thread run(String name, Task task, Runnable onFinish) {
        return run(name, () -> {
            try {
                task.run();
            } finally {
                SwingUtilities.invokeLater(onFinish);
            }
        });
    }
}
