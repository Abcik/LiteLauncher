package net.litelauncher.backend.auth;

import net.litelauncher.backend.LauncherLog;

import java.io.IOException;
import java.time.Duration;

/** Keeps tokens of Microsoft accounts fresh. */
final class MicrosoftSessions {

    /** A token must live at least this long to be worth using. */
    static final Duration MIN_LIFETIME = Duration.ofMinutes(5);
    /**
     * Minecraft tokens live about a day and the game cannot renew its own one, so a new game gets a
     * token with at least this much life left. Renewing only below this keeps login_with_xbox calls
     * to about one per day: that endpoint answers 429 when it is called on every launch.
     */
    private static final Duration GAME_LIFETIME = Duration.ofHours(6);

    private final MicrosoftSessionStore store = new MicrosoftSessionStore();
    private final MicrosoftClient client;

    MicrosoftSessions(MicrosoftClient client) {
        this.client = client;
    }

    MicrosoftSessionStore store() {
        return store;
    }

    MicrosoftSession get(MicrosoftProfile profile) throws SessionExpiredException {
        MicrosoftSession session = store.read(profile.id());
        if (session == null) {
            throw new SessionExpiredException("There is no saved session of " + profile.username());
        }
        return session;
    }

    /**
     * Without a network an old token is returned while it is still usable.
     *
     * @param lock of this profile
     */
    MicrosoftSession getFresh(MicrosoftProfile profile, AccountLock lock) throws IOException, InterruptedException {
        MicrosoftSession session = get(profile);
        if (session.isValidFor(GAME_LIFETIME)) {
            return session;
        }
        if (lock.isGameRunning()) {
            if (session.isValidFor(MIN_LIFETIME)) {
                return session;
            }
            throw new IOException("The token cannot be renewed while a game is using it.");
        }
        try {
            return client.renew(session, store::save);
        } catch (SessionExpiredException exception) {
            store.save(session.withoutMinecraftToken());
            throw exception;
        } catch (IOException exception) {
            if (!session.isValidFor(MIN_LIFETIME)) {
                throw exception;
            }
            LauncherLog.error("Unable to renew the Microsoft session, the current token is still valid.", exception);
            return get(profile);
        }
    }

    /**
     * Replaces a token Minecraft does not accept, unless someone has already done it.
     *
     * @param lock of this profile
     * @return null when it cannot be replaced now, because a game is using the account
     */
    MicrosoftSession replaceRejected(MicrosoftProfile profile, String rejectedToken, AccountLock lock)
            throws IOException, InterruptedException {
        MicrosoftSession session = get(profile);
        if (rejectedToken.equals(session.minecraftToken())) {
            session = session.withoutMinecraftToken();
            store.save(session);
        }
        if (session.isValidFor(MIN_LIFETIME)) {
            return session;
        }
        return lock.isGameRunning() ? null : client.renew(session, store::save);
    }
}
