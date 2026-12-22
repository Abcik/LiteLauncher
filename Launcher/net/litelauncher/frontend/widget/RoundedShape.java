package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.PixelGraphics;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.geom.Area;

/** A rectangle with stepped corners. */
public final class RoundedShape {

    /** Small elements like buttons and fields. */
    static final RoundedShape SMALL = new RoundedShape(1, 4, 2, 1, 1);
    /** The same with pixels of double size. */
    static final RoundedShape LARGE = new RoundedShape(2, 4, 2, 1, 1);
    public static final RoundedShape WINDOW = new RoundedShape(2, 5, 3, 2, 1, 1);

    /** Side of the squares the shape consists of. */
    private final int step;
    /** For every row from the edge to the middle: how far it starts from the side. */
    private final int[] insets;

    private RoundedShape(int step, int... insets) {
        this.step = step;
        this.insets = insets;
    }

    void fill(PixelGraphics graphics, int x, int y, int width, int height, Color color) {
        for (int row = 0; row < insets.length; row++) {
            int inset = insets[row] * step;
            graphics.fill(x + inset, y + row * step, width - 2 * inset, step, color);
            graphics.fill(x + inset, y + height - (row + 1) * step, width - 2 * inset, step, color);
        }
        int corner = insets.length * step;
        graphics.fill(x, y + corner, width, height - 2 * corner, color);
    }

    void outline(PixelGraphics graphics, int x, int y, int width, int height, Color color) {
        bevel(graphics, x, y, width, height, color, color);
    }

    /** An outline lit from the top left. */
    void bevel(PixelGraphics graphics, int x, int y, int width, int height, Color light, Color shadow) {
        int edge = insets[0] * step;
        graphics.fill(x + edge, y, width - 2 * edge, step, light);
        graphics.fill(x + edge, y + height - step, width - 2 * edge, step, shadow);

        for (int row = 1; row < insets.length; row++) {
            int inset = insets[row] * step;
            int length = Math.max(step, insets[row - 1] * step - inset);
            int right = x + width - inset - length;
            int top = y + row * step;
            int bottom = y + height - (row + 1) * step;
            graphics.fill(x + inset, top, length, step, light);
            graphics.fill(right, top, length, step, shadow);
            graphics.fill(x + inset, bottom, length, step, row == 1 ? shadow : light);
            graphics.fill(right, bottom, length, step, shadow);
        }

        int corner = insets.length * step;
        graphics.fill(x, y + corner, step, height - 2 * corner, light);
        graphics.fill(x + width - step, y + corner, step, height - 2 * corner, shadow);
    }

    /** The shape of a whole window in the pixels of the screen. */
    public Area toArea(int width, int height, int scale) {
        int corner = insets.length * step;
        Area area = new Area(new Rectangle(0, corner * scale, width * scale, (height - 2 * corner) * scale));
        for (int row = 0; row < insets.length; row++) {
            int inset = insets[row] * step;
            int top = row * step;
            area.add(new Area(new Rectangle(inset * scale, top * scale,
                    (width - 2 * inset) * scale, (height - 2 * top) * scale)));
        }
        return area;
    }
}
