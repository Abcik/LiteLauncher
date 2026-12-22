package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.canvas.Images;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Button.Painter;
import net.litelauncher.frontend.widget.Button.State;

import java.awt.Color;

/** Everything the widgets are made of. */
public final class Painters {

    private static final Color TRANSPARENT = new Color(0, true);

    private Painters() {
    }

    /** The background of the window or, half transparent, the fog between it and a popup. */
    public static void window(PixelGraphics graphics, Palette color) {
        RoundedShape.LARGE.fill(graphics, 2, 2, 436, 326, color.color());
    }

    public static void popup(PixelGraphics graphics, int x, int y, int width, int height) {
        RoundedShape.LARGE.fill(graphics, x, y, width, height, Palette.GENERAL_BACKGROUND.color());
        RoundedShape.LARGE.outline(graphics, x, y, width, height, Palette.OUTLINE.color());
    }

    public static void panel(PixelGraphics graphics, int x, int y, int width, int height) {
        RoundedShape.SMALL.fill(graphics, x, y, width, height, Palette.ELEMENT_BACKGROUND.color());
        RoundedShape.SMALL.outline(graphics, x, y, width, height, Palette.OUTLINE.color());
    }

    /** An ordinary button. */
    public static void element(PixelGraphics graphics, int x, int y, int width, int height, State state) {
        panel(graphics, x, y, width, height);
        RoundedShape.SMALL.fill(graphics, x, y, width, height, overlay(state));
    }

    /** A list row that is already selected or not available: nothing to click. */
    public static void selected(PixelGraphics graphics, int x, int y, int width, int height) {
        RoundedShape.SMALL.outline(graphics, x, y, width, height, Palette.ELEMENT_BACKGROUND.color());
    }

    public static void accent(PixelGraphics graphics, int x, int y, int width, int height, State state) {
        RoundedShape.SMALL.fill(graphics, x, y, width, height, Palette.ACCENT.color());
        RoundedShape.SMALL.bevel(graphics, x, y, width, height,
                Palette.ACCENT_GLARE.color(), Palette.ACCENT_SHADOW.color());
        RoundedShape.SMALL.fill(graphics, x, y, width, height, accentOverlay(state));
    }

    /** The Play button. */
    public static void play(PixelGraphics graphics, int x, int y, int width, int height, State state) {
        large(graphics, x, y, width, height, state, Palette.ACCENT_GLARE, Palette.ACCENT, Palette.ACCENT_SHADOW);
    }

    /** The Play button while it cancels the launch. */
    public static void cancel(PixelGraphics graphics, int x, int y, int width, int height, State state) {
        large(graphics, x, y, width, height, state, Palette.DANGER_GLARE, Palette.DANGER, Palette.DANGER_SHADOW);
    }

    private static void large(PixelGraphics graphics, int x, int y, int width, int height, State state,
                              Palette light, Palette color, Palette shadow) {
        RoundedShape.LARGE.fill(graphics, x, y, width, height, color.color());
        RoundedShape.LARGE.bevel(graphics, x, y, width, height, light.color(), shadow.color());
        graphics.fill(x + width - 8, y + 2, 4, 2, light.color()); // Here the light reaches a bit further.
        RoundedShape.LARGE.fill(graphics, x, y, width, height, accentOverlay(state));
    }

    /** A small square button with an icon. */
    public static Painter accentIcon(Icon icon, int iconX, int iconY) {
        return (graphics, x, y, width, _, state) -> {
            bead(graphics, x, y, width, state);
            Palette color = state == State.DISABLED ? Palette.ACCENT_SUBTITLE : Palette.ACCENT_TITLE;
            icon.draw(graphics, x + iconX, y + iconY, color.color());
        };
    }

    public static Painter icon(Icon icon) {
        return (graphics, x, y, _, _, state) -> {
            icon.draw(graphics, x, y, Palette.OUTLINE.color());
            icon.draw(graphics, x, y, overlay(state));
        };
    }

    public static Painter image(String path) {
        return (graphics, x, y, _, _, _) -> graphics.image(x, y, Images.get(path));
    }

    public static Palette closeColor(State state) {
        return state == State.HOVERED || state == State.PRESSED ? Palette.DANGER : Palette.OUTLINE;
    }

    /** The avatar consists of a head and shoulders with empty corners above them. */
    public static void avatarOverlay(PixelGraphics graphics, int x, int y, State state) {
        graphics.fill(x + 4, y, 8, 8, overlay(state));
        graphics.fill(x, y + 8, 16, 8, overlay(state));
    }

    /** A cross that deletes or cancels something. */
    public static void delete(PixelGraphics graphics, int x, int y, int width, int height, State state) {
        Palette color = state == State.HOVERED ? Palette.DANGER : Palette.OUTLINE;
        Icon.DELETE.draw(graphics, x, y, color.color());
    }

    /** A little convex square: small buttons, the slider knob, the light of a running game. */
    static void bead(PixelGraphics graphics, int x, int y, int size, State state) {
        graphics.fill(x + 1, y + 1, size - 2, size - 2, Palette.ACCENT.color());
        beadFrame(graphics, x, y, size);
        track(graphics, x, y, size, size, accentOverlay(state));
    }

    static void beadFrame(PixelGraphics graphics, int x, int y, int size) {
        Color light = Palette.ACCENT_GLARE.color();
        graphics.fill(x + 1, y, size - 2, 1, light);
        graphics.fill(x, y + 1, 2, 1, light);
        graphics.fill(x + size - 2, y + 1, 2, 1, light);
        graphics.fill(x, y + 2, 1, size - 4, light);

        Color shadow = Palette.ACCENT_SHADOW.color();
        graphics.fill(x + size - 1, y + 2, 1, size - 4, shadow);
        graphics.fill(x, y + size - 2, 2, 1, shadow);
        graphics.fill(x + size - 2, y + size - 2, 2, 1, shadow);
        graphics.fill(x + 1, y + size - 1, size - 2, 1, shadow);
    }

    /** Only the frame, in one color. */
    static void beadOutline(PixelGraphics graphics, int x, int y, int size, Color color) {
        graphics.fill(x + 1, y, size - 2, 1, color);
        graphics.fill(x, y + 1, 1, size - 2, color);
        graphics.fill(x + size - 1, y + 1, 1, size - 2, color);
        graphics.fill(x + 1, y + size - 1, size - 2, 1, color);
        for (int cornerX : new int[]{x + 1, x + size - 2}) {
            graphics.fill(cornerX, y + 1, 1, 1, color);
            graphics.fill(cornerX, y + size - 2, 1, 1, color);
        }
    }

    public static void gameRunning(PixelGraphics graphics, int x, int y) {
        bead(graphics, x, y, 6, State.NORMAL);
    }

    public static void colorPreview(PixelGraphics graphics, int x, int y, Color color) {
        Color outline = Palette.OUTLINE.color();
        graphics.fill(x + 2, y, 5, 9, outline);
        graphics.fill(x + 1, y + 1, 7, 7, outline);
        graphics.fill(x, y + 2, 9, 5, outline);
        graphics.fill(x + 2, y + 1, 5, 1, color);
        graphics.fill(x + 1, y + 2, 7, 5, color);
        graphics.fill(x + 2, y + 7, 5, 1, color);
    }

    /** The empty part of a progress bar, slider or scroll bar. */
    static void track(PixelGraphics graphics, int x, int y, int width, int height, Color color) {
        graphics.fill(x + 1, y, width - 2, 1, color);
        graphics.fill(x, y + 1, width, height - 2, color);
        graphics.fill(x + 1, y + height - 1, width - 2, 1, color);
    }

    /** The filled part of a progress bar, slider or scroll bar. */
    static void bar(PixelGraphics graphics, int x, int y, int width, int height) {
        Color light = Palette.ACCENT_GLARE.color();
        Color shadow = Palette.ACCENT_SHADOW.color();
        if (width > 1) {
            graphics.fill(x + 1, y, width - 2, 1, light);
            graphics.fill(x + 1, y + 1, width - 2, height - 2, Palette.ACCENT.color());
            graphics.fill(x + 1, y + height - 1, width - 2, 1, shadow);
            graphics.fill(x + width - 1, y + 1, 1, height - 2, shadow);
        }
        if (width > 0) {
            graphics.fill(x, y + 1, 1, height - 2, light);
        }
    }

    /** Lies over a button to show its state. */
    static Color overlay(State state) {
        return switch (state) {
            case HOVERED -> Palette.HOVERED.color();
            case PRESSED -> Palette.PRESSED.color();
            case NORMAL, DISABLED -> TRANSPARENT;
        };
    }

    static Color accentOverlay(State state) {
        return switch (state) {
            case HOVERED -> Palette.ACCENT_HOVERED.color();
            case PRESSED -> Palette.ACCENT_PRESSED.color();
            case NORMAL, DISABLED -> TRANSPARENT;
        };
    }
}
