package net.litelauncher.backend.launch;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a line of arguments the way a terminal does: spaces separate them, quotes and backslashes
 * keep them together. Backslashes before anything else stay, so Windows paths need no escaping.
 */
final class ArgumentText {

    private final String text;
    private final List<String> arguments = new ArrayList<>();
    private final StringBuilder current = new StringBuilder();
    private int position;
    private char quote;
    private boolean started;

    private ArgumentText(String text) {
        this.text = text;
    }

    static List<String> split(String text) {
        return new ArgumentText(text).split();
    }

    private List<String> split() {
        while (position < text.length()) {
            char c = text.charAt(position);
            if (c == '\\') {
                readBackslashes();
                continue;
            }
            position++;
            if (quote != 0) {
                readQuoted(c);
            } else if (c == '\'' || c == '"') {
                quote = c;
                started = true;
            } else if (Character.isWhitespace(c)) {
                finishArgument();
            } else {
                append(c);
            }
        }
        finishArgument();
        return arguments;
    }

    private void readQuoted(char c) {
        if (c == quote) {
            quote = 0;
        } else {
            append(c);
        }
    }

    private void readBackslashes() {
        int count = 0;
        while (position < text.length() && text.charAt(position) == '\\') {
            position++;
            count++;
        }
        started = true;

        char next = position < text.length() ? text.charAt(position) : 0;
        boolean escapes = count % 2 != 0;
        if (next == '"' && quote != '\'') {
            // Before a double quote every pair is one backslash, like in Windows and Java itself.
            current.repeat('\\', count / 2);
            if (escapes) {
                append(next);
                position++;
            }
        } else if (escapes && quote == 0 && (next == '\'' || Character.isWhitespace(next))) {
            current.repeat('\\', count - 1);
            append(next);
            position++;
        } else {
            current.repeat('\\', count);
        }
    }

    private void append(char c) {
        current.append(c);
        started = true;
    }

    private void finishArgument() {
        if (started) {
            arguments.add(current.toString());
            current.setLength(0);
            started = false;
        }
    }
}
