package net.litelauncher.backend.launch;

import net.litelauncher.backend.auth.AuthService;
import net.litelauncher.backend.auth.Profile;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.java.JavaRuntimeService;
import net.litelauncher.backend.loader.LoaderService;
import net.litelauncher.backend.manifest.VersionManifest;
import net.litelauncher.backend.modpack.ModpackService;
import net.litelauncher.backend.version.Version;

/** Starts the game. Everything a launch needs from the rest of the launcher is here. */
public final class GameLauncher {

    private final AuthService auth;
    private final VersionResolver versions;
    private final ModpackService modpacks;
    private final LoaderService loaders;
    private final DownloadService downloads;
    private final JavaRuntimeService java;
    private final ElyByAuthlib elyBy;

    public GameLauncher(AuthService auth, VersionManifest manifest, ModpackService modpacks, LoaderService loaders,
                        DownloadService downloads, ElyByAuthlib elyBy) {
        this.auth = auth;
        this.versions = new VersionResolver(manifest);
        this.modpacks = modpacks;
        this.loaders = loaders;
        this.downloads = downloads;
        this.java = new JavaRuntimeService(downloads);
        this.elyBy = elyBy;
    }

    /** Blocks until the game process runs. Cancelling the monitor ends it with a CancellationException. */
    public ProcessHandle launch(Profile profile, Version version, LaunchSettings settings, TaskMonitor monitor)
            throws GameLaunchException {
        return new LaunchTask(this, profile, version, settings, monitor).run();
    }

    AuthService auth() {
        return auth;
    }

    VersionResolver versions() {
        return versions;
    }

    ModpackService modpacks() {
        return modpacks;
    }

    LoaderService loaders() {
        return loaders;
    }

    DownloadService downloads() {
        return downloads;
    }

    JavaRuntimeService java() {
        return java;
    }

    ElyByAuthlib elyBy() {
        return elyBy;
    }
}
