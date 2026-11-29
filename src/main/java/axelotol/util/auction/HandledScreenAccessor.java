package axelotol.util.auction;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.screen.slot.Slot;

public interface HandledScreenAccessor {
    Slot axelotol$getFocusedSlot();
    void axelotol$drawMouseoverTooltip(DrawContext context, int x, int y);
}
