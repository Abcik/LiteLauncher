package net.litelauncher.app;

import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.Messages;
import net.litelauncher.backend.auth.AuthService;
import net.litelauncher.backend.auth.ElyBySkins;
import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.OfflineProfile;
import net.litelauncher.backend.auth.PlayerSkin;
import net.litelauncher.backend.auth.Profile;
import net.litelauncher.backend.auth.SessionExpiredException;
import net.litelauncher.i18n.I18n;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** The list of accounts and the selected one. */
public final class ProfileController {

    private static final int SESSION_CHECK_MILLIS = 10 * 60 * 1000;

    private final AuthService auth;
    private final ElyBySkins elyBySkins;
    private final Settings settings;
    private final EventBus events;

    /** Accounts that are being updated right now. */
    private final Set<String> refreshing = new HashSet<>();
    private List<Profile> profiles;

    @FunctionalInterface
    private interface Update {
        MicrosoftProfile run() throws IOException, InterruptedException;
    }

    ProfileController(AuthService auth, ElyBySkins elyBySkins, Settings settings, EventBus events) {
        this.auth = auth;
        this.elyBySkins = elyBySkins;
        this.settings = settings;
        this.events = events;
        this.profiles = List.copyOf(auth.loadProfiles());
        if (selected() == null && !profiles.isEmpty()) {
            settings.setSelectedProfileId(profiles.getFirst().id());
        }
    }

    void start() {
        elyBySkins.retain(profiles);
        refresh(selected());
        new Timer(SESSION_CHECK_MILLIS, _ -> keepSessionFresh()).start();
    }

    /** Costs nothing while the token is fresh, and later the game starts without waiting for a new one. */
    private void keepSessionFresh() {
        if (selected() instanceof MicrosoftProfile profile) {
            Background.run("session-check", () -> auth.keepSessionFresh(profile));
        }
    }

    public List<Profile> all() {
        return profiles;
    }

    /** Null when there are no profiles. */
    public Profile selected() {
        return find(settings.selectedProfileId());
    }

    public boolean isSelected(Profile profile) {
        return profile.id().equals(settings.selectedProfileId());
    }

    /** Null when the profile does not exist anymore. */
    public Profile find(String id) {
        for (Profile profile : profiles) {
            if (profile.id().equals(id)) {
                return profile;
            }
        }
        return null;
    }

    public void select(Profile profile) {
        if (isSelected(profile)) {
            return;
        }
        settings.setSelectedProfileId(profile.id());
        events.emit(LauncherEvent.PROFILES_CHANGED);
        refresh(profile);
    }

    /** Signing in to a known account again replaces it. */
    public void add(Profile profile) {
        List<Profile> updated = new ArrayList<>(profiles);
        int index = updated.indexOf(find(profile.id()));
        if (index >= 0) {
            updated.set(index, profile);
        } else {
            updated.add(profile);
        }
        settings.setSelectedProfileId(profile.id());
        setProfiles(updated);
        refresh(profile);
    }

    public void delete(Profile profile) {
        if (profile instanceof MicrosoftProfile microsoft && !auth.delete(microsoft)) {
            return;
        }
        int index = profiles.indexOf(profile);
        List<Profile> updated = new ArrayList<>(profiles);
        updated.remove(profile);

        boolean wasSelected = isSelected(profile);
        if (wasSelected) {
            Profile neighbour = updated.isEmpty() ? null : updated.get(Math.min(index, updated.size() - 1));
            settings.setSelectedProfileId(neighbour == null ? null : neighbour.id());
        }
        setProfiles(updated);
        elyBySkins.retain(profiles);
        if (wasSelected) {
            refresh(selected());
        }
    }

    private void replace(Profile profile) {
        int index = profiles.indexOf(find(profile.id()));
        if (index >= 0 && !profiles.get(index).equals(profile)) {
            List<Profile> updated = new ArrayList<>(profiles);
            updated.set(index, profile);
            setProfiles(updated);
        }
    }

    private void setProfiles(List<Profile> updated) {
        profiles = List.copyOf(updated);
        auth.saveOfflineProfiles(profiles);
        events.emit(LauncherEvent.PROFILES_CHANGED);
    }

    /** Null when the player has no skin at Ely.by or does not use it. */
    public PlayerSkin elyBySkin(OfflineProfile profile) {
        return elyBySkins.get(profile);
    }

    public void setElyBy(OfflineProfile profile, boolean enabled) {
        OfflineProfile updated = new OfflineProfile(profile.username(), enabled);
        replace(updated);
        refreshSkin(updated);
    }

    /** Must be called before {@link #signIn}. */
    public void openSignIn() throws IOException {
        auth.openSignIn();
    }

    public void closeSignIn() {
        auth.closeSignIn();
    }

    public void signIn(Consumer<String> onError) {
        Background.run("sign-in", () -> {
            try {
                MicrosoftProfile profile = auth.signIn();
                SwingUtilities.invokeLater(() -> add(profile));
            } catch (IOException | RuntimeException exception) {
                LauncherLog.error("Microsoft sign-in failed.", exception);
                SwingUtilities.invokeLater(() -> onError.accept(I18n.text(Messages.SIGN_IN_ERROR)));
            }
        });
    }

    public void uploadSkin(MicrosoftProfile profile, byte[] png, boolean slim,
                           Consumer<String> onError, Runnable onFinish) {
        update(() -> auth.uploadSkin(profile, png, slim), Messages.SKIN_ERROR, onError, onFinish);
    }

    /** @param capeId null to take the cape off */
    public void setCape(MicrosoftProfile profile, String capeId, Consumer<String> onError, Runnable onFinish) {
        update(() -> auth.setCape(profile, capeId), Messages.CAPE_ERROR, onError, onFinish);
    }

    private void update(Update update, String errorKey, Consumer<String> onError, Runnable onFinish) {
        Background.run("profile-update", () -> {
            try {
                MicrosoftProfile updated = update.run();
                SwingUtilities.invokeLater(() -> replace(updated));
            } catch (IOException | RuntimeException exception) {
                LauncherLog.error("Unable to update the Minecraft profile.", exception);
                String key = exception instanceof SessionExpiredException ? Messages.SIGN_IN_ERROR : errorKey;
                SwingUtilities.invokeLater(() -> onError.accept(I18n.text(key)));
            }
        }, onFinish);
    }

    /** Loads the current name, skin and capes from the network. */
    private void refresh(Profile profile) {
        switch (profile) {
            case MicrosoftProfile microsoft -> refreshMicrosoft(microsoft);
            case OfflineProfile offline -> refreshSkin(offline);
            case null -> {
            }
        }
    }

    private void refreshMicrosoft(MicrosoftProfile profile) {
        if (!refreshing.add(profile.id())) {
            return;
        }
        Background.run("profile-refresh", () -> {
            try {
                MicrosoftProfile updated = auth.refresh(profile);
                SwingUtilities.invokeLater(() -> replace(updated));
            } catch (IOException exception) {
                LauncherLog.error("Unable to refresh the Microsoft profile.", exception);
            }
        }, () -> refreshing.remove(profile.id()));
    }

    public void refreshSkin(OfflineProfile profile) {
        if (!profile.elyBy() || !refreshing.add(profile.id())) {
            return;
        }
        Background.run("skin-refresh", () -> elyBySkins.refresh(profile), () -> {
            refreshing.remove(profile.id());
            events.emit(LauncherEvent.PROFILE_SKIN_CHANGED);
        });
    }
}
