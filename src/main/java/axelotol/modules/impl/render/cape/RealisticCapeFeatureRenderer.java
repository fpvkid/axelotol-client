package axelotol.modules.impl.render.cape;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.render.Cape;
import axelotol.util.render.PreviewHook;

public class RealisticCapeFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private final Int2ObjectMap<CapeMotion> cloths = new Int2ObjectOpenHashMap<>();
    private final CapeMotion preview = new CapeMotion(0);
    private Object world;

    public RealisticCapeFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    public static boolean preview(PlayerEntityRenderState state) {
        return PreviewHook.staged(state) && (PreviewHook.active("Cape") || PreviewHook.active("Плащи"));
    }

    public static boolean physics(PlayerEntityRenderState state) {
        return preview(state) ? Cape.getInstance() != null && Cape.getInstance().physics.isValue() : Cape.isPhysicsEnabled();
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!physics(state) || state.invisible || !state.capeVisible
                || state.skinTextures == null || state.skinTextures.cape() == null
                || state.equippedChestStack.isOf(Items.ELYTRA)) return;
        boolean staged = preview(state);
        if (world != mc.world) {
            cloths.clear();
            world = mc.world;
        }
        if (!staged) {
            if (mc.world == null || PreviewHook.staged(state)) return;
            Entity entity = mc.world.getEntityById(state.id);
            if (!Cape.shouldDisplay(entity)) return;
            if (mc.player != null && state.id == mc.player.getId() && mc.options.getPerspective().isFirstPerson()) return;
        }
        CapeMotion motion = staged ? preview : cloths.computeIfAbsent(state.id, CapeMotion::new);
        motion.update(state.age / 20.0, staged ? 0 : state.x, staged ? 0 : state.y, staged ? 0 : state.z,
                staged ? 0 : state.bodyYaw, state.limbSwingAnimationProgress, state.limbSwingAmplitude,
                state.isInSneakingPose, state.touchingWater);
        CapeCloth cloth = motion.cloth;
        EquippableComponent equippable = state.equippedChestStack.get(DataComponentTypes.EQUIPPABLE);
        boolean armor = equippable != null && equippable.slot() == EquipmentSlot.CHEST;
        matrices.push();
        getContextModel().body.applyTransform(matrices);
        matrices.translate(0f, -0.01f + cloth.crouch() * 0.065f, 0.16f + cloth.crouch() * 0.08f + (armor ? 0.105f : 0f));
        Identifier texture = state.skinTextures.cape().texturePath();
        RenderLayer layer = armor ? RenderLayers.entityCutoutNoCullZOffset(texture) : RenderLayers.entityCutoutNoCull(texture);
        queue.submitCustom(matrices, layer, (entry, consumer) -> emit(entry, consumer, light, cloth));
        matrices.pop();
        if (cloths.size() > 64 && mc.world != null) cloths.int2ObjectEntrySet().removeIf(e -> mc.world.getEntityById(e.getIntKey()) == null);
    }

    private static void emit(MatrixStack.Entry entry, VertexConsumer consumer, int light, CapeCloth cloth) {
        CapeMesh.emit(cloth, (x, y, z, u, v, nx, ny, nz) -> consumer.vertex(entry, x, y, z)
                .color(255, 255, 255, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, nx, ny, nz));
    }
}
