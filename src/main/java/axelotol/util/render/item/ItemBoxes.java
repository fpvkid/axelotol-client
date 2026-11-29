package axelotol.util.render.item;

import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.math.Box;
import axelotol.mixin.ItemLayerAccess;

public final class ItemBoxes {
    private static final int CAP = 2048;
    private static Entry[] table = new Entry[4096];
    private static int size;

    private ItemBoxes() {}

    public static Box get(ItemDisplayContext context, ItemRenderState.LayerRenderState[] layers, int count) {
        if (count <= 0) return null;
        int hash = hash(context, layers, count);
        Entry[] tab = table;
        int mask = tab.length - 1;
        for (int slot = hash & mask; ; slot = (slot + 1) & mask) {
            Entry entry = tab[slot];
            if (entry == null) return null;
            if (entry.hash == hash && entry.same(context, layers, count)) return entry.box;
        }
    }

    public static void put(ItemDisplayContext context, ItemRenderState.LayerRenderState[] layers, int count, Box box) {
        if (count <= 0 || box == null) return;
        if (size >= CAP) clear();
        int hash = hash(context, layers, count);
        Entry[] tab = table;
        int mask = tab.length - 1;
        int slot = hash & mask;
        while (tab[slot] != null) {
            if (tab[slot].hash == hash && tab[slot].same(context, layers, count)) {
                tab[slot].box = box;
                return;
            }
            slot = (slot + 1) & mask;
        }
        Entry entry = new Entry();
        entry.hash = hash;
        entry.context = context;
        entry.verts = new Object[count];
        entry.transforms = new Object[count];
        entry.count = count;
        entry.box = box;
        copy(layers, count, entry);
        tab[slot] = entry;
        size++;
    }

    public static void clear() {
        table = new Entry[4096];
        size = 0;
    }

    private static int hash(ItemDisplayContext context, ItemRenderState.LayerRenderState[] layers, int count) {
        int hash = context.ordinal() + 1;
        for (int i = 0; i < count; i++) {
            ItemLayerAccess layer = (ItemLayerAccess) layers[i];
            hash = 31 * hash + System.identityHashCode(layer.vertices());
            hash = 31 * hash + System.identityHashCode(layer.transform());
        }
        return hash;
    }

    private static void copy(ItemRenderState.LayerRenderState[] layers, int count, Entry entry) {
        for (int i = 0; i < count; i++) {
            ItemLayerAccess layer = (ItemLayerAccess) layers[i];
            entry.verts[i] = layer.vertices();
            entry.transforms[i] = layer.transform();
        }
    }

    private static final class Entry {
        int hash;
        int count;
        ItemDisplayContext context;
        Object[] verts;
        Object[] transforms;
        Box box;

        boolean same(ItemDisplayContext ctx, ItemRenderState.LayerRenderState[] layers, int n) {
            if (ctx != context || n != count) return false;
            for (int i = 0; i < n; i++) {
                ItemLayerAccess layer = (ItemLayerAccess) layers[i];
                if (layer.vertices() != verts[i] || layer.transform() != transforms[i]) return false;
            }
            return true;
        }
    }
}
