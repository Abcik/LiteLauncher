package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.LauncherEvent;
import net.litelauncher.app.ProfileController;
import net.litelauncher.backend.auth.MicrosoftProfile;
import net.litelauncher.backend.auth.MinecraftCape;
import net.litelauncher.backend.auth.PlayerSkin;
import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.canvas.PixelGraphics;
import net.litelauncher.frontend.popup.FileDropArea;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.skin.SkinFile;
import net.litelauncher.frontend.skin.SkinImages;
import net.litelauncher.frontend.skin.SkinView;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.widget.Button;
import net.litelauncher.frontend.widget.ListRow;
import net.litelauncher.frontend.widget.ListView;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Panel;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.TextButton;
import net.litelauncher.frontend.widget.WidgetGroup;
import net.litelauncher.i18n.I18n;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The skin and capes of a Microsoft profile. */
final class AppearancePopup extends Popup {

    private static final int CAPE_ROW_HEIGHT = 26;

    private final MainScene main;
    private final ProfileController profiles;
    private final SkinView skinView;
    private final FileDropArea dropArea = new FileDropArea(130, 252, 180, 39, "", this::chooseSkin);
    private MicrosoftProfile profile;

    private List<Cape> capes;
    private String selectedCapeId;
    private boolean changingCape;

    /** Null until the user drops a file. */
    private SkinFile newSkin;
    private boolean newSkinSlim;
    private boolean uploading;

    /** The first item of the list has no id: it takes the cape off. */
    private record Cape(String id, String name, BufferedImage image) {

        BufferedImage icon() {
            return image == null || image.getWidth() < 11 || image.getHeight() < 17
                    ? null : image.getSubimage(1, 1, 10, 16);
        }
    }

    AppearancePopup(MainScene main, Launcher launcher, MicrosoftProfile profile) {
        super(main, "appearance");
        this.main = main;
        this.profiles = launcher.profiles();

        skinView = add(new SkinView(main, 130, 88));
        add(new ListView<>(main, 224, 88, 90, 160, CAPE_ROW_HEIGHT, () -> capes, CapeRow::new));
        add(new Panel(130, 252, 180, 39));
        addDropMessage();
        addNewSkinControls();
        setProfile(profile);
        showSavedSkin();
        skinView.setCape(selectedCape().image());
    }

    private void addDropMessage() {
        WidgetGroup message = add(new WidgetGroup());
        message.setVisibleWhen(() -> newSkin == null);
        message.add(new Text(135, 259, 170, "appearance.dropSkin").align(Align.CENTER));
        message.add(new Text(135, 271, 170, "appearance.formatSkin").align(Align.CENTER));
    }

    private void addNewSkinControls() {
        WidgetGroup controls = add(new WidgetGroup());
        controls.setVisibleWhen(() -> newSkin != null);
        controls.add(new Text(135, 255, 71, () -> newSkin.name()));
        controls.add(new Button(main, 210, 259, 5, 5, Painters::delete, this::cancelNewSkin));

        Button.Painter left = Painters.accentIcon(Icon.CHEVRON_LEFT, 2, 2);
        Button.Painter right = Painters.accentIcon(Icon.CHEVRON_RIGHT, 3, 2);
        controls.add(new Button(main, 225, 257, 9, 9, left, this::changeModel));
        controls.add(new Text(238, 255, 54, this::modelName).align(Align.CENTER));
        controls.add(new Button(main, 296, 257, 9, 9, right, this::changeModel));

        Button apply = controls.add(TextButton.accent(main, 135, 270, 170, 16, "appearance.apply", this::upload));
        apply.setEnabledWhen(() -> !uploading);
    }

    private void setProfile(MicrosoftProfile profile) {
        this.profile = profile;
        if (!changingCape) {
            MinecraftCape active = profile.activeCape();
            selectedCapeId = active == null ? null : active.id();
        }
        capes = new ArrayList<>();
        capes.add(new Cape(null, "", null));
        for (MinecraftCape cape : profile.capes()) {
            capes.add(new Cape(cape.id(), cape.name(), SkinImages.decode(cape.png())));
        }
    }

    private Cape selectedCape() {
        return capes.stream().filter(this::isSelected).findFirst().orElse(capes.getFirst());
    }

    private boolean isSelected(Cape cape) {
        return Objects.equals(cape.id(), selectedCapeId);
    }

    private void selectCape(Cape cape) {
        changingCape = true;
        selectedCapeId = cape.id();
        skinView.setCape(cape.image());
        profiles.setCape(profile, cape.id(), this::showError, () -> {
            changingCape = false;
            onEvent(LauncherEvent.PROFILES_CHANGED);
        });
    }

    private void showSavedSkin() {
        skinView.setSkin(SkinImages.skin(profile));
    }

    private void showNewSkin() {
        skinView.setSkin(new PlayerSkin(newSkin.image(), newSkinSlim));
    }

    private void chooseSkin(Path file) {
        try {
            newSkin = SkinFile.read(file);
            newSkinSlim = profile.slim();
            showNewSkin();
        } catch (SkinFile.InvalidSkinException exception) {
            main.showError(I18n.text(exception.messageKey()));
        }
    }

    private void cancelNewSkin() {
        newSkin = null;
        showSavedSkin();
    }

    private String modelName() {
        return I18n.text(newSkinSlim ? "appearance.slim" : "appearance.classic");
    }

    private void changeModel() {
        newSkinSlim = !newSkinSlim;
        showNewSkin();
    }

    private void upload() {
        uploading = true;
        main.repaint();
        profiles.uploadSkin(profile, newSkin.png(), newSkinSlim, this::showError, () -> {
            uploading = false;
            onEvent(LauncherEvent.PROFILES_CHANGED);
            cancelNewSkin();
        });
    }

    private void showError(String message) {
        if (main.isOpen(this)) {
            main.showError(message);
        }
    }

    @Override
    public void onEvent(LauncherEvent event) {
        if (event != LauncherEvent.PROFILES_CHANGED || !main.isOpen(this)) {
            return;
        }
        if (profiles.find(profile.id()) instanceof MicrosoftProfile updated) {
            setProfile(updated);
        } else {
            main.closePopup();
        }
    }

    @Override
    public void renderOverlay(Graphics2D graphics) {
        skinView.renderOverlay(graphics);
    }

    @Override
    public FileDropArea dropArea() {
        return dropArea;
    }

    private final class CapeRow extends ListRow<Cape> {

        private static final int TEXT_X = 5;
        private static final int TEXT_X_AFTER_ICON = 19;

        private final Text noCape = add(new Text(TEXT_X, 7, 0, "appearance.noCape"));
        private final Text name = add(new Text(TEXT_X_AFTER_ICON, 7, 0, () -> item().name()));

        CapeRow() {
            super(main, CAPE_ROW_HEIGHT);
            noCape.setVisibleWhen(() -> item().id() == null);
            name.setVisibleWhen(() -> item().id() != null);
        }

        @Override
        protected void layout(Cape cape, int width) {
            noCape.setWidth(width - TEXT_X - 5);
            name.setWidth(width - TEXT_X_AFTER_ICON - 5);
        }

        @Override
        protected boolean isEnabled(Cape cape) {
            return !isSelected(cape);
        }

        @Override
        protected void onClick(Cape cape) {
            if (!changingCape) {
                selectCape(cape);
            }
        }

        @Override
        public void render(PixelGraphics graphics) {
            super.render(graphics);
            BufferedImage icon = item().icon();
            if (icon != null) {
                graphics.image(TEXT_X, 5, icon);
            }
        }
    }
}
