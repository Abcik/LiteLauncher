package net.litelauncher.backend.version;

import net.litelauncher.backend.loader.LoaderVersion;
import net.litelauncher.backend.manifest.VersionType;

/**
 * One line of the version list.
 *
 * @param modded      has a mod loader, or is an official version changed by hand
 * @param installed   its files are already in place
 * @param releaseTime milliseconds, zero when unknown
 * @param loader      the loader to install on the first launch, null for every other origin
 */
public record Version(
        String id,
        String title,
        String subtitle,
        VersionType type,
        Origin origin,
        boolean modded,
        boolean installed,
        long releaseTime,
        LoaderVersion loader
) {

    private static final long MINECRAFT_1_0_RELEASE_TIME = 1_321_567_200_000L;

    public enum Origin {
        /** Published by Mojang. */
        OFFICIAL,
        /** Found on disk and unknown to Mojang, usually a mod loader. */
        CUSTOM,
        /** A mod loader chosen in the launcher but not installed yet. */
        PENDING_LOADER,
        MODPACK
    }

    static Version official(String id, VersionType type, boolean modded, boolean installed, long releaseTime) {
        return new Version(id, "Minecraft " + id, id, type, Origin.OFFICIAL, modded, installed, releaseTime, null);
    }

    public static Version pendingLoader(LoaderVersion loader, long releaseTime) {
        return new Version(loader.id(), loader.title(), loader.version(), VersionType.RELEASE, Origin.PENDING_LOADER,
                true, false, releaseTime, loader);
    }

    public static Version modpack(String id, String name, String minecraftVersion,
                                  boolean installed, long releaseTime) {
        return new Version(id, name + " " + minecraftVersion, id, VersionType.CUSTOM, Origin.MODPACK,
                true, installed, releaseTime, null);
    }

    public boolean isModpack() {
        return origin == Origin.MODPACK;
    }

    public boolean isPendingLoader() {
        return origin == Origin.PENDING_LOADER;
    }

    /** Older than 1.0. */
    public boolean isLegacy() {
        return !isModpack() && releaseTime > 0 && releaseTime < MINECRAFT_1_0_RELEASE_TIME;
    }

    /** A modpack leaves files behind even before its first launch. */
    public boolean isRemovable() {
        return installed || isModpack();
    }

    /** True when the launcher can put a mod loader on top of this version. */
    public boolean supportsLoaders() {
        return origin == Origin.OFFICIAL && type == VersionType.RELEASE && !modded && isAtLeast1_12_2();
    }

    private boolean isAtLeast1_12_2() {
        String[] parts = id.split("\\.");
        if (parts.length < 2) {
            return false;
        }
        try {
            int major = Integer.parseInt(parts[0]);
            int minor = Integer.parseInt(parts[1]);
            int patch = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
            if (major != 1) {
                return major > 1; // 26.1 and other year-based versions
            }
            return minor > 12 || minor == 12 && patch >= 2;
        } catch (NumberFormatException _) {
            return false;
        }
    }
}
