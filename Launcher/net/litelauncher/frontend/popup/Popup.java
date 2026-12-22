package net.litelauncher.frontend.popup;

import net.litelauncher.app.LauncherEvent;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.WidgetGroup;
import net.litelauncher.i18n.I18n;

import java.awt.Graphics2D;
import java.util.function.Supplier;

/** A window over the main scene. Closes when the user clicks somewhere else. */
public abstract class Popup extends WidgetGroup {

    protected static final int X = 124;
    protected static final int WIDTH = 192;

    protected final PixelCanvas canvas;
    private final int y;
    private final int height;

    private Popup(PixelCanvas canvas, int y, int height) {
        this.canvas = canvas;
        this.y = y;
        this.height = height;
    }

    /** @param name of the translations: popup.name.title and popup.name.subtitle */
    protected Popup(PixelCanvas canvas, String name) {
        this(canvas, name, () -> I18n.text("popup." + name + ".subtitle"));
    }

    protected Popup(PixelCanvas canvas, String name, Supplier<String> subtitle) {
        this(canvas, 45, 254);
        add(new Text(X + 8, y + 4, WIDTH - 16, "popup." + name + ".title").scale(2).color(Palette.TITLE));
        add(new Text(X + 8, y + 28, WIDTH - 16, subtitle));
    }

    /** A small one with a message. */
    protected Popup(PixelCanvas canvas, Supplier<String> title, Supplier<String> message) {
        this(canvas, 101, 116);
        add(new Text(X + 8, y + 4, WIDTH - 16, title).scale(2).color(Palette.TITLE)
                .align(Align.CENTER));
        add(new Text(X + 6, y + 28, WIDTH - 12, message).align(Align.CENTER).wrapped());
    }

    final boolean contains(int pointX, int pointY) {
        return pointX >= X && pointX < X + WIDTH && pointY >= y && pointY < y + height;
    }

    @Override
    public final void render(PixelGraphics graphics) {
        Painters.popup(graphics, X, y, WIDTH, height);
        super.render(graphics);
    }

    /** Draws on top in the pixels of the screen. */
    public void renderOverlay(Graphics2D graphics) {
    }

    public void onOpen() {
    }

    public void onClose() {
    }

    /** Called while the popup is open. */
    public void onEvent(LauncherEvent event) {
    }

    /** False if the user has to answer. */
    public boolean closesOnClickOutside() {
        return true;
    }

    /** Where files can be dropped, null if nowhere. */
    public FileDropArea dropArea() {
        return null;
    }
}
