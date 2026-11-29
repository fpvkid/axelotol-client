package axelotol.screens.clickgui.impl.v2;

import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Zones {

    public record Zone(String id, int arg, float x, float y, float w, float h) {
    }

    private final List<Zone> zones = new ArrayList<>();
    private final Map<String, Spring> hovers = new HashMap<>();
    private float top;
    private float bottom;

    public void begin(float clipTop, float clipBottom) {
        zones.clear();
        clip(clipTop, clipBottom);
    }

    public void clip(float clipTop, float clipBottom) {
        top = clipTop;
        bottom = clipBottom;
    }

    public void add(String id, float x, float y, float w, float h) {
        add(id, 0, x, y, w, h);
    }

    public void add(String id, int arg, float x, float y, float w, float h) {
        float clippedY = Math.max(y, top);
        float clippedH = Math.min(y + h, bottom) - clippedY;
        if (w <= 0f || clippedH <= 0f) return;
        zones.add(new Zone(id, arg, x, clippedY, w, clippedH));
    }

    public Zone at(float mouseX, float mouseY) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone zone = zones.get(i);
            if (Ui.hit(mouseX, mouseY, zone.x(), zone.y(), zone.w(), zone.h())) return zone;
        }
        return null;
    }

    public boolean over(Zone zone, String id, int arg) {
        return zone != null && zone.id().equals(id) && zone.arg() == arg;
    }

    public float hover(String key, boolean on, float delta) {
        return hovers.computeIfAbsent(key, ignored -> new Spring(0f, 18f)).toward(on).update(delta);
    }
}
