package net.litelauncher.frontend.canvas;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;

/** Draws a small picture, shows it enlarged and passes on the input in the pixels of the small one. */
public abstract class PixelCanvas extends JPanel {

    /** About 30 frames per second; more would only cost CPU, the animations are slow. */
    private static final int MIN_FRAME_MILLIS = 33;

    private final int scale;
    private final BufferedImage frame;
    private final Timer nextFrame = new Timer(0, _ -> repaint());
    private final Mouse mouse = new Mouse();
    /** Where the window is held while the user drags it, null otherwise. */
    private Point windowGrip;
    private KeyInput keyInput;

    protected PixelCanvas(int width, int height, int scale) {
        this.scale = scale;
        frame = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        nextFrame.setRepeats(false);

        setOpaque(false);
        setFocusable(true);
        setPreferredSize(new Dimension(width * scale, height * scale));

        MouseInput mouseInput = new MouseInput();
        addMouseListener(mouseInput);
        addMouseMotionListener(mouseInput);
        addMouseWheelListener(mouseInput);
        addKeyListener(new KeyboardInput());
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent event) {
                setKeyInput(null);
            }
        });
    }

    protected abstract void render(PixelGraphics graphics);

    /** Draws on top in the pixels of the screen. */
    protected abstract void renderOverlay(Graphics2D graphics);

    protected abstract void handleInput(Mouse mouse);

    /** The window can be moved by this point. */
    protected abstract boolean isWindowGrip(int x, int y);

    public int scale() {
        return scale;
    }

    /** Gives the keyboard to somebody else; null takes it away. */
    public void setKeyInput(KeyInput target) {
        keyInput = target;
        if (target != null) {
            requestFocusInWindow();
        }
        repaint();
    }

    public boolean hasKeyInput(KeyInput target) {
        return keyInput == target;
    }

    /** For a click that puts something else under the mouse. */
    public void resetCursor() {
        mouse.clearCursor();
    }

    @Override
    protected final void paintComponent(Graphics screen) {
        PixelGraphics graphics = new PixelGraphics(frame, System.nanoTime() / 1_000_000);
        render(graphics);
        graphics.dispose();
        if (graphics.isFrameRequested()) {
            nextFrame.setInitialDelay((int) Math.max(MIN_FRAME_MILLIS, graphics.nextFrameDelay()));
            nextFrame.restart();
        }

        Graphics2D copy = (Graphics2D) screen.create();
        copy.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        copy.drawImage(frame, 0, 0, frame.getWidth() * scale, frame.getHeight() * scale, null);
        renderOverlay(copy);
        copy.dispose();
    }

    private final class MouseInput extends MouseAdapter {

        @Override
        public void mousePressed(MouseEvent event) {
            move(event);
            Window window = SwingUtilities.getWindowAncestor(PixelCanvas.this);
            if (event.getButton() == MouseEvent.BUTTON1 && isWindowGrip(mouse.x(), mouse.y())) {
                windowGrip = event.getLocationOnScreen();
                windowGrip.translate(-window.getX(), -window.getY());
                return;
            }
            mouse.press(event.getButton());
            dispatch();
        }

        @Override
        public void mouseReleased(MouseEvent event) {
            move(event);
            if (event.getButton() == MouseEvent.BUTTON1 && windowGrip != null) {
                windowGrip = null;
                return;
            }
            mouse.release(event.getButton());
            dispatch();
        }

        @Override
        public void mouseDragged(MouseEvent event) {
            move(event);
            if (windowGrip != null) {
                Window window = SwingUtilities.getWindowAncestor(PixelCanvas.this);
                window.setLocation(event.getXOnScreen() - windowGrip.x, event.getYOnScreen() - windowGrip.y);
                return;
            }
            dispatch();
        }

        @Override
        public void mouseMoved(MouseEvent event) {
            move(event);
            dispatch();
        }

        @Override
        public void mouseEntered(MouseEvent event) {
            mouseMoved(event);
        }

        @Override
        public void mouseExited(MouseEvent event) {
            mouseMoved(event);
        }

        @Override
        public void mouseWheelMoved(MouseWheelEvent event) {
            move(event);
            mouse.turnWheel(event.getPreciseWheelRotation());
            dispatch();
        }

        private void move(MouseEvent event) {
            mouse.moveTo(Math.floorDiv(event.getX(), scale), Math.floorDiv(event.getY(), scale));
        }

        private void dispatch() {
            handleInput(mouse);
            Cursor cursor = mouse.cursor().toAwt();
            if (getCursor() != cursor) {
                setCursor(cursor);
            }
            mouse.endEvent();
        }
    }

    private final class KeyboardInput extends KeyAdapter {

        @Override
        public void keyTyped(KeyEvent event) {
            if (keyInput != null) {
                keyInput.keyTyped(event);
            }
        }

        @Override
        public void keyPressed(KeyEvent event) {
            if (keyInput != null) {
                keyInput.keyPressed(event);
            }
        }
    }
}
