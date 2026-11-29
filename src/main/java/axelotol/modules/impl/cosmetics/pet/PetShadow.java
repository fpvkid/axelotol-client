package axelotol.modules.impl.cosmetics.pet;

import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

final class PetShadow {
    private static final Identifier TEXTURE = Identifier.ofVanilla("textures/misc/shadow.png");
    record Piece(float left, float front, float width, float height, float alpha) {}

    private PetShadow() {}

    static List<Piece> capture(ClientWorld world, Vec3d feet, float size) {
        float radius = size * 0.38f, width = radius / 2;
        List<Piece> pieces = new ArrayList<>(16);
        BlockPos.Mutable block = new BlockPos.Mutable();
        for (int column = 0; column < 4; column++) for (int row = 0; row < 4; row++) {
            float left = -radius + column * width, front = -radius + row * width;
            double centerX = feet.x + left + width / 2, centerZ = feet.z + front + width / 2;
            double floor = Double.NaN;
            for (int down = 0; down <= 8; down++) {
                block.set(centerX, feet.y - down, centerZ);
                var state = world.getBlockState(block);
                for (Box box : state.getCollisionShape(world, block).getBoundingBoxes()) {
                    if (centerX < block.getX() + box.minX || centerX > block.getX() + box.maxX
                            || centerZ < block.getZ() + box.minZ || centerZ > block.getZ() + box.maxZ) continue;
                    double top = block.getY() + box.maxY;
                    if (top <= feet.y + 0.03 && (!Double.isFinite(floor) || top > floor)) floor = top;
                }
                if (Double.isFinite(floor)) break;
            }
            if (Double.isFinite(floor)) {
                float height = (float) (floor - feet.y);
                pieces.add(new Piece(left, front, width, height + 0.015f, Math.max(0, 0.36f * (1 + height / 8))));
            }
        }
        return pieces;
    }

    static void draw(MatrixStack stack, OrderedRenderCommandQueue queue, List<Piece> pieces, float size) {
        if (pieces.isEmpty()) return;
        float radius = size * 0.38f;
        queue.submitCustom(stack, RenderLayers.entityShadow(TEXTURE), (entry, vertices) -> {
            for (Piece piece : pieces) {
                vertex(entry, vertices, piece.left, piece.height, piece.front, radius, piece.alpha);
                vertex(entry, vertices, piece.left, piece.height, piece.front + piece.width, radius, piece.alpha);
                vertex(entry, vertices, piece.left + piece.width, piece.height, piece.front + piece.width, radius, piece.alpha);
                vertex(entry, vertices, piece.left + piece.width, piece.height, piece.front, radius, piece.alpha);
            }
        });
    }

    private static void vertex(MatrixStack.Entry entry, VertexConsumer vertices, float horizontal, float height, float depth, float radius, float alpha) {
        vertices.vertex(entry, horizontal, height, depth).color(1, 1, 1, alpha)
                .texture(horizontal / (radius * 2) + 0.5f, depth / (radius * 2) + 0.5f)
                .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(entry, 0, 1, 0);
    }
}
