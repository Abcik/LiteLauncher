package net.litelauncher.frontend.canvas;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/** Pictures from the jar. */
public final class Images {

    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private Images() {
    }

    /** @param path inside the assets folder */
    public static InputStream open(String path) throws IOException {
        InputStream stream = Images.class.getResourceAsStream("/assets/" + path);
        if (stream == null) {
            throw new FileNotFoundException("Missing resource: " + path);
        }
        return stream;
    }

    public static BufferedImage load(String path) {
        try (InputStream stream = open(path)) {
            return toArgb(ImageIO.read(stream));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** For pictures that are drawn again and again. */
    public static BufferedImage get(String path) {
        return CACHE.computeIfAbsent(path, Images::load);
    }

    /** Copying pixels of the same format is much faster than converting them every time. */
    private static BufferedImage toArgb(BufferedImage image) {
        BufferedImage converted = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = converted.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return converted;
    }

    /** Direct access to the pixels of an ARGB image. */
    public static int[] pixels(BufferedImage image) {
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }
}
