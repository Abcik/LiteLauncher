package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.LauncherEvent;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.common.AppInfo;
import net.litelauncher.frontend.canvas.Images;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.theme.ThemeLibrary;
import net.litelauncher.frontend.widget.RoundedShape;

import javax.swing.JFrame;
import javax.swing.WindowConstants;
import java.awt.Frame;
import java.awt.Taskbar;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** The window without a system frame. */
public final class LauncherWindow {

    private final Launcher launcher;
    private final ThemeLibrary themes = new ThemeLibrary();
    private JFrame frame;
    private MainScene scene;

    public LauncherWindow(Launcher launcher) {
        this.launcher = launcher;
        // Before the scene subscribes, so that it already draws with new colors.
        launcher.events().subscribe(event -> {
            if (event == LauncherEvent.THEME_CHANGED) {
                applyTheme();
            }
        });
        applyTheme();
        setTaskbarIcon();
    }

    private void applyTheme() {
        themes.apply(launcher.settings().theme(), launcher.settings().colorThemeId());
    }

    ThemeLibrary themes() {
        return themes;
    }

    /** Only macOS has a separate icon for the dock. */
    private static void setTaskbarIcon() {
        if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(Images.load("common/icon_taskbar.png"));
        }
    }

    public void open() {
        frame = new JFrame(AppInfo.NAME);
        frame.setIconImage(Images.get("common/icon_window.png"));
        frame.setUndecorated(true);
        frame.setResizable(false);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosing(WindowEvent event) {
                close();
            }

            @Override
            public void windowDeiconified(WindowEvent event) {
                scene.repaint(); // Starts the animations again.
            }
        });

        scene = new MainScene(launcher, this);
        frame.setContentPane(scene);
        frame.pack();
        updateBackground();
        setShape();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void setShape() {
        try {
            frame.setShape(RoundedShape.WINDOW.toArea(AppInfo.WIDTH, AppInfo.HEIGHT, scene.scale()));
        } catch (UnsupportedOperationException exception) {
            LauncherLog.info("Windows with rounded corners are not supported here.");
        }
    }

    /** It is visible around the scene as an outline. */
    void updateBackground() {
        frame.setBackground(Palette.OUTLINE.color());
    }

    /** Applies another scale. */
    MainScene reopen() {
        dispose();
        open();
        return scene;
    }

    private void dispose() {
        scene.dispose();
        frame.dispose();
    }

    void minimize() {
        frame.setState(Frame.ICONIFIED);
    }

    public void activate() {
        frame.setExtendedState(frame.getExtendedState() & ~Frame.ICONIFIED);
        frame.setVisible(true);
        frame.toFront();
        frame.requestFocus();
    }

    /** Ends the launcher. */
    public void close() {
        try {
            launcher.shutdown();
        } catch (RuntimeException exception) {
            LauncherLog.error("Unable to shut down normally.", exception);
        }
        dispose();
        System.exit(0);
    }
}
