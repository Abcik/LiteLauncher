package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.MouseCursor;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.theme.Palette;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

/** Chooses a value from 0 to 1. It is kept somewhere else. */
public final class Slider extends Widget {

    private static final int KNOB_SIZE = 8;
    private static final int TRACK_HEIGHT = 4;

    private final PixelCanvas canvas;
    private final int x;
    private final int y;
    private final int length;
    private final DoubleSupplier value;
    private final DoubleConsumer onChange;
    private BooleanSupplier enabled = () -> true;

    private Button.State state = Button.State.NORMAL;
    private boolean dragging;
    /** Where the knob is held, counted from its center. */
    private int grip;

    /** @param length of the track, that is the number of positions */
    public Slider(PixelCanvas canvas, int x, int y, int length, DoubleSupplier value, DoubleConsumer onChange) {
        this.canvas = canvas;
        this.x = x;
        this.y = y;
        this.length = length;
        this.value = value;
        this.onChange = onChange;
    }

    public void setEnabledWhen(BooleanSupplier condition) {
        enabled = condition;
    }

    private int position() {
        return (int) Math.round(value.getAsDouble() * (length - 1));
    }

    private int trackX() {
        return x + KNOB_SIZE / 2;
    }

    private int trackY() {
        return y + (KNOB_SIZE - TRACK_HEIGHT) / 2;
    }

    @Override
    public void render(PixelGraphics graphics) {
        int position = position();
        Painters.track(graphics, trackX(), trackY(), length, TRACK_HEIGHT, Palette.OUTLINE.color());
        Painters.bar(graphics, trackX(), trackY(), position + 1, TRACK_HEIGHT);

        // The bar ends under the knob, its overlay must end before it.
        graphics.pushClip(trackX(), trackY(), Math.max(0, position - KNOB_SIZE / 2), TRACK_HEIGHT);
        Painters.track(graphics, trackX(), trackY(), length, TRACK_HEIGHT, Painters.accentOverlay(state));
        graphics.popClip();
        Painters.bead(graphics, x + position, y, KNOB_SIZE, state);
    }

    @Override
    public void handleInput(Mouse mouse) {
        if (!enabled.getAsBoolean()) {
            reset();
            return;
        }
        boolean overKnob = mouse.isOver(x + position(), y, KNOB_SIZE, KNOB_SIZE);
        boolean over = overKnob || mouse.isOver(trackX(), trackY(), length, TRACK_HEIGHT);

        if (mouse.isPressed() && over && !mouse.isConsumed()) {
            dragging = true;
            grip = overKnob ? mouse.x() - trackX() - position() : 0;
        } else if (!mouse.isDown()) {
            dragging = false;
        }
        if (dragging) {
            mouse.consume();
            moveTo(mouse.x() - trackX() - grip);
        }

        if (over || dragging) {
            mouse.requestCursor(dragging ? MouseCursor.RESIZE : MouseCursor.HAND);
        }
        Button.State idle = over ? Button.State.HOVERED : Button.State.NORMAL;
        show(dragging ? Button.State.PRESSED : idle);
    }

    private void moveTo(int position) {
        int limited = Math.clamp(position, 0, length - 1);
        if (limited != position()) {
            onChange.accept((double) limited / (length - 1));
        }
    }

    @Override
    public void reset() {
        dragging = false;
        show(Button.State.NORMAL);
    }

    private void show(Button.State state) {
        if (this.state != state) {
            this.state = state;
            canvas.repaint();
        }
    }
}
