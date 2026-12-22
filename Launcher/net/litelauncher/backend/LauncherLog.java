package net.litelauncher.backend;

import net.litelauncher.backend.platform.LauncherPaths;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

/** A plain text log of the current run. Losing it must never break the launcher. */
public final class LauncherLog {

    private static PrintWriter writer;

    private LauncherLog() {
    }

    public static Path file() {
        return LauncherPaths.logsDirectory().resolve("litelauncher_latest.log");
    }

    /** Also takes the errors that no thread has caught: nobody sees the console of the launcher. */
    public static synchronized void start() {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                error("Unexpected error in the thread " + thread.getName(), error));
        try {
            Files.createDirectories(file().getParent());
            BufferedWriter output = Files.newBufferedWriter(file());
            writer = new PrintWriter(output);
        } catch (IOException exception) {
            System.err.println("Unable to open launcher log: " + exception.getMessage());
            return;
        }
        writer.println("LiteLauncher log - " + Instant.now());
        info("Launcher started");
        info("OS: " + System.getProperty("os.name") + " / " + System.getProperty("os.arch"));
        info("Java: " + System.getProperty("java.version"));
        info("Minecraft directory: " + LauncherPaths.minecraftDirectory());
    }

    public static void info(String message) {
        write("INFO", message, null);
    }

    public static void error(String message) {
        write("ERROR", message, null);
    }

    public static void error(String message, Throwable cause) {
        write("ERROR", message, cause);
    }

    private static synchronized void write(String level, String message, Throwable cause) {
        if (writer == null) {
            return;
        }
        writer.println("[" + Instant.now() + "] " + level + "  " + message);
        if (cause != null) {
            cause.printStackTrace(writer);
            writer.println();
        }
        writer.flush();
    }
}
