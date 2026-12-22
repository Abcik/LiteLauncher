package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.LauncherEvent;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.Links;
import net.litelauncher.backend.Messages;
import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.OfflineProfile;
import net.litelauncher.backend.auth.Profile;
import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Button;
import net.litelauncher.frontend.widget.InputField;
import net.litelauncher.frontend.widget.ListRow;
import net.litelauncher.frontend.widget.ListView;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Panel;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.TextButton;
import net.litelauncher.frontend.widget.Widget;
import net.litelauncher.frontend.widget.WidgetGroup;
import net.litelauncher.i18n.I18n;

import java.io.IOException;

final class ProfilesPopup extends Popup {

    private static final int ROW_HEIGHT = 30;
    private static final int MIN_USERNAME_LENGTH = 3;
    private static final int MAX_USERNAME_LENGTH = 16;

    private final MainScene main;
    private final Launcher launcher;
    private final InputField username;
    private boolean signingIn;

    ProfilesPopup(MainScene main, Launcher launcher) {
        super(main, "profiles");
        this.main = main;
        this.launcher = launcher;

        add(new ListView<>(main, 130, 88, 184, 151, ROW_HEIGHT, launcher.profiles()::all, Row::new));
        addEmptyMessage();

        add(new Panel(130, 243, 180, 48));
        add(new Panel(135, 248, 170, 16));
        add(new EnterArrow());

        // The button does what the field needs, so the field is added later to get a click first.
        Button signIn = add(TextButton.accent(main, 135, 268, 170, 18, this::buttonTitle, this::onButton));
        username = add(new InputField(main, 139, 250, 162, MAX_USERNAME_LENGTH, Align.LEFT,
                () -> I18n.text("profiles.offlineUsername")));
        username.setFilter(OfflineProfile::isUsernameCharacter);
        username.setOnEnter(this::addOffline);
        signIn.setEnabledWhen(() -> !signingIn && (!isTyping() || isUsernameReady()));
        add(new Text(268, 249, 28, "profiles.enter").align(Align.RIGHT).color(Palette.OUTLINE));
    }

    private void addEmptyMessage() {
        WidgetGroup message = add(new WidgetGroup());
        message.setVisibleWhen(() -> launcher.profiles().all().isEmpty());
        message.add(new Text(151, 141, 138, "profiles.emptyAccount").align(Align.CENTER).color(Palette.TITLE));
        message.add(new Button(main, 151, 160, 138, 18, Painters::accent, () -> Links.open(Links.BUY_MINECRAFT)));
        message.add(new Text(152, 163, 138, "profiles.buyMinecraft")
                .align(Align.CENTER).color(Palette.ACCENT_TITLE));
    }

    /** Then the button adds an offline profile instead of signing in. */
    private boolean isTyping() {
        return username.isActive() || !username.value().isBlank();
    }

    private boolean isUsernameReady() {
        return username.value().strip().length() >= MIN_USERNAME_LENGTH;
    }

    private String buttonTitle() {
        return I18n.text(isTyping() ? "profiles.addOfflineAccount" : "profiles.microsoftSignIn");
    }

    private void onButton() {
        if (isTyping()) {
            addOffline();
        } else {
            signingIn = true;
            launcher.profiles().signIn(this::showError);
        }
    }

    private void addOffline() {
        if (isUsernameReady()) {
            OfflineProfile profile = new OfflineProfile(username.value().strip(), false);
            username.clear();
            username.reset();
            launcher.profiles().add(profile);
        }
    }

    private void showError(String message) {
        if (main.isOpen(this)) {
            main.showError(message);
        }
    }

    @Override
    public void onOpen() {
        signingIn = false;
        try {
            launcher.profiles().openSignIn();
        } catch (IOException exception) {
            LauncherLog.error("Unable to prepare Microsoft sign-in.", exception);
            showError(I18n.text(Messages.SIGN_IN_ERROR));
        }
    }

    @Override
    public void onClose() {
        launcher.profiles().closeSignIn();
    }

    @Override
    public void onEvent(LauncherEvent event) {
        if (event == LauncherEvent.PROFILES_CHANGED) {
            signingIn = false;
        }
    }

    private final class Row extends ListRow<Profile> {

        private final Text name = add(new Text(5, 2, 0, () -> item().username()).color(Palette.TITLE));
        private final Text type = add(new Text(5, 15, 0, () -> describe(item())));
        private final Button appearanceButton =
                add(new Button(main, 0, 5, 5, 5, Painters.icon(Icon.MENU), () -> main.openAppearance(item())));
        private final Button deleteButton =
                add(new Button(main, 0, 5, 5, 5, Painters::delete, () -> launcher.profiles().delete(item())));

        Row() {
            super(main, ROW_HEIGHT);
        }

        @Override
        protected void layout(Profile profile, int width) {
            name.setWidth(width - 20);
            type.setWidth(width - 20);
            appearanceButton.setX(width - 20);
            deleteButton.setX(width - 11);
        }

        @Override
        protected boolean isEnabled(Profile profile) {
            return !launcher.profiles().isSelected(profile);
        }

        @Override
        protected void onClick(Profile profile) {
            launcher.profiles().select(profile);
        }
    }

    private static String describe(Profile profile) {
        return I18n.text(profile instanceof MicrosoftProfile
                ? "profiles.microsoftAccount" : "profiles.offlineAccount");
    }

    private static final class EnterArrow extends Widget {

        @Override
        public void render(PixelGraphics graphics) {
            Icon.ENTER.draw(graphics, 294, 254, Palette.OUTLINE.color());
        }
    }
}
