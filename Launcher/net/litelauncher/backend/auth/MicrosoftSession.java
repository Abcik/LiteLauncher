package net.litelauncher.backend.auth;

import java.time.Duration;
import java.time.Instant;

/**
 * Tokens of one Microsoft account.
 *
 * @param uuid           of the player
 * @param refreshToken   gets new tokens without asking the user
 * @param minecraftToken goes to the game; null when there is none
 */
record MicrosoftSession(
        String clientId,
        String redirectUri,
        String uuid,
        String refreshToken,
        String minecraftToken,
        Instant minecraftTokenExpiresAt,
        String xuid
) {

    boolean isValidFor(Duration time) {
        return minecraftToken != null
                && minecraftTokenExpiresAt != null
                && minecraftTokenExpiresAt.isAfter(Instant.now().plus(time));
    }

    MicrosoftSession withUuid(String uuid) {
        return new MicrosoftSession(clientId, redirectUri, uuid, refreshToken,
                minecraftToken, minecraftTokenExpiresAt, xuid);
    }

    MicrosoftSession withRefreshToken(String token) {
        return new MicrosoftSession(clientId, redirectUri, uuid, token,
                minecraftToken, minecraftTokenExpiresAt, xuid);
    }

    MicrosoftSession withMinecraftToken(String token, Instant expiresAt, String xuid) {
        return new MicrosoftSession(clientId, redirectUri, uuid, refreshToken, token, expiresAt, xuid);
    }

    MicrosoftSession withoutMinecraftToken() {
        return withMinecraftToken(null, null, xuid);
    }
}
