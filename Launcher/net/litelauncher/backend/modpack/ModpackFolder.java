package net.litelauncher.backend.modpack;

import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.platform.OperatingSystem;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The game folder of a modpack. Paths from the modpack may not leave it or touch the launcher's files in it. */
final class ModpackFolder {

    private static final Set<String> RESERVED = Set.of(ModpackInstance.METADATA_FILE, "manifest", "versions");

    private final Path root;

    ModpackFolder(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    Path resolve(String relative) throws IOException {
        String path = normalize(relative);
        boolean absolute = path.startsWith("/") || path.matches("[A-Za-z]:.*");
        if (path.isBlank() || absolute || List.of(path.split("/")).contains("..")) {
            throw new IOException("Invalid modpack path: " + relative);
        }

        Path file = FileUtils.resolveInside(root, path);
        String top = root.relativize(file).getName(0).toString().toLowerCase(Locale.ROOT);
        if (RESERVED.contains(top) || top.startsWith(".litelauncher")) {
            throw new IOException("Modpack path targets launcher metadata: " + relative);
        }
        return file;
    }

    /** The same text for the same file, however its path was written. */
    String key(Path file) {
        String key = root.relativize(file).toString().replace('\\', '/');
        return OperatingSystem.isWindows() ? key.toLowerCase(Locale.ROOT) : key;
    }

    static String normalize(String path) {
        String result = path.replace('\\', '/');
        while (result.startsWith("./")) {
            result = result.substring(2);
        }
        return result;
    }
}
