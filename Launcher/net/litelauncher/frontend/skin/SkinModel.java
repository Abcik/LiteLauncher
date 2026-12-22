package net.litelauncher.frontend.skin;

import net.litelauncher.backend.auth.PlayerSkin;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Builds the player out of boxes, the same way the game does. One unit is one pixel of the skin. */
final class SkinModel {

    private static final Vector UP = new Vector(0, 1, 0);
    private static final Vector DOWN = new Vector(0, -1, 0);
    private static final Vector LEFT = new Vector(1, 0, 0);
    private static final Vector RIGHT = new Vector(-1, 0, 0);
    private static final Vector FRONT = new Vector(0, 0, 1);
    private static final Vector BACK = new Vector(0, 0, -1);

    private static final Vector MAIN_LIGHT = new Vector(-0.32, 0.80, 0.66).unit();
    private static final Vector SIDE_LIGHT = new Vector(0.62, 0.30, 0.28).unit();
    private static final double CONTRAST = 1.02;
    private static final int TRANSPARENT_ALPHA = 16;

    private static final Vector CAPE_CENTER = new Vector(0, 16.25, -3.15);
    private static final double CAPE_ANGLE = Math.toRadians(10);

    private final List<Face> faces = new ArrayList<>();

    /** @param inflate how much bigger the box is than its texture, on every side */
    private record Box(Vector center, int width, int height, int depth, double inflate, double angle) {

        private Vector half() {
            return new Vector(width / 2.0 + inflate, height / 2.0 + inflate, depth / 2.0 + inflate);
        }
    }

    private enum Layer {
        INNER, OUTER, CAPE
    }

    private SkinModel() {
    }

    /** @param cape null if there is none */
    static List<Face> build(PlayerSkin skin, BufferedImage cape) {
        SkinModel model = new SkinModel();
        BufferedImage image = skin.image();
        int arm = skin.slim() ? 3 : 4;
        double armX = 4 + arm / 2.0;

        model.addPart(image, new Vector(0, 28, 0), 8, 8, 8, 0, 0, 32, 0, 0.55); // head
        model.addPart(image, new Vector(0, 18, 0), 8, 12, 4, 16, 16, 16, 32, 0.32); // body
        model.addPart(image, new Vector(-armX, 18, 0), arm, 12, 4, 40, 16, 40, 32, 0.28);
        model.addPart(image, new Vector(armX, 18, 0), arm, 12, 4, 32, 48, 48, 48, 0.28);
        model.addPart(image, new Vector(-2, 6, 0), 4, 12, 4, 0, 16, 0, 32, 0.26); // legs
        model.addPart(image, new Vector(2, 6, 0), 4, 12, 4, 16, 48, 0, 48, 0.26);
        if (cape != null) {
            model.addBox(cape, new Box(CAPE_CENTER, 10, 16, 1, 0, CAPE_ANGLE), 0, 0, Layer.CAPE);
        }
        return model.faces;
    }

    private void addPart(BufferedImage skin, Vector center, int width, int height, int depth,
                         int innerU, int innerV, int outerU, int outerV, double outerInflate) {
        addBox(skin, new Box(center, width, height, depth, 0, 0), innerU, innerV, Layer.INNER);
        addBox(skin, new Box(center, width, height, depth, outerInflate, 0), outerU, outerV, Layer.OUTER);
    }

    /** The sides are placed around the point u, v of the texture like an unfolded box. */
    private void addBox(BufferedImage image, Box box, int u, int v, Layer layer) {
        int w = box.width();
        int h = box.height();
        int d = box.depth();
        int frontU = u + d;
        int backU = u + d + w + d;
        if (layer == Layer.CAPE) { // Hangs on the back with its front side outwards.
            frontU = backU;
            backU = u + d;
        }
        addFace(image, box, UP, LEFT, FRONT, u + d, v, w, d, layer);
        addFace(image, box, DOWN, LEFT, FRONT, u + d + w, v, w, d, layer);
        addFace(image, box, RIGHT, FRONT, DOWN, u, v + d, d, h, layer);
        addFace(image, box, FRONT, LEFT, DOWN, frontU, v + d, w, h, layer);
        addFace(image, box, LEFT, BACK, DOWN, u + d + w, v + d, d, h, layer);
        addFace(image, box, BACK, RIGHT, DOWN, backU, v + d, w, h, layer);
    }

    /** @param right where the lines of the texture go, @param down where its columns go */
    private void addFace(BufferedImage image, Box box, Vector normal, Vector right, Vector down,
                         int u, int v, int width, int height, Layer layer) {
        Vector turnedNormal = normal.rotateX(box.angle());
        int[] texture = image.getRGB(u, v, width, height, null, 0, width);
        double light = light(turnedNormal);
        for (int index = 0; index < texture.length; index++) {
            texture[index] = shade(texture[index], light, layer == Layer.INNER);
        }
        if (Arrays.stream(texture).allMatch(pixel -> pixel == 0)) {
            return;
        }

        Vector half = box.half();
        Vector toSide = right.times(Math.abs(right.dot(half)));
        Vector toBottom = down.times(Math.abs(down.dot(half)));
        Vector corner = normal.times(Math.abs(normal.dot(half))).plus(toSide.times(-1)).plus(toBottom.times(-1));
        faces.add(new Face(texture, width, height, turnedNormal,
                corner.rotateX(box.angle()).plus(box.center()),
                toSide.times(2).rotateX(box.angle()),
                toBottom.times(2).rotateX(box.angle()),
                layer == Layer.OUTER));
    }

    private static double light(Vector normal) {
        double light = 0.90 + 0.08 * Math.max(0, normal.dot(MAIN_LIGHT)) + 0.04 * Math.max(0, normal.dot(SIDE_LIGHT));
        return Math.clamp(light, 0.86, 1.04);
    }

    /** The inner layer is never transparent, the game shows it the same way. */
    private static int shade(int argb, double light, boolean opaque) {
        int alpha = argb >>> 24;
        if (alpha <= TRANSPARENT_ALPHA) {
            return opaque ? 0xFF000000 : 0;
        }
        if (opaque) {
            alpha = 255;
        }
        int red = shadeChannel(argb >> 16 & 0xFF, light, alpha);
        int green = shadeChannel(argb >> 8 & 0xFF, light, alpha);
        int blue = shadeChannel(argb & 0xFF, light, alpha);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static int shadeChannel(int value, double light, int alpha) {
        double shaded = ((value - 128) * CONTRAST + 128) * light;
        int limited = Math.clamp(Math.round(shaded), 0, 255);
        return (limited * alpha + 127) / 255;
    }
}
