package net.litelauncher.backend.version;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Profiles of the official launcher. Deleted versions are removed from them, or it would show broken ones. */
final class LauncherProfiles {

    private LauncherProfiles() {
    }

    static void removeVersion(String versionId) {
        removeVersion(LauncherPaths.launcherProfilesFile(), versionId);
        removeVersion(LauncherPaths.microsoftStoreProfilesFile(), versionId);
    }

    private static void removeVersion(Path file, String versionId) {
        if (!Files.exists(file)) {
            return;
        }
        try {
            JsonObject json = Json.read(file);
            if (removeVersion(json, versionId)) {
                Json.write(file, json);
            }
        } catch (IOException exception) {
            LauncherLog.error("Unable to update launcher profiles: " + file, exception);
        }
    }

    private static boolean removeVersion(JsonObject json, String versionId) {
        JsonObject profiles = Json.object(json, "profiles");
        List<String> removed = profiles.keySet().stream()
                .filter(key -> key.equals(versionId) || usesVersion(profiles.getObject(key), versionId))
                .toList();
        profiles.keySet().removeAll(removed);

        String selected = json.getString("selectedProfile", "");
        boolean selectedRemoved = selected.equals(versionId) || removed.contains(selected);
        if (selectedRemoved) {
            json.remove("selectedProfile");
        }
        return selectedRemoved || !removed.isEmpty();
    }

    private static boolean usesVersion(JsonObject profile, String versionId) {
        return profile != null && versionId.equals(profile.getString("lastVersionId"));
    }
}
