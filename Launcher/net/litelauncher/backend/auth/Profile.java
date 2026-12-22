package net.litelauncher.backend.auth;

/** A player the game can be launched as. */
public sealed interface Profile permits OfflineProfile, MicrosoftProfile {

    /** Unique among all profiles of the launcher. */
    String id();

    String username();
}
