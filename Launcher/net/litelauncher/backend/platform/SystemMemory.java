package net.litelauncher.backend.platform;

import com.sun.management.OperatingSystemMXBean;

import java.lang.management.ManagementFactory;

/** How much memory the computer has and how much of it the game may get. */
public final class SystemMemory {

    public static final int MIN_MB = 512;

    private static final int DEFAULT_MB = 2048;
    private static final int MAX_AUTOMATIC_MB = 4096;
    private static final int STEP_MB = 256;

    /** Zero when the system does not tell. */
    private static final int TOTAL_MB = readTotal();

    private SystemMemory() {
    }

    public static int maximumMb() {
        return TOTAL_MB > 0 ? Math.max(MIN_MB, TOTAL_MB) : MAX_AUTOMATIC_MB;
    }

    /** A quarter of the memory rounded to the nearest step, within sensible limits. */
    public static int automaticMb() {
        if (TOTAL_MB <= 0) {
            return DEFAULT_MB;
        }
        int quarter = TOTAL_MB / 4;
        int rounded = (quarter + STEP_MB / 2) / STEP_MB * STEP_MB;
        return Math.clamp(rounded, MIN_MB, MAX_AUTOMATIC_MB);
    }

    private static int readTotal() {
        try {
            var system = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
            long megabytes = system.getTotalMemorySize() / 1024 / 1024;
            return Math.clamp(megabytes, 0, Integer.MAX_VALUE);
        } catch (Throwable _) {
            return 0;
        }
    }
}
