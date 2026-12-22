package net.litelauncher.backend.java;

import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.TaskMonitor;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Unpacks Java archives without their single top folder (jdk-21.0.5+11-jre/...).
 *
 * The JDK has no tar reader, so this class knows as much of the format as those archives use.
 */
final class ArchiveExtractor {

    private static final int TAR_BLOCK = 512;
    private static final int ANY_EXECUTE_BIT = 0111;

    private final Path target;
    private final TaskMonitor monitor;

    ArchiveExtractor(Path target, TaskMonitor monitor) {
        this.target = target.toAbsolutePath().normalize();
        this.monitor = monitor;
    }

    void extractZip(Path archive) throws IOException {
        Files.createDirectories(target);
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                monitor.checkCancelled();
                Path file = destination(entry.getName());
                if (file == null) {
                    continue;
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(file);
                } else {
                    write(zip, file);
                }
            }
        }
    }

    void extractTarGz(Path archive) throws IOException {
        Files.createDirectories(target);
        try (InputStream tar = new GZIPInputStream(Files.newInputStream(archive))) {
            byte[] header = new byte[TAR_BLOCK];
            while (tar.readNBytes(header, 0, TAR_BLOCK) == TAR_BLOCK && header[0] != 0) {
                monitor.checkCancelled();
                extractTarEntry(tar, header);
            }
        }
    }

    private void extractTarEntry(InputStream tar, byte[] header) throws IOException {
        String name = text(header, 0, 100);
        long mode = octal(header, 100, 8);
        long size = octal(header, 124, 12);
        char type = (char) header[156];

        LimitedInput content = new LimitedInput(tar, size);
        Path file = destination(name);
        if (file != null && type == '5') {
            Files.createDirectories(file);
        } else if (file != null && (type == '0' || type == 0)) {
            write(content, file);
            if ((mode & ANY_EXECUTE_BIT) != 0) {
                JavaLocator.makeExecutable(file);
            }
        }

        long padding = -size & (TAR_BLOCK - 1);
        tar.skipNBytes(content.remaining() + padding);
    }

    private void write(InputStream input, Path file) throws IOException {
        Files.createDirectories(file.getParent());
        try (OutputStream output = Files.newOutputStream(file)) {
            FileUtils.copy(input, output, monitor);
        }
    }

    /** Null for the top folder itself and for anything that points outside of the target. */
    private Path destination(String name) {
        int slash = name.replace('\\', '/').indexOf('/');
        if (slash < 0) {
            return null;
        }
        try {
            return FileUtils.resolveInside(target, name.substring(slash + 1));
        } catch (IOException _) {
            return null;
        }
    }

    private static String text(byte[] data, int offset, int length) {
        int end = offset;
        while (end < offset + length && data[end] != 0) {
            end++;
        }
        return new String(data, offset, end - offset, StandardCharsets.UTF_8).trim();
    }

    private static long octal(byte[] data, int offset, int length) {
        String digits = text(data, offset, length);
        return digits.isEmpty() ? 0 : Long.parseLong(digits, 8);
    }

    /** The content of one tar entry. */
    private static final class LimitedInput extends InputStream {

        private final InputStream input;
        private long left;

        LimitedInput(InputStream input, long size) {
            this.input = input;
            this.left = size;
        }

        @Override
        public int read() throws IOException {
            byte[] single = new byte[1];
            return read(single, 0, 1) < 0 ? -1 : single[0] & 0xFF;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (left == 0) {
                return -1;
            }
            int read = input.read(buffer, offset, (int) Math.min(length, left));
            if (read < 0) {
                throw new EOFException("Java archive is incomplete.");
            }
            left -= read;
            return read;
        }

        long remaining() {
            return left;
        }
    }
}
