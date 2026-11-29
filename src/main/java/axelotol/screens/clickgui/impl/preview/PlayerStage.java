package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import axelotol.screens.menu.account.Profiles;
import axelotol.util.render.PreviewHook;
import axelotol.util.render.Render2D;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PlayerStage {

    public record Placement(EntityRenderState state, float centerX, float centerY, float feetY,
                            float pxPerBlock, float bodyYaw, float heightBlocks) {

        public float headY() {
            return feetY - heightBlocks * pxPerBlock;
        }
    }

    private static net.minecraft.client.network.OtherClientPlayerEntity mannequin;
    private static boolean armor;
    private static final long started = System.nanoTime();

    public static PlayerEntityRenderState player(boolean armored) {
        PlayerEntityRenderState state = new PlayerEntityRenderState();
        state.entityType = EntityType.PLAYER;
        state.id = -0x4E59;
        state.height = 1.8f;
        state.width = 0.6f;
        state.standingEyeHeight = 1.62f;
        state.capeVisible = false;
        if (armored) {
            state.equippedHeadStack = new ItemStack(Items.NETHERITE_HELMET);
            state.equippedChestStack = new ItemStack(Items.NETHERITE_CHESTPLATE);
            state.equippedLegsStack = new ItemStack(Items.NETHERITE_LEGGINGS);
            state.equippedFeetStack = new ItemStack(Items.NETHERITE_BOOTS);
        }
        return state;
    }

    public static Placement renderPlayer(DrawContext context, PlayerEntityRenderState state, float x, float y, float w, float h,
                                         float yaw, float pitch) {
        MinecraftClient mc = MinecraftClient.getInstance();
        state.skinTextures = mc.player == null ? Profiles.activeSkin() : mc.player.getSkin();
        state.age = (System.nanoTime() - started) / 50_000_000f;
        state.bodyYaw = yaw;
        state.light = net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE;
        PreviewHook.stage(state);
        float scale = Math.min(h / 2.05f, w / 1.25f), mul = Render2D.getScaleMultiplier();
        float cx = x + w * 0.5f, cy = y + h * 0.5f, feet = cy + 0.93f * scale;
        PreviewStage.shadow(cx, feet, scale * 0.7f, 190, axelotol.screens.clickgui.impl.v2.GuiLayout.INSTANCE);
        Render2D.flushBatches();
        context.addEntity(state, scale * mul * Render2D.zoom(), new Vector3f(0f, 0.93f, 0f),
                new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(pitch)), new Quaternionf(),
                (int) Math.floor(Render2D.tx(x) * mul), (int) Math.floor(Render2D.ty(y) * mul),
                (int) Math.ceil(Render2D.tx(x + w) * mul), (int) Math.ceil(Render2D.ty(y + h) * mul));
        return new Placement(state, cx, cy, feet, scale, yaw, 1.8f);
    }

    private PlayerStage() {
    }

    public static Placement render(DrawContext context, float x, float y, float w, float h,
                                   float bodyYaw, float pitch, float viewportBlocks) {
        return renderEntity(context, MinecraftClient.getInstance().player, x, y, w, h,
                bodyYaw, pitch, viewportBlocks);
    }

    public static Placement renderEntity(DrawContext context, net.minecraft.entity.LivingEntity entity,
                                         float x, float y, float w, float h,
                                         float bodyYaw, float pitch, float viewportBlocks) {
        return renderEntity(context, entity, x, y, w, h, bodyYaw, pitch, viewportBlocks, 0.5f);
    }

    public static net.minecraft.entity.LivingEntity demo(boolean armored) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return null;
        if (mannequin == null || mannequin.getEntityWorld() != mc.world) {
            mannequin = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world, mc.player.getGameProfile());
            mannequin.setId(-0x4E58);
            armor = !armored;
        }
        if (armor != armored) {
            armor = armored;
            net.minecraft.item.Item[] set = {net.minecraft.item.Items.NETHERITE_HELMET, net.minecraft.item.Items.NETHERITE_CHESTPLATE,
                    net.minecraft.item.Items.NETHERITE_LEGGINGS, net.minecraft.item.Items.NETHERITE_BOOTS};
            net.minecraft.entity.EquipmentSlot[] slots = {net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST,
                    net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET};
            for (int i = 0; i < slots.length; i++) {
                mannequin.equipStack(slots[i], armored ? new net.minecraft.item.ItemStack(set[i]) : net.minecraft.item.ItemStack.EMPTY);
            }
        }
        return mannequin;
    }

    public static Placement renderEntity(DrawContext context, net.minecraft.entity.LivingEntity entity,
                                         float x, float y, float w, float h,
                                         float bodyYaw, float pitch, float viewportBlocks, float focus) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (entity == null || mc.world == null) return null;

        try {
            float pxPerBlock = Math.round(h / Math.max(0.6f, viewportBlocks));
            float centerX = Math.round(x + w * 0.5f);
            float centerY = Math.round(y + h * 0.5f);
            float height = Math.max(0.4f, entity.getHeight());

            float prevBodyYaw = entity.bodyYaw;
            float prevLastBodyYaw = entity.lastBodyYaw;
            float prevYaw = entity.getYaw();
            float prevLastYaw = entity.lastYaw;
            float prevPitch = entity.getPitch();
            float prevLastPitch = entity.lastPitch;
            float prevHeadYaw = entity.headYaw;
            float prevLastHeadYaw = entity.lastHeadYaw;

            entity.bodyYaw = bodyYaw;
            entity.lastBodyYaw = bodyYaw;
            entity.setYaw(bodyYaw);
            entity.lastYaw = bodyYaw;
            entity.setPitch(pitch);
            entity.lastPitch = pitch;
            entity.headYaw = bodyYaw;
            entity.lastHeadYaw = bodyYaw;

            float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
            EntityRenderState state = mc.getEntityRenderDispatcher()
                    .getAndUpdateRenderState(entity, tickDelta);

            entity.bodyYaw = prevBodyYaw;
            entity.lastBodyYaw = prevLastBodyYaw;
            entity.setYaw(prevYaw);
            entity.lastYaw = prevLastYaw;
            entity.setPitch(prevPitch);
            entity.lastPitch = prevLastPitch;
            entity.headYaw = prevHeadYaw;
            entity.lastHeadYaw = prevLastHeadYaw;

            if (state == null) return null;
            state.light = net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE;
            axelotol.util.render.PreviewHook.stage(state);

            Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf cameraAngle = new Quaternionf();
            Vector3f translation = new Vector3f(0f, height * focus, 0f);

            float mul = Render2D.getScaleMultiplier();
            int x1 = (int) Math.floor(x * mul);
            int y1 = (int) Math.floor(y * mul);
            int x2 = (int) Math.ceil((x + w) * mul);
            int y2 = (int) Math.ceil((y + h) * mul);

            float feetY = Math.round(centerY + height * focus * pxPerBlock);
            float spread = pxPerBlock * 0.95f, depth = pxPerBlock * 0.16f;
            if (feetY < y + h) Render2D.shadow(centerX - spread * 0.5f, feetY - depth * 0.5f, spread, depth,
                    axelotol.util.ui.UiTheme.sink(150), depth * 0.5f, depth * 1.4f);
            Render2D.flushBatches();
            context.addEntity(state, pxPerBlock, translation, rotation, cameraAngle, x1, y1, x2, y2);

            return new Placement(state, centerX, centerY, feetY, pxPerBlock, bodyYaw, height);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
