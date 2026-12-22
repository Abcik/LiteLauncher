package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Sounds, languages and icons of the game. They are stored by hash, and an index gives them their names. */
final class GameAssets {

    private static final String RESOURCES_URL = "https://resources.download.minecraft.net/";

    private final JsonObject index;
    private final JsonObject objects;

    private GameAssets(JsonObject index) {
        this.index = index;
        this.objects = Json.object(index, "objects");
    }

    static GameAssets none() {
        return new GameAssets(new JsonObject());
    }

    static GameAssets read(DownloadFile indexFile) throws IOException {
        return new GameAssets(Json.read(indexFile.path()));
    }

    /** Returns null for a version without assets. */
    static DownloadFile indexDownload(GameVersion version) throws IOException {
        JsonObject index = version.assetIndex();
        if (index == null) {
            return null;
        }
        String id = Strings.first(index.getString("id"), version.assetsId());
        Path file = FileUtils.resolveInside(LauncherPaths.assetIndexesDirectory(), id + ".json");
        return new DownloadFile(index.getString("url", ""), file, index.getString("sha1", ""),
                index.getLong("size", 0), I18n.text("progress.downloadingAssetIndex"));
    }

    List<DownloadFile> downloads() throws IOException {
        String label = I18n.text("progress.downloadingAssets");
        List<DownloadFile> files = new ArrayList<>();
        for (String name : objects.keySet()) {
            String hash = hash(name);
            if (!hash.isEmpty()) {
                String url = RESOURCES_URL + hash.substring(0, 2) + "/" + hash;
                long size = objects.getObject(name).getLong("size", 0);
                files.add(new DownloadFile(url, objectFile(hash), hash, size, label));
            }
        }
        return files;
    }

    /** The stored file of an asset. Returns null when the asset is unknown or not downloaded. */
    Path find(String name) throws IOException {
        String hash = hash(name);
        if (hash.isEmpty()) {
            return null;
        }
        Path file = objectFile(hash);
        return Files.isRegularFile(file) ? file : null;
    }

    /** The folder a version old enough to know nothing about hashes reads its assets from. */
    Path directory(Path gameDirectory) {
        if (index.getBoolean("map_to_resources", false)) {
            return gameDirectory.resolve("resources"); // Before 1.6
        }
        if (index.getBoolean("virtual", false)) {
            return LauncherPaths.legacyAssetsDirectory(); // 1.6
        }
        return LauncherPaths.assetsDirectory();
    }

    /** Gives assets their real names for the versions that need it. */
    void copyForOldVersions(Path gameDirectory, TaskMonitor monitor) throws IOException {
        Path target = directory(gameDirectory);
        if (target.equals(LauncherPaths.assetsDirectory())) {
            return;
        }
        for (String name : objects.keySet()) {
            monitor.checkCancelled();
            Path source = find(name);
            if (source == null) {
                continue;
            }
            Path copy = FileUtils.resolveInside(target, name);
            if (!Files.isRegularFile(copy) || Files.size(copy) != Files.size(source)) {
                FileUtils.copyAtomic(source, copy);
            }
        }
    }

    private String hash(String name) {
        String hash = Json.object(objects, name).getString("hash", "");
        return hash.length() > 2 ? hash : "";
    }

    private static Path objectFile(String hash) throws IOException {
        return FileUtils.resolveInside(LauncherPaths.assetObjectsDirectory(), hash.substring(0, 2) + "/" + hash);
    }
}
