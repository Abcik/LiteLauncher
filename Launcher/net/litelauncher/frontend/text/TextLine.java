package net.litelauncher.frontend.text;

import java.awt.Color;
import java.awt.image.BufferedImage;

/** One line of text with the positions of its characters, for editing. */
public final class TextLine {

    public static final int HEIGHT = PixelFont.LINE_HEIGHT;

    private final String text;
    /** Where every character starts, and the end of the last one. */
    private final int[] stops;

    public TextLine(String text) {
        this.text = text;
        stops = new int[text.length() + 1];
        for (int index = 0; index < text.length(); index++) {
            stops[index + 1] = stops[index] + PixelFont.width(text.charAt(index));
        }
    }

    public int width() {
        return stops[text.length()];
    }

    public int stop(int index) {
        return stops[index];
    }

    /** The gap between characters closest to the point. */
    public int indexAt(int x) {
        for (int index = 1; index < stops.length; index++) {
            if (x < (stops[index - 1] + stops[index]) / 2) {
                return index - 1;
            }
        }
        return text.length();
    }

    public BufferedImage draw(Color color) {
        return PixelFont.draw(text, color);
    }
}
