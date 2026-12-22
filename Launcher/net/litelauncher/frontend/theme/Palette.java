package net.litelauncher.frontend.theme;

import net.litelauncher.common.Theme;

import java.awt.Color;
import java.util.Arrays;

/** Colors of the interface. Their names are used in theme files, too. */
public enum Palette {

    GENERAL_BACKGROUND(new Color(251, 251, 252), new Color(18, 18, 21)),
    POPUP_FOGGING(new Color(251, 251, 252, 230), new Color(18, 18, 21, 230)),
    ELEMENT_BACKGROUND(new Color(242, 242, 244), new Color(30, 30, 35)),
    OUTLINE(new Color(222, 222, 225), new Color(52, 52, 57)),
    SUBTITLE(new Color(94, 94, 103), new Color(154, 154, 160)),
    TITLE(new Color(18, 18, 21), new Color(245, 245, 247)),

    ACCENT_TITLE(new Color(245, 245, 247)),
    ACCENT_SUBTITLE(new Color(222, 222, 225)),
    ACCENT_GLARE(new Color(165, 198, 99)),
    ACCENT(new Color(122, 159, 53)),
    ACCENT_SHADOW(new Color(86, 119, 20)),

    DANGER_GLARE(new Color(242, 163, 155)),
    DANGER(new Color(204, 108, 97)),
    DANGER_SHADOW(new Color(163, 76, 66)),

    ACCENT_HOVERED(new Color(251, 251, 252, 60), new Color(18, 18, 21, 60)),
    ACCENT_PRESSED(new Color(251, 251, 252, 120), new Color(18, 18, 21, 120)),

    HOVERED(new Color(251, 251, 252, 120), new Color(18, 18, 21, 120)),
    PRESSED(new Color(251, 251, 252, 200), new Color(18, 18, 21, 200));

    /** By ordinal. Replaced as a whole, because the sign-in page is drawn by another thread. */
    private static volatile Color[] current =
            Arrays.stream(values()).map(color -> color.light).toArray(Color[]::new);

    private static volatile Theme theme = Theme.LIGHT;

    private final Color light;
    private final Color dark;

    Palette(Color light, Color dark) {
        this.light = light;
        this.dark = dark;
    }

    Palette(Color both) {
        this(both, both);
    }

    static void setCurrent(Theme theme, Color[] colors) {
        Palette.theme = theme;
        current = colors;
    }

    /** The current theme. */
    public static Theme theme() {
        return theme;
    }

    /** In the current theme. */
    public Color color() {
        return current[ordinal()];
    }

    public Color defaultColor(Theme theme) {
        return theme == Theme.DARK ? dark : light;
    }
}
