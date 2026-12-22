package net.litelauncher.backend.platform;

import java.util.Locale;

public enum OperatingSystem {

    WINDOWS("windows", "windows"),
    MACOS("osx", "mac"),
    LINUX("linux", "linux"),
    UNKNOWN("linux", "");

    private static final OperatingSystem CURRENT = detect();

    private final String minecraftRuleName;
    private final String javaManifestName;

    OperatingSystem(String minecraftRuleName, String javaManifestName) {
        this.minecraftRuleName = minecraftRuleName;
        this.javaManifestName = javaManifestName;
    }

    public static OperatingSystem current() {
        return CURRENT;
    }

    public static boolean isWindows() {
        return CURRENT == WINDOWS;
    }

    public static boolean isMacos() {
        return CURRENT == MACOS;
    }

    /** The name Mojang uses for this system in version files. */
    public String minecraftRuleName() {
        return minecraftRuleName;
    }

    /** The name of this system in the launcher's Java manifest; empty when there is no Java for it. */
    public String javaManifestName() {
        return javaManifestName;
    }

    private static OperatingSystem detect() {
        String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (name.contains("win")) {
            return WINDOWS;
        }
        if (name.contains("mac")) {
            return MACOS;
        }
        if (name.contains("linux")) {
            return LINUX;
        }
        return UNKNOWN;
    }
}
