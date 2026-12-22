package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.manifest.VersionJson;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything needed to run a version, merged from its file and the files it inherits from. */
final class GameVersion {

    private final Map<String, Library> libraries = new LinkedHashMap<>();
    private final JsonArray jvmArguments = new JsonArray();
    private final JsonArray gameArguments = new JsonArray();
    private final String launchId;

    private String id;
    private String type = "release";
    private String mainClass = "";
    private String legacyArguments = "";
    private String assetsId = "legacy";
    private JsonObject assetIndex;
    private int javaMajor = Runtime.version().feature();

    private String jarId = "";
    private String clientId = "";
    private String clientType = "release";
    private long clientReleaseTime;
    private JsonObject client = new JsonObject();

    /**
     * @param launchId the version chosen for launch
     * @param chain    version files from the oldest ancestor to the chosen version itself
     */
    GameVersion(String launchId, List<JsonObject> chain) throws IOException {
        this.launchId = launchId;
        this.id = launchId;
        for (JsonObject json : chain) {
            merge(json);
        }
        if (mainClass.isBlank()) {
            throw new IOException("Version has no main class: " + launchId);
        }
    }

    private void merge(JsonObject json) throws IOException {
        id = json.getString("id", id);
        type = json.getString("type", type);
        mainClass = json.getString("mainClass", mainClass);
        jarId = json.getString("jar", jarId);
        assetsId = json.getString("assets", assetsId);
        assetIndex = json.getObject("assetIndex", assetIndex);
        javaMajor = Json.object(json, "javaVersion").getInt("majorVersion", javaMajor);
        mergeClient(json);
        mergeLibraries(json);

        // Before 1.13 arguments are one line, and a child replaces it instead of adding to it.
        legacyArguments = Strings.first(json.getString("minecraftArguments"), legacyArguments);
        JsonObject arguments = Json.object(json, "arguments");
        jvmArguments.addAll(arguments.getArray("jvm", new JsonArray()));
        gameArguments.addAll(arguments.getArray("game", new JsonArray()));
    }

    private void mergeClient(JsonObject json) {
        JsonObject download = Json.object(json, "downloads", "client");
        if (download.isEmpty()) {
            return;
        }
        client = download;
        clientId = id;
        clientType = json.getString("type", clientType);
        clientReleaseTime = VersionJson.releaseTime(json);
    }

    private void mergeLibraries(JsonObject json) throws IOException {
        for (JsonObject library : Json.objects(json.getArray("libraries"))) {
            if (Rules.allow(library.getArray("rules"))) {
                libraries.put(Library.key(library), Library.parse(library));
            }
        }
    }

    /** The version chosen for launch. */
    String launchId() {
        return launchId;
    }

    /** The name the chosen version gives itself; usually the same as {@link #launchId}. */
    String id() {
        return id;
    }

    String type() {
        return type;
    }

    String mainClass() {
        return mainClass;
    }

    List<Library> libraries() {
        return new ArrayList<>(libraries.values());
    }

    boolean hasLibrary(String group, String artifact) {
        return libraries.values().stream().anyMatch(library -> library.is(group, artifact));
    }

    JsonArray jvmArguments() {
        return jvmArguments;
    }

    JsonArray gameArguments() {
        return gameArguments;
    }

    String legacyArguments() {
        return legacyArguments;
    }

    String assetsId() {
        return assetsId;
    }

    /** Null when the version has no assets. */
    JsonObject assetIndex() {
        return assetIndex;
    }

    int javaMajor() {
        return javaMajor;
    }

    /** The version whose jar must be used, empty when the file does not insist on any. */
    String jarId() {
        return jarId;
    }

    /** The Minecraft version the client is downloaded from, empty when there is no download. */
    String clientId() {
        return clientId;
    }

    /** Address, size and SHA-1 of the client. */
    JsonObject client() {
        return client;
    }

    String clientType() {
        return clientType;
    }

    /** Milliseconds, zero when unknown. */
    long clientReleaseTime() {
        return clientReleaseTime;
    }

    /** "1.21.1" even when a mod loader or a modpack is launched. */
    String minecraftId() {
        return Strings.first(clientId, jarId, launchId);
    }
}
