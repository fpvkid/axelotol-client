package axelotol.mixin;

import net.minecraft.client.render.model.json.GeneratedItemModel;
import net.minecraft.client.render.model.json.ModelElement;
import net.minecraft.client.render.model.json.ModelElementFace;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.util.math.AxisRotation;
import net.minecraft.util.math.Direction;
import axelotol.util.render.item.ItemEdges;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mixin(GeneratedItemModel.class)
public class GeneratedItemModelMixin {
    @Inject(method = "addSubComponents", at = @At("HEAD"), cancellable = true)
    private static void merge(SpriteContents sprite, String texture, int tint, CallbackInfoReturnable<List<ModelElement>> cir) {
        int w = sprite.getWidth(), h = sprite.getHeight();
        if (Math.max(w, h) < 64) return;
        byte[] edges = new byte[w * h];
        sprite.getDistinctFrameCount().forEach(frame -> ItemEdges.add(edges, w, h,
                i -> !sprite.isPixelTransparent(frame, i % w, i / w)));
        List<ItemEdges.Span> spans = ItemEdges.merge(edges, w, h);
        List<ModelElement> elements = new ArrayList<>(spans.size());
        float sx = 16f / w, sy = 16f / h;
        for (ItemEdges.Span span : spans) {
            float x = span.x(), y = span.y();
            boolean horizontal = span.side() < 2;
            float endX = x + (horizontal ? span.length() : 1);
            float endY = y + (horizontal ? 1 : span.length());
            ModelElementFace.UV uv = new ModelElementFace.UV((x + 0.1f) * sx,
                    (horizontal ? y + 0.1f : endY - 0.1f) * sy, (endX - 0.1f) * sx,
                    (horizontal ? endY - 0.1f : y + 0.1f) * sy);
            Direction face = switch (span.side()) {
                case 0 -> Direction.UP;
                case 1 -> Direction.DOWN;
                case 2 -> Direction.EAST;
                default -> Direction.WEST;
            };
            float x1 = x * sx, x2 = endX * sx;
            float y1 = 16f - y * sy, y2 = 16f - endY * sy;
            if (span.side() == 0) y2 = y1;
            else if (span.side() == 1) y1 = y2;
            else if (span.side() == 2) x2 = x1;
            else x1 = x2;
            elements.add(new ModelElement(new Vector3f(x1, y1, 7.5f), new Vector3f(x2, y2, 8.5f),
                    Map.of(face, new ModelElementFace(null, tint, texture, uv, AxisRotation.R0))));
        }
        cir.setReturnValue(elements);
    }
}
