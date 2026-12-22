package net.litelauncher.frontend.popup;

import net.litelauncher.app.LauncherEvent;
import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Painters;

import java.awt.Graphics2D;

/** Shows one popup at a time. */
public final class PopupLayer {

    private final PixelCanvas canvas;
    private Popup popup;

    public PopupLayer(PixelCanvas canvas) {
        this.canvas = canvas;
    }

    public boolean isOpen() {
        return popup != null;
    }

    public boolean isOpen(Popup other) {
        return popup == other;
    }

    public void open(Popup next) {
        close();
        popup = next;
        canvas.setTransferHandler(next.dropArea());
        canvas.resetCursor();
        canvas.repaint();
        next.onOpen();
    }

    public void close() {
        if (popup == null) {
            return;
        }
        Popup closed = popup;
        popup = null;
        canvas.setTransferHandler(null);
        canvas.repaint();
        closed.reset();
        closed.onClose();
    }

    public void render(PixelGraphics graphics) {
        if (popup != null) {
            Painters.window(graphics, Palette.POPUP_FOGGING);
            popup.render(graphics);
        }
    }

    public void renderOverlay(Graphics2D graphics) {
        if (popup != null) {
            popup.renderOverlay(graphics);
        }
    }

    public void handleInput(Mouse mouse) {
        if (!mouse.isPressed() || popup.contains(mouse.x(), mouse.y())) {
            popup.handleInput(mouse);
        } else if (popup.closesOnClickOutside()) {
            close();
        }
    }

    public void onEvent(LauncherEvent event) {
        if (popup != null) {
            popup.onEvent(event);
        }
    }
}
