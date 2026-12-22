package net.litelauncher.frontend.canvas;

import java.awt.event.KeyEvent;

/** Something that can have the keyboard. */
public interface KeyInput {

    void keyTyped(KeyEvent event);

    void keyPressed(KeyEvent event);
}
