package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** A list with any number of items. Only as many rows exist as fit on the screen. */
public final class ListView<T> extends Widget {

    private static final int ROW_GAP = 1;

    private final int rowStep;
    private final Supplier<List<T>> items;
    private final Supplier<ListRow<T>> rowFactory;
    /** The row of an item is found by the remainder of its index, so it stays the same while scrolling. */
    private final List<ListRow<T>> rows = new ArrayList<>();
    private final ScrollView scroll;

    public ListView(PixelCanvas canvas, int x, int y, int width, int height, int rowHeight,
                    Supplier<List<T>> items, Supplier<ListRow<T>> rowFactory) {
        this.rowStep = rowHeight + ROW_GAP;
        this.items = items;
        this.rowFactory = rowFactory;
        this.scroll = new ScrollView(canvas, x, y, width, height, new Content(), 0);
    }

    public void setHeight(int height) {
        scroll.setHeight(height);
    }

    @Override
    public void render(PixelGraphics graphics) {
        updateContentHeight();
        scroll.render(graphics);
    }

    @Override
    public void handleInput(Mouse mouse) {
        updateContentHeight();
        scroll.handleInput(mouse);
    }

    @Override
    public void reset() {
        scroll.reset();
    }

    private void updateContentHeight() {
        scroll.setContentHeight(Math.max(0, items.get().size() * rowStep - ROW_GAP));
    }

    private final class Content extends Widget {

        @Override
        public void render(PixelGraphics graphics) {
            forVisibleRows((row, y) -> {
                graphics.translate(0, y);
                row.render(graphics);
                graphics.translate(0, -y);
            });
        }

        @Override
        public void handleInput(Mouse mouse) {
            forVisibleRows((row, y) -> {
                mouse.translate(0, y);
                row.handleInput(mouse);
                mouse.translate(0, -y);
            });
        }

        @Override
        public void reset() {
            rows.forEach(Widget::reset);
        }

        private void forVisibleRows(RowAction<T> action) {
            List<T> current = items.get();
            int first = scroll.offset() / rowStep;
            int last = Math.min(current.size() - 1, (scroll.offset() + scroll.height() - 1) / rowStep);
            int width = scroll.viewWidth();
            while (rows.size() < scroll.height() / rowStep + 2) {
                rows.add(rowFactory.get());
            }
            for (int index = first; index <= last; index++) {
                ListRow<T> row = rows.get(index % rows.size());
                row.show(current.get(index), width);
                action.accept(row, index * rowStep);
            }
        }
    }

    @FunctionalInterface
    private interface RowAction<T> {
        void accept(ListRow<T> row, int y);
    }
}
