package net.litelauncher.frontend.text;

public enum Align {

    LEFT, CENTER, RIGHT;

    /** Where something starts inside a box. */
    public int offset(int boxWidth, int width) {
        return switch (this) {
            case LEFT -> 0;
            case CENTER -> (boxWidth - width) / 2;
            case RIGHT -> boxWidth - width;
        };
    }
}
