package net.litelauncher.backend.java;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.download.DownloadService;
import net.litelauncher.backend.platform.Architecture;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Path;

/** Installs the Java each Minecraft version asks for. */
public final class JavaRuntimeService {

    private final DownloadService downloads;

    public JavaRuntimeService(DownloadService downloads) {
        this.downloads = downloads;
    }

    /** True when this Java is installed or can be downloaded for the given architecture. */
    public boolean isAvailable(int requestedMajor, Architecture architecture) throws InterruptedException {
        int major = supportedMajor(requestedMajor);
        if (JavaLocator.find(directory(major, architecture)) != null) {
            return true;
        }
        try {
            return JavaManifest.load().contains(major, architecture);
        } catch (IOException exception) {
            // Unknown (e.g. offline): let the native path try and report its own error.
            LauncherLog.error("Unable to check Java " + major + " for " + architecture + ".", exception);
            return true;
        }
    }

    /** Returns the java executable, installing it first when needed. */
    public Path ensureInstalled(int requestedMajor, Architecture architecture, TaskMonitor monitor)
            throws IOException, InterruptedException {
        int major = supportedMajor(requestedMajor);
        Path directory = directory(major, architecture);
        Path java = JavaLocator.find(directory);
        if (java == null) {
            LauncherLog.info("Java " + major + " is missing, installing to " + directory);
            JavaPackage runtime = JavaManifest.load().get(major, architecture);
            LauncherLog.info("Java download address: " + runtime.url());
            java = install(runtime, directory, monitor);
        }
        JavaLocator.makeExecutable(java);
        return java;
    }

    private Path install(JavaPackage runtime, Path directory, TaskMonitor monitor) throws IOException {
        String name = directory.getFileName().toString();
        Path archive = directory.resolveSibling(name + runtime.archiveExtension());
        Path unpacked = directory.resolveSibling(name + ".tmp");
        try {
            // Never trust an archive or a folder left by an interrupted installation.
            FileUtils.deleteQuietly(archive);
            FileUtils.deleteTreeQuietly(unpacked);

            downloads.download(new DownloadFile(runtime.url(), archive, runtime.sha1(), runtime.size(),
                    I18n.text("progress.downloadingJava")), monitor);

            monitor.report(0.96, I18n.text("progress.installingJava"), name);
            unpack(runtime, archive, unpacked, monitor);
            if (JavaLocator.find(unpacked) == null) {
                throw new IOException("There is no Java in " + runtime.name());
            }

            monitor.checkCancelled();
            FileUtils.deleteTreeQuietly(directory);
            FileUtils.moveReplacing(unpacked, directory);
            LauncherLog.info("Java installed: " + directory);
            return JavaLocator.find(directory);
        } finally {
            FileUtils.deleteQuietly(archive);
            FileUtils.deleteTreeQuietly(unpacked);
        }
    }

    private static void unpack(JavaPackage runtime, Path archive, Path target, TaskMonitor monitor) throws IOException {
        ArchiveExtractor extractor = new ArchiveExtractor(target, monitor);
        if (runtime.isZip()) {
            extractor.extractZip(archive);
        } else {
            extractor.extractTarGz(archive);
        }
    }

    /** Java 16 was needed only by 1.17 snapshots and is long gone; 17 runs them just as well. */
    private static int supportedMajor(int major) {
        return major == 16 ? 17 : major;
    }

    /** Native runtimes are called jre-8; an emulated one gets its own folder, jre-8-x64. */
    private static Path directory(int major, Architecture architecture) {
        String name = "jre-" + major;
        if (architecture != Architecture.host()) {
            name += "-" + architecture.id();
        }
        return LauncherPaths.javaDirectory().resolve(name);
    }
}
