package net.litelauncher.backend.java;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.platform.OperatingSystem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.stream.Stream;

/** Finds the java executable inside an unpacked runtime. */
public final class JavaLocator {

    private static final String EXECUTABLE = OperatingSystem.isWindows() ? "java.exe" : "java";
    /* On macOS it is as deep as jre-21/Contents/Home/bin/java. */
    private static final int SEARCH_DEPTH = 8;

    private JavaLocator() {
    }

    /** The Java that runs the launcher itself. */
    public static Path current() {
        return Path.of(System.getProperty("java.home"), "bin", EXECUTABLE);
    }

    /** Returns null when the folder has no Java in it. */
    static Path find(Path root) {
        Path usual = root.resolve("bin").resolve(EXECUTABLE);
        if (Files.isRegularFile(usual)) {
            return usual;
        }
        if (!Files.isDirectory(root)) {
            return null;
        }
        try (Stream<Path> files = Files.find(root, SEARCH_DEPTH, (path, attributes) ->
                attributes.isRegularFile() && path.endsWith(Path.of("bin", EXECUTABLE)))) {
            return files.findFirst().orElse(null);
        } catch (IOException | RuntimeException exception) {
            LauncherLog.error("Unable to look for Java in " + root, exception);
            return null;
        }
    }

    static void makeExecutable(Path file) {
        if (OperatingSystem.isWindows()) {
            return;
        }
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rwxr-xr-x"));
        } catch (IOException | UnsupportedOperationException exception) {
            LauncherLog.error("Unable to make executable: " + file, exception);
        }
    }
}
