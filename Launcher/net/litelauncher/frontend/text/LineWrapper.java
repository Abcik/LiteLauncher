package net.litelauncher.frontend.text;

import java.util.ArrayList;
import java.util.List;

/** Splits a text into lines that fit into the width. */
public final class LineWrapper {

    private final int width;
    private final List<String> lines = new ArrayList<>();
    private String line = "";

    public LineWrapper(int width) {
        this.width = width;
    }

    public List<String> wrap(String text) {
        for (String paragraph : text.split("\n", -1)) {
            for (String word : paragraph.split(" ")) {
                addWord(word);
            }
            endLine();
        }
        return lines;
    }

    private void addWord(String word) {
        if (!line.isEmpty()) {
            String extended = line + " " + word;
            if (PixelFont.width(extended) <= width) {
                line = extended;
                return;
            }
            endLine();
        }
        // Even a whole line may be too short for the word.
        for (int index = 0; index < word.length(); index++) {
            char character = word.charAt(index);
            if (!line.isEmpty() && PixelFont.width(line) + PixelFont.width(character) > width) {
                endLine();
            }
            line += character;
        }
    }

    private void endLine() {
        lines.add(line);
        line = "";
    }
}
