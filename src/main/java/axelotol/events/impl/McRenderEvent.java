package axelotol.events.impl;

import axelotol.events.api.events.Event;

public final class McRenderEvent implements Event {
    public static final McRenderEvent INSTANCE = new McRenderEvent();

    private McRenderEvent() {}
}

