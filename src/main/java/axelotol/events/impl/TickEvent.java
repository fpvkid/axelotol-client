package axelotol.events.impl;

import axelotol.events.api.events.Event;

public final class TickEvent implements Event {
    public static final TickEvent INSTANCE = new TickEvent();

    private TickEvent() {}
}
