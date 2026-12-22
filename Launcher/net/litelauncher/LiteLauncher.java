package net.litelauncher;

import net.litelauncher.app.Launcher;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.SingleInstance;
import net.litelauncher.backend.platform.Desktop;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.common.AppInfo;
import net.litelauncher.frontend.auth.SignInPage;
import net.litelauncher.frontend.scene.LauncherWindow;

import javax.swing.SwingUtilities;
import java.io.IOException;

public final class LiteLauncher {

    /** Used only by the Swing thread. Null until the window is open. */
    private static LauncherWindow window;

    private LiteLauncher() {
    }

    public static void main(String[] args) {
        // Both work only before the first use of AWT.
        Desktop.setApplicationName(AppInfo.NAME);
        Desktop.disableSystemScaling();

        if (isAlreadyRunning()) {
            return;
        }
        LauncherLog.start();
        SwingUtilities.invokeLater(LiteLauncher::open);
    }

    /** Then the other launcher shows its window. */
    private static boolean isAlreadyRunning() {
        try {
            SingleInstance instance = SingleInstance.open(LauncherPaths.dataDirectory(),
                    () -> SwingUtilities.invokeLater(LiteLauncher::activate));
            if (instance == null) {
                return true;
            }
            Runtime.getRuntime().addShutdownHook(new Thread(instance::close, "launcher-instance"));
            return false;
        } catch (IOException exception) {
            System.err.println(exception.getMessage());
            return true;
        }
    }

    private static void open() {
        Launcher launcher = new Launcher(new SignInPage());
        window = new LauncherWindow(launcher);
        window.open();
        launcher.start();
    }

    private static void activate() {
        if (window != null) {
            window.activate();
        }
    }
}
