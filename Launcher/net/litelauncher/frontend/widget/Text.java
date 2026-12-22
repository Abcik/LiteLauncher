package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.text.LineWrapper;
import net.litelauncher.frontend.text.PixelFont;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.i18n.I18n;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Supplier;

/**
 * Text in a box of a fixed width. A line that does not fit slowly moves back and forth.
 *
 * The content is asked for on every frame, so it is always up to date.
 */
public final class Text extends Widget {

    private static final int PAUSE_MILLIS = 720;
    private static final int MILLIS_PER_PIXEL = 40;
    /** After such a break the text was not on the screen, and moving starts over. */
    private static final int HIDDEN_MILLIS = 1500;

    private final Supplier<String> content;
    private final int x;
    private final int y;
    private int width;
    private Align align = Align.LEFT;
    private Palette palette = Palette.SUBTITLE;
    private int scale = 1;
    private boolean wrapped;

    private String drawnContent;
    private Color drawnColor;
    private int drawnWidth;
    private BufferedImage image;
    private long shownSince;
    private long lastFrame = Long.MIN_VALUE / 2;

    public Text(int x, int y, int width, Supplier<String> content) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.content = content;
    }

    /** @param key of a translation */
    public Text(int x, int y, int width, String key) {
        this(x, y, width, () -> I18n.text(key));
    }

    public Text align(Align align) {
        this.align = align;
        return this;
    }

    public Text color(Palette palette) {
        this.palette = palette;
        return this;
    }

    public Text scale(int scale) {
        this.scale = scale;
        return this;
    }

    /** Continues long lines on the next one instead of moving them. */
    public Text wrapped() {
        wrapped = true;
        return this;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    @Override
    public void render(PixelGraphics graphics) {
        update(graphics.time());
        graphics.pushClip(x, y, width, image.getHeight());
        graphics.image(x + offset(graphics), y, image);
        graphics.popClip();
    }

    private void update(long time) {
        String text = content.get();
        Color color = palette.color();
        boolean moved = !text.equals(drawnContent) || width != drawnWidth;
        if (moved || !color.equals(drawnColor)) {
            List<String> lines = wrapped ? new LineWrapper(width).wrap(text) : List.of(text.replace('\n', ' '));
            image = PixelFont.draw(lines, color, scale);
            drawnContent = text;
            drawnColor = color;
            drawnWidth = width;
        }
        if (moved || time - lastFrame > HIDDEN_MILLIS) {
            shownSince = time;
        }
        lastFrame = time;
    }

    private int offset(PixelGraphics graphics) {
        int overflow = image.getWidth() - width;
        if (wrapped || overflow <= 0) {
            return align.offset(width, image.getWidth());
        }

        long moving = (long) overflow * MILLIS_PER_PIXEL;
        long time = (graphics.time() - shownSince) % (2 * (PAUSE_MILLIS + moving));
        boolean back = time >= PAUSE_MILLIS + moving;
        if (back) {
            time -= PAUSE_MILLIS + moving;
        }
        long passed = Math.max(0, time - PAUSE_MILLIS);
        int pixels = (int) (passed / MILLIS_PER_PIXEL);
        graphics.requestFrame(time < PAUSE_MILLIS ? PAUSE_MILLIS - time : MILLIS_PER_PIXEL - passed % MILLIS_PER_PIXEL);
        return back ? pixels - overflow : -pixels;
    }
}
