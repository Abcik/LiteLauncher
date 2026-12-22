package net.litelauncher.backend.launch;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Versions before 1.6 crash on a language written the new way: they want "en_US" in options.txt,
 * while the current ones leave "en_us" there.
 */
final class LegacyOptions {

    private static final long NEW_OPTIONS_TIME = Instant.parse("2013-07-01T00:00:00Z").toEpochMilli();
    private static final String LANGUAGE = "lang:";
    private static final String DEFAULT_LANGUAGE = "en_US";

    private LegacyOptions() {
    }

    static void fix(GameVersion version, Path gameDirectory) throws IOException {
        Path file = gameDirectory.resolve("options.txt");
        if (!isOld(version) || !Files.isRegularFile(file)) {
            return;
        }

        List<String> lines = Files.readAllLines(file);
        List<String> fixed = new ArrayList<>(lines);
        fixed.replaceAll(LegacyOptions::fixLine);
        if (fixed.stream().noneMatch(line -> line.startsWith(LANGUAGE))) {
            fixed.add(LANGUAGE + DEFAULT_LANGUAGE);
        }
        if (!fixed.equals(lines)) {
            backUp(file);
            Files.write(file, fixed);
            LauncherLog.info("Language fixed for an old version in " + file);
        }
    }

    private static boolean isOld(GameVersion version) {
        long time = version.clientReleaseTime();
        return version.assetsId().equals("pre-1.6") || (time > 0 && time < NEW_OPTIONS_TIME);
    }

    private static String fixLine(String line) {
        return line.startsWith(LANGUAGE) ? LANGUAGE + fixLanguage(line.substring(LANGUAGE.length()).trim()) : line;
    }

    private static String fixLanguage(String language) {
        if (language.isEmpty()) {
            return DEFAULT_LANGUAGE;
        }
        String[] parts = language.split("[-_]");
        if (parts.length >= 2 && parts[0].length() == 2 && parts[1].length() == 2) {
            return parts[0].toLowerCase(Locale.ROOT) + "_" + parts[1].toUpperCase(Locale.ROOT);
        }
        return language;
    }

    private static void backUp(Path file) throws IOException {
        Path backup = LauncherPaths.dataDirectory().resolve("options-backups").resolve("options-legacy-backup.txt");
        if (!Files.exists(backup)) {
            Files.createDirectories(backup.getParent());
            Files.copy(file, backup);
        }
    }
}
