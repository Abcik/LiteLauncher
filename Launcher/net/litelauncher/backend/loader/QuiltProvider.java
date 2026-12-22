package net.litelauncher.backend.loader;

import java.io.IOException;

final class QuiltProvider extends MetaProvider {

    QuiltProvider() {
        super("https://meta.quiltmc.org/v3");
    }

    /** Quilt lives on beta builds, so they are not skipped. */
    @Override
    public LoaderVersion findLatest(String minecraftVersion) throws IOException, InterruptedException {
        String latest = BuildOrder.latest(listBuilds(minecraftVersion).stream()
                .map(loader -> loader.getString("version")));
        return latest == null ? null : LoaderVersion.quilt(minecraftVersion, latest);
    }
}
