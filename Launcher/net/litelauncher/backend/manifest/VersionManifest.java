package net.litelauncher.backend.manifest;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Mojang's list of all versions. It is kept on disk for offline use and in memory between refreshes. */
public final class VersionManifest {

    private static final String URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final int MANIFEST_TIMEOUT_SECONDS = 12;
    private static final int VERSION_TIMEOUT_SECONDS = 30;

    private volatile Map<String, Entry> entries;

    public record Entry(String id, VersionType type, String url, long releaseTime) {
    }

    /** All versions, newest first; empty when the launcher has never been online. */
    public Collection<Entry> entries() {
        return known().values();
    }

    public long releaseTime(String id) {
        Entry entry = known().get(id);
        return entry == null ? 0 : entry.releaseTime();
    }

    public void refresh() throws IOException, InterruptedException {
        String text = Http.getText(URL, MANIFEST_TIMEOUT_SECONDS);
        entries = parse(text);
        try {
            FileUtils.writeAtomic(LauncherPaths.versionManifestFile(), text);
        } catch (IOException exception) {
            LauncherLog.error("Unable to cache version manifest.", exception);
        }
    }

    /** Downloads the JSON file of an official version into its folder. Returns null for an unknown version. */
    public JsonObject downloadVersion(String id, Path versionsDirectory) throws IOException, InterruptedException {
        Entry entry = known().get(id);
        if (entry == null) {
            // It may have been released after the last refresh.
            refresh();
            entry = known().get(id);
        }
        if (entry == null) {
            return null;
        }

        LauncherLog.info("Downloading version JSON: " + id + " <- " + entry.url());
        String text = Http.getText(entry.url(), VERSION_TIMEOUT_SECONDS);
        JsonObject json = Json.parse(text);
        FileUtils.writeAtomic(FileUtils.resolveInside(versionsDirectory, id + "/" + id + ".json"), text);
        return json;
    }

    private synchronized Map<String, Entry> known() {
        if (entries == null) {
            entries = readCached();
        }
        return entries;
    }

    private static Map<String, Entry> readCached() {
        Path file = LauncherPaths.versionManifestFile();
        if (!Files.exists(file)) {
            return Map.of();
        }
        try {
            return parse(Files.readString(file));
        } catch (IOException exception) {
            LauncherLog.error("Unable to read cached version manifest.", exception);
            return Map.of();
        }
    }

    private static Map<String, Entry> parse(String text) throws IOException {
        Map<String, Entry> result = new LinkedHashMap<>();
        for (JsonObject json : Json.objects(Json.parse(text).getArray("versions"))) {
            String id = json.getString("id", "");
            if (!id.isBlank()) {
                result.put(id, new Entry(id, VersionJson.type(json), json.getString("url", ""),
                        VersionJson.releaseTime(json)));
            }
        }
        return result;
    }
}
