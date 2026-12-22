package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Skins from Ely.by: the game gets them when Mojang's authlib is replaced with the one built by
 * Ely.by. The launcher's server lists which build replaces which version.
 */
public final class ElyByAuthlib {

    private static final String MANIFEST_URL = "https://litelauncher.net/api/v1/launcher/ely_manifest.json";
    private static final int SCHEMA_VERSION = 1;
    private static final int TIMEOUT_SECONDS = 12;

    private final DownloadService downloads;
    /** Builds by the version they replace. */
    private volatile Map<String, Build> builds;
    private boolean refreshed;

    private record Build(String version, String url, String sha1, long size) {

        private DownloadFile download() throws IOException {
            String path = "by/ely/authlib/" + version + "/authlib-" + version + ".jar";
            return new DownloadFile(url, FileUtils.resolveInside(LauncherPaths.librariesDirectory(), path),
                    sha1, size, I18n.text("progress.downloadingLibraries"));
        }
    }

    public ElyByAuthlib(DownloadService downloads) {
        this.downloads = downloads;
        this.builds = readCache();
    }

    /** Updates the list of builds, once per session. Without a network the saved one is used. */
    public synchronized void refresh() throws InterruptedException {
        if (refreshed) {
            return;
        }
        try {
            HttpRequest request = Http.request(MANIFEST_URL, TIMEOUT_SECONDS)
                    .version(HttpClient.Version.HTTP_1_1)
                    .build();
            JsonObject manifest = Json.parse(Http.getText(request));
            builds = parse(manifest);
            Json.write(LauncherPaths.elyByAuthlibManifestFile(), manifest);
            LauncherLog.info("Ely.by Authlib list updated: " + builds.size() + " builds");
        } catch (IOException exception) {
            LauncherLog.error("Unable to update Ely.by Authlib list.", exception);
        }
        refreshed = true;
    }

    private static Map<String, Build> readCache() {
        Path cache = LauncherPaths.elyByAuthlibManifestFile();
        if (!Files.isRegularFile(cache)) {
            return Map.of();
        }
        try {
            return parse(Json.read(cache));
        } catch (IOException exception) {
            LauncherLog.error("Unable to read saved Ely.by Authlib list.", exception);
            return Map.of();
        }
    }

    private static Map<String, Build> parse(JsonObject manifest) throws IOException {
        if (manifest.getInt("schemaVersion", 0) != SCHEMA_VERSION) {
            throw new IOException("Unknown format of Ely.by Authlib list.");
        }
        JsonObject libraries = Json.object(manifest, "libraries");
        Map<String, Build> builds = new HashMap<>();
        for (String replaced : libraries.keySet()) {
            Build build = parseBuild(replaced, Json.object(libraries, replaced));
            if (build != null) {
                builds.put(replaced, build);
            }
        }
        return builds;
    }

    /** Returns null for an entry that cannot be trusted. */
    private static Build parseBuild(String replaced, JsonObject json) {
        String version = json.getString("name", "").replaceFirst("^authlib-(.+)\\.jar$", "$1");
        String url = json.getString("url", "");
        String sha1 = json.getString("sha1", "").toLowerCase(Locale.ROOT);
        long size = json.getLong("size", 0);
        boolean valid = version.startsWith(replaced + "-ely.")
                && version.matches("[A-Za-z0-9._+-]+")
                && url.startsWith("https://")
                && sha1.matches("[0-9a-f]{40}")
                && size > 0;
        return valid ? new Build(version, url, sha1, size) : null;
    }

    /**
     * Downloads the build for this version of the game.
     *
     * @return null when there is none; the game then starts without skins from Ely.by
     */
    Path prepare(GameVersion version, TaskMonitor monitor) throws InterruptedException {
        try {
            DownloadFile file = find(version);
            if (file == null) {
                return null;
            }
            monitor.report(0.0, I18n.text("progress.checkingFiles"), "Ely.by Authlib");
            downloads.download(file, monitor);
            LauncherLog.info("Ely.by Authlib is used: " + file.path().getFileName());
            return file.path();
        } catch (IOException exception) {
            LauncherLog.error("Unable to prepare Ely.by Authlib.", exception);
            return null;
        }
    }

    private DownloadFile find(GameVersion version) throws IOException, InterruptedException {
        List<String> authlibs = version.libraries().stream()
                .filter(ElyByAuthlib::isReplaceable)
                .map(library -> library.maven().version())
                .distinct()
                .toList();
        if (authlibs.size() != 1) {
            LauncherLog.info("Ely.by Authlib is not used, the game has these ones: " + authlibs);
            return null;
        }
        String authlib = authlibs.getFirst();
        if (!builds.containsKey(authlib)) {
            refresh();
        }
        Build build = builds.get(authlib);
        if (build == null) {
            LauncherLog.info("There is no Ely.by Authlib for " + authlib);
            return null;
        }
        return build.download();
    }

    static boolean isReplaceable(Library library) {
        return library.is("com.mojang", "authlib");
    }
}
