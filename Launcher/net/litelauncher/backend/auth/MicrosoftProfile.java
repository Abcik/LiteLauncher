package net.litelauncher.backend.auth;

import java.util.List;

/**
 * A player with a Microsoft account, as it was seen last time.
 *
 * @param uuid    the player's UUID without dashes
 * @param skinPng the skin file in Base64, null when it is unknown
 */
public record MicrosoftProfile(String uuid, String username, String skinPng, boolean slim, List<MinecraftCape> capes)
        implements Profile {

    private static final String ID_PREFIX = "microsoft:";
    private static final String UNKNOWN_USERNAME = "Unknown";

    /** The account is known, but not the player: the saved profile has been lost. */
    static MicrosoftProfile unknown(String uuid) {
        return new MicrosoftProfile(uuid, UNKNOWN_USERNAME, null, false, List.of());
    }

    static String id(String uuid) {
        return ID_PREFIX + uuid;
    }

    @Override
    public String id() {
        return id(uuid);
    }

    /** Null when no cape is worn. */
    public MinecraftCape activeCape() {
        for (MinecraftCape cape : capes) {
            if (cape.active()) {
                return cape;
            }
        }
        return null;
    }

    /** Null when the player does not have such a cape. */
    MinecraftCape findCape(String id) {
        for (MinecraftCape cape : capes) {
            if (cape.id().equals(id)) {
                return cape;
            }
        }
        return null;
    }
}
