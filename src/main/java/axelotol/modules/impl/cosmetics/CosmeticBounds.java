package axelotol.modules.impl.cosmetics;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import axelotol.modules.impl.cosmetics.model.Look;
import axelotol.modules.impl.cosmetics.model.ModelShape;
import axelotol.modules.impl.cosmetics.model.Models;

import java.util.Map;
import java.util.stream.Collectors;

public final class CosmeticBounds {
    private static final Map<String, ModelShape> SHAPES = Models.all().collect(Collectors.toUnmodifiableMap(Look::id, ModelShape::of));

    private CosmeticBounds() {}

    public static Box of(PlayerEntity player) {
        float padding = 0;
        Accessories accessories = Accessories.getInstance();
        if (accessories != null && CosmeticView.visible(player, accessories, accessories.targets)) {
            Look head = Models.find(Models.HEADS, accessories.head.getSelected());
            float headReach = head == null && !accessories.head.isSelected("Нет") ? 1 : reach(head);
            padding = headReach * 1.3f * accessories.scale.getValue();
            if (padding > 0) padding += Math.abs(accessories.yOffset.getValue()) + Math.abs(accessories.zOffset.getValue());
        }
        return padding > 0 ? player.getBoundingBox().expand(padding * player.getScale() + 0.15) : null;
    }

    private static float reach(Look look) {
        return look == null ? 0 : SHAPES.get(look.id()).reach();
    }
}
