package net.litelauncher.backend.auth;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.platform.Desktop;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Everything about the players: saved profiles, signing in, skins and capes of Microsoft accounts. */
public final class AuthService {

    private final OfflineProfileStore offlineProfiles = new OfflineProfileStore();
    private final MicrosoftProfileStore microsoftProfiles = new MicrosoftProfileStore();
    private final MicrosoftClient microsoft = new MicrosoftClient();
    private final MicrosoftSessions sessions = new MicrosoftSessions(microsoft);
    private final MinecraftProfileClient minecraft = new MinecraftProfileClient();
    private final SignInPages pages;
    private final SignInServer signInServer;

    @FunctionalInterface
    private interface ProfileRequest {
        MicrosoftProfile send(String token, MicrosoftProfile previous) throws IOException, InterruptedException;
    }

    public AuthService(SignInPages pages) {
        this.pages = pages;
        this.signInServer = new SignInServer(pages);
    }

    public List<Profile> loadProfiles() {
        List<Profile> profiles = new ArrayList<>(offlineProfiles.read());
        for (MicrosoftSession session : sessions.store().readAll().values()) {
            profiles.add(microsoftProfiles.read(session.uuid()));
        }
        return profiles;
    }

    /** Microsoft profiles are saved on their own, as soon as they change. */
    public void saveOfflineProfiles(List<Profile> profiles) {
        offlineProfiles.write(profiles.stream()
                .filter(OfflineProfile.class::isInstance)
                .map(OfflineProfile.class::cast)
                .toList());
    }

    /** Returns false when the account is busy and must stay for now. */
    public boolean delete(MicrosoftProfile profile) {
        try (AccountLock lock = AccountLock.tryAcquire(profile)) {
            if (lock == null) {
                return false;
            }
            sessions.store().remove(profile.id());
            microsoftProfiles.delete(profile.uuid());
            return true;
        } catch (IOException exception) {
            LauncherLog.error("Unable to delete a Microsoft profile.", exception);
            return false;
        }
    }

    /** Must be called before {@link #signIn}. */
    public void openSignIn() throws IOException {
        signInServer.open();
    }

    /** Also cancels a sign-in that is still going on. */
    public void closeSignIn() {
        signInServer.close();
    }

    /** Opens the browser and waits for the user to finish there. */
    public MicrosoftProfile signIn() throws IOException, InterruptedException {
        SignInAttempt attempt = signInServer.begin();
        String page = null;
        try {
            Desktop.open(attempt.signInPage());
            MicrosoftSession session = microsoft.signIn(attempt.waitForCode(), attempt);
            MicrosoftProfile profile = minecraft.fetchLicensed(session.minecraftToken());
            try (AccountLock _ = AccountLock.acquire(profile)) {
                sessions.store().save(session.withUuid(profile.uuid()));
                microsoftProfiles.save(profile);
            }
            page = pages.successHtml(profile);
            return profile;
        } catch (NoLicenseException exception) {
            page = pages.noLicenseHtml();
            throw exception;
        } finally {
            attempt.showPage(page != null ? page : pages.errorHtml());
            signInServer.finish(attempt);
        }
    }

    public MicrosoftProfile refresh(MicrosoftProfile profile) throws IOException, InterruptedException {
        return update(profile, minecraft::fetch);
    }

    public MicrosoftProfile uploadSkin(MicrosoftProfile profile, byte[] png, boolean slim)
            throws IOException, InterruptedException {
        return update(profile, (token, previous) -> minecraft.uploadSkin(token, png, slim, previous));
    }

    /** @param capeId null to take the cape off */
    public MicrosoftProfile setCape(MicrosoftProfile profile, String capeId) throws IOException, InterruptedException {
        return update(profile, (token, previous) -> minecraft.setCape(token, capeId, previous));
    }

    /** The account is locked only while tokens change, so that slow pictures do not delay a launch. */
    private MicrosoftProfile update(MicrosoftProfile profile, ProfileRequest request)
            throws IOException, InterruptedException {
        String token;
        try (AccountLock lock = AccountLock.acquire(profile)) {
            token = sessions.getFresh(profile, lock).minecraftToken();
        }

        MicrosoftProfile previous = microsoftProfiles.read(profile.uuid());
        MicrosoftProfile updated;
        try {
            updated = request.send(token, previous);
        } catch (ServiceException exception) {
            if (!exception.isTokenRejected()) {
                throw exception;
            }
            updated = request.send(replaceRejected(profile, token, exception), previous);
        }

        try (AccountLock _ = AccountLock.acquire(profile)) {
            sessions.get(profile); // Fails if the account was deleted in the meantime.
            microsoftProfiles.save(updated);
        }
        return updated;
    }

    private String replaceRejected(MicrosoftProfile profile, String token, ServiceException reason)
            throws IOException, InterruptedException {
        try (AccountLock lock = AccountLock.acquire(profile)) {
            MicrosoftSession session = sessions.replaceRejected(profile, token, lock);
            if (session == null) {
                throw reason;
            }
            return session.minecraftToken();
        }
    }

    /**
     * Called from time to time, so that a launch usually finds a fresh token and does not have to wait
     * for the network. Does nothing when the account is busy.
     */
    public void keepSessionFresh(MicrosoftProfile profile) throws InterruptedException {
        try (AccountLock lock = AccountLock.tryAcquire(profile)) {
            if (lock != null) {
                sessions.getFresh(profile, lock);
            }
        } catch (IOException exception) {
            LauncherLog.error("Unable to renew the Microsoft session in the background.", exception);
        }
    }

    /** The session must be closed when the launch is over, successfully or not. */
    public LaunchSession prepareLaunch(Profile profile) {
        return LaunchSession.open(profile, sessions);
    }
}
