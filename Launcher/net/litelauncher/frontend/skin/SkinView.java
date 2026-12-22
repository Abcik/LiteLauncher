package net.litelauncher.frontend.skin;

import net.litelauncher.backend.auth.PlayerSkin;
import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.MouseCursor;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Widget;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** The player in 3D. Turns slowly on its own or follows the mouse. */
public final class SkinView extends Widget {

    private static final int WIDTH = 90;
    private static final int HEIGHT = 160;
    private static final int MARGIN = 4;

    private static final double IDLE_SPEED = 0.0005;
    private static final double YAW_PER_PIXEL = 0.012;
    private static final double PITCH_PER_PIXEL = 0.010;
    private static final double MIN_PITCH = Math.toRadians(-38);
    private static final double MAX_PITCH = Math.toRadians(28);
    /** After a longer break the model goes on from where it was. */
    private static final int MAX_FRAME_MILLIS = 200;

    private final PixelCanvas canvas;
    private final int x;
    private final int y;
    private final SkinRenderer renderer;
    private PlayerSkin skin;
    private BufferedImage cape;
    /** Null when something has changed. */
    private List<Face> faces;

    private double yaw = Math.toRadians(32);
    private double pitch = Math.toRadians(9);
    private long lastFrame;
    private boolean dragging;
    private int lastX;
    private int lastY;

    public SkinView(PixelCanvas canvas, int x, int y) {
        this.canvas = canvas;
        this.x = x;
        this.y = y;
        this.renderer = new SkinRenderer(WIDTH - 2 * MARGIN, HEIGHT - 2 * MARGIN, canvas.scale());
    }

    /** @param skin null for a dark silhouette */
    public void setSkin(PlayerSkin skin) {
        this.skin = skin != null ? skin
                : new PlayerSkin(new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB), false);
        faces = null;
        canvas.repaint();
    }

    /** @param cape null if there is none */
    public void setCape(BufferedImage cape) {
        this.cape = cape != null && cape.getWidth() >= 22 && cape.getHeight() >= 17 ? cape : null;
        faces = null;
        canvas.repaint();
    }

    @Override
    public void render(PixelGraphics graphics) {
        Painters.panel(graphics, x, y, WIDTH, HEIGHT);
        long passed = graphics.time() - lastFrame;
        if (!dragging && passed < MAX_FRAME_MILLIS) {
            yaw += passed * IDLE_SPEED;
        }
        lastFrame = graphics.time();
        graphics.requestFrame(0);
    }

    /** The model is much finer than launcher pixels, so it is drawn right on the screen. */
    public void renderOverlay(Graphics2D graphics) {
        if (faces == null) {
            faces = SkinModel.build(skin, cape);
        }
        BufferedImage picture = renderer.render(faces, yaw, pitch);
        graphics.drawImage(picture, (x + MARGIN) * canvas.scale(), (y + MARGIN) * canvas.scale(), null);
    }

    @Override
    public void handleInput(Mouse mouse) {
        boolean over = mouse.isOver(x, y, WIDTH, HEIGHT);
        if (mouse.isAnyPressed() && over && !mouse.isConsumed()) {
            dragging = true;
        } else if (!mouse.isAnyDown()) {
            dragging = false;
        } else if (dragging) {
            yaw += (mouse.x() - lastX) * YAW_PER_PIXEL;
            pitch = Math.clamp(pitch + (mouse.y() - lastY) * PITCH_PER_PIXEL, MIN_PITCH, MAX_PITCH);
            canvas.repaint();
        }
        lastX = mouse.x();
        lastY = mouse.y();

        if (dragging) {
            mouse.consume();
        }
        if (over || dragging) {
            mouse.requestCursor(MouseCursor.MOVE);
        }
    }

    @Override
    public void reset() {
        dragging = false;
    }
}
