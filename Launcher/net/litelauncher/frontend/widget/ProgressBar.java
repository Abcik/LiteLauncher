package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.theme.Palette;

import java.util.function.DoubleSupplier;

public final class ProgressBar extends Widget {

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final DoubleSupplier progress;

    /** @param progress from 0 to 1 */
    public ProgressBar(int x, int y, int width, int height, DoubleSupplier progress) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.progress = progress;
    }

    @Override
    public void render(PixelGraphics graphics) {
        int filled = (int) Math.round(width * progress.getAsDouble());
        Painters.track(graphics, x, y, width, height, Palette.OUTLINE.color());
        Painters.bar(graphics, x, y, filled, height);
    }
}
