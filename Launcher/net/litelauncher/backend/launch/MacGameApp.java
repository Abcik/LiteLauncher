package net.litelauncher.backend.launch;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Minecraft as a real macOS application, with its own name in the menu bar and its own place in the
 * Dock. The application is a script that becomes Java: exec keeps the process id, so the launcher
 * can watch the game as usual.
 */
final class MacGameApp {

    private static final String MARKER = "LiteLauncher Minecraft application v1\n";
    private static final Duration START_TIMEOUT = Duration.ofSeconds(15);
    private static final int POLL_MILLIS = 20;

    private static final String INFO_PLIST = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
            <plist version="1.0"><dict>
            <key>CFBundleExecutable</key><string>Minecraft</string>
            <key>CFBundleIdentifier</key><string>local.litelauncher.minecraft.%s</string>
            <key>CFBundleName</key><string>Minecraft</string>
            <key>CFBundleDisplayName</key><string>%s</string>
            <key>CFBundlePackageType</key><string>APPL</string>
            <key>CFBundleVersion</key><string>1</string>
            <key>NSHighResolutionCapable</key><true/>
            </dict></plist>
            """;

    /**
     * Writes its process id to the handshake file and waits for "run" there. macOS may start the
     * application late, when the launch is already cancelled: the file is gone then, and so is the script.
     */
    private static final String SCRIPT = """
            #!/bin/sh
            work=$1
            handshake=$2
            log=$3
            shift 3
            [ -f "$handshake" ] || exit 1
            cd "$work" || exit 1
            exec >>"$log" 2>&1
            trap 'rm -f "$handshake"' EXIT
            printf '%s\\n' "$$" >"$handshake" || exit 1
            count=0
            while [ "$count" -lt 750 ] && [ -f "$handshake" ]; do
                IFS= read -r state <"$handshake"
                if [ "$state" = run ]; then
                    rm -f "$handshake"
                    exec JAVA_BINARY "$@"
                    exit 1
                fi
                count=$((count + 1))
                sleep 0.02
            done
            exit 1
            """;

    private final ProcessBuilder game;
    private final TaskMonitor monitor;
    private final Path java;
    private final Path log;
    private final String name;
    private final String id;
    private final long deadline = System.nanoTime() + START_TIMEOUT.toNanos();

    /** @param game the command to run, with its folder and environment */
    MacGameApp(ProcessBuilder game, String versionId, TaskMonitor monitor) {
        this.game = game;
        this.monitor = monitor;
        this.java = Path.of(game.command().getFirst()).toAbsolutePath().normalize();
        this.log = game.directory().toPath().toAbsolutePath().normalize().resolve("logs/litelauncher-game.log");
        this.name = "Minecraft " + safeName(versionId);
        this.id = hash(versionId + "\0" + java);
    }

    private static String safeName(String versionId) {
        String name = versionId.replaceAll("[^\\p{L}\\p{N} ._+\\-]", "_");
        return name.length() > 80 ? name.substring(0, 80) : name;
    }

    private static String hash(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception); // Every Java has SHA-256.
        }
    }

    ProcessHandle start() throws IOException, InterruptedException {
        Path app = Path.of(System.getProperty("user.home"), "Applications", "LiteLauncher Games", id, name + ".app");
        write(app);
        Files.createDirectories(log.getParent());
        Files.createDirectories(LauncherPaths.dataDirectory());

        Path handshake = Files.createTempFile(LauncherPaths.dataDirectory(), "mac-game-", ".pid");
        Process opener = null;
        ProcessHandle process = null;
        boolean started = false;
        try {
            Instant openTime = Instant.now();
            opener = new ProcessBuilder(openCommand(app, handshake)).directory(game.directory()).inheritIO().start();
            process = waitForProcess(handshake, opener);
            checkIdentity(process, opener, openTime);
            Files.writeString(handshake, "run\n");
            waitForJava(handshake, process);
            started = true;
        } finally {
            Files.deleteIfExists(handshake);
            if (!started) {
                stop(process, opener);
            }
        }

        Process running = opener;
        process.onExit().thenRun(() -> {
            running.destroy();
            LauncherLog.info(name + " exited.");
        });
        LauncherLog.info(name + " started, pid " + process.pid() + ", its output is in " + log);
        return process;
    }

    private List<String> openCommand(Path app, Path handshake) {
        List<String> command = new ArrayList<>(List.of("/usr/bin/open", "-n", "-W", "-a", app.toString()));
        game.environment().forEach((key, value) -> {
            command.add("--env");
            command.add(key + "=" + value);
        });
        command.add("--args");
        command.add(game.directory().toPath().toAbsolutePath().normalize().toString());
        command.add(handshake.toString());
        command.add(log.toString());
        command.addAll(game.command().subList(1, game.command().size()));
        return command;
    }

    private ProcessHandle waitForProcess(Path handshake, Process opener) throws IOException, InterruptedException {
        while (true) {
            String pid = Files.readString(handshake).trim();
            if (pid.matches("\\d+")) {
                return ProcessHandle.of(Long.parseLong(pid)).orElseThrow(this::exitedEarly);
            }
            if (!opener.isAlive()) {
                throw new IOException("macOS could not open Minecraft, see " + log);
            }
            pause();
        }
    }

    /** The script removes the file right before it becomes Java. */
    private void waitForJava(Path handshake, ProcessHandle process) throws IOException, InterruptedException {
        while (Files.exists(handshake)) {
            if (!process.isAlive()) {
                throw exitedEarly();
            }
            pause();
        }
    }

    private void pause() throws IOException, InterruptedException {
        monitor.checkCancelled();
        if (System.nanoTime() > deadline) {
            throw new IOException("macOS did not start Minecraft in time.");
        }
        Thread.sleep(POLL_MILLIS);
    }

    private IOException exitedEarly() {
        return new IOException("Minecraft exited during startup, see " + log);
    }

    /** The id comes from a file, and later the launcher may kill this process. It must be the right one. */
    private static void checkIdentity(ProcessHandle process, Process opener, Instant openTime) throws IOException {
        // Start times are rounded, so give them some slack.
        boolean recent = process.info().startInstant()
                .filter(time -> time.isAfter(openTime.minusSeconds(2)))
                .isPresent();
        if (!recent || process.pid() == opener.pid() || process.equals(ProcessHandle.current())) {
            throw new IOException("Invalid Minecraft process.");
        }
    }

    private static void stop(ProcessHandle process, Process opener) {
        if (process != null && !process.equals(ProcessHandle.current())) {
            process.destroyForcibly();
        }
        if (opener != null) {
            opener.destroyForcibly();
        }
    }

    private void write(Path app) throws IOException {
        Path contents = app.resolve("Contents");
        Path resources = contents.resolve("Resources");
        Path marker = resources.resolve("litelauncher.marker");
        if (Files.exists(app, LinkOption.NOFOLLOW_LINKS)
                && !(isOwnFile(marker) && Files.readString(marker).equals(MARKER))) {
            throw new IOException("Refusing to replace an application not created by LiteLauncher: " + app);
        }

        Path executable = contents.resolve("MacOS").resolve("Minecraft");
        String quotedJava = "'" + java.toString().replace("'", "'\"'\"'") + "'";
        writeChanged(marker, MARKER);
        writeChanged(contents.resolve("Info.plist"), INFO_PLIST.formatted(id, escapeXml(name)));
        writeChanged(executable, SCRIPT.replace("JAVA_BINARY", quotedJava));
        if (!executable.toFile().setExecutable(true, false)) {
            throw new IOException("Unable to make Minecraft application executable.");
        }
    }

    private static boolean isOwnFile(Path file) {
        return Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS);
    }

    private static void writeChanged(Path file, String text) throws IOException {
        if (!isOwnFile(file) || !Files.readString(file).equals(text)) {
            FileUtils.writeAtomic(file, text);
        }
    }

    private static String escapeXml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
