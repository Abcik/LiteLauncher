package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.manifest.VersionManifest;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.net.http.HttpTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * OptiFine has an installer with a window and no command line, so the launcher does its work: patches
 * the vanilla client, puts the libraries in place and writes the version file.
 *
 * The official site has no API either; builds are listed and served by the BMCLAPI mirror.
 */
final class OptiFineProvider implements LoaderProvider {

    private static final String MIRROR = "https://bmclapi2.bangbang93.com/optifine/";
    /** The mirror answers within a second or not at all, so it is better to ask again than to wait. */
    private static final int LIST_TIMEOUT_SECONDS = 8;
    private static final int LIST_ATTEMPTS = 4;
    private static final String DEFAULT_LAUNCH_WRAPPER = "net.minecraft:launchwrapper:1.12";

    private final DownloadService downloads;
    private final VersionManifest manifest;

    OptiFineProvider(DownloadService downloads, VersionManifest manifest) {
        this.downloads = downloads;
        this.manifest = manifest;
    }

    @Override
    public LoaderVersion findLatest(String minecraftVersion) throws IOException, InterruptedException {
        String list = loadList(MIRROR + Http.pathSegment(minecraftVersion));

        Map<String, String> artifacts = new LinkedHashMap<>();
        List<String> stable = new ArrayList<>();
        for (JsonObject build : Json.objects(Json.parseArray(list))) {
            String type = build.getString("type", "");
            String patch = build.getString("patch", "");
            if (type.isBlank() || patch.isBlank()
                    || !build.getString("mcversion", minecraftVersion).equals(minecraftVersion)) {
                continue;
            }
            String version = (type + "_" + patch).replace(' ', '_');
            artifacts.put(version, type + "/" + patch);
            if (!build.getString("filename", "").startsWith("preview_")) {
                stable.add(version);
            }
        }

        String latest = BuildOrder.latestStable(stable);
        if (latest == null) {
            latest = BuildOrder.latest(artifacts.keySet().stream());
        }
        return latest == null ? null : LoaderVersion.optiFine(minecraftVersion, latest, artifacts.get(latest));
    }

    private static String loadList(String url) throws IOException, InterruptedException {
        for (int attempt = 1; attempt < LIST_ATTEMPTS; attempt++) {
            try {
                return Http.getText(url, LIST_TIMEOUT_SECONDS);
            } catch (HttpTimeoutException _) {
                LauncherLog.info("OptiFine mirror does not answer, trying again.");
            }
        }
        return Http.getText(url, LIST_TIMEOUT_SECONDS);
    }

    @Override
    public String install(LoaderVersion loader, InstallTarget target, TaskMonitor monitor)
            throws IOException, InterruptedException {
        String minecraft = loader.minecraftVersion();
        String title = loader.type().title();
        monitor.report(0.02, I18n.text("progress.downloadingLoader"), title);
        InstallerJar installer = InstallerJar.download(loader, downloadUrl(loader), downloads,
                monitor.section(0.02, 0.30));
        Path client = ensureClient(minecraft, target.versions(), monitor.section(0.30, 0.55));

        monitor.report(0.58, I18n.text("progress.installingLoader"), title);
        String version = minecraft + "_" + loader.version();
        Path library = library("optifine/OptiFine/" + version + "/OptiFine-" + version + ".jar");
        createLibrary(installer, client, library, target.work(), monitor);

        JsonObject profile = createProfile(loader, "optifine:OptiFine:" + version, installLaunchWrapper(installer));
        target.writeVersion(loader.id(), profile);
        return loader.id();
    }

    private static String downloadUrl(LoaderVersion loader) {
        String[] typeAndPatch = loader.artifactVersion().split("/", 2);
        return MIRROR + Http.pathSegment(loader.minecraftVersion())
                + "/" + Http.pathSegment(typeAndPatch[0]) + "/" + Http.pathSegment(typeAndPatch[1]);
    }

    /** The patcher needs the vanilla client even when this version has never been launched. */
    private Path ensureClient(String minecraftVersion, Path versions, TaskMonitor monitor)
            throws IOException, InterruptedException {
        monitor.report(0.05, I18n.text("progress.checkingFiles"), minecraftVersion);
        Path directory = FileUtils.resolveInside(versions, minecraftVersion);
        Path jsonFile = directory.resolve(minecraftVersion + ".json");
        JsonObject json = Files.isRegularFile(jsonFile) ? Json.read(jsonFile) : new JsonObject();
        if (Json.object(json, "downloads", "client").isEmpty()) {
            json = manifest.downloadVersion(minecraftVersion, versions);
        }
        if (json == null) {
            throw new IOException("Minecraft version was not found: " + minecraftVersion);
        }

        JsonObject client = Json.object(json, "downloads", "client");
        Path jar = directory.resolve(minecraftVersion + ".jar");
        downloads.download(new DownloadFile(client.getString("url", ""), jar, client.getString("sha1", ""),
                client.getLong("size", 0), I18n.text("progress.downloadingClient")), monitor.section(0.15, 1.0));
        return jar;
    }

    /** New builds are patches for the client, old ones are ready libraries. */
    private static void createLibrary(InstallerJar installer, Path client, Path library, Path work, TaskMonitor monitor)
            throws IOException, InterruptedException {
        Files.createDirectories(library.getParent());
        boolean patch;
        try (ZipFile zip = new ZipFile(installer.file().toFile())) {
            patch = zip.getEntry("optifine/Patcher.class") != null;
        }
        if (patch) {
            Files.deleteIfExists(library);
            installer.run("optifine.Patcher",
                    List.of(client.toString(), installer.file().toString(), library.toString()),
                    work, work.resolve("optifine-patcher.log"), monitor);
            if (!InstallerJar.isValidJar(library)) {
                throw new IOException("OptiFine patcher did not create a library.");
            }
        } else {
            FileUtils.copyAtomic(installer.file(), library);
        }
        removeForgeMetadata(library);
    }

    /** With this file inside, OptiFine would introduce itself as a Forge mod. */
    private static void removeForgeMetadata(Path library) {
        try (FileSystem zip = FileSystems.newFileSystem(library)) {
            Files.deleteIfExists(zip.getPath("/META-INF/mods.toml"));
        } catch (IOException | RuntimeException exception) {
            LauncherLog.error("Unable to remove mods.toml from " + library, exception);
        }
    }

    /** Unpacks the launch wrappers a build brings along. Returns the names of the libraries to use. */
    private static List<String> installLaunchWrapper(InstallerJar installer) throws IOException {
        List<String> libraries = new ArrayList<>();
        try (ZipFile zip = new ZipFile(installer.file().toFile())) {
            if (extract(zip, "launchwrapper-2.0.jar", library("optifine/launchwrapper/2.0/launchwrapper-2.0.jar"))) {
                libraries.add("optifine:launchwrapper:2.0");
            }

            ZipEntry versionFile = zip.getEntry("launchwrapper-of.txt");
            if (versionFile != null) {
                String version;
                try (InputStream input = zip.getInputStream(versionFile)) {
                    version = new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
                }
                String name = "launchwrapper-of-" + version + ".jar";
                if (extract(zip, name, library("optifine/launchwrapper-of/" + version + "/" + name))) {
                    libraries.add("optifine:launchwrapper-of:" + version);
                }
            }
        }
        return libraries.isEmpty() ? List.of(DEFAULT_LAUNCH_WRAPPER) : libraries;
    }

    private static boolean extract(ZipFile zip, String name, Path target) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) {
            return false;
        }
        try (InputStream input = zip.getInputStream(entry)) {
            FileUtils.copyAtomic(input, target);
        }
        return true;
    }

    private static Path library(String path) throws IOException {
        return FileUtils.resolveInside(LauncherPaths.librariesDirectory(), path);
    }

    private static JsonObject createProfile(LoaderVersion loader, String optiFineLibrary, List<String> launchWrappers) {
        JsonArray libraries = new JsonArray();
        libraries.add(namedLibrary(optiFineLibrary));
        for (String wrapper : launchWrappers) {
            libraries.add(namedLibrary(wrapper));
        }

        JsonObject arguments = new JsonObject();
        arguments.put("game", new JsonArray(List.of("--tweakClass", "optifine.OptiFineTweaker")));

        JsonObject profile = LoaderService.createProfile(loader.minecraftVersion());
        profile.put("mainClass", "net.minecraft.launchwrapper.Launch");
        profile.put("libraries", libraries);
        profile.put("arguments", arguments);
        return profile;
    }

    private static JsonObject namedLibrary(String name) {
        JsonObject library = new JsonObject();
        library.put("name", name);
        return library;
    }
}
