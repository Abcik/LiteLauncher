package net.litelauncher.frontend.canvas;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * An endless animation from a GIF file.
 *
 * Most frames of a GIF are small patches over the previous picture. They are put together once,
 * while loading, so drawing a frame is no harder than drawing any other image.
 */
public final class GifAnimation {

    private static final String METADATA_FORMAT = "javax_imageio_gif_image_1.0";
    /** Browsers slow down too fast animations in the same way. */
    private static final int MIN_DELAY = 20;
    private static final int DEFAULT_DELAY = 100;

    private final List<Frame> frames = new ArrayList<>();
    private long duration;

    /** @param end when the next frame has to appear, in milliseconds from the start */
    private record Frame(BufferedImage image, long end) {
    }

    /** @param path inside the assets folder */
    public GifAnimation(String path) {
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (InputStream stream = Images.open(path);
             ImageInputStream input = ImageIO.createImageInputStream(stream)) {
            reader.setInput(input);
            readFrames(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } finally {
            reader.dispose();
        }
    }

    private void readFrames(ImageReader reader) throws IOException {
        // The first frame always covers the whole picture.
        BufferedImage canvas = new BufferedImage(reader.getWidth(0), reader.getHeight(0), BufferedImage.TYPE_INT_ARGB);
        int count = reader.getNumImages(true);
        for (int index = 0; index < count; index++) {
            BufferedImage patch = reader.read(index);
            Element metadata = metadata(reader.getImageMetadata(index));
            int x = number(metadata, "ImageDescriptor", "imageLeftPosition");
            int y = number(metadata, "ImageDescriptor", "imageTopPosition");
            int delay = number(metadata, "GraphicControlExtension", "delayTime") * 10;

            BufferedImage image = copy(canvas);
            draw(image, patch, x, y, AlphaComposite.SrcOver);
            duration += delay < MIN_DELAY ? DEFAULT_DELAY : delay;
            frames.add(new Frame(image, duration));

            switch (attribute(metadata, "GraphicControlExtension", "disposalMethod")) {
                case "restoreToPrevious" -> {
                    // The next patch lies over the same canvas.
                }
                case "restoreToBackgroundColor" -> {
                    canvas = copy(image);
                    draw(canvas, patch, x, y, AlphaComposite.Clear);
                }
                default -> canvas = image;
            }
        }
    }

    private static void draw(BufferedImage target, BufferedImage patch, int x, int y, AlphaComposite composite) {
        Graphics2D graphics = target.createGraphics();
        graphics.setComposite(composite);
        graphics.drawImage(patch, x, y, null);
        graphics.dispose();
    }

    private static BufferedImage copy(BufferedImage image) {
        BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        image.copyData(copy.getRaster());
        return copy;
    }

    private static Element metadata(IIOMetadata metadata) {
        return (Element) metadata.getAsTree(METADATA_FORMAT);
    }

    private static String attribute(Element metadata, String section, String name) {
        Node node = metadata.getElementsByTagName(section).item(0);
        return node instanceof Element element ? element.getAttribute(name) : "";
    }

    private static int number(Element metadata, String section, String name) {
        String value = attribute(metadata, section, name);
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    public void render(PixelGraphics graphics, int x, int y) {
        long time = graphics.time() % duration;
        for (Frame frame : frames) {
            if (time < frame.end()) {
                graphics.image(x, y, frame.image());
                graphics.requestFrame(frame.end() - time);
                return;
            }
        }
    }
}
