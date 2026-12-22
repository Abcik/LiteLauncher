package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.platform.LauncherPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Saved names, skins and capes of Microsoft accounts, to show them at once and without a network. */
final class MicrosoftProfileStore {

    private static final int VERSION = 1;

    /** Returns a nameless profile when nothing is saved. */
    MicrosoftProfile read(String uuid) {
        Path file = file(uuid);
        if (Files.isRegularFile(file)) {
            try {
                JsonObject json = Json.read(file);
                if (json.getInt("version", 0) == VERSION) {
                    return parse(uuid, json);
                }
            } catch (IOException exception) {
                LauncherLog.error("Unable to read a Microsoft profile: " + file, exception);
            }
        }
        return MicrosoftProfile.unknown(uuid);
    }

    private static MicrosoftProfile parse(String uuid, JsonObject json) {
        List<MinecraftCape> capes = new ArrayList<>();
        for (JsonObject cape : Json.objects(json.getArray("capes"))) {
            String id = Strings.textOrNull(cape.getString("id"));
            if (id != null) {
                capes.add(new MinecraftCape(id, Strings.first(cape.getString("name"), "Cape"),
                        Strings.textOrNull(cape.getString("png")), cape.getBoolean("active", false),
                        Strings.textOrNull(cape.getString("url"))));
            }
        }
        String username = Strings.first(json.getString("playerName"), MicrosoftProfile.unknown(uuid).username());
        return new MicrosoftProfile(uuid, username, Strings.textOrNull(json.getString("skinPng")),
                json.getBoolean("slim", false), List.copyOf(capes));
    }

    void save(MicrosoftProfile profile) throws IOException {
        JsonArray capes = new JsonArray();
        for (MinecraftCape cape : profile.capes()) {
            JsonObject json = new JsonObject();
            json.put("id", cape.id());
            json.put("name", cape.name());
            json.put("png", cape.png());
            json.put("active", cape.active());
            json.put("url", cape.textureUrl());
            capes.add(json);
        }

        JsonObject json = new JsonObject();
        json.put("version", VERSION);
        json.put("playerName", profile.username());
        json.put("skinPng", profile.skinPng());
        json.put("slim", profile.slim());
        json.put("capes", capes);
        json.put("savedAt", Instant.now().toString());
        Json.write(file(profile.uuid()), json);
    }

    void delete(String uuid) {
        FileUtils.deleteQuietly(file(uuid));
    }

    /** The file has the UUID with dashes in its name. */
    private static Path file(String uuid) {
        String name = uuid.toLowerCase(Locale.ROOT)
                .replace("-", "")
                .replaceFirst("^(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})$", "$1-$2-$3-$4-$5");
        return LauncherPaths.microsoftProfilesDirectory().resolve(Strings.fileName(name) + ".json");
    }
}
