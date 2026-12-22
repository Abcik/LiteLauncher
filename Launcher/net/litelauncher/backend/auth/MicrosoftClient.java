package net.litelauncher.backend.auth;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import net.litelauncher.backend.common.Json;
import net.litelauncher.backend.common.Strings;

import java.io.IOException;
import java.net.http.HttpRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gets a Minecraft token for a Microsoft account. The way there is long: the Microsoft token is
 * exchanged for an Xbox one, that one for an XSTS one, and only then for a Minecraft token.
 */
final class MicrosoftClient {

    private static final String XBOX_URL = "https://user.auth.xboxlive.com/user/authenticate";
    private static final String XSTS_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
    private static final String MINECRAFT_URL = "https://api.minecraftservices.com/authentication/login_with_xbox";

    /** Errors after which the refresh token is of no use. */
    private static final Set<String> SESSION_ERRORS =
            Set.of("invalid_grant", "interaction_required", "login_required", "consent_required");

    /** The account has never been used with Xbox, which nobody can buy Minecraft without. */
    private static final String NO_XBOX_PROFILE = "2148916233";

    @FunctionalInterface
    interface SessionSaver {
        void save(MicrosoftSession session) throws IOException;
    }

    private record MicrosoftTokens(String accessToken, String refreshToken) {
    }

    private record XboxToken(String token, String userHash, String xuid) {
    }

    /** Finishes a sign-in. The session has no player yet. */
    MicrosoftSession signIn(String code, SignInAttempt attempt) throws IOException, InterruptedException {
        MicrosoftTokens tokens = requestTokens(Map.of(
                "client_id", MicrosoftOAuth.CLIENT_ID,
                "grant_type", "authorization_code",
                "code", code,
                "code_verifier", attempt.codeVerifier(),
                "redirect_uri", attempt.redirectUri(),
                "scope", MicrosoftOAuth.SCOPE
        ));
        if (tokens.refreshToken() == null) {
            throw new IOException("Microsoft did not return a refresh token.");
        }
        MicrosoftSession session = new MicrosoftSession(MicrosoftOAuth.CLIENT_ID, attempt.redirectUri(), "",
                tokens.refreshToken(), null, null, "");
        try {
            return withMinecraftToken(session, tokens.accessToken());
        } catch (ServiceException exception) {
            if (exception.error().equals(NO_XBOX_PROFILE)) {
                throw new NoLicenseException("This Microsoft account has no Xbox profile.", exception);
            }
            throw exception;
        }
    }

    /** Gets a new Minecraft token without the user. */
    MicrosoftSession renew(MicrosoftSession session, SessionSaver saver) throws IOException, InterruptedException {
        MicrosoftTokens tokens;
        try {
            tokens = requestTokens(Map.of(
                    "client_id", MicrosoftOAuth.CLIENT_ID,
                    "grant_type", "refresh_token",
                    "refresh_token", session.refreshToken(),
                    "redirect_uri", session.redirectUri(),
                    "scope", MicrosoftOAuth.SCOPE
            ));
        } catch (ServiceException exception) {
            if (SESSION_ERRORS.contains(exception.error())) {
                throw new SessionExpiredException("Microsoft rejected the saved session.", exception);
            }
            throw exception;
        }

        // The old refresh token may already be dead, so save the new one before anything else can fail.
        if (tokens.refreshToken() != null) {
            session = session.withRefreshToken(tokens.refreshToken());
            saver.save(session);
        }
        session = withMinecraftToken(session, tokens.accessToken());
        saver.save(session);
        return session;
    }

    private static MicrosoftTokens requestTokens(Map<String, String> form) throws IOException, InterruptedException {
        JsonObject json = ServiceClient.send(ServiceClient.request(MicrosoftOAuth.TOKEN_URL)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(MicrosoftOAuth.encodeQuery(form))));
        return new MicrosoftTokens(required(json, "access_token"), Strings.textOrNull(json.getString("refresh_token")));
    }

    private static MicrosoftSession withMinecraftToken(MicrosoftSession session, String microsoftToken)
            throws IOException, InterruptedException {
        XboxToken xsts = requestXstsToken(requestXboxToken(microsoftToken).token());
        JsonObject request = new JsonObject();
        request.put("identityToken", "XBL3.0 x=" + xsts.userHash() + ";" + xsts.token());

        JsonObject json = ServiceClient.post(MINECRAFT_URL, request);
        int lifetimeSeconds = json.getInt("expires_in", 86400);
        return session.withMinecraftToken(required(json, "access_token"),
                Instant.now().plusSeconds(lifetimeSeconds), Strings.first(xsts.xuid(), session.xuid()));
    }

    private static XboxToken requestXboxToken(String microsoftToken) throws IOException, InterruptedException {
        return requestXboxToken(XBOX_URL, "http://auth.xboxlive.com", Map.of(
                "AuthMethod", "RPS",
                "SiteName", "user.auth.xboxlive.com",
                "RpsTicket", "d=" + microsoftToken
        ));
    }

    private static XboxToken requestXstsToken(String xboxToken) throws IOException, InterruptedException {
        return requestXboxToken(XSTS_URL, "rp://api.minecraftservices.com/", Map.of(
                "SandboxId", "RETAIL",
                "UserTokens", new JsonArray(List.of(xboxToken))
        ));
    }

    private static XboxToken requestXboxToken(String url, String relyingParty, Map<String, Object> properties)
            throws IOException, InterruptedException {
        JsonObject request = new JsonObject();
        request.put("RelyingParty", relyingParty);
        request.put("TokenType", "JWT");
        request.put("Properties", new JsonObject(new LinkedHashMap<>(properties)));

        JsonObject json = ServiceClient.send(ServiceClient.request(url)
                .header("Content-Type", "application/json")
                .header("x-xbl-contract-version", "1")
                .POST(ServiceClient.body(request)));
        List<JsonObject> claims = Json.objects(Json.object(json, "DisplayClaims").getArray("xui"));
        JsonObject user = claims.isEmpty() ? new JsonObject() : claims.getFirst();
        return new XboxToken(required(json, "Token"), required(user, "uhs"),
                Strings.first(user.getString("xid"), user.getString("xuid")));
    }

    private static String required(JsonObject json, String key) throws IOException {
        String value = json.getString(key, "");
        if (value.isBlank()) {
            throw new IOException("The answer of an account service has no " + key + ".");
        }
        return value;
    }
}
