package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.backend.version.Version;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.widget.TextButton;
import net.litelauncher.i18n.I18n;

/** Asks before deleting a version together with worlds and settings. */
final class DeletePopup extends Popup {

    DeletePopup(MainScene main, Launcher launcher, Version version) {
        super(main, () -> I18n.text("deleteConfirmation.title"),
                () -> I18n.text(version.isModpack() ? "deleteConfirmation.modpack" : "deleteConfirmation.instance"));
        add(TextButton.plain(main, 141, 193, 72, 16, "deleteConfirmation.yes", () -> {
            launcher.versions().delete(version);
            main.openVersions();
        }));
        add(TextButton.plain(main, 227, 193, 72, 16, "deleteConfirmation.no", main::openVersions));
    }

    @Override
    public boolean closesOnClickOutside() {
        return false;
    }
}
