package net.litelauncher.frontend.scene;

import net.litelauncher.app.Launcher;
import net.litelauncher.app.Settings;
import net.litelauncher.backend.Links;
import net.litelauncher.backend.platform.Desktop;
import net.litelauncher.backend.platform.SystemMemory;
import net.litelauncher.common.AppInfo;
import net.litelauncher.frontend.canvas.Icon;
import net.litelauncher.frontend.popup.Popup;
import net.litelauncher.frontend.text.Align;
import net.litelauncher.frontend.theme.Palette;
import net.litelauncher.frontend.widget.Button;
import net.litelauncher.frontend.widget.CheckBox;
import net.litelauncher.frontend.widget.InputField;
import net.litelauncher.frontend.widget.Painters;
import net.litelauncher.frontend.widget.Panel;
import net.litelauncher.frontend.widget.ScrollView;
import net.litelauncher.frontend.widget.Slider;
import net.litelauncher.frontend.widget.Text;
import net.litelauncher.frontend.widget.TextButton;
import net.litelauncher.frontend.widget.WidgetGroup;
import net.litelauncher.i18n.I18n;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

final class ParametersPopup extends Popup {

    private static final int CONTENT_HEIGHT = 363;
    private static final int PANEL_WIDTH = 172;
    private static final int TEXT_WIDTH = 162;
    /** The slider chooses only round numbers. */
    private static final int MEMORY_STEP = 256;
    private static final int MAX_ARGUMENTS_LENGTH = 256;

    private final MainScene main;
    private final Launcher launcher;
    private final Settings settings;
    private final int maximumMemory = SystemMemory.maximumMb();
    private final WidgetGroup content = new WidgetGroup();
    private final ScrollView scroll;

    ParametersPopup(MainScene main, Launcher launcher) {
        super(main, "parameters");
        this.main = main;
        this.launcher = launcher;
        this.settings = launcher.settings();

        addMemory();
        addScreen();
        addArguments();
        addLauncher();
        addInformation();
        scroll = add(new ScrollView(main, 130, 88, 184, 203, content, CONTENT_HEIGHT));
    }

    int scrollOffset() {
        return scroll.offset();
    }

    void scrollTo(int offset) {
        scroll.scrollTo(offset);
    }

    @Override
    public void onClose() {
        settings.save();
    }

    private void addMemory() {
        addSection(0, 51, "parameters.memory");

        Slider slider = content.add(new Slider(main, 5, 21, 90, this::memoryPosition, this::setMemoryPosition));
        slider.setEnabledWhen(() -> !settings.autoMemory());

        int digits = Math.max(6, String.valueOf(maximumMemory).length());
        content.add(new Panel(107, 17, 45, 16));
        addNumber(112, 19, digits, "1024", settings::memory, settings::setMemory)
                .setEnabledWhen(() -> !settings.autoMemory());
        content.add(new Text(156, 19, 12, "parameters.mb"));

        addCheckBox(37, "parameters.automatically", 149, settings::autoMemory, settings::setAutoMemory);
    }

    private double memoryPosition() {
        int range = maximumMemory - SystemMemory.MIN_MB;
        return range <= 0 ? 0 : Math.clamp((settings.memory() - SystemMemory.MIN_MB) / (double) range, 0, 1);
    }

    private void setMemoryPosition(double position) {
        int memory = maximumMemory;
        if (position < 1) {
            double exact = SystemMemory.MIN_MB + position * (maximumMemory - SystemMemory.MIN_MB);
            memory = (int) Math.round(exact / MEMORY_STEP) * MEMORY_STEP;
        }
        settings.setMemory(Math.clamp(memory, SystemMemory.MIN_MB, maximumMemory));
    }

    private void addScreen() {
        addSection(52, 51, "parameters.screen");
        content.add(new Panel(5, 69, 39, 16));
        addNumber(7, 71, 5, "854", settings::screenWidth, settings::setScreenWidth);
        content.add(new Text(48, 70, 12, "parameters.resolutionSeparator").color(Palette.OUTLINE));
        content.add(new Panel(57, 69, 39, 16));
        addNumber(59, 71, 5, "480", settings::screenHeight, settings::setScreenHeight);
        addCheckBox(89, "parameters.fullscreen", 149, settings::fullscreen, settings::setFullscreen);
    }

    private void addArguments() {
        addSection(104, 38, "parameters.launchArguments");
        content.add(new Panel(5, 121, 162, 16));
        InputField arguments = content.add(new InputField(main, 9, 123, 154, MAX_ARGUMENTS_LENGTH, Align.LEFT,
                () -> I18n.text("parameters.jvmArguments")));
        arguments.setSource(settings::jvmArguments);
        arguments.setOnChange(settings::setJvmArguments);
    }

    private void addLauncher() {
        addSection(143, 70, "parameters.launcher");

        addSmallButton(5, 160, Painters.accentIcon(Icon.CHEVRON_DOWN, 2, 3), () -> changeScale(-1))
                .setEnabledWhen(() -> settings.scale() > 1);
        content.add(new Text(18, 158, 12, () -> String.valueOf(settings.scale())));
        addSmallButton(27, 160, Painters.accentIcon(Icon.CHEVRON_UP, 2, 2), () -> changeScale(1))
                .setEnabledWhen(() -> settings.scale() < Desktop.maximumScale(AppInfo.HEIGHT));
        content.add(new Text(40, 158, 127, "parameters.scaling"));

        addCheckBox(173, "parameters.closeAfterLaunch", 149,
                settings::closeAfterLaunch, settings::setCloseAfterLaunch);
        addCheckBox(186, "parameters.instancesStorageSystem", 149,
                settings::separateInstances, launcher::setSeparateInstances);
        addSmallButton(5, 199, Painters.accentIcon(Icon.MENU, 2, 2), main::openThemes);
        content.add(new Text(18, 197, 149, "parameters.themes"));
    }

    private void changeScale(int difference) {
        main.changeScale(settings.scale() + difference);
    }

    private void addInformation() {
        addSection(214, 126, "parameters.information");
        content.add(new Text(5, 228, TEXT_WIDTH, "parameters.description").wrapped());
        content.add(new Text(5, 324, 163, () -> I18n.format("parameters.byVersion", "version", AppInfo.VERSION))
                .align(Align.RIGHT));

        content.add(TextButton.accent(main, 0, 344, 100, 18,
                "parameters.visitWebsite", () -> Links.open(Links.WEBSITE)));
        addLink(104, "common/discord.png", Links.DISCORD);
        addLink(128, "common/github.png", Links.GITHUB);
        addLink(152, "common/donate.png", Links.DONATE);
    }

    private void addSection(int y, int height, String titleKey) {
        content.add(new Panel(0, y, PANEL_WIDTH, height));
        content.add(new Text(5, y + 2, TEXT_WIDTH, titleKey).color(Palette.TITLE));
    }

    private void addCheckBox(int y, String key, int textWidth, BooleanSupplier value, Consumer<Boolean> onChange) {
        content.add(new CheckBox(main, 5, y, value, onChange));
        content.add(new Text(18, y - 2, textWidth, key));
    }

    private InputField addNumber(int x, int y, int digits, String placeholder,
                                 IntSupplier value, IntConsumer onChange) {
        InputField field = content.add(new InputField(main, x, y, 37, digits, Align.CENTER, () -> placeholder));
        field.setFilter(character -> character >= '0' && character <= '9');
        field.setSource(() -> String.valueOf(value.getAsInt()));
        field.setOnChange(text -> {
            if (!text.isEmpty()) {
                onChange.accept(Integer.parseInt(text));
            }
        });
        return field;
    }

    private Button addSmallButton(int x, int y, Button.Painter painter, Runnable onClick) {
        return content.add(new Button(main, x, y, 9, 9, painter, onClick));
    }

    private void addLink(int x, String image, String link) {
        content.add(new Button(main, x, 343, 20, 20, Painters.image(image), () -> Links.open(link)));
    }
}
