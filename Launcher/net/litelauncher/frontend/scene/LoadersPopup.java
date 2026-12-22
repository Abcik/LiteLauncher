package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.backend.loader.LoaderType;
import net.litelauncher.backend.loader.LoaderVersion;
import net.litelauncher.backend.version.Version;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.ListRow;
import net.litelauncher.frontend.widget.ListView;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.i18n.I18n;

import java.util.List;
import java.util.Map;

/** Adds Fabric, Forge and others to a version. */
final class LoadersPopup extends Popup {

    private static final List<LoaderType> LOADERS = List.of(
            LoaderType.OPTIFINE, LoaderType.FABRIC, LoaderType.FORGE, LoaderType.NEOFORGE, LoaderType.QUILT);
    private static final int ROW_HEIGHT = 30;

    private final MainScene main;
    private final Launcher launcher;
    private final Version version;
    /** Null while they are being searched for. */
    private Map<LoaderType, LoaderVersion> found;

    LoadersPopup(MainScene main, Launcher launcher, Version version) {
        super(main, "modifications");
        this.main = main;
        this.launcher = launcher;
        this.version = version;

        add(new Text(132, 168, 176, "modifications.loading").align(Align.CENTER))
                .setVisibleWhen(() -> found == null);
        add(new ListView<>(main, 130, 88, 184, 154, ROW_HEIGHT, () -> LOADERS, Row::new))
                .setVisibleWhen(() -> found != null);
    }

    @Override
    public void onOpen() {
        launcher.versions().findLoaders(version, loaders -> {
            found = loaders;
            main.repaint();
        });
    }

    private final class Row extends ListRow<LoaderType> {

        private final Text title =
                add(new Text(5, 2, 0, () -> item().title() + " " + version.id()).color(Palette.TITLE));
        private final Text subtitle = add(new Text(5, 14, 0, () -> describe(item())));

        Row() {
            super(main, ROW_HEIGHT);
        }

        @Override
        protected void layout(LoaderType type, int width) {
            title.setWidth(width - 10);
            subtitle.setWidth(width - 10);
        }

        @Override
        protected boolean isEnabled(LoaderType type) {
            return found.containsKey(type);
        }

        @Override
        protected void onClick(LoaderType type) {
            launcher.versions().chooseLoader(found.get(type), version);
            main.openVersions();
        }
    }

    private String describe(LoaderType type) {
        LoaderVersion loader = found.get(type);
        if (loader == null) {
            return I18n.format("modifications.unavailable", "version", version.id());
        }
        return loader.version();
    }
}
