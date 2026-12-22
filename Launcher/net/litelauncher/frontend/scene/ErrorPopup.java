package net.litelauncher.frontend.scene;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.platform.Desktop;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.widget.TextButton;
import net.litelauncher.i18n.I18n;

import java.io.IOException;

final class ErrorPopup extends Popup {

    ErrorPopup(MainScene main, String message) {
        super(main, () -> I18n.text("common.error"), () -> message);
        add(TextButton.plain(main, 166, 193, 108, 16, "common.openLogFile", ErrorPopup::openLog));
    }

    private static void openLog() {
        try {
            Desktop.open(LauncherLog.file());
        } catch (IOException exception) {
            LauncherLog.error("Unable to open the log file.", exception);
        }
    }
}
