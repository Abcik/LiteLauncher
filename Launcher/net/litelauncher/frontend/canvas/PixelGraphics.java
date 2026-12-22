package net.litelauncher.frontend.canvas;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/** Draws one frame in launcher pixels. */
public final class PixelGraphics {

    private final BufferedImage canvas;
    private final int[] pixels;
    private final Graphics2D graphics;
    private final long time;
    private final Deque<Rectangle> clips = new ArrayDeque<>();
    private Rectangle clip;
    private int originX;
    private int originY;
    private long nextFrameDelay = Long.MAX_VALUE;

    /** @param time of this frame in milliseconds, counted from any moment */
    public PixelGraphics(BufferedImage canvas, long time) {
        this.canvas = canvas;
        this.pixels = Images.pixels(canvas);
        this.graphics = canvas.createGraphics();
        this.time = time;
        this.clip = new Rectangle(canvas.getWidth(), canvas.getHeight());
        Arrays.fill(pixels, 0);
    }

    public void dispose() {
        graphics.dispose();
    }

    public long time() {
        return time;
    }

    /** An animation asks for the next frame every time it is drawn, so hidden ones cost nothing. */
    public void requestFrame(long delayMillis) {
        nextFrameDelay = Math.min(nextFrameDelay, delayMillis);
    }

    boolean isFrameRequested() {
        return nextFrameDelay != Long.MAX_VALUE;
    }

    long nextFrameDelay() {
        return nextFrameDelay;
    }

    /** Moves the origin of coordinates. Has to be undone with the opposite values. */
    public void translate(int dx, int dy) {
        originX += dx;
        originY += dy;
    }

    public void pushClip(int x, int y, int width, int height) {
        clips.push(clip);
        clip = clip.intersection(new Rectangle(originX + x, originY + y, width, height));
        graphics.setClip(clip);
    }

    public void popClip() {
        clip = clips.pop();
        graphics.setClip(clip);
    }

    public void fill(int x, int y, int width, int height, Color color) {
        int left = Math.max(originX + x, clip.x);
        int top = Math.max(originY + y, clip.y);
        int right = Math.min(originX + x + width, clip.x + clip.width);
        int bottom = Math.min(originY + y + height, clip.y + clip.height);
        if (left >= right || top >= bottom || color.getAlpha() == 0) {
            return;
        }
        if (color.getAlpha() < 255) {
            graphics.setColor(color);
            graphics.fillRect(left, top, right - left, bottom - top);
            return;
        }
        for (int row = top; row < bottom; row++) {
            int start = row * canvas.getWidth();
            Arrays.fill(pixels, start + left, start + right, color.getRGB());
        }
    }

    public void image(int x, int y, BufferedImage image) {
        graphics.drawImage(image, originX + x, originY + y, null);
    }
}
