package net.litelauncher.backend.launch;

import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.TaskMonitor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Unpacks native code of the libraries: old versions load it from a folder instead of jars. */
final class NativeLibraries {

    private final Path directory;
    private final TaskMonitor monitor;

    NativeLibraries(Path directory, TaskMonitor monitor) {
        this.directory = directory;
        this.monitor = monitor;
    }

    void extract(GameVersion version) throws IOException {
        Files.createDirectories(directory);
        for (Library library : version.libraries()) {
            if (library.natives() != null) {
                extract(library);
            }
        }
    }

    private void extract(Library library) throws IOException {
        try (ZipFile zip = new ZipFile(library.natives().path().toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                monitor.checkCancelled();
                boolean excluded = library.nativeExcludes().stream().anyMatch(entry.getName()::startsWith);
                if (!entry.isDirectory() && !excluded) {
                    extract(zip, entry);
                }
            }
        }
    }

    /** A file in place is not touched: another running game may be using it. */
    private void extract(ZipFile zip, ZipEntry entry) throws IOException {
        Path target = FileUtils.resolveInside(directory, entry.getName());
        if (Files.isRegularFile(target) && Files.size(target) == entry.getSize()) {
            return;
        }
        try (InputStream input = zip.getInputStream(entry)) {
            FileUtils.copyAtomic(input, target);
        }
    }
}
