package net.litelauncher.frontend.canvas;

import java.awt.event.MouseEvent;

/**
 * The mouse during one input event, in launcher pixels.
 *
 * Widgets get it one after another. The one that uses a click consumes it, so that nothing below reacts.
 */
public final class Mouse {

    private int canvasX;
    private int canvasY;
    private int originX;
    private int originY;
    private boolean hidden;

    private boolean down;
    private boolean pressed;
    private boolean released;
    private boolean rightDown;
    private boolean rightPressed;
    private double wheel;
    private boolean consumed;
    private MouseCursor cursor = MouseCursor.DEFAULT;

    void moveTo(int x, int y) {
        canvasX = x;
        canvasY = y;
    }

    void press(int button) {
        if (button == MouseEvent.BUTTON1) {
            down = true;
            pressed = true;
        } else if (button == MouseEvent.BUTTON3) {
            rightDown = true;
            rightPressed = true;
        }
    }

    void release(int button) {
        if (button == MouseEvent.BUTTON1) {
            down = false;
            released = true;
        } else if (button == MouseEvent.BUTTON3) {
            rightDown = false;
        }
    }

    void turnWheel(double rotation) {
        wheel = rotation;
    }

    /** Forgets what belongs to one event only. */
    void endEvent() {
        pressed = false;
        released = false;
        rightPressed = false;
        wheel = 0;
        consumed = false;
        cursor = MouseCursor.DEFAULT;
    }

    MouseCursor cursor() {
        return cursor;
    }

    void clearCursor() {
        cursor = MouseCursor.DEFAULT;
    }

    public void requestCursor(MouseCursor cursor) {
        if (cursor.compareTo(this.cursor) > 0) {
            this.cursor = cursor;
        }
    }

    /** Moves the origin of coordinates. Has to be undone with the opposite values. */
    public void translate(int dx, int dy) {
        originX += dx;
        originY += dy;
    }

    /** While hidden, the mouse is not over anything: used for the clipped part of a scroll view. */
    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public int x() {
        return canvasX - originX;
    }

    public int y() {
        return canvasY - originY;
    }

    public boolean isOver(int x, int y, int width, int height) {
        return !hidden && x() >= x && x() < x + width && y() >= y && y() < y + height;
    }

    public boolean isDown() {
        return down;
    }

    /** True only for the event of pressing. */
    public boolean isPressed() {
        return pressed;
    }

    /** True only for the event of releasing. */
    public boolean isReleased() {
        return released;
    }

    public boolean isAnyDown() {
        return down || rightDown;
    }

    public boolean isAnyPressed() {
        return pressed || rightPressed;
    }

    public double wheel() {
        return wheel;
    }

    public void consume() {
        consumed = true;
    }

    public boolean isConsumed() {
        return consumed;
    }
}
