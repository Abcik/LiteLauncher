package net.litelauncher.backend.platform;

import net.litelauncher.backend.common.Strings;

import java.nio.file.Path;

/**
 * Where everything lives. The launcher shares .minecraft with other launchers
 * and keeps its own files in litelauncher/.
 */
public final class LauncherPaths {

    private static final Path MINECRAFT = locateMinecraft();

    private LauncherPaths() {
    }

    // Shared with other launchers

    public static Path minecraftDirectory() {
        return MINECRAFT;
    }

    public static Path versionsDirectory() {
        return MINECRAFT.resolve("versions");
    }

    public static Path versionManifestFile() {
        return versionsDirectory().resolve("version_manifest_v2.json");
    }

    public static Path librariesDirectory() {
        return MINECRAFT.resolve("libraries");
    }

    public static Path assetsDirectory() {
        return MINECRAFT.resolve("assets");
    }

    public static Path legacyAssetsDirectory() {
        return assetsDirectory().resolve("virtual").resolve("legacy");
    }

    public static Path assetIndexesDirectory() {
        return assetsDirectory().resolve("indexes");
    }

    public static Path assetObjectsDirectory() {
        return assetsDirectory().resolve("objects");
    }

    public static Path logsDirectory() {
        return MINECRAFT.resolve("logs");
    }

    public static Path launcherProfilesFile() {
        return MINECRAFT.resolve("launcher_profiles.json");
    }

    public static Path microsoftStoreProfilesFile() {
        return MINECRAFT.resolve("launcher_profiles_microsoft_store.json");
    }

    // Isolated games

    public static Path modpacksDirectory() {
        return MINECRAFT.resolve("modpacks");
    }

    public static Path instancesDirectory() {
        return MINECRAFT.resolve("instances");
    }

    public static Path instanceDirectory(String versionId) {
        String id = versionId.trim();
        if (id.isEmpty() || id.equals(".") || id.equals("..") || id.contains("/") || id.contains("\\")) {
            throw new IllegalArgumentException("Invalid version id: " + versionId);
        }
        return instancesDirectory().resolve(id);
    }

    public static Path instanceVersionsDirectory(String versionId) {
        return instanceDirectory(versionId).resolve("versions");
    }

    // LiteLauncher's own files

    public static Path launcherDirectory() {
        return MINECRAFT.resolve("litelauncher");
    }

    public static Path javaDirectory() {
        return launcherDirectory().resolve("java");
    }

    public static Path dataDirectory() {
        return launcherDirectory().resolve("data");
    }

    public static Path settingsFile() {
        return dataDirectory().resolve("launcher-state.json");
    }

    public static Path themesDirectory() {
        return dataDirectory().resolve("themes");
    }

    public static Path authDirectory() {
        return dataDirectory().resolve("auth");
    }

    public static Path offlineSessionsFile() {
        return authDirectory().resolve("offline-sessions.json");
    }

    public static Path microsoftSessionsFile() {
        return authDirectory().resolve("microsoft-sessions.json");
    }

    public static Path microsoftProfilesDirectory() {
        return authDirectory().resolve("cache");
    }

    public static Path elyByAuthlibManifestFile() {
        return dataDirectory().resolve("elyby").resolve("ely_manifest.json");
    }

    public static Path elyBySkinsDirectory() {
        return dataDirectory().resolve("elyby").resolve("skins");
    }

    private static Path locateMinecraft() {
        String home = System.getProperty("user.home", ".");
        return switch (OperatingSystem.current()) {
            case WINDOWS -> {
                String appData = System.getenv("APPDATA");
                yield Strings.hasText(appData)
                        ? Path.of(appData, ".minecraft")
                        : Path.of(home, "AppData", "Roaming", ".minecraft");
            }
            case MACOS -> Path.of(home, "Library", "Application Support", "minecraft");
            case LINUX, UNKNOWN -> Path.of(home, ".minecraft");
        };
    }
}
