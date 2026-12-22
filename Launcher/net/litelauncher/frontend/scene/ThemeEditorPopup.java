package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.Settings;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.ColorTheme;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.theme.ThemeLibrary;
import net.litelauncher.frontend.widget.InputField;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Panel;
import net.litelauncher.frontend.widget.ScrollView;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.Widget;
import net.litelauncher.frontend.widget.WidgetGroup;

/** Changes the colors of a theme for the current mode, light or dark. */
final class ThemeEditorPopup extends Popup {

    private static final int ROW_HEIGHT = 25;
    private static final int ROW_STEP = ROW_HEIGHT + 1;
    private static final int HEX_LENGTH = 6;

    private final MainScene main;
    private final Settings settings;
    private final ThemeLibrary themes;
    private ColorTheme theme;

    ThemeEditorPopup(MainScene main, Launcher launcher, ThemeLibrary themes, ColorTheme edited) {
        super(main, "themeEditor", () -> themes.find(launcher.settings().colorThemeId()).title());
        this.main = main;
        this.settings = launcher.settings();
        this.themes = themes;
        this.theme = edited;

        WidgetGroup rows = new WidgetGroup();
        for (Palette color : Palette.values()) {
            addRow(rows, color.ordinal() * ROW_STEP, color);
        }
        add(new ScrollView(main, 130, 88, 184, 203, rows, Palette.values().length * ROW_STEP - 1));
    }

    private void addRow(WidgetGroup rows, int y, Palette color) {
        rows.add(new Panel(0, y, 172, ROW_HEIGHT));
        rows.add(new Text(4, y + 6, 92, color::name));
        rows.add(new Text(99, y + 6, 8, () -> "#").align(Align.CENTER).color(Palette.OUTLINE));

        rows.add(new Panel(109, y + 5, 45, 15));
        InputField field = rows.add(new InputField(main, 114, y + 6, 37, HEX_LENGTH, Align.CENTER,
                () -> ColorTheme.toHex(color.defaultColor(settings.theme()))));
        field.setConverter(Character::toUpperCase);
        field.setFilter(character -> character < 128 && Character.digit(character, 16) >= 0);
        field.setSource(() -> theme.hex(settings.theme(), color));
        field.setOnChange(hex -> change(color, hex));

        rows.add(new Preview(158, y + 8, color));
    }

    private void change(Palette color, String hex) {
        if (!hex.isEmpty() && hex.length() != HEX_LENGTH) {
            return;
        }
        ColorTheme changed = themes.changeColor(theme, settings.theme(), color, hex);
        if (changed != theme) {
            theme = changed;
            settings.setColorThemeId(theme.id()); // It is a new theme after the first change of a built-in one.
        }
    }

    private final class Preview extends Widget {

        private final int x;
        private final int y;
        private final Palette color;

        Preview(int x, int y, Palette color) {
            this.x = x;
            this.y = y;
            this.color = color;
        }

        @Override
        public void render(PixelGraphics graphics) {
            Painters.colorPreview(graphics, x, y, theme.color(settings.theme(), color));
        }
    }
}
