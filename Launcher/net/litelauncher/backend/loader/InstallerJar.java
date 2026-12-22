package net.litelauncher.backend.loader;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.java.JavaLocator;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

/** The program a mod loader is distributed with. It is kept, so a reinstall needs no download. */
final class InstallerJar {

    private final Path file;

    private InstallerJar(Path file) {
        this.file = file;
    }

    static InstallerJar download(LoaderVersion loader, String url, DownloadService downloads, TaskMonitor monitor)
            throws IOException {
        // The id contains the Minecraft version, too: OptiFine builds for different versions share their names.
        String name = loader.type().name().toLowerCase(Locale.ROOT)
                + "-" + Strings.fileName(loader.id()) + ".jar";
        Path file = LauncherPaths.dataDirectory().resolve("loader-installers").resolve(name);
        if (!isValidJar(file)) {
            FileUtils.deleteQuietly(file);
            downloads.download(new DownloadFile(url, file, "", 0, I18n.text("progress.downloadingLoader")), monitor);
        }
        if (!isValidJar(file)) {
            FileUtils.deleteQuietly(file);
            throw new IOException("Downloaded loader installer is not a valid JAR: " + name);
        }
        return new InstallerJar(file);
    }

    static boolean isValidJar(Path file) {
        if (!Files.isRegularFile(file)) {
            return false;
        }
        try (ZipFile zip = new ZipFile(file.toFile())) {
            return zip.size() > 0;
        } catch (IOException _) {
            return false;
        }
    }

    Path file() {
        return file;
    }

    /** Runs the main class of the jar. */
    void run(List<String> arguments, Path directory, Path log, TaskMonitor monitor)
            throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("-jar", file.toString()));
        command.addAll(arguments);
        runJava(command, directory, log, monitor);
    }

    void run(String mainClass, List<String> arguments, Path directory, Path log, TaskMonitor monitor)
            throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("-cp", file.toString(), mainClass));
        command.addAll(arguments);
        runJava(command, directory, log, monitor);
    }

    private void runJava(List<String> arguments, Path directory, Path log, TaskMonitor monitor)
            throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add(JavaLocator.current().toString());
        command.addAll(arguments);

        monitor.checkCancelled();
        Process process = new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()))
                .start();
        try {
            while (!process.waitFor(200, TimeUnit.MILLISECONDS)) {
                monitor.checkCancelled();
            }
        } finally {
            stop(process);
        }
        if (process.exitValue() != 0) {
            throw new IOException(file.getFileName() + " exited with code " + process.exitValue() + ", see " + log);
        }
    }

    /** Its files are deleted right after this, and Windows refuses to delete files of a live process. */
    private static void stop(Process process) {
        if (process.isAlive()) {
            LauncherLog.info("Stopping loader installer.");
            process.destroyForcibly();
            process.onExit().join();
        }
    }
}
