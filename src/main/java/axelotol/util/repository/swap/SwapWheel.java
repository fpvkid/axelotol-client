package axelotol.util.repository.swap;

import axelotol.util.config.impl.swap.SwapWheelConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SwapWheel {

    public static final int CAPACITY = 8;

    private static SwapWheel instance;

    private final List<SwapEntry> entries = new ArrayList<>(Collections.nCopies(CAPACITY, null));
    private int quick;

    SwapWheel() {}

    public static synchronized SwapWheel get() {
        if (instance == null) {
            instance = new SwapWheel();
            SwapWheelConfig.getInstance().load();
        }
        return instance;
    }

    public List<SwapEntry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public boolean isEmpty() {
        for (SwapEntry entry : entries) if (entry != null) return false;
        return true;
    }

    public int quickSlot() {
        return at(quick) == null ? -1 : quick;
    }

    public void setQuick(int index) {
        if (at(index) == null || quick == index) return;
        quick = index;
        changed();
    }

    public SwapWheel copy() {
        SwapWheel copy = new SwapWheel();
        copy.apply(entries, quick);
        return copy;
    }

    public boolean same(SwapWheel other) {
        return quick == other.quick && entries.equals(other.entries);
    }

    public void replace(SwapWheel other) {
        apply(other.entries, other.quick);
        changed();
    }

    public SwapEntry at(int index) {
        return index < 0 || index >= entries.size() ? null : entries.get(index);
    }

    public int indexOf(SwapEntry entry) {
        if (entry == null) return -1;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i) != null && entries.get(i).same(entry)) return i;
        }
        return -1;
    }

    public boolean put(int index, SwapEntry entry) {
        if (entry == null || index < 0 || index >= CAPACITY) return false;
        int existing = indexOf(entry);
        if (existing == index) return false;
        if (existing >= 0) {
            swap(index, existing);
            return true;
        }
        entries.set(index, entry);
        repairQuick();
        changed();
        return true;
    }

    public void remove(int index) {
        if (at(index) == null) return;
        entries.set(index, null);
        repairQuick();
        changed();
    }

    public void swap(int a, int b) {
        if (a < 0 || a >= entries.size() || b < 0 || b >= entries.size() || a == b) return;
        SwapEntry temp = entries.get(a);
        entries.set(a, entries.get(b));
        entries.set(b, temp);
        if (quick == a) quick = b;
        else if (quick == b) quick = a;
        changed();
    }

    public void clear() {
        Collections.fill(entries, null);
        quick = 0;
        changed();
    }

    public void applyPreset(List<SwapEntry> preset) {
        apply(preset, 0);
        changed();
    }

    public void apply(List<SwapEntry> loaded, int quick) {
        List<SwapEntry> source = new ArrayList<>(loaded);
        Collections.fill(entries, null);
        for (int i = 0; i < Math.min(CAPACITY, source.size()); i++) {
            SwapEntry entry = source.get(i);
            if (entry != null && indexOf(entry) < 0) entries.set(i, entry);
        }
        this.quick = Math.max(0, Math.min(CAPACITY - 1, quick));
        repairQuick();
    }

    private void repairQuick() {
        if (at(quick) != null) return;
        quick = 0;
        for (int i = 0; i < CAPACITY; i++) {
            if (at(i) == null) continue;
            quick = i;
            return;
        }
    }

    private void changed() {
        if (this == instance) SwapWheelConfig.getInstance().markDirty();
    }
}
