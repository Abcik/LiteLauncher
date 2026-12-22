package net.litelauncher.frontend.skin;

import net.litelauncher.backend.auth.OfflineProfile;
import net.litelauncher.backend.auth.PlayerSkin;
import net.litelauncher.frontend.canvas.Images;

import java.util.UUID;

/** Skins of players who have none. The game chooses the same one for the same player. */
public final class DefaultSkins {

    private static final String[] NAMES = {
            "alex", "ari", "efe", "kai", "makena", "noor", "steve", "sunny", "zuri"
    };

    private DefaultSkins() {
    }

    public static PlayerSkin of(OfflineProfile profile) {
        int hash = UUID.fromString(profile.id()).hashCode();
        int index = Math.floorMod(hash, NAMES.length * 2);
        boolean slim = index < NAMES.length;
        String path = "common/skins/" + (slim ? "slim/" : "wide/") + NAMES[index % NAMES.length] + ".png";
        return new PlayerSkin(Images.get(path), slim);
    }
}
