package net.litelauncher.backend.launch;

import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.modpack.ModpackInstance;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The folders of one game.
 *
 * @param versions       where the launched version is
 * @param sharedVersions where the versions it is built on are looked up and downloaded to
 * @param versionId      the version to launch
 */
record LaunchEnvironment(Path gameDirectory, Path versions, Path sharedVersions, String versionId) {

    /** The usual .minecraft. */
    static LaunchEnvironment shared(String versionId) {
        Path versions = LauncherPaths.versionsDirectory();
        return new LaunchEnvironment(LauncherPaths.minecraftDirectory(), versions, versions, versionId);
    }

    /** A folder with everything of its own, so that it can be deleted without a trace. */
    static LaunchEnvironment instance(String instanceId, String versionId) {
        Path versions = LauncherPaths.instanceVersionsDirectory(instanceId);
        return new LaunchEnvironment(LauncherPaths.instanceDirectory(instanceId), versions, versions, versionId);
    }

    /** A modpack keeps its mod loader to itself, but takes Minecraft from the shared folder. */
    static LaunchEnvironment modpack(ModpackInstance modpack) {
        return new LaunchEnvironment(modpack.directory(), modpack.versionsDirectory(),
                LauncherPaths.versionsDirectory(), modpack.launchVersionId());
    }

    Path nativesDirectory() {
        return versions.resolve(versionId).resolve("natives");
    }

    /** The file may not exist yet; then this is where it should be. */
    Path versionJson(String id) throws IOException {
        return versionFile(id, ".json");
    }

    Path versionJar(String id) throws IOException {
        return versionFile(id, ".jar");
    }

    private Path versionFile(String id, String extension) throws IOException {
        String name = id + "/" + id + extension;
        Path own = FileUtils.resolveInside(versions, name);
        if (id.equals(versionId) || Files.isRegularFile(own)) {
            return own;
        }
        return FileUtils.resolveInside(sharedVersions, name);
    }
}
