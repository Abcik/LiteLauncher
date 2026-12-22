package net.litelauncher.backend.modpack;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** An .mrpack file. Sizes are limited because a tiny archive can unpack into terabytes. */
final class ModpackArchive implements AutoCloseable {

    private static final long MB = 1024L * 1024;
    private static final long MAX_INDEX_BYTES = 16 * MB;
    private static final long MAX_FILE_BYTES = 2560 * MB;
    private static final long MAX_TOTAL_BYTES = 10240 * MB;
    /** Client files come second to replace the common ones. */
    private static final List<String> OVERRIDE_FOLDERS = List.of("overrides/", "client-overrides/");

    private final ZipFile zip;
    private long totalBytes;

    ModpackArchive(Path file) throws IOException {
        zip = new ZipFile(file.toFile());
    }

    byte[] readIndex() throws IOException {
        ZipEntry entry = zip.getEntry(ModpackIndex.FILE_NAME);
        if (entry == null) {
            throw new IOException(ModpackIndex.FILE_NAME + " is missing.");
        }
        try (InputStream input = zip.getInputStream(entry)) {
            byte[] data = input.readNBytes((int) MAX_INDEX_BYTES + 1);
            if (data.length > MAX_INDEX_BYTES) {
                throw new IOException("Modpack index is too large.");
            }
            return data;
        }
    }

    /** Unpacks the files that come inside the modpack. Returns their keys in the folder. */
    Set<String> extractOverrides(Path directory) throws IOException {
        ModpackFolder folder = new ModpackFolder(directory);
        Set<String> files = new HashSet<>();
        for (String prefix : OVERRIDE_FOLDERS) {
            Set<Path> extracted = new HashSet<>();
            for (ZipEntry entry : Collections.list(zip.entries())) {
                String name = ModpackFolder.normalize(entry.getName());
                if (!name.startsWith(prefix) || name.equals(prefix)) {
                    continue;
                }
                Path target = folder.resolve(name.substring(prefix.length()));
                if (entry.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                if (!extracted.add(target)) {
                    throw new IOException("Duplicate override: " + name);
                }
                extract(entry, target);
                files.add(folder.key(target));
            }
        }
        return files;
    }

    private void extract(ZipEntry entry, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        long fileBytes = 0;
        try (InputStream input = zip.getInputStream(entry);
             OutputStream output = Files.newOutputStream(target)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                fileBytes += read;
                totalBytes += read;
                if (fileBytes > MAX_FILE_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                    throw new IOException("Modpack overrides are too large.");
                }
                output.write(buffer, 0, read);
            }
        }
    }

    @Override
    public void close() throws IOException {
        zip.close();
    }
}
