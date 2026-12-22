package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.download.DownloadException;
import net.litelauncher.backend.manifest.VersionManifest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/** Collects the files a version consists of and downloads the ones Mojang has. */
final class VersionResolver {

    private final VersionManifest manifest;

    VersionResolver(VersionManifest manifest) {
        this.manifest = manifest;
    }

    GameVersion resolve(LaunchEnvironment environment) throws IOException, InterruptedException {
        LinkedList<JsonObject> chain = new LinkedList<>();
        Set<String> visited = new HashSet<>();
        String id = environment.versionId();
        while (!id.isBlank()) {
            if (!visited.add(id)) {
                throw new IOException("Version inherits from itself: " + id);
            }
            JsonObject json = load(id, environment);
            chain.addFirst(json);
            id = json.getString("inheritsFrom", "");
        }
        LauncherLog.info("Version chain, launched one first: " + visited);
        return new GameVersion(environment.versionId(), List.copyOf(chain));
    }

    private JsonObject load(String id, LaunchEnvironment environment) throws IOException, InterruptedException {
        Path file = environment.versionJson(id);
        if (Files.isRegularFile(file)) {
            try {
                return Json.read(file);
            } catch (IOException exception) {
                LauncherLog.error("Unable to read version file, downloading it again: " + file, exception);
            }
        }

        JsonObject json;
        try {
            json = manifest.downloadVersion(id, environment.sharedVersions());
        } catch (IOException exception) {
            throw new DownloadException("Unable to download version file: " + id, exception);
        }
        if (json == null) {
            throw new IOException("Version was not found: " + id);
        }
        return json;
    }
}
