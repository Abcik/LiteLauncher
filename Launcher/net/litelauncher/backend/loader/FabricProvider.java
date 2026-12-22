package net.litelauncher.backend.loader;

import java.io.IOException;

final class FabricProvider extends MetaProvider {

    FabricProvider() {
        super("https://meta.fabricmc.net/v2");
    }

    @Override
    public LoaderVersion findLatest(String minecraftVersion) throws IOException, InterruptedException {
        String latest = BuildOrder.latest(listBuilds(minecraftVersion).stream()
                .filter(loader -> loader.getBoolean("stable", true))
                .map(loader -> loader.getString("version")));
        return latest == null ? null : LoaderVersion.fabric(minecraftVersion, latest);
    }
}
