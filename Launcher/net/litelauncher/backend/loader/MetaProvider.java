package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.TaskMonitor;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.util.List;

/** Fabric and Quilt: a web service lists the builds and hands out a ready version file. */
abstract class MetaProvider implements LoaderProvider {

    private static final int LIST_TIMEOUT_SECONDS = 35;
    private static final int PROFILE_TIMEOUT_SECONDS = 45;

    private final String url;

    MetaProvider(String url) {
        this.url = url;
    }

    /** Descriptions of all builds for this Minecraft version. */
    List<JsonObject> listBuilds(String minecraftVersion) throws IOException, InterruptedException {
        String list = Http.getText(url + "/versions/loader/" + Http.pathSegment(minecraftVersion),
                LIST_TIMEOUT_SECONDS);
        return Json.objects(Json.parseArray(list)).stream()
                .map(build -> build.getObject("loader", build))
                .filter(loader -> !loader.getString("version", "").isBlank())
                .toList();
    }

    @Override
    public String install(LoaderVersion loader, InstallTarget target, TaskMonitor monitor)
            throws IOException, InterruptedException {
        String title = loader.type().title();
        monitor.report(0.05, I18n.text("progress.downloadingLoader"), title);
        JsonObject profile = Http.getJson(url + "/versions/loader/" + Http.pathSegment(loader.minecraftVersion())
                + "/" + Http.pathSegment(loader.version()) + "/profile/json", PROFILE_TIMEOUT_SECONDS);

        monitor.checkCancelled();
        monitor.report(0.85, I18n.text("progress.installingLoader"), title);
        String id = target.versionId() != null ? target.versionId() : profile.getString("id", loader.id());
        target.writeVersion(id, profile);
        return id;
    }
}
