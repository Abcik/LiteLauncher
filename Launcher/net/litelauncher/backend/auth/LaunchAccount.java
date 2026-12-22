package net.litelauncher.backend.auth;

/**
 * What the game is told about the player.
 *
 * @param uuid     without dashes
 * @param isOnline signed in to a Microsoft account
 */
public record LaunchAccount(String uuid, String username, String accessToken, String xuid, boolean isOnline) {

    static LaunchAccount online(MicrosoftProfile profile, MicrosoftSession session) {
        return new LaunchAccount(plainUuid(profile), profile.username(),
                session.minecraftToken(), session.xuid(), true);
    }

    /** Enough for single player and for servers that do not check accounts. */
    static LaunchAccount offline(Profile profile) {
        String uuid = plainUuid(profile);
        return new LaunchAccount(uuid, profile.username(), "offline-" + uuid, "", false);
    }

    private static String plainUuid(Profile profile) {
        String uuid = switch (profile) {
            case MicrosoftProfile microsoft -> microsoft.uuid();
            case OfflineProfile offline -> offline.id();
        };
        return uuid.replace("-", "");
    }

    public String userType() {
        return isOnline ? "msa" : "legacy";
    }

    /** The way versions before 1.6 take the token. */
    public String legacySession() {
        return isOnline ? "token:" + accessToken + ":" + uuid : accessToken;
    }
}
