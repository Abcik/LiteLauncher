package net.litelauncher.backend.modpack;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.download.DownloadFile;
import net.litelauncher.backend.loader.LoaderType;
import net.litelauncher.i18n.I18n;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * modrinth.index.json, the description of a modpack: https://support.modrinth.com/en/articles/8802351
 *
 * @param loader null for a modpack without a mod loader
 */
record ModpackIndex(String name, String versionId, String minecraftVersion,
                    LoaderType loader, String loaderVersion, JsonArray files) {

    static final String FILE_NAME = "modrinth.index.json";

    private static final String MINECRAFT = "minecraft";
    private static final Map<String, LoaderType> LOADERS = Map.of(
            "fabric-loader", LoaderType.FABRIC,
            "quilt-loader", LoaderType.QUILT,
            "forge", LoaderType.FORGE,
            "neoforge", LoaderType.NEOFORGE
    );
    /** The only sites the format allows downloads from. */
    private static final Set<String> DOWNLOAD_HOSTS = Set.of(
            "cdn.modrinth.com",
            "github.com",
            "raw.githubusercontent.com",
            "gitlab.com"
    );

    static ModpackIndex parse(String text) throws IOException {
        JsonObject json = Json.parse(text);
        if (json.getInt("formatVersion", 0) != 1 || !MINECRAFT.equals(json.getString("game"))) {
            throw new IOException("Unsupported .mrpack format.");
        }

        JsonObject dependencies = Json.object(json, "dependencies");
        LoaderType loader = null;
        String loaderVersion = "";
        for (String id : dependencies.keySet()) {
            if (id.equals(MINECRAFT)) {
                continue;
            }
            if (loader != null) {
                throw new IOException("Multiple mod loaders are not supported.");
            }
            loader = LOADERS.get(id);
            if (loader == null) {
                throw new IOException("Unsupported mod loader: " + id);
            }
            loaderVersion = required(dependencies, id);
        }
        return new ModpackIndex(required(json, "name"), required(json, "versionId"),
                required(dependencies, MINECRAFT), loader, loaderVersion, json.getArray("files", new JsonArray()));
    }

    /** The files to download, except the ones the modpack brings itself. */
    List<DownloadFile> downloads(ModpackInstance instance) throws IOException {
        ModpackFolder folder = new ModpackFolder(instance.directory());
        String label = I18n.text("progress.downloadingModpackFiles");
        List<DownloadFile> result = new ArrayList<>();
        Set<Path> targets = new HashSet<>();
        for (Object item : files) {
            if (!(item instanceof JsonObject file)) {
                throw new IOException("Invalid modpack file entry.");
            }
            if (!isForClient(file)) {
                continue;
            }

            Path target = folder.resolve(required(file, "path"));
            if (!targets.add(target)) {
                throw new IOException("Duplicate modpack file: " + target);
            }
            String sha1 = required(Json.object(file, "hashes"), "sha1");
            long size = file.getLong("fileSize", 0);
            if (!sha1.matches("[0-9a-fA-F]{40}") || size < 0) {
                throw new IOException("Invalid SHA-1 or size of modpack file: " + target);
            }
            String url = downloadUrl(file);
            if (!instance.overrides().contains(folder.key(target))) {
                result.add(new DownloadFile(url, target, sha1, size, label));
            }
        }
        return result;
    }

    private static boolean isForClient(JsonObject file) throws IOException {
        String client = Json.object(file, "env").getString("client", "required");
        return switch (client.toLowerCase(Locale.ROOT)) {
            case "required", "optional" -> true;
            case "unsupported" -> false;
            default -> throw new IOException("Invalid client environment value: " + client);
        };
    }

    private static String downloadUrl(JsonObject file) throws IOException {
        for (Object url : file.getArray("downloads", new JsonArray())) {
            if (url instanceof String text && isAllowed(text)) {
                return text;
            }
        }
        throw new IOException("Modpack file has no allowed download address: " + file.getString("path"));
    }

    private static boolean isAllowed(String url) {
        try {
            URI uri = URI.create(url);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && DOWNLOAD_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException _) {
            return false;
        }
    }

    private static String required(JsonObject json, String key) throws IOException {
        String value = json.getString(key, "");
        if (value.isBlank()) {
            throw new IOException("Modpack index has no " + key + ".");
        }
        return value;
    }
}
