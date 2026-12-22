package net.litelauncher.backend;

import net.litelauncher.backend.platform.Desktop;

import java.io.IOException;
import java.net.URI;

public final class Links {

    public static final String BUY_MINECRAFT = "https://www.minecraft.net/store/minecraft-java-bedrock-edition-pc";
    public static final String WEBSITE = "https://litelauncher.net";
    public static final String DISCORD = "https://discord.com/invite/DJ2YYnS8YV";
    public static final String GITHUB = "https://github.com/abcik/LiteLauncher";
    public static final String DONATE = "https://ko-fi.com/abcik";
    public static final String ELY_BY_LOGIN = "https://account.ely.by/login";

    private Links() {
    }

    public static void open(String url) {
        try {
            Desktop.open(URI.create(url));
        } catch (IOException | RuntimeException exception) {
            LauncherLog.error("Unable to open link: " + url, exception);
        }
    }
}
