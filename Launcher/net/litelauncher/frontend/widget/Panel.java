package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.PixelGraphics;

/** A frame around other widgets. */
public final class Panel extends Widget {

    private final int x;
    private final int y;
    private final int width;
    private final int height;

    public Panel(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    @Override
    public void render(PixelGraphics graphics) {
        Painters.panel(graphics, x, y, width, height);
    }
}
