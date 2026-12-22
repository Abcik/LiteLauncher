package net.litelauncher.backend.modpack;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.loader.InstallTarget;
import net.litelauncher.backend.loader.LoaderService;
import net.litelauncher.backend.loader.LoaderVersion;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Imports Modrinth modpacks and prepares them for launch. */
public final class ModpackService {

    private static final String EXTENSION = ".mrpack";
    private static final String UNFINISHED_PREFIX = ".import-";

    private final LoaderService loaders;
    private final DownloadService downloads;

    public ModpackService(LoaderService loaders, DownloadService downloads) {
        this.loaders = loaders;
        this.downloads = downloads;
    }

    /** All imported modpacks; broken ones are skipped. */
    public List<ModpackInstance> instances() {
        List<ModpackInstance> result = new ArrayList<>();
        try {
            for (Path directory : FileUtils.directories(LauncherPaths.modpacksDirectory())) {
                boolean unfinished = directory.getFileName().toString().startsWith(UNFINISHED_PREFIX);
                if (!unfinished && ModpackInstance.existsIn(directory)) {
                    addReadable(result, directory);
                }
            }
        } catch (IOException exception) {
            LauncherLog.error("Unable to read modpacks.", exception);
        }
        return result;
    }

    private static void addReadable(List<ModpackInstance> instances, Path directory) {
        try {
            instances.add(ModpackInstance.read(directory));
        } catch (IOException | RuntimeException exception) {
            LauncherLog.error("Unable to read modpack: " + directory.getFileName(), exception);
        }
    }

    /** Returns false when this version of the modpack is already imported. */
    public boolean importPack(Path file) throws IOException {
        if (!file.toString().toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
            throw new IOException("Only " + EXTENSION + " files are supported.");
        }

        try (ModpackArchive archive = new ModpackArchive(file)) {
            byte[] indexData = archive.readIndex();
            ModpackIndex index = ModpackIndex.parse(new String(indexData, StandardCharsets.UTF_8));
            String id = ModpackId.of(index.name(), index.versionId());
            Path target = directory(id);
            if (Files.exists(target)) {
                return false;
            }

            // Everything is prepared aside, so a broken modpack never shows up in the list.
            Path unfinished = directory(UNFINISHED_PREFIX + UUID.randomUUID());
            try {
                Files.createDirectories(unfinished);
                ModpackInstance instance = new ModpackInstance(unfinished, id, index.name(), index.versionId(),
                        index.minecraftVersion(), index.loader(), index.loaderVersion(), "", false,
                        archive.extractOverrides(unfinished));
                index.downloads(instance); // Fails now rather than at launch if the index is invalid.
                FileUtils.writeAtomic(instance.indexFile(), indexData);
                instance.write();
                FileUtils.move(unfinished, target);
            } finally {
                FileUtils.deleteTreeQuietly(unfinished);
            }
            LauncherLog.info("Modpack imported: " + id + " <- " + file.getFileName());
            return true;
        }
    }

    /** Installs the mod loader and downloads whatever is missing. */
    public ModpackInstance prepare(String id, TaskMonitor monitor) throws IOException, InterruptedException {
        String action = I18n.text("progress.preparingModpack");
        ModpackInstance instance = ModpackInstance.read(directory(id));

        if (!isLoaderInstalled(instance)) {
            monitor.report(0.02, action, instance.name());
            instance = instance.withLaunchVersion(installLoader(instance, monitor.section(0.02, 0.42)));
            instance.write();
        }

        monitor.checkCancelled();
        ModpackIndex index = ModpackIndex.parse(Files.readString(instance.indexFile()));
        downloads.download(index.downloads(instance), monitor.section(0.42, 0.99));
        if (!instance.installed()) {
            instance = instance.asInstalled();
            instance.write();
        }
        monitor.report(1.0, action, instance.name());
        return instance;
    }

    public void delete(String id) throws IOException {
        FileUtils.deleteTree(directory(id));
    }

    private static Path directory(String id) throws IOException {
        return FileUtils.resolveInside(LauncherPaths.modpacksDirectory(), id);
    }

    private static boolean isLoaderInstalled(ModpackInstance instance) {
        String id = instance.launchVersionId();
        if (id.isBlank()) {
            return false;
        }
        try {
            JsonObject json = Json.read(instance.versionsDirectory().resolve(id).resolve(id + ".json"));
            return id.equals(json.getString("id"));
        } catch (IOException _) {
            return false;
        }
    }

    private String installLoader(ModpackInstance instance, TaskMonitor monitor)
            throws IOException, InterruptedException {
        String ownId = "litelauncher-" + instance.id();
        InstallTarget target = new InstallTarget(instance.versionsDirectory(),
                instance.manifestDirectory().resolve("loader-work"), ownId);
        if (instance.loader() == null) {
            loaders.installVanilla(instance.minecraftVersion(), target);
            return ownId;
        }
        return loaders.install(loaderVersion(instance), target, monitor);
    }

    private static LoaderVersion loaderVersion(ModpackInstance instance) {
        String minecraft = instance.minecraftVersion();
        String version = instance.loaderVersion();
        return switch (instance.loader()) {
            case FABRIC -> LoaderVersion.fabric(minecraft, version);
            case QUILT -> LoaderVersion.quilt(minecraft, version);
            case FORGE -> LoaderVersion.forge(minecraft, version);
            case NEOFORGE -> LoaderVersion.neoForge(minecraft, version);
            case OPTIFINE -> throw new IllegalStateException("OptiFine cannot be a modpack loader.");
        };
    }
}
