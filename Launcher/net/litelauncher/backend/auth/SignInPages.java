package net.litelauncher.backend.auth;

/** Web pages the browser shows when a sign-in is over. */
public interface SignInPages {

    String successHtml(MicrosoftProfile profile);

    /** For an account without Minecraft: Java Edition. */
    String noLicenseHtml();

    String errorHtml();
}
