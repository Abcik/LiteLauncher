package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.LauncherEvent;
import net.litelauncher.app.ProfileController;
import net.litelauncher.backend.Links;
import net.litelauncher.backend.auth.OfflineProfile;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.skin.SkinView;
import net.litelauncher.frontend.widget.CheckBox;
import net.litelauncher.frontend.widget.Panel;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.TextButton;

import java.awt.Graphics2D;

/** An offline player can only have a skin from Ely.by. */
final class OfflineAppearancePopup extends Popup {

    private final MainScene main;
    private final ProfileController profiles;
    private final ProfileSkins skins;
    private final SkinView skinView;
    private OfflineProfile profile;

    OfflineAppearancePopup(MainScene main, Launcher launcher, ProfileSkins skins, OfflineProfile profile) {
        super(main, "appearance");
        this.main = main;
        this.profiles = launcher.profiles();
        this.skins = skins;
        this.profile = profile;

        skinView = add(new SkinView(main, 175, 88));
        skinView.setSkin(skins.offline(profile));

        add(new Panel(130, 252, 180, 39));
        add(new CheckBox(main, 135, 257, () -> this.profile.elyBy(), this::setElyBy));
        add(new Text(148, 255, 157, "appearance.useElyBy"));
        add(TextButton.accent(main, 135, 270, 170, 16,
                "appearance.changeSkinOnElyBy", () -> Links.open(Links.ELY_BY_LOGIN)));
    }

    private void setElyBy(boolean enabled) {
        profiles.setElyBy(profile, enabled);
    }

    @Override
    public void onOpen() {
        profiles.refreshSkin(profile);
    }

    @Override
    public void renderOverlay(Graphics2D graphics) {
        skinView.renderOverlay(graphics);
    }

    @Override
    public void onEvent(LauncherEvent event) {
        if (event != LauncherEvent.PROFILES_CHANGED && event != LauncherEvent.PROFILE_SKIN_CHANGED) {
            return;
        }
        if (profiles.find(profile.id()) instanceof OfflineProfile updated) {
            profile = updated;
            skinView.setSkin(skins.offline(profile));
        } else {
            main.closePopup();
        }
    }
}
