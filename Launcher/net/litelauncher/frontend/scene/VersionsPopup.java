package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.LauncherEvent;
import net.litelauncher.app.Settings;
import net.litelauncher.backend.version.Version;
import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.popup.FileDropArea;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Button;
import net.litelauncher.frontend.widget.CheckBox;
import net.litelauncher.frontend.widget.ListRow;
import net.litelauncher.frontend.widget.ListView;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Panel;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.WidgetGroup;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class VersionsPopup extends Popup {

    private static final int ROW_HEIGHT = 30;
    private static final int LIST_HEIGHT = 166;
    /** With the place for modpack files below. */
    private static final int SHORT_LIST_HEIGHT = 132;

    private final MainScene main;
    private final Launcher launcher;
    private final Settings settings;
    private final ListView<Version> list;
    private final FileDropArea dropArea;

    VersionsPopup(MainScene main, Launcher launcher) {
        super(main, "versions");
        this.main = main;
        this.launcher = launcher;
        this.settings = launcher.settings();

        list = add(new ListView<>(main, 130, 88, 184, LIST_HEIGHT, ROW_HEIGHT, launcher.versions()::visible, Row::new));
        dropArea = new FileDropArea(130, 224, 180, 30, ".mrpack",
                file -> launcher.versions().importModpack(file, main::showError));
        dropArea.setEnabledWhen(settings::modpacksShown);

        WidgetGroup drop = add(new WidgetGroup());
        drop.setVisibleWhen(settings::modpacksShown);
        drop.add(new Panel(130, 224, 180, 30));
        drop.add(new Text(135, 226, 170, "versions.dropModpackLine1").align(Align.CENTER));
        drop.add(new Text(135, 238, 170, "versions.dropModpackLine2").align(Align.CENTER));

        add(new Panel(130, 258, 180, 33));
        addFilter(135, 264, "versions.releases", settings::releasesShown, settings::setReleasesShown);
        addFilter(135, 277, "versions.snapshots", settings::snapshotsShown, settings::setSnapshotsShown);
        addFilter(220, 264, "versions.legacy", settings::legacyShown, settings::setLegacyShown);
        addFilter(220, 277, "versions.modpacks", settings::modpacksShown, settings::setModpacksShown);
        updateListHeight();
    }

    private void addFilter(int x, int y, String key, BooleanSupplier value, Consumer<Boolean> onChange) {
        add(new CheckBox(main, x, y, value, onChange));
        add(new Text(x + 13, y - 2, 69, key));
    }

    private void updateListHeight() {
        list.setHeight(settings.modpacksShown() ? SHORT_LIST_HEIGHT : LIST_HEIGHT);
    }

    @Override
    public void onOpen() {
        launcher.versions().reload();
    }

    @Override
    public void onEvent(LauncherEvent event) {
        updateListHeight();
    }

    @Override
    public FileDropArea dropArea() {
        return dropArea;
    }

    private final class Row extends ListRow<Version> {

        private final Text title = add(new Text(5, 2, 0, () -> item().title()).color(Palette.TITLE));
        private final Text subtitle = add(new Text(5, 14, 0, () -> item().subtitle()));
        private final Button loadersButton =
                add(new Button(main, 0, 5, 5, 5, Painters.icon(Icon.MENU), () -> main.openLoaders(item())));
        private final Button deleteButton =
                add(new Button(main, 0, 5, 5, 5, Painters::delete, () -> delete(item())));

        Row() {
            super(main, ROW_HEIGHT);
            loadersButton.setVisibleWhen(() -> item().supportsLoaders());
            deleteButton.setVisibleWhen(() -> item().isRemovable());
        }

        @Override
        protected void layout(Version version, int width) {
            int buttons = 0;
            if (version.isRemovable()) {
                deleteButton.setX(width - 11);
                buttons++;
            }
            if (version.supportsLoaders()) {
                loadersButton.setX(width - 11 - 9 * buttons);
                buttons++;
            }
            title.setWidth(width - 11 - 9 * buttons + (buttons == 0 ? 1 : 0));
            subtitle.setWidth(width - 10);
        }

        @Override
        protected boolean isEnabled(Version version) {
            return !launcher.versions().isSelected(version);
        }

        @Override
        protected void onClick(Version version) {
            launcher.versions().select(version);
        }
    }

    private void delete(Version version) {
        if (version.isModpack() || settings.separateInstances()) {
            main.askToDelete(version);
        } else {
            launcher.versions().delete(version);
        }
    }
}
