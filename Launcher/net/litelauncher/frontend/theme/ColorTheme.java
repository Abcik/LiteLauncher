package net.litelauncher.frontend.theme;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.common.Theme;

import java.awt.Color;
import java.io.IOException;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Colors of the interface for both the light and the dark mode. It never changes, an edited theme is a new object.
 *
 * @param id      the name in the jar or the name of the user's file
 * @param builtIn comes with the launcher and cannot be edited or deleted
 * @param colors  only the ones that differ from the standard colors
 */
public record ColorTheme(
        String id,
        boolean builtIn,
        String title,
        String subtitle,
        Map<Theme, Map<Palette, Color>> colors
) {

    private static final String TITLE = "title";
    private static final String SUBTITLE = "subtitle";

    static ColorTheme parse(String id, boolean builtIn, JsonObject json) throws IOException {
        String title = json.getString(TITLE, "").strip();
        String subtitle = json.getString(SUBTITLE, "").strip();
        if (title.isEmpty()) {
            throw new IOException("The theme has no title.");
        }
        ColorTheme theme = new ColorTheme(id, builtIn, title, subtitle, noColors());
        for (Theme mode : Theme.values()) {
            Json.object(json, mode.identifier()).forEach((name, hex) -> theme.readColor(mode, name, hex));
        }
        return theme;
    }

    /** A color that is unknown or written with a mistake stays standard. */
    private void readColor(Theme mode, String name, Object hex) {
        try {
            put(mode, Palette.valueOf(name), String.valueOf(hex));
        } catch (IllegalArgumentException _) {
            LauncherLog.info("Theme " + title + " has a wrong color: " + name + " = " + hex);
        }
    }

    JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.put(TITLE, title);
        json.put(SUBTITLE, subtitle);
        for (Theme mode : Theme.values()) {
            JsonObject section = new JsonObject();
            colors.get(mode).forEach((color, value) -> section.put(color.name(), "#" + toHex(value)));
            json.put(mode.identifier(), section);
        }
        return json;
    }

    public Color color(Theme mode, Palette color) {
        return colors.get(mode).getOrDefault(color, color.defaultColor(mode));
    }

    /** An empty text when the color is standard. */
    public String hex(Theme mode, Palette color) {
        Color custom = colors.get(mode).get(color);
        return custom == null ? "" : toHex(custom);
    }

    /** @param hex six digits, or an empty text for the standard color */
    ColorTheme withColor(Theme mode, Palette color, String hex) {
        Map<Theme, Map<Palette, Color>> copy = noColors();
        colors.forEach((theme, values) -> copy.get(theme).putAll(values));
        ColorTheme changed = new ColorTheme(id, builtIn, title, subtitle, copy);
        if (hex.isEmpty()) {
            copy.get(mode).remove(color);
        } else {
            changed.put(mode, color, hex);
        }
        return changed;
    }

    /** The same colors as a theme of the user. */
    ColorTheme asCustom(String id, String title, String subtitle) {
        return new ColorTheme(id, false, title, subtitle, colors);
    }

    /** Transparency always stays standard, otherwise a theme could hide the interface. */
    private void put(Theme mode, Palette color, String hex) {
        Color standard = color.defaultColor(mode);
        int rgb = parseHex(hex);
        if (rgb == (standard.getRGB() & 0xFFFFFF)) {
            colors.get(mode).remove(color);
        } else {
            colors.get(mode).put(color, new Color(standard.getAlpha() << 24 | rgb, true));
        }
    }

    private static Map<Theme, Map<Palette, Color>> noColors() {
        Map<Theme, Map<Palette, Color>> colors = new EnumMap<>(Theme.class);
        for (Theme mode : Theme.values()) {
            colors.put(mode, new EnumMap<>(Palette.class));
        }
        return colors;
    }

    private static int parseHex(String text) {
        String hex = text.strip();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() != 6) {
            throw new IllegalArgumentException("Expected six digits: " + text);
        }
        return HexFormat.fromHexDigits(hex);
    }

    public static String toHex(Color color) {
        return HexFormat.of().withUpperCase().toHexDigits(color.getRGB(), 6);
    }
}
