package net.litelauncher.app;

import net.litelauncher.backend.auth.AuthService;
import net.litelauncher.backend.auth.ElyBySkins;
import net.litelauncher.backend.auth.SignInPages;
import net.litelauncher.backend.discord.DiscordPresence;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.launch.ElyByAuthlib;
import net.litelauncher.backend.launch.GameLauncher;
import net.litelauncher.backend.loader.LoaderService;
import net.litelauncher.backend.manifest.VersionManifest;
import net.litelauncher.backend.modpack.ModpackService;
import net.litelauncher.backend.version.VersionService;
import net.litelauncher.i18n.I18n;

/** Puts all parts together. Must be used from the Swing thread only. */
public final class Launcher {

    private final EventBus events = new EventBus();
    private final Settings settings = new Settings(events);
    private final DiscordPresence discord = new DiscordPresence();
    private final ElyByAuthlib elyByAuthlib;
    private final ProfileController profiles;
    private final VersionController versions;
    private final LaunchController launch;

    /** @param signInPages what the browser shows after a Microsoft sign-in */
    public Launcher(SignInPages signInPages) {
        // The first subscriber: everybody else already sees new texts.
        events.subscribe(event -> {
            if (event == LauncherEvent.LANGUAGE_CHANGED) {
                I18n.setLanguage(settings.language());
            }
        });
        I18n.setLanguage(settings.language());

        DownloadService downloads = new DownloadService();
        AuthService auth = new AuthService(signInPages);
        VersionManifest manifest = new VersionManifest();
        LoaderService loaders = new LoaderService(downloads, manifest);
        ModpackService modpacks = new ModpackService(loaders, downloads);
        elyByAuthlib = new ElyByAuthlib(downloads);
        GameLauncher games = new GameLauncher(auth, manifest, modpacks, loaders, downloads, elyByAuthlib);

        profiles = new ProfileController(auth, new ElyBySkins(), settings, events);
        versions = new VersionController(new VersionService(manifest, modpacks), modpacks, loaders, settings, events);
        launch = new LaunchController(games, discord, profiles, versions, settings, events);
    }

    /** Starts background updates. */
    public void start() {
        discord.showLauncher();
        versions.start(launch::isLaunching);
        profiles.start();
        Background.run("ely-by-refresh", elyByAuthlib::refresh);
    }

    public void shutdown() {
        settings.save();
        launch.shutdown();
    }

    public EventBus events() {
        return events;
    }

    public Settings settings() {
        return settings;
    }

    public ProfileController profiles() {
        return profiles;
    }

    public VersionController versions() {
        return versions;
    }

    public LaunchController launch() {
        return launch;
    }

    /** Must be called when the files of the themes may have changed. */
    public void themesChanged() {
        events.emit(LauncherEvent.THEME_CHANGED);
    }

    /** Ignored while version files are in use. */
    public void setSeparateInstances(boolean separate) {
        if (!launch.isLaunching() && !versions.isModifying()) {
            settings.setSeparateInstances(separate);
        }
    }
}
