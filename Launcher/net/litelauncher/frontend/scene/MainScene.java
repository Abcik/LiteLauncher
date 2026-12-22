package net.litelauncher.frontend.scene;

import net.litelauncher.app.LaunchController;
import net.litelauncher.app.Launcher;
import net.litelauncher.app.LauncherEvent;
import net.litelauncher.backend.LauncherLog;
import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.OfflineProfile;
import net.litelauncher.backend.auth.Profile;
import net.litelauncher.backend.platform.Desktop;
import net.litelauncher.backend.platform.LauncherPaths;
import net.litelauncher.backend.version.Version;
import net.litelauncher.common.AppInfo;
import net.litelauncher.common.Theme;
import net.litelauncher.frontend.canvas.GifAnimation;
import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.canvas.Images;
import net.litelauncher.frontend.canvas.Mouse;
import net.litelauncher.frontend.canvas.PixelCanvas;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.popup.PopupLayer;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.ColorTheme;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Button;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.ProgressBar;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.WidgetGroup;
import net.litelauncher.i18n.I18n;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Everything inside the window. */
final class MainScene extends PixelCanvas {

    private static final int HEADER_HEIGHT = 36;
    private static final int HEADER_BUTTON_SIZE = 16;

    private final Launcher launcher;
    private final LauncherWindow window;
    private final Consumer<LauncherEvent> listener = this::onEvent;
    private final ProfileSkins skins;
    private final WidgetGroup widgets = new WidgetGroup();
    private final List<Button> headerButtons = new ArrayList<>();
    private final GifAnimation illustration = new GifAnimation("common/illustration.gif");

    private final PopupLayer popups = new PopupLayer(this);
    /* Created when opened for the first time, and kept, because they remember where the user scrolled. */
    private ParametersPopup parameters;
    private LanguagePopup languages;
    private ProfilesPopup profiles;
    private VersionsPopup versions;
    private ThemesPopup themes;

    MainScene(Launcher launcher, LauncherWindow window) {
        super(AppInfo.WIDTH, AppInfo.HEIGHT, launcher.settings().scale());
        this.launcher = launcher;
        this.window = window;
        this.skins = new ProfileSkins(launcher.profiles());

        addHeader();
        addLaunchControls();
        addProgress();
        launcher.events().subscribe(listener);
    }

    private void addHeader() {
        widgets.add(new Text(34, 11, 90, () -> AppInfo.NAME).color(Palette.TITLE));
        widgets.add(new Text(210, 12, 80, this::profileTitle).align(Align.RIGHT).color(Palette.TITLE));

        addHeaderButton(294, this::paintAvatar, this::openProfiles);
        addHeaderButton(314, this::paintThemeIcon, launcher.settings()::toggleTheme);
        addHeaderButton(334, Painters.icon(Icon.LANGUAGE), this::openLanguages);
        addHeaderButton(354, Painters.icon(Icon.FOLDER), this::openMinecraftFolder);
        addHeaderButton(374, Painters.icon(Icon.PARAMETERS), () -> openParameters(0));
        addHeaderButton(394, Painters.icon(Icon.MINIMIZE), this::minimize);
        addHeaderButton(414, MainScene::paintCloseIcon, window::close);
    }

    private void minimize() {
        widgets.reset(); // The mouse will not leave the button in the usual way.
        window.minimize();
    }

    private void addHeaderButton(int x, Button.Painter painter, Runnable onClick) {
        headerButtons.add(widgets.add(
                new Button(this, x, 10, HEADER_BUTTON_SIZE, HEADER_BUTTON_SIZE, painter, onClick)));
    }

    private void addLaunchControls() {
        LaunchController launch = launcher.launch();

        Button play = widgets.add(new Button(this, 150, 240, 140, 32, this::paintPlayButton, this::launchOrCancel));
        play.setEnabledWhen(() -> !launch.isButtonPaused());
        widgets.add(new Text(158, 244, 124, () -> I18n.text(launch.isLaunching() ? "main.cancel" : "main.play"))
                .align(Align.CENTER).color(Palette.ACCENT_TITLE).scale(2));

        Button version = widgets.add(
                new Button(this, 166, 278, 108, 16, Painters::element, this::openVersions));
        version.setEnabledWhen(() -> !launch.isLaunching());
        widgets.add(new Text(171, 280, 100, this::versionTitle).align(Align.CENTER));

        widgets.add(new Text(382, 310, 48, () -> AppInfo.VERSION)
                .align(Align.RIGHT).color(Palette.ELEMENT_BACKGROUND));
    }

    private void addProgress() {
        LaunchController launch = launcher.launch();
        WidgetGroup progress = widgets.add(new WidgetGroup());
        progress.setVisibleWhen(launch::isLaunching);
        progress.add(new ProgressBar(60, 314, 320, 6, launch::progress));
        progress.add(new Text(62, 299, 200, launch::action).color(Palette.TITLE));
        progress.add(new Text(262, 299, 116, launch::details).align(Align.RIGHT).color(Palette.OUTLINE));
    }

    /** Must be called when the scene is replaced with a new one. */
    public void dispose() {
        popups.close();
        launcher.events().unsubscribe(listener);
    }

    private void onEvent(LauncherEvent event) {
        switch (event) {
            case THEME_CHANGED -> window.updateBackground();
            case PROFILES_CHANGED, PROFILE_SKIN_CHANGED -> skins.resetAvatar();
            default -> {
                // Only the popup may need to know.
            }
        }
        popups.onEvent(event);
        repaint();
    }

    @Override
    protected void render(PixelGraphics graphics) {
        Painters.window(graphics, Palette.GENERAL_BACKGROUND);
        graphics.fill(10, 34, 420, 2, Palette.OUTLINE.color());
        graphics.image(10, 9, Images.get(launcher.settings().theme().identifier() + "/logo.png"));
        illustration.render(graphics, 80, 60);
        if (launcher.launch().isGameRunning()) {
            Painters.gameRunning(graphics, 10, 314);
        }
        widgets.render(graphics);
        popups.render(graphics);
    }

    @Override
    protected void renderOverlay(Graphics2D graphics) {
        popups.renderOverlay(graphics);
    }

    @Override
    protected void handleInput(Mouse mouse) {
        if (popups.isOpen()) {
            popups.handleInput(mouse);
        } else {
            widgets.handleInput(mouse);
        }
    }

    @Override
    protected boolean isWindowGrip(int x, int y) {
        return y < HEADER_HEIGHT && headerButtons.stream().noneMatch(button -> button.contains(x, y));
    }

    private String profileTitle() {
        Profile profile = launcher.profiles().selected();
        return profile == null ? I18n.text("main.signIn") : profile.username();
    }

    private String versionTitle() {
        Version version = launcher.versions().selected();
        return version == null ? "" : version.title();
    }

    private void launchOrCancel() {
        LaunchController launch = launcher.launch();
        if (launch.isLaunching()) {
            launch.cancel();
        } else {
            launch.launch(this::showError, window::close);
        }
    }

    private void openMinecraftFolder() {
        try {
            Path folder = LauncherPaths.minecraftDirectory();
            Files.createDirectories(folder);
            Desktop.open(folder);
        } catch (IOException exception) {
            LauncherLog.error("Unable to open the Minecraft folder.", exception);
            showError("Unable to open .minecraft folder.");
        }
    }

    void changeScale(int scale) {
        launcher.settings().setScale(scale);
        window.reopen().openParameters(parameters.scrollOffset());
    }

    private void openProfiles() {
        if (profiles == null) {
            profiles = new ProfilesPopup(this, launcher);
        }
        open(profiles);
    }

    private void openLanguages() {
        if (languages == null) {
            languages = new LanguagePopup(this, launcher);
        }
        open(languages);
    }

    void openParameters(int scrollOffset) {
        if (parameters == null) {
            parameters = new ParametersPopup(this, launcher);
        }
        parameters.scrollTo(scrollOffset);
        open(parameters);
    }

    void openThemes() {
        if (themes == null) {
            themes = new ThemesPopup(this, launcher, window.themes());
        }
        open(themes);
    }

    void openThemeEditor(ColorTheme theme) {
        open(new ThemeEditorPopup(this, launcher, window.themes(), theme));
    }

    void openVersions() {
        if (versions == null) {
            versions = new VersionsPopup(this, launcher);
        }
        open(versions);
    }

    void openLoaders(Version version) {
        open(new LoadersPopup(this, launcher, version));
    }

    void askToDelete(Version version) {
        open(new DeletePopup(this, launcher, version));
    }

    void openAppearance(Profile profile) {
        open(switch (profile) {
            case MicrosoftProfile microsoft -> new AppearancePopup(this, launcher, microsoft);
            case OfflineProfile offline -> new OfflineAppearancePopup(this, launcher, skins, offline);
        });
    }

    void showError(String message) {
        open(new ErrorPopup(this, message));
    }

    private void open(Popup popup) {
        widgets.reset();
        popups.open(popup);
    }

    void closePopup() {
        popups.close();
    }

    /** Answers from the network may come when the user has already closed the popup. */
    boolean isOpen(Popup popup) {
        return popups.isOpen(popup);
    }

    private void paintPlayButton(PixelGraphics graphics, int x, int y, int width, int height, Button.State state) {
        if (launcher.launch().isLaunching()) {
            Painters.cancel(graphics, x, y, width, height, state);
        } else {
            Painters.play(graphics, x, y, width, height, state);
        }
    }

    private void paintAvatar(PixelGraphics graphics, int x, int y, int width, int height, Button.State state) {
        BufferedImage avatar = skins.avatar();
        graphics.image(x, y, avatar == null ? Images.get("common/profile.png") : avatar);
        Painters.avatarOverlay(graphics, x, y, state);
    }

    private void paintThemeIcon(PixelGraphics graphics, int x, int y, int width, int height, Button.State state) {
        Icon icon = launcher.settings().theme() == Theme.DARK ? Icon.MOON : Icon.SUN;
        Painters.icon(icon).paint(graphics, x, y, width, height, state);
    }

    private static void paintCloseIcon(PixelGraphics graphics, int x, int y, int width, int height,
                                       Button.State state) {
        Icon.CLOSE.draw(graphics, x, y, Painters.closeColor(state).color());
    }
}
