package net.litelauncher.backend.platform;

import java.util.Locale;

/** Processor architecture, named the way the Java manifest names it. */
public enum Architecture {

    X64("x64"),
    ARM64("aarch64"),
    OTHER("");

    private static final Architecture HOST = detect();

    private final String id;

    Architecture(String id) {
        this.id = id;
    }

    public static Architecture host() {
        return HOST;
    }

    public String id() {
        return id;
    }

    private static Architecture detect() {
        String name = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        if (name.contains("aarch64") || name.contains("arm64")) {
            return ARM64;
        }
        if (name.contains("amd64") || name.contains("x86_64") || name.equals("x64")) {
            return X64;
        }
        return OTHER;
    }
}
