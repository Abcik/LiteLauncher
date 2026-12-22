package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.FileUtils;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.platform.LauncherPaths;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Skins from Ely.by, for the launcher itself. They are kept on disk to be there without a network.
 * The site is asked over HTTP/1.1 on purpose.
 */
public final class ElyBySkins {

    private static final String TEXTURES_URL = "https://skinsystem.ely.by/textures/";
    private static final int TIMEOUT_SECONDS = 12;
    private static final int CACHE_VERSION = 1;

    /** An empty value: this player has no skin there. */
    private final Map<String, Optional<PlayerSkin>> skins = new ConcurrentHashMap<>();

    /** The last known skin, null when there is none. */
    public PlayerSkin get(OfflineProfile profile) {
        if (!profile.elyBy()) {
            return null;
        }
        return skins.computeIfAbsent(profile.id(), _ -> Optional.ofNullable(readSaved(profile))).orElse(null);
    }

    public void refresh(OfflineProfile profile) throws InterruptedException {
        try {
            PlayerSkin skin = download(profile.username());
            skins.put(profile.id(), Optional.ofNullable(skin));
            if (skin == null) {
                FileUtils.deleteQuietly(file(profile));
                LauncherLog.info(profile.username() + " has no skin at Ely.by.");
            } else {
                save(profile, skin);
                LauncherLog.info("Ely.by skin updated: " + profile.username());
            }
        } catch (IOException | IllegalArgumentException exception) {
            LauncherLog.error("Unable to update the Ely.by skin of " + profile.username(), exception);
        }
    }

    /** Forgets skins of deleted profiles. */
    public void retain(List<Profile> profiles) {
        Set<String> ids = profiles.stream().map(Profile::id).collect(Collectors.toSet());
        skins.keySet().retainAll(ids);

        Path directory = LauncherPaths.elyBySkinsDirectory();
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(file -> !ids.contains(file.getFileName().toString().replace(".json", "")))
                    .forEach(FileUtils::deleteQuietly);
        } catch (IOException exception) {
            LauncherLog.error("Unable to clean up Ely.by skins.", exception);
        }
    }

    /** Returns null when the player has no skin. */
    private static PlayerSkin download(String username) throws IOException, InterruptedException {
        HttpResponse<byte[]> response = get(TEXTURES_URL + Http.pathSegment(username));
        if (response.statusCode() == 404 || response.body().length == 0) {
            return null;
        }
        Http.requireSuccess(response);

        JsonObject json = Json.object(Json.parse(new String(response.body())), "SKIN");
        String url = json.getString("url", "");
        if (url.isBlank()) {
            return null;
        }
        HttpResponse<byte[]> image = get(url);
        Http.requireSuccess(image);
        boolean slim = "slim".equalsIgnoreCase(Json.object(json, "metadata").getString("model"));
        return new PlayerSkin(decode(image.body()), slim);
    }

    private static HttpResponse<byte[]> get(String url) throws IOException, InterruptedException {
        HttpRequest request = Http.request(url, TIMEOUT_SECONDS).version(HttpClient.Version.HTTP_1_1).build();
        return Http.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private static BufferedImage decode(byte[] png) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (!PlayerSkin.isSkin(image)) {
            throw new IOException("This is not a skin.");
        }
        return PlayerSkin.modernize(image);
    }

    private static PlayerSkin readSaved(OfflineProfile profile) {
        Path file = file(profile);
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            JsonObject json = Json.read(file);
            String png = Strings.first(json.getString("skinPng"));
            return new PlayerSkin(decode(Base64.getDecoder().decode(png)), json.getBoolean("slim", false));
        } catch (IOException | IllegalArgumentException exception) {
            LauncherLog.error("Unable to read a saved Ely.by skin.", exception);
            return null;
        }
    }

    private static void save(OfflineProfile profile, PlayerSkin skin) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(skin.image(), "png", png);
        JsonObject json = new JsonObject();
        json.put("version", CACHE_VERSION);
        json.put("skinPng", Base64.getEncoder().encodeToString(png.toByteArray()));
        json.put("slim", skin.slim());
        Json.write(file(profile), json);
    }

    private static Path file(OfflineProfile profile) {
        return LauncherPaths.elyBySkinsDirectory().resolve(profile.id() + ".json");
    }
}
