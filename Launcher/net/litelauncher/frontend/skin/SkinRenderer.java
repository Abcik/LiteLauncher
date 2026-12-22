package net.litelauncher.frontend.skin;

import net.litelauncher.frontend.canvas.Images;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

/**
 * Draws the model without perspective. That keeps every side a parallelogram, so its texture can be
 * walked with two constant steps.
 *
 * The picture is drawn twice as large and then reduced, which makes the edges smooth.
 */
final class SkinRenderer {

    private static final int SMOOTHING = 2;
    private static final double MODEL_CENTER_Y = 16.5;
    private static final double MODEL_SHIFT_Y = -2;
    private static final double PIXELS_PER_UNIT = 4.35;
    /** Pixels exactly on an edge must not fall between two sides. */
    private static final double EDGE_TOLERANCE = 0.0001;
    /** Keeps the outer layer above the inner one where both are at the same depth. */
    private static final double OUTER_LAYER_DEPTH = 0.004;

    private final int width;
    private final int height;
    private final int scale;
    private final int[] pixels;
    private final double[] depths;
    private final BufferedImage result;

    /** @param scale how many pixels of the screen a launcher pixel has */
    SkinRenderer(int width, int height, int scale) {
        this.width = width * scale * SMOOTHING;
        this.height = height * scale * SMOOTHING;
        this.scale = scale;
        pixels = new int[this.width * this.height];
        depths = new double[pixels.length];
        result = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    /** The same picture is reused for every call. */
    BufferedImage render(List<Face> faces, double yaw, double pitch) {
        Arrays.fill(pixels, 0);
        Arrays.fill(depths, Double.NEGATIVE_INFINITY);
        for (Face face : faces) {
            Vector normal = face.normal().rotateY(yaw).rotateX(pitch);
            if (normal.z() > EDGE_TOLERANCE) {
                draw(face, yaw, pitch);
            }
        }
        reduce();
        return result;
    }

    private void draw(Face face, double yaw, double pitch) {
        double zoom = PIXELS_PER_UNIT * scale * SMOOTHING;
        Vector corner = face.corner().plus(new Vector(0, -MODEL_CENTER_Y, 0)).rotateY(yaw).rotateX(pitch);
        Vector right = face.right().rotateY(yaw).rotateX(pitch);
        Vector down = face.down().rotateY(yaw).rotateX(pitch);

        double cornerX = width / 2.0 + corner.x() * zoom;
        double cornerY = height / 2.0 + MODEL_SHIFT_Y * scale * SMOOTHING - corner.y() * zoom;
        double rightX = right.x() * zoom;
        double rightY = -right.y() * zoom;
        double downX = down.x() * zoom;
        double downY = -down.y() * zoom;
        double area = rightX * downY - rightY * downX;
        double cornerDepth = corner.z() + (face.outer() ? OUTER_LAYER_DEPTH : 0);

        int left = Math.max(0, (int) (cornerX + Math.min(0, rightX) + Math.min(0, downX)));
        int end = Math.min(width, (int) (cornerX + Math.max(0, rightX) + Math.max(0, downX)) + 1);
        int top = Math.max(0, (int) (cornerY + Math.min(0, rightY) + Math.min(0, downY)));
        int bottom = Math.min(height, (int) (cornerY + Math.max(0, rightY) + Math.max(0, downY)) + 1);

        for (int y = top; y < bottom; y++) {
            for (int x = left; x < end; x++) {
                // The position inside the side: both go from 0 to 1.
                double dx = x + 0.5 - cornerX;
                double dy = y + 0.5 - cornerY;
                double u = (dx * downY - dy * downX) / area;
                double v = (dy * rightX - dx * rightY) / area;
                if (u < -EDGE_TOLERANCE || v < -EDGE_TOLERANCE || u > 1 + EDGE_TOLERANCE || v > 1 + EDGE_TOLERANCE) {
                    continue;
                }
                int index = y * width + x;
                double depth = cornerDepth + right.z() * u + down.z() * v;
                if (depth >= depths[index]) {
                    int color = texel(face, u, v);
                    if (color != 0) {
                        depths[index] = depth;
                        pixels[index] = blend(color, pixels[index]);
                    }
                }
            }
        }
    }

    private static int texel(Face face, double u, double v) {
        int x = Math.clamp((int) (u * face.width()), 0, face.width() - 1);
        int y = Math.clamp((int) (v * face.height()), 0, face.height() - 1);
        return face.texture()[y * face.width() + x];
    }

    /** Both colors are premultiplied. */
    private static int blend(int over, int under) {
        int rest = 255 - (over >>> 24);
        if (rest == 0) {
            return over;
        }
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int channel = (over >>> shift & 0xFF) + ((under >>> shift & 0xFF) * rest + 127) / 255;
            result |= Math.min(255, channel) << shift;
        }
        return result;
    }

    /** Four pixels become one. */
    private void reduce() {
        int[] target = Images.pixels(result);
        int index = 0;
        for (int y = 0; y < height; y += SMOOTHING) {
            for (int x = 0; x < width; x += SMOOTHING) {
                int first = y * width + x;
                target[index++] = average(pixels[first], pixels[first + 1],
                        pixels[first + width], pixels[first + width + 1]);
            }
        }
    }

    /** Two channels are added at once, there is enough room between them. */
    private static int average(int a, int b, int c, int d) {
        int mask = 0x00FF00FF;
        int half = 0x00020002;
        int low = (a & mask) + (b & mask) + (c & mask) + (d & mask) + half;
        int high = (a >>> 8 & mask) + (b >>> 8 & mask) + (c >>> 8 & mask) + (d >>> 8 & mask) + half;
        return low >>> 2 & mask | (high >>> 2 & mask) << 8;
    }
}
