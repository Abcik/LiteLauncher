package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.text.TextLine;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.i18n.I18n;

import java.util.function.Supplier;

/** A button with a line of text in the middle. */
public final class TextButton extends Button {

    private static final int PADDING = 4;

    private final Text text;

    private TextButton(PixelCanvas canvas, int x, int y, int width, int height,
                       Painter painter, Palette color, Supplier<String> title, Runnable onClick) {
        super(canvas, x, y, width, height, painter, onClick);
        text = new Text(x + PADDING, y + (height - TextLine.HEIGHT) / 2, width - 2 * PADDING, title)
                .align(Align.CENTER).color(color);
    }

    public static TextButton plain(PixelCanvas canvas, int x, int y, int width, int height,
                                   String key, Runnable onClick) {
        return new TextButton(canvas, x, y, width, height,
                Painters::element, Palette.SUBTITLE, () -> I18n.text(key), onClick);
    }

    public static TextButton accent(PixelCanvas canvas, int x, int y, int width, int height,
                                    Supplier<String> title, Runnable onClick) {
        return new TextButton(canvas, x, y, width, height,
                Painters::accent, Palette.ACCENT_TITLE, title, onClick);
    }

    public static TextButton accent(PixelCanvas canvas, int x, int y, int width, int height,
                                    String key, Runnable onClick) {
        return accent(canvas, x, y, width, height, () -> I18n.text(key), onClick);
    }

    @Override
    public void render(PixelGraphics graphics) {
        super.render(graphics);
        text.render(graphics);
    }
}
