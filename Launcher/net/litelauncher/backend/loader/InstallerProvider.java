package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Forge and NeoForge: only their own installer knows how to build them. It runs in an empty folder
 * that looks like .minecraft, and the result is moved from there to the right place.
 */
abstract class InstallerProvider implements LoaderProvider {

    static final int LIST_TIMEOUT_SECONDS = 35;

    private final DownloadService downloads;

    InstallerProvider(DownloadService downloads) {
        this.downloads = downloads;
    }

    abstract String installerUrl(LoaderVersion loader);

    /** Tells this loader's version from others the installer may have created. The id is in lower case. */
    abstract boolean matches(String versionId, JsonObject json);

    @Override
    public String install(LoaderVersion loader, InstallTarget target, TaskMonitor monitor)
            throws IOException, InterruptedException {
        InstallerJar installer = InstallerJar.download(loader, installerUrl(loader), downloads,
                monitor.section(0.0, 0.55));

        Path staging = target.work().resolve("installer-staging");
        FileUtils.deleteTreeQuietly(staging);
        try {
            Files.createDirectories(staging);
            // The installer refuses to work without this file.
            Files.writeString(staging.resolve("launcher_profiles.json"), "{\"profiles\":{}}");

            monitor.report(0.60, I18n.text("progress.installingLoader"), loader.type().title());
            installer.run(List.of("--installClient", staging.toAbsolutePath().toString()),
                    staging, target.work().resolve("loader-installer.log"), monitor);

            monitor.checkCancelled();
            copyMissing(staging.resolve("libraries"), LauncherPaths.librariesDirectory(), monitor);
            return takeVersion(loader, staging.resolve("versions"), target.versions(), monitor);
        } finally {
            FileUtils.deleteTreeQuietly(staging);
        }
    }

    private String takeVersion(LoaderVersion loader, Path created, Path versions, TaskMonitor monitor)
            throws IOException {
        Path best = null;
        String bestId = null;
        int bestScore = -1;
        for (Path directory : FileUtils.directories(created)) {
            Path jsonFile = findJson(directory);
            if (jsonFile == null) {
                continue;
            }
            JsonObject json = Json.read(jsonFile);
            String id = json.getString("id", directory.getFileName().toString());
            int score = score(loader, id, json);
            if (score > bestScore) {
                best = jsonFile;
                bestId = id;
                bestScore = score;
            }
        }
        if (best == null) {
            throw new IOException("Loader installer did not create a version.");
        }

        Path target = FileUtils.resolveInside(versions, bestId);
        Path expectedJson = best.resolveSibling(bestId + ".json");
        if (!best.equals(expectedJson)) {
            FileUtils.moveReplacing(best, expectedJson);
        }
        FileUtils.deleteTreeQuietly(target);
        copyMissing(best.getParent(), target, monitor);
        return bestId;
    }

    /** The installer also creates the plain Minecraft version; the loader's own one gets the most points. */
    private int score(LoaderVersion loader, String id, JsonObject json) {
        String lowerId = id.toLowerCase(Locale.ROOT);
        int score = 0;
        if (!id.equals(loader.minecraftVersion())) {
            score += 2;
        }
        if (json.getString("inheritsFrom", "").equals(loader.minecraftVersion())) {
            score += 3;
        }
        if (lowerId.contains(loader.version().toLowerCase(Locale.ROOT))) {
            score += 4;
        }
        if (matches(lowerId, json)) {
            score += 8;
        }
        if (id.equals(loader.id())) {
            score += 16;
        }
        return score;
    }

    private static Path findJson(Path directory) throws IOException {
        Path usual = directory.resolve(directory.getFileName() + ".json");
        if (Files.isRegularFile(usual)) {
            return usual;
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(file -> file.toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .filter(Files::isRegularFile)
                    .findFirst()
                    .orElse(null);
        }
    }

    private static void copyMissing(Path source, Path target, TaskMonitor monitor) throws IOException {
        if (!Files.isDirectory(source)) {
            return;
        }
        List<Path> files;
        try (Stream<Path> tree = Files.walk(source)) {
            files = tree.filter(Files::isRegularFile).toList();
        }
        for (Path file : files) {
            monitor.checkCancelled();
            Path copy = target.resolve(source.relativize(file).toString());
            if (!Files.isRegularFile(copy) || Files.size(copy) != Files.size(file)) {
                FileUtils.copyAtomic(file, copy);
            }
        }
    }
}
