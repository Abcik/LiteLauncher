package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.backend.platform.OperatingSystem;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/**
 * A library of a version. It has a jar for the classpath, a jar with native code to unpack, or both.
 *
 * @param maven          null when the name is not a Maven one
 * @param jar            null when there are only natives
 * @param natives        null when there are none for this system
 * @param nativeExcludes prefixes of the files that must not be unpacked
 */
record Library(String name, MavenName maven, DownloadFile jar, DownloadFile natives, Set<String> nativeExcludes) {

    private static final String DEFAULT_REPOSITORY = "https://libraries.minecraft.net/";

    static Library parse(JsonObject json) throws IOException {
        String name = json.getString("name", "");
        MavenName maven = MavenName.parse(name);
        String repository = Strings.first(json.getString("url"), DEFAULT_REPOSITORY);

        DownloadFile natives = parseNatives(json, maven, repository);
        DownloadFile jar = null;
        JsonObject artifact = Json.object(json, "downloads", "artifact");
        if (!artifact.isEmpty() || natives == null) {
            jar = download(artifact, maven, repository, "progress.downloadingLibraries");
        }
        return new Library(name, maven, jar, natives, parseExcludes(json));
    }

    /** Before 1.19 natives are in separate jars, one for every system. */
    private static DownloadFile parseNatives(JsonObject json, MavenName maven, String repository) throws IOException {
        String system = OperatingSystem.current().minecraftRuleName();
        String classifier = Json.object(json, "natives").getString(system, "");
        if (classifier.isBlank() || maven == null) {
            return null;
        }
        boolean is64Bit = System.getProperty("os.arch", "").contains("64");
        classifier = classifier.replace("${arch}", is64Bit ? "64" : "32");
        JsonObject artifact = Json.object(json, "downloads", "classifiers", classifier);
        return download(artifact, maven.withClassifier(classifier), repository, "progress.downloadingNatives");
    }

    /** Mod loaders often give nothing but a name and a repository; the rest follows from them. */
    private static DownloadFile download(JsonObject artifact, MavenName maven, String repository, String label)
            throws IOException {
        String path = Strings.first(artifact.getString("path"), maven == null ? "" : maven.path());
        path = path.replace('\\', '/').replaceFirst("^/*(libraries/)?", "");
        if (path.isEmpty()) {
            return null;
        }
        String url = Strings.first(artifact.getString("url"),
                repository.endsWith("/") ? repository + path : repository + "/" + path);
        return new DownloadFile(url, FileUtils.resolveInside(LauncherPaths.librariesDirectory(), path),
                artifact.getString("sha1", ""), artifact.getLong("size", 0), I18n.text(label));
    }

    private static Set<String> parseExcludes(JsonObject json) {
        Set<String> excludes = new HashSet<>();
        excludes.add("META-INF/");
        for (Object prefix : Json.object(json, "extract").getArray("exclude", new JsonArray())) {
            excludes.add(String.valueOf(prefix));
        }
        return excludes;
    }

    /** Libraries with the same key replace each other when versions are merged. */
    static String key(JsonObject json) {
        String name = json.getString("name", "");
        MavenName maven = MavenName.parse(name);
        if (maven == null) {
            return name;
        }
        // Mojang lists one library several times, with different versions for different systems.
        JsonArray rules = json.getArray("rules");
        return rules == null ? maven.moduleKey() : maven.moduleKey() + "|" + Json.compact(rules);
    }

    boolean is(String group, String artifact) {
        return maven != null && maven.is(group, artifact);
    }
}
