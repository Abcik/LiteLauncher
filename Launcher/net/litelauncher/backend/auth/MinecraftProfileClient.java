package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Http;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** The player's name, skin and capes at Mojang. */
final class MinecraftProfileClient {

    private static final String OWNERSHIP_URL = "https://api.minecraftservices.com/entitlements/mcstore";
    private static final String PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile";
    private static final String SKINS_URL = PROFILE_URL + "/skins";
    private static final String ACTIVE_CAPE_URL = PROFILE_URL + "/capes/active";
    private static final int IMAGE_TIMEOUT_SECONDS = 15;

    /** Gets the player of an account that has just signed in, if it owns the game. */
    MicrosoftProfile fetchLicensed(String token) throws IOException, InterruptedException {
        JsonObject json = ServiceClient.send(ServiceClient.request(OWNERSHIP_URL, token));
        List<JsonObject> products = Json.objects(json.getArray("items"));
        if (products.isEmpty()) {
            throw new NoLicenseException("This Microsoft account does not own Minecraft.");
        }
        try {
            return fetch(token, null);
        } catch (ServiceException exception) {
            // The products may also be of Bedrock Edition only, and then there is no player.
            if (exception.isNotFound() && products.stream().noneMatch(MinecraftProfileClient::isJavaEdition)) {
                throw new NoLicenseException("This Microsoft account does not own Java Edition.", exception);
            }
            throw exception;
        }
    }

    private static boolean isJavaEdition(JsonObject product) {
        String name = product.getString("name", "");
        return name.equals("product_minecraft") || name.equals("game_minecraft");
    }

    /** @param previous what is already known, null when nothing is */
    MicrosoftProfile fetch(String token, MicrosoftProfile previous) throws IOException, InterruptedException {
        return parse(ServiceClient.send(ServiceClient.request(PROFILE_URL, token)), previous);
    }

    MicrosoftProfile uploadSkin(String token, byte[] png, boolean slim, MicrosoftProfile previous)
            throws IOException, InterruptedException {
        String boundary = "LiteLauncherBoundary" + UUID.randomUUID();
        JsonObject answer = ServiceClient.send(ServiceClient.request(SKINS_URL, token)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(skinForm(png, slim, boundary)));

        // Shown even if the new skin cannot be downloaded back right away.
        MicrosoftProfile uploaded = new MicrosoftProfile(previous.uuid(), previous.username(),
                Base64.getEncoder().encodeToString(png), slim, previous.capes());
        return parseOrFetch(answer, token, uploaded);
    }

    /** @param capeId null to take the cape off */
    MicrosoftProfile setCape(String token, String capeId, MicrosoftProfile previous)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = ServiceClient.request(ACTIVE_CAPE_URL, token);
        if (capeId == null) {
            request.DELETE();
        } else {
            JsonObject payload = new JsonObject();
            payload.put("capeId", capeId);
            request.header("Content-Type", "application/json").PUT(ServiceClient.body(payload));
        }
        return parseOrFetch(ServiceClient.send(request), token, previous);
    }

    private MicrosoftProfile parseOrFetch(JsonObject answer, String token, MicrosoftProfile previous)
            throws IOException, InterruptedException {
        return answer.isEmpty() ? fetch(token, previous) : parse(answer, previous);
    }

    private static HttpRequest.BodyPublisher skinForm(byte[] png, boolean slim, String boundary) throws IOException {
        String head = """
                --%1$s
                Content-Disposition: form-data; name="variant"

                %2$s
                --%1$s
                Content-Disposition: form-data; name="file"; filename="skin.png"
                Content-Type: image/png

                """.formatted(boundary, slim ? "slim" : "classic").replace("\n", "\r\n");
        ByteArrayOutputStream form = new ByteArrayOutputStream();
        form.write(head.getBytes(StandardCharsets.US_ASCII));
        form.write(png);
        form.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        return HttpRequest.BodyPublishers.ofByteArray(form.toByteArray());
    }

    private static MicrosoftProfile parse(JsonObject json, MicrosoftProfile previous)
            throws IOException, InterruptedException {
        String uuid = json.getString("id", "");
        String name = json.getString("name", "");
        if (uuid.isBlank() || name.isBlank()) {
            throw new IOException("This account has no Minecraft profile yet.");
        }
        if (previous == null) {
            previous = MicrosoftProfile.unknown(uuid);
        }

        JsonObject skin = activeSkin(Json.objects(json.getArray("skins")));
        String skinUrl = skin.getString("url", "");
        String skinPng = null;
        if (!skinUrl.isBlank()) {
            skinPng = Strings.firstOrNull(fetchImage(skinUrl), previous.skinPng());
        }
        boolean slim = "SLIM".equalsIgnoreCase(skin.getString("variant"));

        List<MinecraftCape> capes = new ArrayList<>();
        for (JsonObject cape : Json.objects(json.getArray("capes"))) {
            if (Strings.hasText(cape.getString("id"))) {
                capes.add(parseCape(cape, previous));
            }
        }
        return new MicrosoftProfile(uuid, name, skinPng, slim, List.copyOf(capes));
    }

    private static JsonObject activeSkin(List<JsonObject> skins) {
        for (JsonObject skin : skins) {
            if (isActive(skin)) {
                return skin;
            }
        }
        return skins.isEmpty() ? new JsonObject() : skins.getFirst();
    }

    private static boolean isActive(JsonObject json) {
        return "ACTIVE".equalsIgnoreCase(json.getString("state"));
    }

    /** A cape never changes under the same address, so it is downloaded only once. */
    private static MinecraftCape parseCape(JsonObject json, MicrosoftProfile previous) throws InterruptedException {
        String id = json.getString("id");
        String url = Strings.textOrNull(json.getString("url"));
        MinecraftCape known = previous.findCape(id);
        String knownName = known == null ? null : known.name();
        String knownUrl = known == null ? null : known.textureUrl();
        String png = known == null ? null : known.png();
        if (url != null && (png == null || !url.equals(knownUrl))) {
            png = Strings.firstOrNull(fetchImage(url), png);
        }
        return new MinecraftCape(id,
                Strings.first(json.getString("name"), json.getString("alias"), knownName, "Cape"),
                png, isActive(json), Strings.firstOrNull(url, knownUrl));
    }

    /** Returns null on failure: a missing picture is no reason to fail the whole request. */
    private static String fetchImage(String url) throws InterruptedException {
        try {
            HttpRequest request = Http.request(url, IMAGE_TIMEOUT_SECONDS).header("Accept", "image/png").build();
            HttpResponse<byte[]> response = Http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            Http.requireSuccess(response);
            return Base64.getEncoder().encodeToString(response.body());
        } catch (IOException | IllegalArgumentException exception) {
            LauncherLog.error("Unable to download a texture.", exception);
            return null;
        }
    }
}
