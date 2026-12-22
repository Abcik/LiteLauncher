package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.download.DownloadService;

import java.io.IOException;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class NeoForgeProvider extends InstallerProvider {

    private static final String REPOSITORY = "https://maven.neoforged.net/releases/net/neoforged/";
    private static final String INSTALLER = "%1$s/%2$s/%1$s-%2$s-installer.jar";
    private static final Pattern LISTED_VERSION = Pattern.compile("<version>\\s*([^<\\s]+)\\s*</version>");
    private static final Pattern MINECRAFT_VERSION = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    NeoForgeProvider(DownloadService downloads) {
        super(downloads);
    }

    /** For 1.20.1 NeoForge was still a copy of Forge, with the same names and version numbers. */
    static boolean isLegacy(String minecraftVersion) {
        return minecraftVersion.equals("1.20.1");
    }

    @Override
    public LoaderVersion findLatest(String minecraftVersion) throws IOException, InterruptedException {
        String prefix = versionPrefix(minecraftVersion);
        if (prefix == null) {
            return null;
        }
        String metadata = Http.getText(REPOSITORY + artifact(minecraftVersion) + "/maven-metadata.xml",
                LIST_TIMEOUT_SECONDS);
        List<String> builds = LISTED_VERSION.matcher(metadata).results()
                .map((MatchResult match) -> match.group(1))
                .filter(version -> version.startsWith(prefix))
                .toList();

        String latest = BuildOrder.latestStable(builds);
        if (latest == null) {
            // New Minecraft versions have only betas for a while.
            latest = BuildOrder.latest(builds.stream().filter(version -> version.contains("beta")));
        }
        return latest == null ? null : LoaderVersion.neoForge(minecraftVersion, latest);
    }

    /** NeoForge numbers follow Minecraft: 21.1.x is for 1.21.1, 21.0.x for 1.21, 26.1.0.x for 26.1. */
    private static String versionPrefix(String minecraftVersion) {
        if (isLegacy(minecraftVersion)) {
            return minecraftVersion + "-";
        }
        Matcher matcher = MINECRAFT_VERSION.matcher(minecraftVersion);
        if (!matcher.matches()) {
            return null;
        }
        String patch = matcher.group(3) == null ? "0" : matcher.group(3);
        String prefix = matcher.group(2) + "." + patch + ".";
        return matcher.group(1).equals("1") ? prefix : matcher.group(1) + "." + prefix;
    }

    private static String artifact(String minecraftVersion) {
        return isLegacy(minecraftVersion) ? "forge" : "neoforge";
    }

    @Override
    String installerUrl(LoaderVersion loader) {
        return REPOSITORY + INSTALLER.formatted(artifact(loader.minecraftVersion()), loader.artifactVersion());
    }

    @Override
    boolean matches(String versionId, JsonObject json) {
        return versionId.contains("neoforge") || Json.compact(json).contains("net.neoforged");
    }
}
