package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.MouseCursor;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;

import java.util.function.BooleanSupplier;

/** An area that can be clicked. How it looks is up to the {@link Painter}. */
public class Button extends Widget {

    public enum State {
        NORMAL, HOVERED, PRESSED, DISABLED
    }

    @FunctionalInterface
    public interface Painter {
        void paint(PixelGraphics graphics, int x, int y, int width, int height, State state);
    }

    private final PixelCanvas canvas;
    private final Painter painter;
    private final Runnable onClick;
    private BooleanSupplier enabled = () -> true;
    private int x;
    private final int y;
    private int width;
    private final int height;

    private boolean hovered;
    private boolean pressed;
    /** The mouse was pressed inside; releasing it here makes a click. */
    private boolean armed;

    public Button(PixelCanvas canvas, int x, int y, int width, int height, Painter painter, Runnable onClick) {
        this.canvas = canvas;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.painter = painter;
        this.onClick = onClick;
    }

    public final void setEnabledWhen(BooleanSupplier condition) {
        enabled = condition;
    }

    public final void setX(int x) {
        this.x = x;
    }

    public final void setWidth(int width) {
        this.width = width;
    }

    public final boolean contains(int pointX, int pointY) {
        return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
    }

    @Override
    public void render(PixelGraphics graphics) {
        painter.paint(graphics, x, y, width, height, state());
    }

    private State state() {
        if (!enabled.getAsBoolean()) {
            return State.DISABLED;
        }
        if (pressed) {
            return State.PRESSED;
        }
        return hovered ? State.HOVERED : State.NORMAL;
    }

    @Override
    public void handleInput(Mouse mouse) {
        if (!enabled.getAsBoolean()) {
            reset();
            return;
        }
        boolean over = mouse.isOver(x, y, width, height);
        show(over, over && mouse.isDown());
        if (over || armed) {
            mouse.requestCursor(MouseCursor.HAND);
        }

        boolean clicked = mouse.isReleased() && armed && over && !mouse.isConsumed();
        if (mouse.isPressed()) {
            armed = over && !mouse.isConsumed();
        } else if (mouse.isReleased()) {
            armed = false;
        }
        if (clicked) {
            mouse.consume();
            onClick.run();
        }
    }

    @Override
    public void reset() {
        armed = false;
        show(false, false);
    }

    private void show(boolean hovered, boolean pressed) {
        if (this.hovered != hovered || this.pressed != pressed) {
            this.hovered = hovered;
            this.pressed = pressed;
            canvas.repaint();
        }
    }
}
