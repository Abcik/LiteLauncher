package net.litelauncher.frontend.theme;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.common.Theme;
import net.litelauncher.frontend.canvas.Images;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** The themes that come with the launcher and the ones the user has added or changed. */
public final class ThemeLibrary {

    /** Files in assets/themes. The standard theme is the first. */
    private static final List<String> BUILT_IN = List.of("standard", "sunset", "sakura", "ocean");
    private static final String EXTENSION = ".json";

    private final List<ColorTheme> builtIn = BUILT_IN.stream().map(ThemeLibrary::readBuiltIn).toList();
    private List<ColorTheme> custom;

    public ThemeLibrary() {
        reload();
    }

    /** Finds themes added, edited or removed by hand. */
    public void reload() {
        custom = readCustom();
    }

    public List<ColorTheme> all() {
        List<ColorTheme> all = new ArrayList<>(builtIn);
        all.addAll(custom);
        return all;
    }

    /** Falls back to the standard theme when there is no such theme. */
    public ColorTheme find(String id) {
        for (ColorTheme theme : all()) {
            if (theme.id().equals(id)) {
                return theme;
            }
        }
        return builtIn.getFirst();
    }

    /** Shows the theme in the interface. */
    public void apply(Theme mode, String id) {
        ColorTheme theme = find(id);
        Palette.setCurrent(mode, Arrays.stream(Palette.values())
                .map(color -> theme.color(mode, color))
                .toArray(Color[]::new));
    }

    private static ColorTheme read(Path file) throws IOException {
        return ColorTheme.parse(file.getFileName().toString(), false, Json.read(file));
    }

    /** Copies a theme to the others. Returns the one from the list, which may have been there already. */
    public ColorTheme importFile(Path file) throws IOException {
        ColorTheme theme = read(file);
        for (ColorTheme known : custom) {
            if (known.toJson().equals(theme.toJson())) {
                return known;
            }
        }
        ColorTheme added = theme.asCustom(freeFileName(theme.id()), theme.title(), theme.subtitle());
        save(added);
        replace(null, added);
        return added;
    }

    /**
     * Changes one color. A theme of the launcher stays as it is, and the user gets a copy.
     *
     * @param hex six digits, or an empty text for the standard color
     * @return the theme with the new color
     */
    public ColorTheme changeColor(ColorTheme theme, Theme mode, Palette color, String hex) {
        ColorTheme changed = theme.withColor(mode, color, hex);
        if (changed.equals(theme)) {
            return theme;
        }
        if (theme.builtIn()) {
            String title = freeTitle(theme.title());
            changed = changed.asCustom(freeFileName(Strings.fileName(title)), title, "");
        }
        replace(theme, changed);
        try {
            save(changed);
        } catch (IOException exception) {
            LauncherLog.error("Unable to save theme: " + changed.id(), exception);
        }
        return changed;
    }

    public void delete(ColorTheme theme) {
        try {
            Files.deleteIfExists(file(theme.id()));
            replace(theme, null);
        } catch (IOException exception) {
            LauncherLog.error("Unable to delete theme: " + theme.id(), exception);
        }
    }

    private void replace(ColorTheme before, ColorTheme after) {
        List<ColorTheme> updated = new ArrayList<>(custom);
        updated.remove(before);
        if (after != null) {
            updated.add(after);
        }
        custom = sorted(updated);
    }

    private static void save(ColorTheme theme) throws IOException {
        Json.write(file(theme.id()), theme.toJson());
    }

    private static Path file(String id) {
        return LauncherPaths.themesDirectory().resolve(id);
    }

    /** Adds a number if there is such a file already. */
    private static String freeFileName(String name) {
        String base = name.endsWith(EXTENSION) ? name.substring(0, name.length() - EXTENSION.length()) : name;
        String result = base + EXTENSION;
        for (int number = 2; Files.exists(file(result)); number++) {
            result = base + "_" + number + EXTENSION;
        }
        return result;
    }

    private String freeTitle(String original) {
        List<String> used = all().stream().map(ColorTheme::title).toList();
        int number = 2;
        while (used.contains(original + " " + number)) {
            number++;
        }
        return original + " " + number;
    }

    private static List<ColorTheme> sorted(List<ColorTheme> themes) {
        return themes.stream()
                .sorted(Comparator.comparing(ColorTheme::title, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ColorTheme::id))
                .toList();
    }

    private static ColorTheme readBuiltIn(String name) {
        try (InputStream stream = Images.open("themes/" + name + EXTENSION)) {
            String text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            return ColorTheme.parse(name, true, Json.parse(text));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static List<ColorTheme> readCustom() {
        Path directory = LauncherPaths.themesDirectory();
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<ColorTheme> themes = new ArrayList<>();
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.filter(path -> path.toString().endsWith(EXTENSION)).toList()) {
                addReadable(themes, file);
            }
        } catch (IOException exception) {
            LauncherLog.error("Unable to read themes.", exception);
        }
        return sorted(themes);
    }

    /** One broken file must not hide the others. */
    private static void addReadable(List<ColorTheme> themes, Path file) {
        try {
            themes.add(read(file));
        } catch (IOException exception) {
            LauncherLog.error("Unable to read theme: " + file.getFileName(), exception);
        }
    }
}
