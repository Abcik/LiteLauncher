package net.litelauncher.frontend.skin;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.auth.PlayerSkin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** A skin the user wants to upload. */
public record SkinFile(String name, byte[] png, BufferedImage image) {

    private static final int MAX_BYTES = 1024 * 1024;

    public static final class InvalidSkinException extends Exception {

        private final String messageKey;

        private InvalidSkinException(String messageKey) {
            super(messageKey);
            this.messageKey = messageKey;
        }

        public String messageKey() {
            return messageKey;
        }
    }

    public static SkinFile read(Path file) throws InvalidSkinException {
        String name = file.getFileName().toString();
        if (!name.toLowerCase(Locale.ROOT).endsWith(".png")) {
            throw new InvalidSkinException("appearance.invalidSkin");
        }
        try {
            long size = Files.size(file);
            if (size == 0 || size > MAX_BYTES) {
                throw new InvalidSkinException("appearance.skinTooLarge");
            }
            byte[] png = Files.readAllBytes(file);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (!PlayerSkin.isSkin(image)) {
                throw new InvalidSkinException("appearance.invalidSkin");
            }
            BufferedImage modern = PlayerSkin.modernize(image);
            return new SkinFile(name, modern == image ? png : toPng(modern), modern);
        } catch (IOException exception) {
            LauncherLog.error("Unable to read the skin: " + file, exception);
            throw new InvalidSkinException("appearance.skinReadError");
        }
    }

    private static byte[] toPng(BufferedImage image) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        return png.toByteArray();
    }
}
