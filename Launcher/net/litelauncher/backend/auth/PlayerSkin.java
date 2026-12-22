package net.litelauncher.backend.auth;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * @param image 64x64
 * @param slim  the model with thin arms
 */
public record PlayerSkin(BufferedImage image, boolean slim) {

    private static final int SIZE = 64;

    /** Sizes the game can use; the second one is from before 1.8. */
    public static boolean isSkin(BufferedImage image) {
        return image != null && image.getWidth() == SIZE
                && (image.getHeight() == SIZE || isLegacy(image));
    }

    private static boolean isLegacy(BufferedImage image) {
        return image.getHeight() == SIZE / 2;
    }

    /** Old skins have only one arm and one leg; the other ones become their mirror images. */
    public static BufferedImage modernize(BufferedImage image) {
        if (!isLegacy(image)) {
            return image;
        }
        BufferedImage result = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        mirrorLimb(graphics, image, 0, 16, 16, 48);
        mirrorLimb(graphics, image, 40, 16, 32, 48);
        graphics.dispose();
        return result;
    }

    /** A limb is 4x4 on both ends and has four sides 4x12 below them. Outer and inner sides swap. */
    private static void mirrorLimb(Graphics2D graphics, BufferedImage image, int x, int y, int toX, int toY) {
        mirror(graphics, image, x + 4, y, 4, toX + 4, toY);
        mirror(graphics, image, x + 8, y, 4, toX + 8, toY);
        mirror(graphics, image, x + 8, y + 4, 12, toX, toY + 4);
        mirror(graphics, image, x + 4, y + 4, 12, toX + 4, toY + 4);
        mirror(graphics, image, x, y + 4, 12, toX + 8, toY + 4);
        mirror(graphics, image, x + 12, y + 4, 12, toX + 12, toY + 4);
    }

    private static void mirror(Graphics2D graphics, BufferedImage image, int x, int y, int height, int toX, int toY) {
        graphics.drawImage(image, toX, toY, toX + 4, toY + height, x + 4, y, x, y + height, null);
    }
}
