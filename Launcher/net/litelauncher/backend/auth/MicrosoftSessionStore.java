package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.backend.platform.MachineId;
import net.litelauncher.common.AppInfo;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Saved tokens of Microsoft accounts. The file is encrypted with a key made of the machine's id, so
 * a copy of it is useless on another computer.
 */
final class MicrosoftSessionStore {

    private static final int VERSION = 2;
    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int TAG_BITS = 128;
    private static final int IV_BYTES = 12;

    private SecretKeySpec key;

    /** Sessions by profile id. */
    synchronized Map<String, MicrosoftSession> readAll() {
        Map<String, MicrosoftSession> sessions = new LinkedHashMap<>();
        Path file = LauncherPaths.microsoftSessionsFile();
        if (!Files.isRegularFile(file)) {
            return sessions;
        }
        try {
            JsonObject content = Json.parse(decrypt(Json.read(file)));
            for (JsonObject json : Json.objects(content.getArray("entries"))) {
                MicrosoftSession session = parse(json);
                if (session != null) {
                    sessions.put(MicrosoftProfile.id(session.uuid()), session);
                }
            }
        } catch (IOException | GeneralSecurityException | IllegalArgumentException exception) {
            LauncherLog.error("Unable to read Microsoft sessions.", exception);
        }
        return sessions;
    }

    /** Returns null when there is no such account. */
    MicrosoftSession read(String profileId) {
        return readAll().get(profileId);
    }

    synchronized void save(MicrosoftSession session) throws IOException {
        Map<String, MicrosoftSession> sessions = readAll();
        sessions.put(MicrosoftProfile.id(session.uuid()), session);
        write(sessions);
    }

    synchronized void remove(String profileId) throws IOException {
        Map<String, MicrosoftSession> sessions = readAll();
        if (sessions.remove(profileId) != null) {
            write(sessions);
        }
    }

    private void write(Map<String, MicrosoftSession> sessions) throws IOException {
        JsonArray entries = new JsonArray();
        sessions.forEach((profileId, session) -> entries.add(toJson(profileId, session)));
        JsonObject content = new JsonObject();
        content.put("entries", entries);
        try {
            Json.write(LauncherPaths.microsoftSessionsFile(), encrypt(Json.compact(content)));
        } catch (GeneralSecurityException exception) {
            throw new IOException("Unable to encrypt Microsoft sessions.", exception);
        }
    }

    /** Returns null for an entry without the necessary fields. */
    private static MicrosoftSession parse(JsonObject json) {
        String clientId = Strings.textOrNull(json.getString("clientId"));
        String uuid = Strings.textOrNull(json.getString("profileId"));
        String refreshToken = Strings.textOrNull(json.getString("microsoftRefreshToken"));
        if (clientId == null || uuid == null || refreshToken == null) {
            return null;
        }
        String redirectUri = Strings.first(json.getString("redirectUri"),
                "http://localhost" + MicrosoftOAuth.REDIRECT_PATH);
        return new MicrosoftSession(clientId, redirectUri, uuid, refreshToken,
                Strings.textOrNull(json.getString("minecraftAccessToken")),
                parseTime(json.getString("minecraftAccessTokenExpiresAt", "")),
                json.getString("xuid", ""));
    }

    private static Instant parseTime(String time) {
        try {
            return time.isEmpty() ? null : Instant.parse(time);
        } catch (DateTimeException _) {
            return null;
        }
    }

    private static JsonObject toJson(String profileId, MicrosoftSession session) {
        Instant expiresAt = session.minecraftTokenExpiresAt();
        JsonObject json = new JsonObject();
        json.put("accountId", profileId);
        json.put("clientId", session.clientId());
        json.put("redirectUri", session.redirectUri());
        json.put("profileId", session.uuid());
        json.put("minecraftAccessToken", session.minecraftToken());
        json.put("minecraftAccessTokenExpiresAt", expiresAt == null ? null : expiresAt.toString());
        json.put("microsoftRefreshToken", session.refreshToken());
        json.put("xuid", session.xuid());
        json.put("savedAt", Instant.now().toString());
        return json;
    }

    private JsonObject encrypt(String text) throws GeneralSecurityException {
        byte[] iv = new byte[IV_BYTES];
        new SecureRandom().nextBytes(iv);
        Cipher cipher = Cipher.getInstance(CIPHER);
        cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
        byte[] encrypted = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));

        JsonObject json = new JsonObject();
        json.put("version", VERSION);
        json.put("cipher", CIPHER);
        json.put("iv", Base64.getEncoder().encodeToString(iv));
        json.put("payload", Base64.getEncoder().encodeToString(encrypted));
        json.put("savedAt", Instant.now().toString());
        return json;
    }

    private String decrypt(JsonObject json) throws IOException, GeneralSecurityException {
        if (json.getInt("version", 0) != VERSION) {
            throw new IOException("Unknown format of Microsoft sessions.");
        }
        byte[] iv = Base64.getDecoder().decode(json.getString("iv", ""));
        byte[] encrypted = Base64.getDecoder().decode(json.getString("payload", ""));
        Cipher cipher = Cipher.getInstance(CIPHER);
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private SecretKeySpec key() throws GeneralSecurityException {
        if (key == null) {
            String machineId = MachineId.read();
            if (machineId == null) {
                throw new GeneralSecurityException("This system has no machine id to make a key of.");
            }
            String text = AppInfo.NAME + "\0" + MicrosoftOAuth.CLIENT_ID + "\0" + machineId;
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            key = new SecretKeySpec(digest, "AES");
        }
        return key;
    }
}
