package net.litelauncher.backend.launch;

/** The only way a launch fails. The message is for the log, the translation key is for the user. */
public final class GameLaunchException extends Exception {

    private final String messageKey;

    GameLaunchException(String message, String messageKey) {
        this(message, messageKey, null);
    }

    GameLaunchException(String message, String messageKey, Throwable cause) {
        super(message, cause);
        this.messageKey = messageKey;
    }

    public String messageKey() {
        return messageKey;
    }
}
