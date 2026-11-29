package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import axelotol.events.impl.PacketEvent;

import java.util.Collections;
import java.util.List;

public interface HudElement {

    void render(DrawContext context, float tickDelta);

    void tick();

    default void onPacket(PacketEvent e) {}

    boolean isEnabled();

    void setEnabled(boolean enabled);

    String getName();

    int getX();

    int getY();

    void setX(int x);

    void setY(int y);

    int getWidth();

    int getHeight();

    void setWidth(int width);

    void setHeight(int height);

    Anchor anchor();

    void anchor(Anchor anchor);

    float offsetX();

    float offsetY();

    void setOffset(float offX, float offY);

    float scale();

    void scale(float scale);

    float opacity();

    void opacity(float opacity);

    void resetLayout();

    boolean draggable();

    default float getRoundingRadius() {
        return HudKit.R;
    }

    default boolean visible() {
        return true;
    }

    default boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    default boolean mouseReleased(double mouseX, double mouseY, int button) {
        return false;
    }

    default boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return false;
    }

    default boolean hitTest(double mouseX, double mouseY) {
        return mouseX >= getX() && mouseX <= getX() + getWidth()
                && mouseY >= getY() && mouseY <= getY() + getHeight();
    }

    default List<HudSetting> getSettings() {
        return Collections.emptyList();
    }

    default String getDisplayName() {
        return getName();
    }
}
