package net.litelauncher.backend.platform;

import net.litelauncher.backend.common.Strings;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

/** An id of this computer that survives restarts. Saved Microsoft sessions are encrypted with it. */
public final class MachineId {

    private MachineId() {
    }

    /** Returns null when the system does not give one. */
    public static String read() {
        return switch (OperatingSystem.current()) {
            case WINDOWS -> firstOf(
                    () -> windowsGuid("HKLM\\SOFTWARE\\Microsoft\\Cryptography"),
                    () -> windowsGuid("HKLM\\SOFTWARE\\WOW6432Node\\Microsoft\\Cryptography"));
            case MACOS -> macHardwareUuid();
            case LINUX, UNKNOWN -> firstOf(
                    () -> readFile(Path.of("/etc/machine-id")),
                    () -> readFile(Path.of("/var/lib/dbus/machine-id")));
        };
    }

    /** The line looks like "MachineGuid    REG_SZ    01234567-...". */
    private static String windowsGuid(String key) {
        String output = run("reg", "query", key, "/v", "MachineGuid");
        if (output == null) {
            return null;
        }
        for (String line : output.split("\\R")) {
            if (!line.contains("MachineGuid")) {
                continue;
            }
            String[] columns = line.trim().split("\\s+", 3);
            if (columns.length == 3) {
                return Strings.textOrNull(columns[2]);
            }
        }
        return null;
    }

    /** The line looks like "IOPlatformUUID" = "01234567-...". */
    private static String macHardwareUuid() {
        String output = firstOf(
                () -> run("/usr/sbin/ioreg", "-rd1", "-c", "IOPlatformExpertDevice"),
                () -> run("ioreg", "-rd1", "-c", "IOPlatformExpertDevice"));
        if (output == null) {
            return null;
        }
        for (String line : output.split("\\R")) {
            if (!line.contains("IOPlatformUUID")) {
                continue;
            }
            String[] quoted = line.split("\"");
            if (quoted.length >= 4) {
                return quoted[3];
            }
        }
        return null;
    }

    private static String firstOf(Supplier<String> first, Supplier<String> second) {
        String value = first.get();
        return value != null ? value : second.get();
    }

    private static String readFile(Path file) {
        try {
            return Strings.textOrNull(Files.readString(file));
        } catch (IOException _) {
            return null;
        }
    }

    private static String run(String... command) {
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            // Read before waiting: a process with a full output pipe never exits.
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            return process.waitFor() == 0 ? Strings.textOrNull(output) : null;
        } catch (IOException _) {
            return null;
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
