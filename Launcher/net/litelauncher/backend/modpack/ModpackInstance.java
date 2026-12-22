package net.litelauncher.backend.modpack;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.loader.LoaderType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/**
 * An imported modpack: a game folder of its own with the launcher's notes about it.
 *
 * @param loader          null for a modpack without a mod loader
 * @param launchVersionId empty until the mod loader is installed
 * @param installed       all files have been downloaded at least once
 * @param overrides       files that came inside the modpack and replace the downloaded ones
 */
public record ModpackInstance(
        Path directory,
        String id,
        String name,
        String versionId,
        String minecraftVersion,
        LoaderType loader,
        String loaderVersion,
        String launchVersionId,
        boolean installed,
        Set<String> overrides
) {

    static final String METADATA_FILE = "litelauncher-modpack.json";

    private static final int SCHEMA_VERSION = 1;
    private static final String NO_LOADER = "VANILLA";

    public Path versionsDirectory() {
        return directory.resolve("versions");
    }

    Path manifestDirectory() {
        return directory.resolve("manifest");
    }

    Path indexFile() {
        return manifestDirectory().resolve(ModpackIndex.FILE_NAME);
    }

    ModpackInstance withLaunchVersion(String id) {
        return new ModpackInstance(directory, this.id, name, versionId, minecraftVersion, loader, loaderVersion,
                id, installed, overrides);
    }

    ModpackInstance asInstalled() {
        return new ModpackInstance(directory, id, name, versionId, minecraftVersion, loader, loaderVersion,
                launchVersionId, true, overrides);
    }

    static boolean existsIn(Path directory) {
        return Files.isRegularFile(directory.resolve(METADATA_FILE));
    }

    static ModpackInstance read(Path directory) throws IOException {
        JsonObject json = Json.read(directory.resolve(METADATA_FILE));
        String id = required(json, "id");
        if (json.getInt("schemaVersion", 0) != SCHEMA_VERSION || !directory.endsWith(id)) {
            throw new IOException("Unknown modpack metadata.");
        }

        LoaderType loader = loader(required(json, "loader"));
        ModpackInstance instance = new ModpackInstance(directory, id, required(json, "name"),
                required(json, "versionId"), required(json, "minecraftVersion"),
                loader, loader == null ? "" : required(json, "loaderVersion"),
                json.getString("launchVersionId", ""), json.getBoolean("installed", false),
                overrides(json, directory));
        if (!Files.isRegularFile(instance.indexFile())) {
            throw new IOException("Modpack index is missing.");
        }
        return instance;
    }

    void write() throws IOException {
        JsonObject json = new JsonObject();
        json.put("schemaVersion", SCHEMA_VERSION);
        json.put("id", id);
        json.put("name", name);
        json.put("versionId", versionId);
        json.put("minecraftVersion", minecraftVersion);
        json.put("loader", loader == null ? NO_LOADER : loader.name());
        json.put("loaderVersion", loaderVersion);
        json.put("launchVersionId", launchVersionId);
        json.put("installed", installed);
        json.put("overrideFiles", new JsonArray(overrides.stream().sorted().toList()));
        Json.write(directory.resolve(METADATA_FILE), json);
    }

    private static LoaderType loader(String name) throws IOException {
        if (name.equals(NO_LOADER)) {
            return null;
        }
        try {
            return LoaderType.valueOf(name);
        } catch (IllegalArgumentException exception) {
            throw new IOException("Unknown mod loader: " + name, exception);
        }
    }

    private static Set<String> overrides(JsonObject json, Path directory) throws IOException {
        ModpackFolder folder = new ModpackFolder(directory);
        Set<String> result = new HashSet<>();
        for (Object file : json.getArray("overrideFiles", new JsonArray())) {
            result.add(folder.key(folder.resolve(String.valueOf(file))));
        }
        return result;
    }

    private static String required(JsonObject json, String key) throws IOException {
        String value = json.getString(key, "");
        if (value.isBlank()) {
            throw new IOException("Modpack metadata has no " + key + ".");
        }
        return value;
    }
}
