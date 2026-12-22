package net.litelauncher.frontend.text;

import net.litelauncher.frontend.canvas.Images;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The only font of the launcher.
 *
 * All glyphs are in one picture. A line of the text file next to it describes one of them: character
 * code, position in the picture (x, y), size (width, height), advance to the next glyph and offset
 * from the baseline (x, y). The first one is drawn in place of unknown characters.
 */
public final class PixelFont {

    static final int LINE_HEIGHT = 12;
    private static final int BASELINE = 10;

    private static final BufferedImage ATLAS = Images.load("font/pixels_atlas.png");
    private static final Map<Character, Glyph> GLYPHS = readGlyphs();
    private static final Glyph UNKNOWN = GLYPHS.get('\0');

    private record Glyph(int x, int y, int width, int height, int advance, int offsetX, int offsetY) {
    }

    private PixelFont() {
    }

    private static Map<Character, Glyph> readGlyphs() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Images.open("font/pixels.txt")))) {
            Map<Character, Glyph> glyphs = new HashMap<>();
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                int[] n = Arrays.stream(line.split(" ")).mapToInt(Integer::parseInt).toArray();
                glyphs.put((char) n[0], new Glyph(n[1], n[2], n[3], n[4], n[5], n[6], n[7]));
            }
            return glyphs;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Glyph glyph(char character) {
        return GLYPHS.getOrDefault(character, UNKNOWN);
    }

    static int width(char character) {
        return glyph(character).advance();
    }

    static int width(String text) {
        int width = 0;
        for (int index = 0; index < text.length(); index++) {
            width += width(text.charAt(index));
        }
        return width;
    }

    static BufferedImage draw(String line, Color color) {
        return draw(List.of(line), color, 1);
    }

    /** The picture is as wide as the longest line. */
    public static BufferedImage draw(List<String> lines, Color color, int scale) {
        int width = lines.stream().mapToInt(PixelFont::width).max().orElse(0);
        BufferedImage image = new BufferedImage(Math.max(1, width * scale), lines.size() * LINE_HEIGHT * scale,
                BufferedImage.TYPE_INT_ARGB);
        int y = 0;
        for (String line : lines) {
            int x = 0;
            for (int index = 0; index < line.length(); index++) {
                Glyph glyph = glyph(line.charAt(index));
                draw(glyph, image, x, y + BASELINE, color.getRGB(), scale);
                x += glyph.advance();
            }
            y += LINE_HEIGHT;
        }
        return image;
    }

    private static void draw(Glyph glyph, BufferedImage image, int x, int baseline, int rgb, int scale) {
        int left = (x + glyph.offsetX()) * scale;
        int top = (baseline - glyph.offsetY()) * scale;
        for (int row = 0; row < glyph.height() * scale; row++) {
            for (int column = 0; column < glyph.width() * scale; column++) {
                boolean filled = ATLAS.getRGB(glyph.x() + column / scale, glyph.y() + row / scale) != 0;
                if (filled && left + column < image.getWidth() && top + row < image.getHeight()) {
                    image.setRGB(left + column, top + row, rgb);
                }
            }
        }
    }
}
