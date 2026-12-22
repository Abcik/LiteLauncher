package net.litelauncher.backend.manifest;

import com.grack.nanojson.JsonObject;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Fields that Mojang's manifest and version files have in common. */
public final class VersionJson {

    private VersionJson() {
    }

    /** Milliseconds, zero when unknown. */
    public static long releaseTime(JsonObject json) {
        try {
            return Instant.parse(json.getString("releaseTime", json.getString("time", ""))).toEpochMilli();
        } catch (DateTimeParseException _) {
            return 0;
        }
    }

    public static VersionType type(JsonObject json) {
        return switch (json.getString("type", "").toLowerCase(Locale.ROOT)) {
            case "release" -> VersionType.RELEASE;
            case "snapshot" -> VersionType.SNAPSHOT;
            case "old_beta" -> VersionType.BETA;
            case "old_alpha" -> VersionType.ALPHA;
            default -> VersionType.CUSTOM;
        };
    }
}
