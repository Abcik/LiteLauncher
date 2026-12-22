package net.litelauncher.backend.loader;

/**
 * A mod loader build for one Minecraft version.
 *
 * @param version         the build as the user sees it
 * @param id              the Minecraft version id it gets once installed
 * @param artifactVersion the build as its repository names it
 */
public record LoaderVersion(
        LoaderType type,
        String minecraftVersion,
        String version,
        String id,
        String artifactVersion
) {

    public static LoaderVersion fabric(String minecraft, String version) {
        return new LoaderVersion(LoaderType.FABRIC, minecraft, version,
                "fabric-loader-" + version + "-" + minecraft, version);
    }

    public static LoaderVersion quilt(String minecraft, String version) {
        return new LoaderVersion(LoaderType.QUILT, minecraft, version,
                "quilt-loader-" + version + "-" + minecraft, version);
    }

    /** Accepts both spellings of the version: "47.3.0" and "1.20.1-47.3.0". */
    public static LoaderVersion forge(String minecraft, String version) {
        return forgeLike(LoaderType.FORGE, minecraft, version);
    }

    /** NeoForge for 1.20.1 was still published the way Forge is. */
    public static LoaderVersion neoForge(String minecraft, String version) {
        if (NeoForgeProvider.isLegacy(minecraft)) {
            return forgeLike(LoaderType.NEOFORGE, minecraft, version);
        }
        return new LoaderVersion(LoaderType.NEOFORGE, minecraft, version, "neoforge-" + version, version);
    }

    /** OptiFine has no repository: its artifact is "type/patch" of the download server. */
    public static LoaderVersion optiFine(String minecraft, String version, String artifact) {
        return new LoaderVersion(LoaderType.OPTIFINE, minecraft, version,
                minecraft + "-OptiFine_" + version, artifact);
    }

    private static LoaderVersion forgeLike(LoaderType type, String minecraft, String version) {
        String prefix = minecraft + "-";
        String shortVersion = version.startsWith(prefix) ? version.substring(prefix.length()) : version;
        return new LoaderVersion(type, minecraft, shortVersion,
                minecraft + "-forge-" + shortVersion, prefix + shortVersion);
    }

    public String title() {
        return type.title() + " " + minecraftVersion;
    }
}
