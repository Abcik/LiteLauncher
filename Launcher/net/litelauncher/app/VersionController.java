package net.litelauncher.app;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.loader.LoaderService;
import net.litelauncher.backend.loader.LoaderType;
import net.litelauncher.backend.loader.LoaderVersion;
import net.litelauncher.backend.manifest.VersionType;
import net.litelauncher.backend.modpack.ModpackService;
import net.litelauncher.backend.version.Version;
import net.litelauncher.backend.version.VersionService;
import net.litelauncher.i18n.I18n;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** The version list, its filters and the selected version. */
public final class VersionController {

    private final VersionService service;
    private final ModpackService modpacks;
    private final LoaderService loaders;
    private final Settings settings;
    private final EventBus events;
    private BooleanSupplier launching = () -> false;

    private List<Version> versions;
    private List<Version> visible;
    /** Only one thing at a time may look at the version folders or change them. */
    private boolean refreshing;
    private boolean modifying;

    @FunctionalInterface
    private interface Change {
        void run() throws IOException;
    }

    VersionController(VersionService service, ModpackService modpacks, LoaderService loaders,
                      Settings settings, EventBus events) {
        this.service = service;
        this.modpacks = modpacks;
        this.loaders = loaders;
        this.settings = settings;
        this.events = events;

        // Subscribed before the interface, which then finds an already filtered list.
        events.subscribe(event -> {
            if (event == LauncherEvent.VERSIONS_CHANGED) {
                updateVisible();
            }
        });
        versions = service.loadVersions(settings.separateInstances());
        updateVisible();
        selectDefaultIfMissing();
    }

    /** @param launching tells if a game is being prepared; the version folders are left alone then */
    void start(BooleanSupplier launching) {
        this.launching = launching;
        reload(true);
    }

    /** True while version files are being changed. */
    boolean isModifying() {
        return modifying;
    }

    private boolean isBusy() {
        return refreshing || modifying || launching.getAsBoolean();
    }

    /** The versions that pass the filters. */
    public List<Version> visible() {
        return visible;
    }

    /** Null when there are no versions at all. */
    public Version selected() {
        return find(settings.selectedVersionId());
    }

    public boolean isSelected(Version version) {
        return version.id().equals(settings.selectedVersionId());
    }

    public void select(Version version) {
        if (!isSelected(version)) {
            settings.setSelectedVersionId(version.id());
            events.emit(LauncherEvent.VERSIONS_CHANGED);
        }
    }

    /** Finds versions installed or removed by hand or by other launchers. */
    public void reload() {
        reload(false);
    }

    private void reload(boolean fromNetwork) {
        if (isBusy()) {
            return;
        }
        refreshing = true;
        boolean instances = settings.separateInstances();
        Background.run("versions-refresh", () -> {
            if (fromNetwork) {
                service.refreshManifest();
            }
            List<Version> loaded = service.loadVersions(instances);
            SwingUtilities.invokeLater(() -> {
                if (settings.separateInstances() == instances) {
                    setVersions(withPendingLoaders(loaded));
                }
            });
        }, () -> {
            refreshing = false;
            if (settings.separateInstances() != instances) {
                reload();
            }
        });
    }

    public void importModpack(Path file, Consumer<String> onError) {
        modify("modpack-import", () -> modpacks.importPack(file), exception -> {
            LauncherLog.error("Unable to import modpack: " + file, exception);
            onError.accept(I18n.text("modpacks.importError"));
        });
    }

    public void delete(Version version) {
        boolean instances = settings.separateInstances();
        modify("version-delete", () -> service.delete(version, instances),
                exception -> LauncherLog.error("Unable to delete version: " + version.id(), exception));
    }

    private void modify(String name, Change change, Consumer<Exception> onError) {
        if (isBusy()) {
            return;
        }
        modifying = true;
        Background.run(name, () -> {
            try {
                change.run();
            } catch (IOException | RuntimeException exception) {
                SwingUtilities.invokeLater(() -> onError.accept(exception));
            }
        }, () -> {
            modifying = false;
            reload();
        });
    }

    /** Mod loaders available for a version. Those that are missing do not support it. */
    public void findLoaders(Version version, Consumer<Map<LoaderType, LoaderVersion>> onFound) {
        Background.run("loaders-search", () -> {
            Map<LoaderType, LoaderVersion> found = loaders.findLatest(version.id());
            SwingUtilities.invokeLater(() -> onFound.accept(found));
        });
    }

    /** Selects the loader. Files are installed only when it is launched for the first time. */
    public void chooseLoader(LoaderVersion loader, Version base) {
        if (isBusy()) {
            return;
        }
        if (find(loader.id()) == null) {
            List<Version> updated = new ArrayList<>(versions);
            insertPending(updated, Version.pendingLoader(loader, base.releaseTime()));
            setVersions(updated);
        }
        select(find(loader.id()));
    }

    private List<Version> withPendingLoaders(List<Version> loaded) {
        List<Version> merged = new ArrayList<>(loaded);
        for (Version version : versions) {
            if (version.isPendingLoader() && find(loaded, version.id()) == null) {
                insertPending(merged, version);
            }
        }
        return merged;
    }

    /** Below the Minecraft version it belongs to and the loaders chosen before. */
    private static void insertPending(List<Version> versions, Version pending) {
        String minecraft = pending.loader().minecraftVersion();
        int index = versions.indexOf(find(versions, minecraft));
        if (index < 0) {
            versions.add(pending);
            return;
        }
        do {
            index++;
        } while (index < versions.size() && versions.get(index).isPendingLoader()
                && versions.get(index).loader().minecraftVersion().equals(minecraft));
        versions.add(index, pending);
    }

    private void setVersions(List<Version> updated) {
        if (!versions.equals(updated)) {
            versions = List.copyOf(updated);
            selectDefaultIfMissing();
            events.emit(LauncherEvent.VERSIONS_CHANGED);
        }
    }

    private void selectDefaultIfMissing() {
        if (selected() == null && !versions.isEmpty()) {
            settings.setSelectedVersionId(defaultVersion().id());
        }
    }

    /** The newest release, preferably without mods. */
    private Version defaultVersion() {
        Version release = null;
        for (Version version : versions) {
            if (version.type() == VersionType.RELEASE) {
                if (!version.modded()) {
                    return version;
                }
                if (release == null) {
                    release = version;
                }
            }
        }
        return release != null ? release : versions.getFirst();
    }

    private void updateVisible() {
        visible = versions.stream().filter(this::isVisible).toList();
    }

    private boolean isVisible(Version version) {
        if (version.isModpack()) {
            return settings.modpacksShown();
        }
        if (version.isLegacy()) {
            return settings.legacyShown();
        }
        return switch (version.type()) {
            case SNAPSHOT -> settings.snapshotsShown();
            case RELEASE, BETA, ALPHA -> settings.releasesShown();
            case CUSTOM -> true;
        };
    }

    private Version find(String id) {
        return find(versions, id);
    }

    private static Version find(List<Version> versions, String id) {
        for (Version version : versions) {
            if (version.id().equals(id)) {
                return version;
            }
        }
        return null;
    }
}
