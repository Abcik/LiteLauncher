package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.download.DownloadService;

import java.io.IOException;

final class ForgeProvider extends InstallerProvider {

    private static final String PROMOTIONS =
            "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";
    private static final String INSTALLER =
            "https://maven.minecraftforge.net/net/minecraftforge/forge/%1$s/forge-%1$s-installer.jar";

    ForgeProvider(DownloadService downloads) {
        super(downloads);
    }

    @Override
    public LoaderVersion findLatest(String minecraftVersion) throws IOException, InterruptedException {
        JsonObject promotions = Json.object(Http.getJson(PROMOTIONS, LIST_TIMEOUT_SECONDS), "promos");
        String version = Strings.first(
                promotions.getString(minecraftVersion + "-recommended"),
                promotions.getString(minecraftVersion + "-latest"));
        return version.isEmpty() ? null : LoaderVersion.forge(minecraftVersion, version);
    }

    @Override
    String installerUrl(LoaderVersion loader) {
        return INSTALLER.formatted(loader.artifactVersion());
    }

    @Override
    boolean matches(String versionId, JsonObject json) {
        return versionId.contains("forge") && !versionId.contains("neoforge");
    }
}
