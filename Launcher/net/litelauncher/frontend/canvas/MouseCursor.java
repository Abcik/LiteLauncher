package net.litelauncher.frontend.canvas;

import java.awt.Cursor;

/** From weak to strong: when widgets overlap, the strongest cursor wins. */
public enum MouseCursor {

    DEFAULT(Cursor.DEFAULT_CURSOR),
    HAND(Cursor.HAND_CURSOR),
    TEXT(Cursor.TEXT_CURSOR),
    RESIZE(Cursor.W_RESIZE_CURSOR),
    MOVE(Cursor.MOVE_CURSOR);

    private final int type;

    MouseCursor(int type) {
        this.type = type;
    }

    Cursor toAwt() {
        return Cursor.getPredefinedCursor(type);
    }
}
