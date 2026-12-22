package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;

import java.util.Locale;

/** Supported mod loaders. The order matters: "neoforge" also contains "forge". */
public enum LoaderType {

    OPTIFINE("OptiFine", "optifine:optifine:"),
    NEOFORGE("NeoForge", "net.neoforged:"),
    FABRIC("Fabric", "net.fabricmc:fabric-loader:"),
    QUILT("Quilt", "org.quiltmc:quilt-loader:"),
    FORGE("Forge", "net.minecraftforge:forge:");

    private final String title;
    private final String libraryPrefix;

    LoaderType(String title, String libraryPrefix) {
        this.title = title;
        this.libraryPrefix = libraryPrefix;
    }

    public String title() {
        return title;
    }

    /** Recognizes the loader of an installed version. Returns null for a version without one. */
    public static LoaderType detect(String versionId, JsonArray libraries) {
        LoaderType byLibrary = null;
        for (JsonObject library : Json.objects(libraries)) {
            String name = library.getString("name", "").toLowerCase(Locale.ROOT);
            for (LoaderType type : values()) {
                if (name.startsWith(type.libraryPrefix)) {
                    byLibrary = type;
                }
            }
            // Other loaders may bring Forge libraries along, so Forge is only the last guess.
            if (byLibrary != null && byLibrary != FORGE) {
                return byLibrary;
            }
        }
        return byLibrary != null ? byLibrary : detect(versionId);
    }

    private static LoaderType detect(String versionId) {
        String id = versionId.toLowerCase(Locale.ROOT);
        for (LoaderType type : values()) {
            if (id.contains(type.name().toLowerCase(Locale.ROOT))) {
                return type;
            }
        }
        return null;
    }
}
