package net.litelauncher.backend.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * A player without an account.
 *
 * @param elyBy take the skin from Ely.by
 */
public record OfflineProfile(String username, boolean elyBy) implements Profile {

    private static final String DEFAULT_USERNAME = "Player";

    public OfflineProfile {
        if (!username.chars().allMatch(OfflineProfile::isUsernameCharacter)) {
            username = DEFAULT_USERNAME;
        }
    }

    public static boolean isUsernameCharacter(int c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
    }

    /** The same UUID a server in offline mode gives to this name. */
    @Override
    public String id() {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
