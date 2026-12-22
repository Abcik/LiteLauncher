package net.litelauncher.app;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Tells the interface about changes. Everything here happens on the Swing thread. */
public final class EventBus {

    private final List<Consumer<LauncherEvent>> listeners = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<LauncherEvent> listener) {
        listeners.add(listener);
    }

    public void unsubscribe(Consumer<LauncherEvent> listener) {
        listeners.remove(listener);
    }

    void emit(LauncherEvent event) {
        for (Consumer<LauncherEvent> listener : listeners) {
            listener.accept(event);
        }
    }
}
