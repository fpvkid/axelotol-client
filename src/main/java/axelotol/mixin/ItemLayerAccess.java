package axelotol.mixin;

import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.json.Transformation;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Supplier;

@Mixin(ItemRenderState.LayerRenderState.class)
public interface ItemLayerAccess {
    @Accessor("vertices")
    Supplier<Vector3fc[]> vertices();

    @Accessor("transform")
    Transformation transform();
}
