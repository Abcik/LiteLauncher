package net.litelauncher.backend.launch;

/**
 * Game settings as they were when the launch began.
 *
 * @param separateInstances give every version a game folder of its own
 */
public record LaunchSettings(
        int memoryMb,
        int screenWidth,
        int screenHeight,
        boolean fullscreen,
        String jvmArguments,
        boolean separateInstances
) {
}
