package net.litelauncher.backend.java;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.platform.Architecture;
import net.litelauncher.backend.platform.OperatingSystem;

import java.io.IOException;

/** The list of Java builds the launcher can install. */
final class JavaManifest {

    private static final String URL = "https://litelauncher.net/api/v1/launcher/java_manifest.json";
    private static final int SCHEMA_VERSION = 1;
    private static final int ATTEMPTS = 3;
    private static final int TIMEOUT_SECONDS = 30;

    private final JsonObject runtimes;

    private JavaManifest(JsonObject runtimes) {
        this.runtimes = runtimes;
    }

    static JavaManifest load() throws IOException, InterruptedException {
        IOException lastError = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            String text;
            try {
                text = Http.getText(URL, TIMEOUT_SECONDS);
            } catch (IOException exception) {
                lastError = exception;
                continue;
            }
            return parse(text);
        }
        throw new IOException("Unable to load Java runtime manifest.", lastError);
    }

    private static JavaManifest parse(String text) throws IOException {
        JsonObject root = Json.parse(text);
        if (root.getInt("schemaVersion", 0) != SCHEMA_VERSION) {
            throw new IOException("Unsupported Java manifest schema version.");
        }
        return new JavaManifest(Json.object(root, "runtimes"));
    }

    boolean contains(int major, Architecture architecture) {
        return !find(major, architecture).isEmpty();
    }

    JavaPackage get(int major, Architecture architecture) throws IOException {
        JsonObject json = find(major, architecture);
        if (json.isEmpty()) {
            throw new IOException("Java " + major + " is unavailable for "
                    + OperatingSystem.current() + "/" + architecture + ".");
        }

        JavaPackage result = new JavaPackage(json.getString("name", ""), json.getString("url", ""),
                json.getString("sha1", ""), json.getLong("size", 0));
        if (!result.isZip() && !result.isTarGz()) {
            throw new IOException("Unsupported Java archive in manifest: " + result.name());
        }
        if (result.url().isBlank() || result.size() <= 0 || !result.sha1().matches("[0-9a-fA-F]{40}")) {
            throw new IOException("Incomplete Java package in manifest: " + result.name());
        }
        return result;
    }

    private JsonObject find(int major, Architecture architecture) {
        String system = OperatingSystem.current().javaManifestName();
        return Json.object(runtimes, Integer.toString(major), system, architecture.id());
    }
}
