package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.theme.Palette;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Shows a value that is kept somewhere else and asks to change it. */
public final class CheckBox extends Button {

    private static final int SIZE = 9;

    public CheckBox(PixelCanvas canvas, int x, int y, BooleanSupplier value, Consumer<Boolean> onChange) {
        super(canvas, x, y, SIZE, SIZE, painter(value), () -> onChange.accept(!value.getAsBoolean()));
    }

    private static Painter painter(BooleanSupplier value) {
        return (graphics, x, y, _, _, state) -> {
            if (value.getAsBoolean()) {
                bead(graphics, x, y, state);
            } else {
                frame(graphics, x, y, state);
            }
        };
    }

    private static void bead(PixelGraphics graphics, int x, int y, State state) {
        Painters.bead(graphics, x, y, SIZE, state);
        Icon.CHECK.draw(graphics, x + 2, y + 2, Palette.ACCENT_TITLE.color());
    }

    private static void frame(PixelGraphics graphics, int x, int y, State state) {
        Painters.beadFrame(graphics, x, y, SIZE);
        Painters.beadOutline(graphics, x, y, SIZE, Painters.accentOverlay(state));
    }
}
