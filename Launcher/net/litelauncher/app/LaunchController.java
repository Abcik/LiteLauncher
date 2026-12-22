package net.litelauncher.app;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.Messages;
import net.litelauncher.backend.auth.Profile;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.discord.DiscordPresence;
import net.litelauncher.backend.launch.GameLaunchException;
import net.litelauncher.backend.launch.GameLauncher;
import net.litelauncher.backend.launch.LaunchSettings;
import net.litelauncher.backend.version.Version;
import net.litelauncher.i18n.I18n;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.time.Duration;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

/** Starts games and keeps track of the running ones. */
public final class LaunchController {

    /** The Play button turns into Cancel; without a pause a double click would press both. */
    private static final int BUTTON_PAUSE_MILLIS = 250;
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(10);

    private final GameLauncher launcher;
    private final DiscordPresence discord;
    private final ProfileController profiles;
    private final VersionController versions;
    private final Settings settings;
    private final EventBus events;
    private final Timer buttonPause = new Timer(BUTTON_PAUSE_MILLIS, _ -> endButtonPause());

    /** Null unless a game is being prepared. */
    private TaskMonitor monitor;
    private Thread thread;
    private double progress;
    private String action = "";
    private String details = "";
    private boolean buttonPaused;
    private int runningGames;

    LaunchController(GameLauncher launcher, DiscordPresence discord, ProfileController profiles,
                     VersionController versions, Settings settings, EventBus events) {
        this.launcher = launcher;
        this.discord = discord;
        this.profiles = profiles;
        this.versions = versions;
        this.settings = settings;
        this.events = events;
        buttonPause.setRepeats(false);
    }

    public boolean isLaunching() {
        return monitor != null;
    }

    public boolean isButtonPaused() {
        return buttonPaused;
    }

    public boolean isGameRunning() {
        return runningGames > 0;
    }

    /** From 0 to 1. */
    public double progress() {
        return progress;
    }

    public String action() {
        return action;
    }

    public String details() {
        return details;
    }

    /** @param onStarted called when the game is running and the launcher should close */
    public void launch(Consumer<String> onError, Runnable onStarted) {
        if (isLaunching() || buttonPaused || versions.isModifying()) {
            return;
        }
        Profile profile = profiles.selected();
        Version version = versions.selected();
        if (profile == null || version == null) {
            onError.accept(I18n.text(profile == null ? Messages.SELECT_PROFILE : Messages.SELECT_VERSION));
            return;
        }

        TaskMonitor current = new TaskMonitor((value, text, extra) ->
                SwingUtilities.invokeLater(() -> showProgress(value, text, extra)));
        monitor = current;
        showProgress(0, I18n.text("progress.preparingLaunch"), "");
        pauseButton();

        LaunchSettings launchSettings = settings.forLaunch();
        thread = Background.run("game-launch", () -> {
            try {
                ProcessHandle game = launcher.launch(profile, version, launchSettings, current);
                SwingUtilities.invokeLater(() -> {
                    finish();
                    addRunningGame(game, version);
                    if (settings.closeAfterLaunch()) {
                        onStarted.run();
                    }
                });
            } catch (CancellationException _) {
                LauncherLog.info("Launch cancelled.");
                SwingUtilities.invokeLater(this::finish);
            } catch (GameLaunchException exception) {
                LauncherLog.error("Launch failed.", exception);
                SwingUtilities.invokeLater(() -> {
                    finish();
                    onError.accept(I18n.text(exception.messageKey()));
                });
            }
        }, () -> {
            if (monitor == current) { // Still not finished: the launch has failed in an unexpected way.
                finish();
            }
        });
    }

    public void cancel() {
        if (isLaunching() && !buttonPaused) {
            pauseButton();
            interrupt();
        }
    }

    private void interrupt() {
        monitor.cancel();
        thread.interrupt();
    }

    private void showProgress(double progress, String action, String details) {
        this.progress = Math.clamp(progress, 0, 1);
        this.action = action;
        this.details = details;
        events.emit(LauncherEvent.LAUNCH_CHANGED);
    }

    private void finish() {
        monitor = null;
        thread = null;
        events.emit(LauncherEvent.LAUNCH_CHANGED);
    }

    private void pauseButton() {
        buttonPaused = true;
        buttonPause.restart();
        events.emit(LauncherEvent.LAUNCH_CHANGED);
    }

    private void endButtonPause() {
        buttonPaused = false;
        events.emit(LauncherEvent.LAUNCH_CHANGED);
    }

    private void addRunningGame(ProcessHandle game, Version version) {
        runningGames++;
        discord.showGame(game, version.title());
        events.emit(LauncherEvent.LAUNCH_CHANGED);
        game.onExit().thenRun(() -> SwingUtilities.invokeLater(() -> {
            runningGames--;
            discord.hideGame(game);
            events.emit(LauncherEvent.LAUNCH_CHANGED);
        }));
    }

    /** Gives an unfinished launch some time to clean up after itself. */
    void shutdown() {
        if (isLaunching()) {
            Thread unfinished = thread;
            interrupt();
            try {
                unfinished.join(SHUTDOWN_TIMEOUT);
            } catch (InterruptedException _) {
                Thread.currentThread().interrupt();
            }
        }
        discord.close();
    }
}
