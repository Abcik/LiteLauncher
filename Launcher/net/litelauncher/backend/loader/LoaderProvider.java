package net.litelauncher.backend.loader;

import net.litelauncher.backend.common.TaskMonitor;

import java.io.IOException;

/** Knows where one mod loader is published and how it is installed. */
interface LoaderProvider {

    /** The build to offer for a Minecraft version, or null when the loader does not support it. */
    LoaderVersion findLatest(String minecraftVersion) throws IOException, InterruptedException;

    /** Installs the build and returns the id of the version to launch. */
    String install(LoaderVersion loader, InstallTarget target, TaskMonitor monitor)
            throws IOException, InterruptedException;
}
