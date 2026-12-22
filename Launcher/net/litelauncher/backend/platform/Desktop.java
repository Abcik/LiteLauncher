package net.litelauncher.backend.platform;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;

/** The desktop around the launcher: screen size, default browser and file manager. */
public final class Desktop {

    private Desktop() {
    }

    /** The launcher scales itself in whole pixels, so Windows must not scale it a second time. */
    public static void disableSystemScaling() {
        if (OperatingSystem.isWindows()) {
            System.setProperty("sun.java2d.uiScale", "1");
        }
    }

    public static void setApplicationName(String name) {
        if (OperatingSystem.isMacos()) {
            System.setProperty("apple.awt.application.name", name);
        }
    }

    /** The scale at which a window of this size takes about half of the screen width. */
    public static int preferredScale(int width, int height) {
        int scale = screenSize().width / 2 / width;
        return Math.clamp(scale, 1, maximumScale(height));
    }

    /** The largest scale at which a window of this height still fits on the screen. */
    public static int maximumScale(int height) {
        return Math.max(1, screenSize().height / height);
    }

    public static void open(URI uri) throws IOException {
        if (supports(java.awt.Desktop.Action.BROWSE)) {
            java.awt.Desktop.getDesktop().browse(uri);
        } else {
            openWithSystemCommand(uri.toString());
        }
    }

    public static void open(Path file) throws IOException {
        if (supports(java.awt.Desktop.Action.OPEN)) {
            java.awt.Desktop.getDesktop().open(file.toFile());
        } else {
            openWithSystemCommand(file.toString());
        }
    }

    private static boolean supports(java.awt.Desktop.Action action) {
        return java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(action);
    }

    private static void openWithSystemCommand(String target) throws IOException {
        ProcessBuilder command = switch (OperatingSystem.current()) {
            case MACOS -> new ProcessBuilder("open", target);
            case WINDOWS -> new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", target);
            case LINUX, UNKNOWN -> new ProcessBuilder("xdg-open", target);
        };
        command.start();
    }

    private static Dimension screenSize() {
        try {
            if (!GraphicsEnvironment.isHeadless()) {
                return Toolkit.getDefaultToolkit().getScreenSize();
            }
        } catch (Throwable _) {
            // No usable display: fall through to the smallest scale.
        }
        return new Dimension();
    }
}
