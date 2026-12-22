package net.litelauncher.frontend.widget;

import net.litelauncher.frontend.canvas.KeyInput;
import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.MouseCursor;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.text.TextLine;
import net.litelauncher.frontend.theme.Palette;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

/** One line of text to edit. */
public final class InputField extends Widget implements KeyInput {

    private static final int CARET_BLINK_MILLIS = 500;

    private final PixelCanvas canvas;
    private final int x;
    private final int y;
    private final int width;
    private final int maxLength;
    private final Align align;
    private final Text valueText;
    private final Text placeholderText;

    private Supplier<String> source;
    private Consumer<String> onChange = _ -> {
    };
    private Runnable onEnter = () -> {
    };
    private IntPredicate filter = _ -> true;
    private IntUnaryOperator converter = character -> character;
    private BooleanSupplier enabled = () -> true;

    private String value = "";
    private TextLine line = new TextLine("");
    /** The selection is between the caret and the anchor. */
    private int caret;
    private int anchor;
    /** How far a long text is moved to the left to show the caret. */
    private int scroll;
    private boolean selecting;
    private boolean caretMoved;
    private long caretMoveTime;

    public InputField(PixelCanvas canvas, int x, int y, int width, int maxLength, Align align,
                      Supplier<String> placeholder) {
        this.canvas = canvas;
        this.x = x;
        this.y = y;
        this.width = width;
        this.maxLength = maxLength;
        this.align = align;
        this.valueText = new Text(x, y, width, () -> value).align(align);
        this.placeholderText = new Text(x, y, width, placeholder).align(align).color(Palette.OUTLINE);
    }

    /** The field shows this value unless the user is typing. */
    public void setSource(Supplier<String> source) {
        this.source = source;
    }

    /** Called only when the user changes something. */
    public void setOnChange(Consumer<String> onChange) {
        this.onChange = onChange;
    }

    public void setOnEnter(Runnable onEnter) {
        this.onEnter = onEnter;
    }

    /** Which characters can be typed. */
    public void setFilter(IntPredicate filter) {
        this.filter = filter;
    }

    /** Replaces characters before they are filtered. */
    public void setConverter(IntUnaryOperator converter) {
        this.converter = converter;
    }

    public void setEnabledWhen(BooleanSupplier condition) {
        enabled = condition;
    }

    public String value() {
        return value;
    }

    public void clear() {
        setValue("");
    }

    private void setValue(String text) {
        value = text;
        line = new TextLine(text);
        caret = text.length();
        anchor = caret;
        scroll = 0;
    }

    public boolean isActive() {
        return canvas.hasKeyInput(this);
    }

    @Override
    public void reset() {
        selecting = false;
        if (isActive()) {
            canvas.setKeyInput(null);
        }
    }

    private void updateFromSource() {
        if (source != null && !isActive() && !source.get().equals(value)) {
            setValue(source.get());
        }
    }

    @Override
    public void render(PixelGraphics graphics) {
        updateFromSource();
        if (isActive()) {
            graphics.pushClip(x, y, width, TextLine.HEIGHT);
            renderActive(graphics);
            graphics.popClip();
        } else if (value.isEmpty()) {
            placeholderText.render(graphics);
        } else {
            valueText.color(enabled.getAsBoolean() ? Palette.SUBTITLE : Palette.OUTLINE).render(graphics);
        }
    }

    private void renderActive(PixelGraphics graphics) {
        int left = x + textOffset();
        graphics.image(left, y, line.draw(Palette.SUBTITLE.color()));

        if (hasSelection()) {
            int from = left + caretPosition(selectionStart());
            int to = left + line.stop(selectionEnd());
            graphics.fill(from, y, to - from, TextLine.HEIGHT, Palette.ACCENT.color());
            graphics.pushClip(from, y, to - from, TextLine.HEIGHT);
            graphics.image(left, y, line.draw(Palette.GENERAL_BACKGROUND.color()));
            graphics.popClip();
            return;
        }

        if (caretMoved) {
            caretMoved = false;
            caretMoveTime = graphics.time();
        }
        long time = graphics.time() - caretMoveTime;
        if (time / CARET_BLINK_MILLIS % 2 == 0) {
            graphics.fill(left + caretPosition(caret), y, 1, TextLine.HEIGHT, Palette.SUBTITLE.color());
        }
        graphics.requestFrame(CARET_BLINK_MILLIS - time % CARET_BLINK_MILLIS);
    }

    /** The empty column before the character. */
    private int caretPosition(int index) {
        return Math.max(0, line.stop(index) - 1);
    }

    private int textOffset() {
        return line.width() > width ? -scroll : align.offset(width, line.width());
    }

    @Override
    public void handleInput(Mouse mouse) {
        if (!enabled.getAsBoolean()) {
            reset();
            return;
        }
        updateFromSource();
        boolean over = mouse.isOver(x, y, width, TextLine.HEIGHT);
        if (over || selecting) {
            mouse.requestCursor(MouseCursor.TEXT);
        }

        if (mouse.isPressed()) {
            if (over && !mouse.isConsumed()) {
                mouse.consume();
                canvas.setKeyInput(this);
                selecting = true;
                anchor = line.indexAt(mouse.x() - x - textOffset());
                moveCaret(anchor, true);
            } else {
                reset();
            }
        } else if (!mouse.isDown()) {
            selecting = false;
        } else if (selecting && isActive()) {
            mouse.consume();
            moveCaret(line.indexAt(mouse.x() - x - textOffset()), true);
        }
    }

    @Override
    public void keyTyped(KeyEvent event) {
        String text = prepare(String.valueOf(event.getKeyChar()));
        if (!text.isEmpty()) {
            replace(selectionStart(), selectionEnd(), text);
        }
    }

    @Override
    public void keyPressed(KeyEvent event) {
        boolean shift = event.isShiftDown();
        boolean collapse = hasSelection() && !shift;
        switch (event.getKeyCode()) {
            case KeyEvent.VK_LEFT -> moveCaret(collapse ? selectionStart() : Math.max(0, caret - 1), shift);
            case KeyEvent.VK_RIGHT ->
                    moveCaret(collapse ? selectionEnd() : Math.min(value.length(), caret + 1), shift);
            case KeyEvent.VK_HOME -> moveCaret(0, shift);
            case KeyEvent.VK_END -> moveCaret(value.length(), shift);
            case KeyEvent.VK_BACK_SPACE -> erase(Math.max(0, caret - 1), caret);
            case KeyEvent.VK_DELETE -> erase(caret, Math.min(value.length(), caret + 1));
            case KeyEvent.VK_ENTER -> onEnter.run();
            default -> {
                if (event.isControlDown() || event.isMetaDown()) {
                    useShortcut(event.getKeyCode());
                }
            }
        }
    }

    private void useShortcut(int key) {
        switch (key) {
            case KeyEvent.VK_A -> {
                anchor = 0;
                moveCaret(value.length(), true);
            }
            case KeyEvent.VK_C -> copy();
            case KeyEvent.VK_V -> paste();
            default -> {
            }
        }
    }

    private void moveCaret(int index, boolean select) {
        caret = index;
        if (!select) {
            anchor = index;
        }
        showCaret();
    }

    private void showCaret() {
        int position = caretPosition(caret);
        if (line.width() <= width) {
            scroll = 0;
        } else if (position < scroll) {
            scroll = position;
        } else if (position >= scroll + width) {
            scroll = position - width + 1;
        }
        caretMoved = true;
        canvas.repaint();
    }

    /** Erases the selection, or the given characters when there is none. */
    private void erase(int from, int to) {
        if (hasSelection()) {
            replace(selectionStart(), selectionEnd(), "");
        } else if (from < to) {
            replace(from, to, "");
        }
    }

    /** Inserts as much as fits. */
    private void replace(int from, int to, String text) {
        int space = maxLength - (value.length() - (to - from));
        String inserted = text.substring(0, Math.min(text.length(), space));
        if (inserted.isEmpty() && from == to) {
            return;
        }
        value = value.substring(0, from) + inserted + value.substring(to);
        line = new TextLine(value);
        moveCaret(from + inserted.length(), false);
        onChange.accept(value);
    }

    /** Leaves only the characters that are allowed here. */
    private String prepare(String text) {
        return text.chars()
                .filter(character -> !Character.isISOControl(character))
                .map(converter)
                .filter(filter)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    private void copy() {
        if (!hasSelection()) {
            return;
        }
        String selected = value.substring(selectionStart(), selectionEnd());
        try {
            clipboard().setContents(new StringSelection(selected), null);
        } catch (IllegalStateException _) {
            // Another application is using the clipboard right now.
        }
    }

    private void paste() {
        try {
            String text = prepare((String) clipboard().getData(DataFlavor.stringFlavor));
            if (!text.isEmpty()) {
                replace(selectionStart(), selectionEnd(), text);
            }
        } catch (UnsupportedFlavorException | IOException | IllegalStateException _) {
            // There is no text, or another application is using the clipboard right now.
        }
    }

    private static Clipboard clipboard() {
        return Toolkit.getDefaultToolkit().getSystemClipboard();
    }

    private boolean hasSelection() {
        return caret != anchor;
    }

    private int selectionStart() {
        return Math.min(caret, anchor);
    }

    private int selectionEnd() {
        return Math.max(caret, anchor);
    }
}
