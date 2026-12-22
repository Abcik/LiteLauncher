package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.theme.Palette;

import java.util.ArrayDeque;
import java.util.Deque;

/** Shows a part of something high. The content has coordinates of its own that start with 0, 0. */
public final class ScrollView extends Widget {

    private static final int BAR_WIDTH = 4;
    private static final int BAR_RIGHT_MARGIN = 4;
    private static final int BAR_SPACE = 12;
    private static final int MIN_THUMB_HEIGHT = 16;
    private static final int WHEEL_STEP = 8;
    private static final int WHEEL_MEMORY_MILLIS = 100;

    private final PixelCanvas canvas;
    private final int x;
    private final int y;
    private final int width;
    private int height;
    private final Widget content;
    private int contentHeight;
    private int offset;

    private Button.State thumbState = Button.State.NORMAL;
    private boolean dragging;
    /** Where the thumb is held, counted from its top. */
    private int grip;
    private final Deque<WheelTurn> wheelTurns = new ArrayDeque<>();

    private record WheelTurn(long time, double rotation) {
    }

    public ScrollView(PixelCanvas canvas, int x, int y, int width, int height, Widget content, int contentHeight) {
        this.canvas = canvas;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.content = content;
        this.contentHeight = contentHeight;
    }

    public void setHeight(int height) {
        this.height = height;
        scrollTo(offset);
    }

    public void setContentHeight(int contentHeight) {
        this.contentHeight = contentHeight;
        scrollTo(offset);
    }

    public int offset() {
        return offset;
    }

    public void scrollTo(int offset) {
        int limited = Math.clamp(offset, 0, maxOffset());
        if (this.offset != limited) {
            this.offset = limited;
            canvas.repaint();
        }
    }

    int height() {
        return height;
    }

    /** The place left for the content. */
    int viewWidth() {
        return width - (maxOffset() > 0 ? BAR_SPACE : BAR_WIDTH);
    }

    private int maxOffset() {
        return Math.max(0, contentHeight - height);
    }

    private int barX() {
        return x + width - BAR_RIGHT_MARGIN - BAR_WIDTH;
    }

    private int thumbHeight() {
        return Math.max(MIN_THUMB_HEIGHT, height * height / contentHeight);
    }

    private int thumbY() {
        return y + offset * (height - thumbHeight()) / maxOffset();
    }

    @Override
    public void render(PixelGraphics graphics) {
        graphics.pushClip(x, y, viewWidth(), height);
        graphics.translate(x, y - offset);
        content.render(graphics);
        graphics.translate(-x, offset - y);
        graphics.popClip();

        if (maxOffset() > 0) {
            Painters.track(graphics, barX(), y, BAR_WIDTH, height, Palette.OUTLINE.color());
            Painters.bar(graphics, barX(), thumbY(), BAR_WIDTH, thumbHeight());
            Painters.track(graphics, barX(), thumbY(), BAR_WIDTH, thumbHeight(), Painters.accentOverlay(thumbState));
        }
    }

    @Override
    public void handleInput(Mouse mouse) {
        if (mouse.wheel() != 0 && !mouse.isConsumed() && mouse.isOver(x, y, width, height)) {
            mouse.consume();
            turnWheel(mouse.wheel());
        }
        if (maxOffset() > 0) {
            handleBar(mouse);
        }

        int contentY = y - offset; // The offset may change while the content handles the input.
        mouse.setHidden(!mouse.isOver(x, y, viewWidth(), height));
        mouse.translate(x, contentY);
        content.handleInput(mouse);
        mouse.translate(-x, -contentY);
        mouse.setHidden(false);
    }

    /** Some wheels jump back for a moment, so a turn has to agree with the direction of the last ones. */
    private void turnWheel(double rotation) {
        long now = System.currentTimeMillis();
        wheelTurns.add(new WheelTurn(now, rotation));
        wheelTurns.removeIf(turn -> now - turn.time() > WHEEL_MEMORY_MILLIS);
        double direction = wheelTurns.stream().mapToDouble(WheelTurn::rotation).sum();
        if (Math.signum(direction) == Math.signum(rotation)) {
            scrollTo(offset + (int) Math.round(rotation * WHEEL_STEP));
        }
    }

    private void handleBar(Mouse mouse) {
        boolean overThumb = mouse.isOver(barX(), thumbY(), BAR_WIDTH, thumbHeight());
        boolean overBar = mouse.isOver(barX(), y, BAR_WIDTH, height);
        if (mouse.isPressed() && overBar && !mouse.isConsumed()) {
            dragging = true;
            grip = overThumb ? mouse.y() - thumbY() : thumbHeight() / 2;
        } else if (!mouse.isDown()) {
            dragging = false;
        }
        if (dragging) {
            mouse.consume();
            int position = Math.clamp(mouse.y() - grip - y, 0, height - thumbHeight());
            scrollTo(position * maxOffset() / (height - thumbHeight()));
        }
        Button.State idle = overThumb ? Button.State.HOVERED : Button.State.NORMAL;
        show(dragging ? Button.State.PRESSED : idle);
    }

    @Override
    public void reset() {
        dragging = false;
        show(Button.State.NORMAL);
        content.reset();
    }

    private void show(Button.State state) {
        if (thumbState != state) {
            thumbState = state;
            canvas.repaint();
        }
    }
}
