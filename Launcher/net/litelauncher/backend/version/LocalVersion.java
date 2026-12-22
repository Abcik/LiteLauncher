package net.litelauncher.backend.version;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.loader.LoaderType;
import net.litelauncher.backend.manifest.VersionJson;
import net.litelauncher.backend.manifest.VersionType;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * A version folder found on disk.
 *
 * @param parent the version it is built on, empty when it stands on its own
 * @param loader null when it has no mod loader
 */
record LocalVersion(String id, VersionType type, long releaseTime, String parent, LoaderType loader) {

    private static final String OPTIFINE_MARK = "-optifine_";

    /** The JSON file has the name of its folder. */
    static Path jsonFile(Path directory) {
        return directory.resolve(directory.getFileName() + ".json");
    }

    static LocalVersion read(Path directory) throws IOException {
        JsonObject json = Json.read(jsonFile(directory));
        String id = json.getString("id", directory.getFileName().toString());
        return new LocalVersion(id, VersionJson.type(json), VersionJson.releaseTime(json),
                json.getString("inheritsFrom", ""), LoaderType.detect(id, json.getArray("libraries")));
    }

    /** A folder without a readable JSON is still shown, so that it can be deleted. */
    static LocalVersion unknown(Path directory) {
        String id = directory.getFileName().toString();
        return new LocalVersion(id, VersionType.CUSTOM, 0, "", null);
    }

    static boolean hasJson(Path directory) {
        return Files.isRegularFile(jsonFile(directory));
    }

    boolean isModded() {
        return hasParent() || loader != null || type == VersionType.CUSTOM;
    }

    boolean hasParent() {
        return !parent.isBlank();
    }

    /** The version as it is listed when Mojang's manifest does not know it. */
    Version toVersion() {
        if (!isModded()) {
            return Version.official(id, type, false, true, releaseTime);
        }
        return new Version(id, title(), subtitle(), type, Version.Origin.CUSTOM, true, true, releaseTime, null);
    }

    private String title() {
        String name = loader == null ? I18n.text("versions.custom") : loader.title();
        return name + " " + minecraftVersion();
    }

    private String minecraftVersion() {
        if (hasParent()) {
            return parent;
        }
        int optiFine = id.toLowerCase(Locale.ROOT).indexOf(OPTIFINE_MARK);
        return optiFine > 0 ? id.substring(0, optiFine) : id;
    }

    /** The loader build cut out of the id, or the whole id when it is not built in a known way. */
    private String subtitle() {
        String lower = id.toLowerCase(Locale.ROOT);
        if (hasParent()) {
            for (String prefix : new String[]{"fabric-loader-", "quilt-loader-"}) {
                if (lower.startsWith(prefix)) {
                    return between(prefix, "-" + parent);
                }
            }
        }
        if (lower.startsWith("neoforge-")) {
            return id.substring("neoforge-".length());
        }
        int optiFine = lower.indexOf(OPTIFINE_MARK);
        if (optiFine >= 0) {
            return id.substring(optiFine + OPTIFINE_MARK.length());
        }
        if (hasParent()) {
            return between(parent + "-forge-", "");
        }
        return id;
    }

    private String between(String prefix, String suffix) {
        boolean matches = id.startsWith(prefix) && id.endsWith(suffix)
                && id.length() > prefix.length() + suffix.length();
        return matches ? id.substring(prefix.length(), id.length() - suffix.length()) : id;
    }
}
