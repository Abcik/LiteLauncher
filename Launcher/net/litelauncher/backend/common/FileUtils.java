package net.litelauncher.backend.common;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

public final class FileUtils {

    private static final int BUFFER_SIZE = 64 * 1024;

    private FileUtils() {
    }

    /** Resolves a path that came from outside (an archive, a manifest) and keeps it inside the root. */
    public static Path resolveInside(Path root, String relative) throws IOException {
        Path base = root.toAbsolutePath().normalize();
        Path resolved;
        try {
            resolved = base.resolve(relative.replace('\\', '/')).normalize();
        } catch (InvalidPathException exception) {
            // For example, Windows does not allow ":" and "?" in names.
            throw new IOException("Invalid path: " + relative, exception);
        }
        if (!resolved.startsWith(base) || resolved.equals(base)) {
            throw new IOException("Path escapes target directory: " + relative);
        }
        return resolved;
    }

    public static void writeAtomic(Path file, String text) throws IOException {
        writeAtomic(file, text.getBytes(StandardCharsets.UTF_8));
    }

    public static void writeAtomic(Path file, byte[] data) throws IOException {
        Path directory = file.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path temp = Files.createTempFile(directory, file.getFileName().toString(), ".tmp");
        try {
            Files.write(temp, data);
            moveReplacing(temp, file);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public static void copyAtomic(Path source, Path target) throws IOException {
        try (InputStream input = Files.newInputStream(source)) {
            copyAtomic(input, target);
        }
    }

    public static void copyAtomic(InputStream input, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".litelauncher-copy");
        try {
            Files.copy(input, temp, StandardCopyOption.REPLACE_EXISTING);
            moveReplacing(temp, target);
        } finally {
            deleteQuietly(temp);
        }
    }

    public static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException _) {
            // Not every file system can move atomically.
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static void move(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException _) {
            Files.move(source, target);
        }
    }

    public static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> tree = Files.walk(root)) {
            for (Path path : tree.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    public static void deleteTreeQuietly(Path root) {
        try {
            deleteTree(root);
        } catch (IOException _) {
            // Leftovers are harmless and get another chance next time.
        }
    }

    public static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException _) {
            // Same as above.
        }
    }

    /** Subdirectories sorted by name; empty when the directory itself does not exist. */
    public static List<Path> directories(Path root) throws IOException {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(root)) {
            return files.filter(Files::isDirectory).sorted().toList();
        }
    }

    /** Copies a stream and stops as soon as the task is cancelled. Returns the number of bytes copied. */
    public static long copy(InputStream input, OutputStream output, TaskMonitor monitor) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        long total = 0;
        int read;
        while ((read = input.read(buffer)) >= 0) {
            monitor.checkCancelled();
            output.write(buffer, 0, read);
            total += read;
        }
        return total;
    }

    public static String sha1(Path file, TaskMonitor monitor) throws IOException {
        MessageDigest digest = sha1Digest();
        byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream input = Files.newInputStream(file)) {
            int read;
            while ((read = input.read(buffer)) >= 0) {
                monitor.checkCancelled();
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest sha1Digest() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception); // Every Java has SHA-1.
        }
    }
}
