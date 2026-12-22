package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

final class OfflineProfileStore {

    List<OfflineProfile> read() {
        List<OfflineProfile> profiles = new ArrayList<>();
        if (!Files.isRegularFile(LauncherPaths.offlineSessionsFile())) {
            return profiles;
        }
        try {
            JsonObject root = Json.read(LauncherPaths.offlineSessionsFile());
            for (JsonObject json : Json.objects(root.getArray("accounts"))) {
                String username = json.getString("username", "");
                if (!username.isBlank()) {
                    profiles.add(new OfflineProfile(username, json.getBoolean("elyBy", false)));
                }
            }
        } catch (IOException exception) {
            LauncherLog.error("Unable to read offline profiles.", exception);
        }
        return profiles;
    }

    void write(List<OfflineProfile> profiles) {
        JsonArray accounts = new JsonArray();
        for (OfflineProfile profile : profiles) {
            JsonObject json = new JsonObject();
            json.put("id", profile.id());
            json.put("username", profile.username());
            json.put("elyBy", profile.elyBy());
            accounts.add(json);
        }
        JsonObject root = new JsonObject();
        root.put("version", 1);
        root.put("accounts", accounts);
        try {
            Json.write(LauncherPaths.offlineSessionsFile(), root);
        } catch (IOException exception) {
            LauncherLog.error("Unable to save offline profiles.", exception);
        }
    }
}
