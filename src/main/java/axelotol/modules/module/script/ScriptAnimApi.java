package axelotol.modules.module.script;

import axelotol.util.ui.Ease;

import java.util.HashMap;
import java.util.Map;

public final class ScriptAnimApi {
    private final Map<String, Double> values = new HashMap<>();
    private final Map<String, Long> stamps = new HashMap<>();
    private final Map<String, Long> marks = new HashMap<>();

    public ScriptSpring spring(double initial, double stiffness) {
        return new ScriptSpring(initial, stiffness);
    }

    public ScriptStopwatch watch() {
        return new ScriptStopwatch();
    }

    public double to(String name, double target, double rate) {
        double current = values.getOrDefault(name, target);
        double next = Ease.damp((float) current, (float) target, (float) delta(name), (float) rate);
        values.put(name, next);
        return next;
    }

    public double fade(String name, boolean visible, double rate) {
        return to(name, visible ? 1 : 0, rate);
    }

    public double count(String name, double target, double perSecond) {
        double current = values.getOrDefault(name, target);
        double step = Math.abs(perSecond) * delta(name);
        double diff = target - current;
        double next = Math.abs(diff) <= step ? target : current + Math.signum(diff) * step;
        values.put(name, next);
        return next;
    }

    public double value(String name) {
        return values.getOrDefault(name, 0.0);
    }

    public void set(String name, double value) {
        values.put(name, value);
        stamps.remove(name);
    }

    public void reset(String name) {
        values.remove(name);
        stamps.remove(name);
        marks.remove(name);
    }

    public String type(String name, String text, double charsPerSecond) {
        if (text == null || text.isEmpty()) return "";
        double current = values.getOrDefault(name, 0.0);
        double next = Math.min(text.length(), current + Math.max(1, charsPerSecond) * delta(name));
        values.put(name, next);
        return text.substring(0, (int) next);
    }

    public void mark(String name) {
        marks.put(name, System.nanoTime());
    }

    public double since(String name) {
        Long stamp = marks.get(name);
        return stamp == null ? -1 : (System.nanoTime() - stamp) / 1.0E6;
    }

    public double flash(String name, double durationMs) {
        double passed = since(name);
        if (passed < 0 || durationMs <= 0) return 0;
        return Math.max(0, 1.0 - passed / durationMs);
    }

    public boolean blink(double periodMs) {
        long period = (long) Math.max(2, periodMs);
        return System.currentTimeMillis() % period < period / 2;
    }

    public int cycle(double periodMs, int steps) {
        if (steps <= 0) return 0;
        long period = (long) Math.max(1, periodMs);
        return (int) ((System.currentTimeMillis() / period) % steps);
    }

    public double pulse(double periodMs) {
        return Ease.pulse((long) Math.max(1, periodMs), 0L);
    }

    public double sweep(double periodMs) {
        return Ease.sweep((long) Math.max(1, periodMs), 0L);
    }

    public void clear() {
        values.clear();
        stamps.clear();
        marks.clear();
    }

    private double delta(String name) {
        long now = System.nanoTime();
        Long previous = stamps.put(name, now);
        return previous == null ? 0 : Math.min(0.1, (now - previous) / 1.0E9);
    }
}
