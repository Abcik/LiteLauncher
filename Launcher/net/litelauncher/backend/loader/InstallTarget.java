package net.litelauncher.backend.loader;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Json;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Where a mod loader is installed.
 *
 * @param versions  the versions folder to put it into
 * @param work      a folder for temporary files and installer logs
 * @param versionId the id to install it under, null to keep the loader's own one
 */
public record InstallTarget(Path versions, Path work, String versionId) {

    void writeVersion(String id, JsonObject json) throws IOException {
        json.put("id", id);
        Json.write(FileUtils.resolveInside(versions, id + "/" + id + ".json"), json);
    }
}
