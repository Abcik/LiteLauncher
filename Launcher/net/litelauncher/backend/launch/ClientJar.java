package net.litelauncher.backend.launch;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The jar with the game itself.
 *
 * @param versionId the version it belongs to
 * @param download  null when the jar was put there by someone else and cannot be downloaded
 */
record ClientJar(String versionId, Path file, DownloadFile download) {

    static ClientJar locate(GameVersion version, LaunchEnvironment environment) throws IOException {
        String id = chooseVersion(version, environment);
        Path file = environment.versionJar(id);
        DownloadFile download = null;
        if (id.equals(version.clientId())) {
            JsonObject client = version.client();
            download = new DownloadFile(client.getString("url", ""), file, client.getString("sha1", ""),
                    client.getLong("size", 0), I18n.text("progress.downloadingClient"));
        }
        return new ClientJar(id, file, download);
    }

    private static String chooseVersion(GameVersion version, LaunchEnvironment environment) throws IOException {
        if (!version.jarId().isBlank()) {
            return version.jarId();
        }
        // Some installers leave an empty jar next to the version file; the real one is in the parent then.
        Path own = environment.versionJar(version.launchId());
        if (Files.isRegularFile(own) && Files.size(own) > 0) {
            return version.launchId();
        }
        return Strings.first(version.clientId(), version.launchId());
    }

    /** Empty when unknown. */
    String sha1() {
        return download == null ? "" : download.sha1();
    }
}
