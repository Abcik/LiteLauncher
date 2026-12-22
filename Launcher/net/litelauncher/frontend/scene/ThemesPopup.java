package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.Settings;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.popup.FileDropArea;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.ColorTheme;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.theme.ThemeLibrary;
import net.litelauncher.frontend.widget.Button;
import net.litelauncher.frontend.widget.ListRow;
import net.litelauncher.frontend.widget.ListView;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Panel;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Path;

/** Chooses the colors of the launcher. */
final class ThemesPopup extends Popup {

    private static final int ROW_HEIGHT = 30;

    private final MainScene main;
    private final Launcher launcher;
    private final Settings settings;
    private final ThemeLibrary themes;
    private final FileDropArea dropArea = new FileDropArea(130, 261, 180, 30, ".json", this::importFile);

    ThemesPopup(MainScene main, Launcher launcher, ThemeLibrary themes) {
        super(main, "themes");
        this.main = main;
        this.launcher = launcher;
        this.settings = launcher.settings();
        this.themes = themes;

        add(new ListView<>(main, 130, 88, 184, 169, ROW_HEIGHT, themes::all, Row::new));
        add(new Panel(130, 261, 180, 30));
        add(new Text(135, 263, 170, "themes.dropFileLine1").align(Align.CENTER));
        add(new Text(135, 275, 170, "themes.dropFileLine2").align(Align.CENTER));
    }

    @Override
    public void onOpen() {
        themes.reload();
        launcher.themesChanged();
    }

    @Override
    public FileDropArea dropArea() {
        return dropArea;
    }

    private void importFile(Path file) {
        try {
            settings.setColorThemeId(themes.importFile(file).id());
        } catch (IOException exception) {
            LauncherLog.error("Unable to import theme: " + file, exception);
            main.showError(I18n.text("themes.importError"));
        }
    }

    private void edit(ColorTheme theme) {
        settings.setColorThemeId(theme.id()); // To see the changes at once.
        main.openThemeEditor(theme);
    }

    private void delete(ColorTheme theme) {
        themes.delete(theme);
        if (theme.id().equals(settings.colorThemeId())) {
            settings.setColorThemeId(null);
        }
    }

    private static String describe(ColorTheme theme) {
        return theme.subtitle().isEmpty() ? I18n.text("themes.custom") : theme.subtitle();
    }

    private final class Row extends ListRow<ColorTheme> {

        private final Text title = add(new Text(5, 2, 0, () -> item().title()).color(Palette.TITLE));
        private final Text subtitle = add(new Text(5, 14, 0, () -> describe(item())));
        private final Button editButton =
                add(new Button(main, 0, 5, 5, 5, Painters.icon(Icon.MENU), () -> edit(item())));
        private final Button deleteButton =
                add(new Button(main, 0, 5, 5, 5, Painters::delete, () -> delete(item())));

        Row() {
            super(main, ROW_HEIGHT);
            deleteButton.setVisibleWhen(() -> !item().builtIn());
        }

        @Override
        protected void layout(ColorTheme theme, int width) {
            deleteButton.setX(width - 11);
            editButton.setX(theme.builtIn() ? width - 11 : width - 20);
            title.setWidth(theme.builtIn() ? width - 20 : width - 29);
            subtitle.setWidth(width - 10);
        }

        @Override
        protected boolean isEnabled(ColorTheme theme) {
            return !theme.equals(themes.find(settings.colorThemeId()));
        }

        @Override
        protected void onClick(ColorTheme theme) {
            settings.setColorThemeId(theme.id());
        }
    }
}
