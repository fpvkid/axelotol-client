package axelotol.modules.module.script;

import axelotol.AxelotolClient;
import axelotol.modules.module.ScriptModule;
import axelotol.screens.hud.Anchor;
import axelotol.screens.hud.HudElement;
import axelotol.screens.hud.HudManager;
import axelotol.screens.hud.ScriptWidget;
import org.mozilla.javascript.Function;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ScriptHudApi {
    private final ScriptModule owner;

    public ScriptHudApi(ScriptModule owner) {
        this.owner = owner;
    }

    public ScriptWidget widget(String name, double x, double y, double w, double h, Function draw) {
        HudManager hud = manager();
        if (hud == null) return null;
        ScriptWidget existing = find(name);
        if (existing != null) {
            existing.bind(owner, draw);
            return existing;
        }
        ScriptWidget widget = new ScriptWidget(name, (int) x, (int) y, (int) w, (int) h, owner, draw);
        hud.register(widget);
        return widget;
    }

    public boolean remove(String name) {
        HudManager hud = manager();
        ScriptWidget widget = find(name);
        if (hud == null || widget == null) return false;
        widget.setEnabled(false);
        return hud.getElements().remove(widget);
    }

    public int removeAll() {
        HudManager hud = manager();
        if (hud == null) return 0;
        List<HudElement> mine = new ArrayList<>();
        for (HudElement element : hud.getElements()) {
            if (element instanceof ScriptWidget widget && widget.owner() == owner) mine.add(element);
        }
        for (HudElement element : mine) {
            element.setEnabled(false);
            hud.getElements().remove(element);
        }
        return mine.size();
    }

    public boolean exists(String name) {
        return find(name) != null;
    }

    public List<String> list() {
        List<String> names = new ArrayList<>();
        HudManager hud = manager();
        if (hud == null) return names;
        for (HudElement element : hud.getElements()) names.add(element.getName());
        return names;
    }

    public boolean move(String name, double x, double y) {
        ScriptWidget widget = find(name);
        if (widget == null) return false;
        widget.setX((int) x);
        widget.setY((int) y);
        return true;
    }

    public boolean resize(String name, double w, double h) {
        ScriptWidget widget = find(name);
        if (widget == null) return false;
        widget.setWidth((int) Math.max(1, w));
        widget.setHeight((int) Math.max(1, h));
        return true;
    }

    public boolean enable(String name, boolean value) {
        ScriptWidget widget = find(name);
        if (widget == null) return false;
        widget.setEnabled(value);
        return true;
    }

    public boolean enabled(String name) {
        ScriptWidget widget = find(name);
        return widget != null && widget.isEnabled();
    }

    public boolean scale(String name, double value) {
        ScriptWidget widget = find(name);
        if (widget == null) return false;
        widget.scale((float) value);
        return true;
    }

    public boolean opacity(String name, double value) {
        ScriptWidget widget = find(name);
        if (widget == null) return false;
        widget.opacity((float) value);
        return true;
    }

    public boolean anchor(String name, String corner, double offsetX, double offsetY) {
        ScriptWidget widget = find(name);
        if (widget == null) return false;
        widget.anchor(corner(corner));
        widget.setOffset((float) offsetX, (float) offsetY);
        return true;
    }

    public ScriptWidget get(String name) {
        return find(name);
    }

    private ScriptWidget find(String name) {
        HudManager hud = manager();
        if (hud == null || name == null) return null;
        for (HudElement element : hud.getElements()) {
            if (element instanceof ScriptWidget widget && name.equals(widget.getName())) return widget;
        }
        return null;
    }

    private static Anchor corner(String name) {
        if (name == null) return Anchor.TOP_LEFT;
        try {
            return Anchor.valueOf(name.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException exception) {
            return Anchor.TOP_LEFT;
        }
    }

    private static HudManager manager() {
        AxelotolClient client = AxelotolClient.getInstance();
        return client == null || client.getCore() == null ? null : client.getCore().getHudManager();
    }
}
