package net.litelauncher.backend.version;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.manifest.VersionManifest;
import net.litelauncher.backend.modpack.ModpackInstance;
import net.litelauncher.backend.modpack.ModpackService;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds the version list out of Mojang's manifest, installed versions and modpacks. */
public final class VersionService {

    private final VersionManifest manifest;
    private final ModpackService modpacks;

    public VersionService(VersionManifest manifest, ModpackService modpacks) {
        this.manifest = manifest;
        this.modpacks = modpacks;
    }

    /** Asks Mojang for new versions. Without a network the last known list stays. */
    public void refreshManifest() throws InterruptedException {
        try {
            manifest.refresh();
        } catch (IOException exception) {
            LauncherLog.error("Unable to update version manifest.", exception);
        }
    }

    /** @param instances list versions installed as separate instances, not the ones of the shared folder */
    public List<Version> loadVersions(boolean instances) {
        Map<String, LocalVersion> installed = instances ? readInstances() : readShared();
        List<Version> standalone = new ArrayList<>();
        Map<String, List<Version>> childrenByParent = new LinkedHashMap<>();

        for (VersionManifest.Entry entry : manifest.entries()) {
            LocalVersion local = installed.remove(entry.id());
            boolean modded = local != null && local.isModded();
            standalone.add(Version.official(entry.id(), entry.type(), modded, local != null, entry.releaseTime()));
        }
        for (LocalVersion local : newestFirst(installed.values())) {
            if (local.hasParent()) {
                childrenByParent.computeIfAbsent(local.parent(), _ -> new ArrayList<>()).add(local.toVersion());
            } else {
                standalone.add(local.toVersion());
            }
        }

        // A mod loader is listed right below the Minecraft version it belongs to.
        List<Version> versions = new ArrayList<>();
        for (Version version : standalone) {
            versions.add(version);
            List<Version> children = childrenByParent.remove(version.id());
            if (children != null) {
                versions.addAll(children);
            }
        }
        childrenByParent.values().forEach(versions::addAll);

        addModpacks(versions);
        return List.copyOf(versions);
    }

    public void delete(Version version, boolean instances) throws IOException {
        if (version.isModpack()) {
            modpacks.delete(version.id());
        } else if (instances) {
            FileUtils.deleteTree(FileUtils.resolveInside(LauncherPaths.instancesDirectory(), version.id()));
        } else {
            deleteShared(version.id());
        }
        LauncherLog.info("Version deleted: " + version.id());
    }

    /** The folder may have another name than the version inside it, so all of them are checked. */
    private static void deleteShared(String versionId) throws IOException {
        LauncherProfiles.removeVersion(versionId);
        for (Path directory : FileUtils.directories(LauncherPaths.versionsDirectory())) {
            String folder = directory.getFileName().toString();
            if (folder.equals(versionId) || readShared(directory).id().equals(versionId)) {
                FileUtils.deleteTree(directory);
                LauncherProfiles.removeVersion(folder);
            }
        }
    }

    private static Map<String, LocalVersion> readShared() {
        Map<String, LocalVersion> versions = new HashMap<>();
        for (Path directory : directories(LauncherPaths.versionsDirectory())) {
            LocalVersion version = readShared(directory);
            versions.put(version.id(), version);
        }
        return versions;
    }

    private static LocalVersion readShared(Path directory) {
        if (LocalVersion.hasJson(directory)) {
            try {
                return LocalVersion.read(directory);
            } catch (IOException | RuntimeException exception) {
                LauncherLog.error("Unable to read local version: " + directory.getFileName(), exception);
            }
        }
        return LocalVersion.unknown(directory);
    }

    private static Map<String, LocalVersion> readInstances() {
        Map<String, LocalVersion> versions = new HashMap<>();
        for (Path instance : directories(LauncherPaths.instancesDirectory())) {
            String id = instance.getFileName().toString();
            Path directory = instance.resolve("versions").resolve(id);
            if (!LocalVersion.hasJson(directory)) {
                continue;
            }
            try {
                LocalVersion version = LocalVersion.read(directory);
                if (version.id().equals(id)) {
                    versions.put(id, version);
                } else {
                    LauncherLog.info("Ignoring instance " + id + " with another version inside: " + version.id());
                }
            } catch (IOException | RuntimeException exception) {
                LauncherLog.error("Unable to read instance: " + id, exception);
            }
        }
        return versions;
    }

    private static List<Path> directories(Path root) {
        try {
            return FileUtils.directories(root);
        } catch (IOException exception) {
            LauncherLog.error("Unable to read directory: " + root, exception);
            return List.of();
        }
    }

    private static List<LocalVersion> newestFirst(Collection<LocalVersion> versions) {
        return versions.stream()
                .sorted(Comparator.comparingLong(LocalVersion::releaseTime).reversed()
                        .thenComparing(LocalVersion::id))
                .toList();
    }

    private void addModpacks(List<Version> versions) {
        List<Version> packs = modpacks.instances().stream()
                .map(this::modpackVersion)
                .sorted(Comparator.comparingLong(Version::releaseTime).reversed()
                        .thenComparing(Version::id))
                .toList();
        for (Version pack : packs) {
            if (versions.stream().anyMatch(version -> version.id().equals(pack.id()))) {
                LauncherLog.info("Skipping modpack with an already used version id: " + pack.id());
            } else {
                versions.add(modpackPosition(versions, pack), pack);
            }
        }
    }

    private Version modpackVersion(ModpackInstance pack) {
        return Version.modpack(pack.id(), pack.name(), pack.minecraftVersion(), pack.installed(),
                manifest.releaseTime(pack.minecraftVersion()));
    }

    /** A modpack goes below its Minecraft version and the mod loaders of that version. */
    private static int modpackPosition(List<Version> versions, Version pack) {
        long minecraftTime = Long.MAX_VALUE;
        for (int index = 0; index < versions.size(); index++) {
            Version version = versions.get(index);
            if (version.origin() != Version.Origin.CUSTOM && version.releaseTime() > 0) {
                minecraftTime = version.releaseTime();
            }
            if (minecraftTime < pack.releaseTime()) {
                return index;
            }
        }
        return versions.size();
    }
}
