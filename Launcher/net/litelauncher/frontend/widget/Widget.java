package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.PixelGraphics;

import java.util.function.BooleanSupplier;

/** A part of the interface. Whoever changes what it shows has to repaint the canvas. */
public abstract class Widget {

    private BooleanSupplier visibility = () -> true;

    public abstract void render(PixelGraphics graphics);

    public void handleInput(Mouse mouse) {
    }

    /** Forgets hovering, pressing and typing. Called when the widget may not get any input for a while. */
    public void reset() {
    }

    public final void setVisibleWhen(BooleanSupplier condition) {
        visibility = condition;
    }

    final boolean isVisible() {
        return visibility.getAsBoolean();
    }
}
