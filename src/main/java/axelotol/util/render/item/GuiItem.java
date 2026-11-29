package axelotol.util.render.item;

import net.minecraft.client.render.item.KeyedItemRenderState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GuiItem extends KeyedItemRenderState {
    public static int tint = -1;
    private final List<Object> keys = new ArrayList<>();
    private List<Object> key;
    private int color;

    public GuiItem(float alpha) {
        alpha(alpha);
    }

    @Override
    public void clear() {
        super.clear();
        keys.clear();
        key = null;
    }

    @Override
    public void addModelKey(Object part) {
        keys.add(part);
        key = null;
    }

    @Override
    public Object getModelKey() {
        if (key == null) key = Collections.unmodifiableList(new ArrayList<>(keys));
        return key;
    }

    public void alpha(float alpha) {
        int channel = Math.clamp(Math.round(alpha * 255f), 0, 255);
        color = channel << 24 | channel << 16 | channel << 8 | channel;
    }

    public int color() {
        return color;
    }
}
