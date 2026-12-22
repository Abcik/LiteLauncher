package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.manifest.VersionManifest;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Finds and installs mod loaders. */
public final class LoaderService {

    private final Map<LoaderType, LoaderProvider> providers = new EnumMap<>(LoaderType.class);
    private final Map<String, Map<LoaderType, LoaderVersion>> latestByMinecraft = new ConcurrentHashMap<>();

    public LoaderService(DownloadService downloads, VersionManifest manifest) {
        providers.put(LoaderType.FABRIC, new FabricProvider());
        providers.put(LoaderType.QUILT, new QuiltProvider());
        providers.put(LoaderType.FORGE, new ForgeProvider(downloads));
        providers.put(LoaderType.NEOFORGE, new NeoForgeProvider(downloads));
        providers.put(LoaderType.OPTIFINE, new OptiFineProvider(downloads, manifest));
    }

    /** The latest build of every loader available for this version. Asks all sites at once and remembers the answer. */
    public Map<LoaderType, LoaderVersion> findLatest(String minecraftVersion) throws InterruptedException {
        Map<LoaderType, LoaderVersion> known = latestByMinecraft.get(minecraftVersion);
        if (known != null) {
            return known;
        }

        Map<LoaderType, LoaderVersion> found = new ConcurrentHashMap<>();
        List<Thread> requests = new ArrayList<>();
        providers.forEach((type, provider) -> requests.add(Thread.ofVirtual().name("loader-" + type).start(() -> {
            LoaderVersion latest = findLatest(provider, type, minecraftVersion);
            if (latest != null) {
                found.put(type, latest);
            }
        })));
        for (Thread request : requests) {
            request.join();
        }
        if (!found.isEmpty()) { // Empty most likely means no network; ask again next time.
            latestByMinecraft.put(minecraftVersion, found);
        }
        return found;
    }

    private static LoaderVersion findLatest(LoaderProvider provider, LoaderType type, String minecraftVersion) {
        try {
            return provider.findLatest(minecraftVersion);
        } catch (Exception exception) {
            LauncherLog.error("Unable to find " + type.title() + " for Minecraft " + minecraftVersion, exception);
            return null;
        }
    }

    /** Returns the id of the version to launch. */
    public String install(LoaderVersion loader, InstallTarget target, TaskMonitor monitor)
            throws IOException, InterruptedException {
        monitor.checkCancelled();
        Files.createDirectories(target.versions());
        Files.createDirectories(target.work());
        String id = providers.get(loader.type()).install(loader, target, monitor);
        monitor.report(1.0, I18n.text("progress.installingLoader"), id);
        LauncherLog.info(loader.type().title() + " installed: " + id);
        return id;
    }

    /** Gives plain Minecraft its own version id, as if it were a mod loader without mods. */
    public void installVanilla(String minecraftVersion, InstallTarget target) throws IOException {
        JsonObject profile = createProfile(minecraftVersion);
        target.writeVersion(target.versionId(), profile);
    }

    static JsonObject createProfile(String minecraftVersion) {
        String now = Instant.now().toString();
        JsonObject profile = new JsonObject();
        profile.put("id", ""); // Keeps the id on top of the file; it is filled in on writing.
        profile.put("inheritsFrom", minecraftVersion);
        profile.put("type", "release");
        profile.put("time", now);
        profile.put("releaseTime", now);
        return profile;
    }
}
