package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.PixelGraphics;

import java.util.ArrayList;
import java.util.List;

/** Widgets drawn one over another. The top one, added last, is the first to get the input. */
public class WidgetGroup extends Widget {

    private final List<Widget> widgets = new ArrayList<>();

    public final <W extends Widget> W add(W widget) {
        widgets.add(widget);
        return widget;
    }

    @Override
    public void render(PixelGraphics graphics) {
        for (Widget widget : widgets) {
            if (widget.isVisible()) {
                widget.render(graphics);
            }
        }
    }

    @Override
    public void handleInput(Mouse mouse) {
        for (Widget widget : widgets.reversed()) {
            if (widget.isVisible()) {
                widget.handleInput(mouse);
            } else {
                widget.reset();
            }
        }
    }

    @Override
    public void reset() {
        widgets.forEach(Widget::reset);
    }
}
