package net.litelauncher.backend.auth;

/** @param png the texture in Base64, null when it could not be downloaded */
public record MinecraftCape(String id, String name, String png, boolean active, String textureUrl) {
}
