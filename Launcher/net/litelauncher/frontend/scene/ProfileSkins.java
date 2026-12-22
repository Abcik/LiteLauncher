package net.litelauncher.frontend.scene;

import net.litelauncher.app.ProfileController;
import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.OfflineProfile;
import net.litelauncher.backend.auth.PlayerSkin;
import net.litelauncher.frontend.skin.DefaultSkins;
import net.litelauncher.frontend.skin.SkinAvatar;
import net.litelauncher.frontend.skin.SkinImages;

import java.awt.image.BufferedImage;

/** How the players look. */
final class ProfileSkins {

    private final ProfileController profiles;
    private BufferedImage avatar;
    private boolean avatarReady;

    ProfileSkins(ProfileController profiles) {
        this.profiles = profiles;
    }

    PlayerSkin offline(OfflineProfile profile) {
        PlayerSkin skin = profiles.elyBySkin(profile);
        return skin != null ? skin : DefaultSkins.of(profile);
    }

    /** Small picture of the selected player, null when there is none. */
    BufferedImage avatar() {
        if (!avatarReady) {
            avatar = createAvatar();
            avatarReady = true;
        }
        return avatar;
    }

    /** Must be called when the profiles or their skins have changed. */
    void resetAvatar() {
        avatarReady = false;
    }

    private BufferedImage createAvatar() {
        PlayerSkin skin = switch (profiles.selected()) {
            case MicrosoftProfile profile -> SkinImages.skin(profile);
            case OfflineProfile profile -> offline(profile);
            case null -> null;
        };
        return skin == null ? null : SkinAvatar.create(skin);
    }
}
