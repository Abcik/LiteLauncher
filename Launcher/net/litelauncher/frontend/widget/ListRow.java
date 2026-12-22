package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;

/** A line of a {@link ListView}. While scrolling, the same row shows different items one after another. */
public abstract class ListRow<T> extends WidgetGroup {

    private final Button background;
    private T item;

    protected ListRow(PixelCanvas canvas, int height) {
        background = add(new Button(canvas, 0, 0, 0, height, this::paintBackground, () -> onClick(item)));
        background.setEnabledWhen(() -> isEnabled(item));
    }

    final void show(T item, int width) {
        this.item = item;
        background.setWidth(width);
        layout(item, width);
    }

    protected final T item() {
        return item;
    }

    /** Places the widgets that depend on the item or on the width. */
    protected abstract void layout(T item, int width);

    /** False for a row that is already selected or cannot be selected at all. */
    protected abstract boolean isEnabled(T item);

    protected abstract void onClick(T item);

    private void paintBackground(PixelGraphics graphics, int x, int y, int width, int height, Button.State state) {
        if (state == Button.State.DISABLED) {
            Painters.selected(graphics, x, y, width, height);
        } else {
            Painters.element(graphics, x, y, width, height, state);
        }
    }
}
