package net.litelauncher.backend.launch;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.Messages;
import net.litelauncher.backend.auth.LaunchAccount;
import net.litelauncher.backend.auth.LaunchSession;
import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.OfflineProfile;
import net.litelauncher.backend.auth.Profile;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadException;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.loader.InstallTarget;
import net.litelauncher.backend.platform.Architecture;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.backend.platform.OperatingSystem;
import net.litelauncher.backend.version.Version;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;

/** One launch of the game, from the click to the running process. */
final class LaunchTask {

    private final GameLauncher services;
    private final Profile profile;
    private final Version version;
    private final LaunchSettings settings;
    private final TaskMonitor monitor;

    /** What to tell the user if the current step fails. */
    private String errorMessage = Messages.LAUNCH_ERROR;

    LaunchTask(GameLauncher services, Profile profile, Version version, LaunchSettings settings, TaskMonitor monitor) {
        this.services = services;
        this.profile = profile;
        this.version = version;
        this.settings = settings;
        this.monitor = monitor;
    }

    /**
     * @throws CancellationException when the user changed their mind
     */
    ProcessHandle run() throws GameLaunchException {
        String account = profile instanceof MicrosoftProfile ? "Microsoft" : "offline";
        LauncherLog.info("Launching " + version.id() + " as " + profile.username() + " (" + account + ")");
        report(0.01, "progress.preparingLaunch", "account");
        try (LaunchSession session = services.auth().prepareLaunch(profile)) {
            return launch(session);
        } catch (CancellationException | GameLaunchException exception) {
            throw exception;
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            throw new CancellationException("Launch interrupted.");
        } catch (Exception exception) {
            if (monitor.cancelled()) {
                throw new CancellationException("Launch cancelled.");
            }
            String message = exception instanceof DownloadException ? Messages.DOWNLOAD_ERROR : errorMessage;
            throw new GameLaunchException("Unable to launch " + version.id(), message, exception);
        }
    }

    private ProcessHandle launch(LaunchSession session)
            throws IOException, InterruptedException, GameLaunchException {
        boolean needsInstall = version.isModpack() || version.isPendingLoader();
        LaunchEnvironment environment = prepareEnvironment();
        Files.createDirectories(environment.gameDirectory());

        report(needsInstall ? 0.31 : 0.03, "progress.preparingLaunch", "version");
        GameVersion game = services.versions().resolve(environment);
        // Without Rosetta an old version will not start anyway, so find it out before the downloads.
        Architecture architecture = chooseArchitecture(game);
        ClientJar client = ClientJar.locate(game, environment);
        LauncherLog.info("Version resolved: Minecraft " + game.minecraftId() + ", Java " + game.javaMajor()
                + ", " + game.libraries().size() + " libraries, main class " + game.mainClass());
        LauncherLog.info("Client jar: " + client.file());
        GameAssets assets = downloadGame(game, client, needsInstall ? 0.33 : 0.05);

        report(0.84, "progress.preparingLaunch", "assets");
        assets.copyForOldVersions(environment.gameDirectory(), monitor);
        LinuxGameWindow linuxWindow = null;
        if (!OperatingSystem.isWindows() && !OperatingSystem.isMacos()) {
            linuxWindow = new LinuxGameWindow(game, client);
            linuxWindow.writeDesktopEntry(assets);
        }

        Path elyByAuthlib = null;
        if (profile instanceof OfflineProfile offline && offline.elyBy()) {
            elyByAuthlib = services.elyBy().prepare(game, monitor.section(0.85, 0.86));
        }

        Path clientJar = client.file();
        if (ClientPatcher.isNeeded(game)) {
            report(0.87, "progress.patchingOldClient", game.id());
            clientJar = new ClientPatcher(client, monitor).patch();
        }

        report(0.89, "progress.preparingNatives", game.id());
        new NativeLibraries(environment.nativesDirectory(), monitor).extract(game);
        LauncherLog.info("Natives are in " + environment.nativesDirectory());

        errorMessage = Messages.JAVA_ERROR;
        Path java = services.java().ensureInstalled(game.javaMajor(), architecture, monitor.section(0.91, 0.98));
        LauncherLog.info("Java executable: " + java);
        errorMessage = Messages.LAUNCH_ERROR;

        report(0.98, "progress.preparingLaunch", "command");
        LegacyOptions.fix(game, environment.gameDirectory());
        LaunchAccount account = session.account();
        List<String> command = new GameCommand(game, settings, account, environment, assets,
                classpath(game, elyByAuthlib), clientJar, elyByAuthlib != null).build(java);

        LauncherLog.info("Starting in " + environment.gameDirectory() + " with " + settings.memoryMb()
                + " MB of memory, " + (account.isOnline() ? "online" : "offline")
                + ", Ely.by Authlib: " + (elyByAuthlib != null));

        report(0.99, "progress.startingGame", game.id());
        ProcessHandle process = start(command, environment, linuxWindow);
        session.gameStarted(process);
        // Too late to cancel, so no more checks from here.
        monitor.report(1.0, I18n.text("progress.gameStarted"), game.id());
        return process;
    }

    private void report(double progress, String actionKey, String details) {
        monitor.checkCancelled();
        monitor.report(progress, I18n.text(actionKey), details);
    }

    /** Decides where the game lives, and installs a modpack or a mod loader if it is not there yet. */
    private LaunchEnvironment prepareEnvironment() throws IOException, InterruptedException {
        if (version.isModpack()) {
            report(0.03, "progress.preparingModpack", version.title());
            errorMessage = Messages.DOWNLOAD_ERROR;
            LaunchEnvironment environment = LaunchEnvironment.modpack(
                    services.modpacks().prepare(version.id(), monitor.section(0.03, 0.30)));
            errorMessage = Messages.LAUNCH_ERROR;
            return environment;
        }

        String launchId = version.id();
        if (version.isPendingLoader()) {
            report(0.03, "progress.preparingLaunch", version.title());
            errorMessage = Messages.DOWNLOAD_ERROR;
            launchId = installLoader();
            errorMessage = Messages.LAUNCH_ERROR;
        }
        return settings.separateInstances()
                ? LaunchEnvironment.instance(version.id(), launchId)
                : LaunchEnvironment.shared(launchId);
    }

    private String installLoader() throws IOException, InterruptedException {
        String id = version.id();
        Path versions = settings.separateInstances()
                ? LauncherPaths.instanceVersionsDirectory(id)
                : LauncherPaths.versionsDirectory();
        if (isInstalled(versions.resolve(id).resolve(id + ".json"))) {
            return id;
        }
        Path work = LauncherPaths.dataDirectory().resolve("loader-work").resolve(Strings.fileName(id));
        InstallTarget target = new InstallTarget(versions, work, null);
        return services.loaders().install(version.loader(), target, monitor.section(0.03, 0.30));
    }

    private boolean isInstalled(Path jsonFile) {
        if (!Files.isRegularFile(jsonFile)) {
            return false;
        }
        try {
            return version.id().equals(Json.read(jsonFile).getString("id"));
        } catch (IOException _) {
            return false;
        }
    }

    /**
     * On ARM Macs and ARM Windows, versions before 1.19 have only x86_64 natives (and Java 8 has
     * no ARM build at Adoptium). Such versions run on x64 Java under emulation: Rosetta 2 on
     * macOS, built-in x64 emulation on Windows 11. Everything else keeps the native architecture.
     */
    private Architecture chooseArchitecture(GameVersion game) throws GameLaunchException, InterruptedException {
        Architecture host = Architecture.host();
        boolean canEmulate = OperatingSystem.isMacos() || OperatingSystem.isWindows();
        if (host != Architecture.ARM64 || !canEmulate) {
            return host;
        }
        if (hasArmNatives(game) && services.java().isAvailable(game.javaMajor(), host)) {
            return host;
        }
        LauncherLog.info("No ARM support in " + game.id() + ", x64 Java will be used.");
        if (OperatingSystem.isMacos()) {
            requireRosetta();
        }
        return Architecture.X64;
    }

    private static boolean hasArmNatives(GameVersion game) {
        String classifier = OperatingSystem.isMacos() ? "natives-macos-arm64" : "natives-windows-arm64";
        return game.libraries().stream()
                .anyMatch(library -> library.maven() != null && library.maven().classifier().equals(classifier));
    }

    private static void requireRosetta() throws GameLaunchException, InterruptedException {
        try {
            Process process = new ProcessBuilder("/usr/bin/arch", "-x86_64", "/usr/bin/true")
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0) {
                return;
            }
            process.destroyForcibly();
        } catch (IOException exception) {
            LauncherLog.error("Unable to check Rosetta 2.", exception);
        }
        throw new GameLaunchException("Rosetta 2 is required to run this version. "
                + "Install it with: softwareupdate --install-rosetta", Messages.ROSETTA_REQUIRED);
    }

    private GameAssets downloadGame(GameVersion game, ClientJar client, double startProgress) throws IOException {
        List<DownloadFile> files = new ArrayList<>();
        if (client.download() != null) {
            files.add(client.download());
        }
        for (Library library : game.libraries()) {
            if (library.jar() != null) {
                files.add(library.jar());
            }
            if (library.natives() != null) {
                files.add(library.natives());
            }
        }

        // The index comes first: only it knows the other assets.
        report(startProgress, "progress.checkingFiles", "asset index");
        GameAssets assets = GameAssets.none();
        DownloadFile index = GameAssets.indexDownload(game);
        double indexProgress = startProgress + 0.03;
        if (index != null) {
            services.downloads().download(index, monitor.section(startProgress, indexProgress));
            assets = GameAssets.read(index);
            files.addAll(assets.downloads());
        }
        services.downloads().download(files, monitor.section(indexProgress, 0.84));
        return assets;
    }

    /** @param elyByAuthlib replaces Mojang's one, null to leave it */
    private static List<Path> classpath(GameVersion game, Path elyByAuthlib) {
        List<Path> classpath = new ArrayList<>();
        for (Library library : game.libraries()) {
            if (library.jar() == null) {
                continue;
            }
            boolean replaced = elyByAuthlib != null && ElyByAuthlib.isReplaceable(library);
            classpath.add(replaced ? elyByAuthlib : library.jar().path());
        }
        return classpath;
    }

    private ProcessHandle start(List<String> command, LaunchEnvironment environment, LinuxGameWindow linuxWindow)
            throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(environment.gameDirectory().toFile())
                .redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT);
        if (linuxWindow != null) {
            linuxWindow.applyTo(builder);
        }

        if (OperatingSystem.isMacos() && !Boolean.getBoolean("litelauncher.macapp.disable")) {
            return new MacGameApp(builder, version.id(), monitor).start();
        }
        Process process = builder.start();
        LauncherLog.info("Minecraft " + version.id() + " started, pid " + process.pid());
        process.onExit().thenAccept(exited ->
                LauncherLog.info("Minecraft " + version.id() + " exited with code " + exited.exitValue()));
        return process.toHandle();
    }
}
