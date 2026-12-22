package net.litelauncher.frontend.skin;

import net.litelauncher.backend.auth.PlayerSkin;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Draws a small front view of the head and shoulders. */
public final class SkinAvatar {

    private static final int SIZE = 16;

    private final BufferedImage skin;
    private final Graphics2D graphics;

    private SkinAvatar(BufferedImage skin, Graphics2D graphics) {
        this.skin = skin;
        this.graphics = graphics;
    }

    public static BufferedImage create(PlayerSkin skin) {
        BufferedImage avatar = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = avatar.createGraphics();
        new SkinAvatar(skin.image(), graphics).draw(skin.slim() ? 3 : 4);
        graphics.dispose();
        return avatar;
    }

    /** Every part has a second layer over it: a hat, a jacket, sleeves. */
    private void draw(int armWidth) {
        drawPart(8, 8, 8, 4, 0);
        drawPart(40, 8, 8, 4, 0);
        drawPart(20, 20, 8, 4, 8);
        drawPart(20, 36, 8, 4, 8);
        drawPart(44, 20, armWidth, 4 - armWidth, 8);
        drawPart(44, 36, armWidth, 4 - armWidth, 8);
        drawPart(36, 52, armWidth, 12, 8);
        drawPart(52, 52, armWidth, 12, 8);
    }

    private void drawPart(int skinX, int skinY, int width, int x, int y) {
        graphics.drawImage(skin.getSubimage(skinX, skinY, width, SIZE / 2), x, y, null);
    }
}
