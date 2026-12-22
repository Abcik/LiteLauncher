package net.litelauncher.frontend.skin;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.PlayerSkin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;

/** Pictures saved in Microsoft profiles. */
public final class SkinImages {

    private SkinImages() {
    }

    /** Null when the skin is not known yet. */
    public static PlayerSkin skin(MicrosoftProfile profile) {
        BufferedImage image = decode(profile.skinPng());
        return PlayerSkin.isSkin(image) ? new PlayerSkin(PlayerSkin.modernize(image), profile.slim()) : null;
    }

    /** Null when there is no picture or it is damaged. */
    public static BufferedImage decode(String base64) {
        if (base64 == null) {
            return null;
        }
        try {
            return ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
        } catch (IOException | IllegalArgumentException exception) {
            LauncherLog.error("Unable to read a saved picture.", exception);
            return null;
        }
    }
}
