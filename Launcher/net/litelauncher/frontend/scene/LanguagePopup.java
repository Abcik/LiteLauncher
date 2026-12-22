package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.Settings;
import net.litelauncher.common.Language;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.widget.ListRow;
import net.litelauncher.frontend.widget.ListView;
import net.litelauncher.frontend.widget.Text;

import java.util.List;

final class LanguagePopup extends Popup {

    private static final List<Language> LANGUAGES = List.of(Language.values());
    private static final int ROW_HEIGHT = 18;

    LanguagePopup(MainScene main, Launcher launcher) {
        super(main, "language");
        add(new ListView<>(main, 130, 88, 184, 203, ROW_HEIGHT,
                () -> LANGUAGES, () -> new Row(main, launcher.settings())));
    }

    private static final class Row extends ListRow<Language> {

        private final Settings settings;
        private final Text title;

        Row(PixelCanvas canvas, Settings settings) {
            super(canvas, ROW_HEIGHT);
            this.settings = settings;
            title = add(new Text(4, 3, 0, () -> item().title()).align(Align.CENTER));
        }

        @Override
        protected void layout(Language language, int width) {
            title.setWidth(width - 8);
        }

        @Override
        protected boolean isEnabled(Language language) {
            return settings.language() != language;
        }

        @Override
        protected void onClick(Language language) {
            settings.setLanguage(language);
        }
    }
}
