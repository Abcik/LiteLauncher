package net.litelauncher.frontend.auth;

import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.PlayerSkin;
import net.litelauncher.backend.auth.SignInPages;
import net.litelauncher.frontend.canvas.Images;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.skin.SkinAvatar;
import net.litelauncher.frontend.skin.SkinImages;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.text.LineWrapper;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.i18n.I18n;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;

/** What the browser shows after signing in: a picture in the style of the launcher. */
public final class SignInPage implements SignInPages {

    private static final int WIDTH = 256;
    private static final int HEIGHT = 128;
    private static final int LINE_HEIGHT = 12;
    private static final String TEMPLATE = """
            <!doctype html>
            <html>
            <head>
            <meta charset="utf-8">
            <title>LiteLauncher</title>
            <style>
            html { --scale: 1 }
            body { margin: 0; width: 100vw; height: 100vh; overflow: hidden; background: #{background};
                display: flex; align-items: center; justify-content: center }
            img { image-rendering: crisp-edges; image-rendering: pixelated }
            .logo { position: fixed; left: calc(6px * var(--scale)); top: calc(5px * var(--scale));
                width: calc(18px * var(--scale)) }
            .message { width: calc({width}px * var(--scale)) }
            </style>
            <script>
            function resize() {
                const scale = Math.max(1, Math.floor(innerWidth / 2 / {width}));
                document.documentElement.style.setProperty('--scale', scale);
            }
            addEventListener('load', resize);
            addEventListener('resize', resize);
            </script>
            </head>
            <body>
            <img class="logo" src="data:image/png;base64,{logo}" alt="">
            <img class="message" src="data:image/png;base64,{message}" alt="">
            </body>
            </html>
            """;

    @Override
    public String successHtml(MicrosoftProfile profile) {
        PlayerSkin skin = SkinImages.skin(profile);
        BufferedImage avatar = skin == null ? Images.load("common/profile.png") : SkinAvatar.create(skin);
        return html(avatar,
                I18n.format("callback.greeting", "name", profile.username()),
                I18n.text("callback.successTitle"),
                I18n.text("callback.successClose"));
    }

    @Override
    public String noLicenseHtml() {
        return html(null,
                I18n.text("callback.failedTitle"),
                I18n.text("callback.noLicense"),
                I18n.text("callback.noLicenseAdvice"));
    }

    @Override
    public String errorHtml() {
        return html(null,
                I18n.text("callback.failedTitle"),
                I18n.text("callback.unableComplete"),
                I18n.text("callback.returnLauncher"));
    }

    private String html(BufferedImage avatar, String title, String result, String advice) {
        BufferedImage message = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        PixelGraphics graphics = new PixelGraphics(message, 0);
        if (avatar != null) {
            graphics.image((WIDTH - avatar.getWidth()) / 2, 36, avatar);
        }
        line(68, title, Palette.TITLE).render(graphics);
        line(80, result, Palette.ACCENT).render(graphics);
        int y = 92;
        for (String part : new LineWrapper(WIDTH).wrap(advice)) {
            line(y, part, Palette.SUBTITLE).render(graphics);
            y += LINE_HEIGHT;
        }
        graphics.dispose();

        String background = "%06x".formatted(Palette.GENERAL_BACKGROUND.color().getRGB() & 0xFFFFFF);
        return TEMPLATE.replace("{background}", background)
                .replace("{width}", String.valueOf(WIDTH))
                .replace("{logo}", toBase64(Images.load(Palette.theme().identifier() + "/logo.png")))
                .replace("{message}", toBase64(message));
    }

    private static Text line(int y, String text, Palette color) {
        return new Text(0, y, WIDTH, () -> text).align(Align.CENTER).color(color);
    }

    private static String toBase64(BufferedImage image) {
        try {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(image, "png", png);
            return Base64.getEncoder().encodeToString(png.toByteArray());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
