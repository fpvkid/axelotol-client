package axelotol.modules.impl.cosmetics;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

public class AccessoryFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    private record HeadFit(float scaleMul, float forwardAdd, float liftAdd) {}
    private record BackEntry(String folder, String geo, String tex, boolean animated) {}

    private static final Map<String, BackEntry> BACK_ENTRIES = new HashMap<>();
    private static final Map<String, EvoGeoModel> EVO_CACHE = new HashMap<>();

    static {
        BACK_ENTRIES.put("Рюкзак Adidas", new BackEntry("backpacks", "adidas", "adidas", false));
        BACK_ENTRIES.put("Рюкзак Gucci", new BackEntry("backpacks", "gucci", "gucci", false));
        BACK_ENTRIES.put("Рюкзак Hermes", new BackEntry("backpacks", "hermes", "hermes", false));
        BACK_ENTRIES.put("Рюкзак Labubu", new BackEntry("backpacks", "labubu", "labubu", false));
        BACK_ENTRIES.put("Рюкзак Louis Vuitton", new BackEntry("backpacks", "lui_vuitton", "lui_vuitton", false));
        BACK_ENTRIES.put("Посох мага", new BackEntry("backpacks", "mage_staff", "mage_staff", false));
        BACK_ENTRIES.put("Рюкзак Nike", new BackEntry("backpacks", "nike", "nike", false));
        BACK_ENTRIES.put("Рюкзак Snoopy", new BackEntry("backpacks", "snoopy", "snoopy", false));

        BACK_ENTRIES.put("Крылья Ангела", new BackEntry("wings", "angel", "angel_white", false));
        BACK_ENTRIES.put("Крылья Синего дракона", new BackEntry("wings", "blue_dragon", "blue_dragon", true));
        BACK_ENTRIES.put("Тёмные крылья", new BackEntry("wings", "dark", "dark", true));
        BACK_ENTRIES.put("Крылья Демона", new BackEntry("wings", "demon", "demon_red", false));
        BACK_ENTRIES.put("Крылья Дракона", new BackEntry("wings", "dragon", "baby_dragon_white", false));
        BACK_ENTRIES.put("Пасхальные крылья", new BackEntry("wings", "easter", "easter", true));
        BACK_ENTRIES.put("Крылья Гуля", new BackEntry("wings", "ghoul", "ghoul", true));
        BACK_ENTRIES.put("Крылья Пульс", new BackEntry("wings", "pulse", "pulse", true));
        BACK_ENTRIES.put("Крылья Рокера", new BackEntry("wings", "rocker", "rocker", true));
        BACK_ENTRIES.put("Крылья Паука", new BackEntry("wings", "spider", "spider", true));
        BACK_ENTRIES.put("Крылья Трезубца", new BackEntry("wings", "trident", "trident", true));
        BACK_ENTRIES.put("Крылья Вулкана", new BackEntry("wings", "vulcano", "vulcano", true));
        BACK_ENTRIES.put("Крылья WOTA", new BackEntry("wings", "wota", "wota", true));
    }

    public AccessoryFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    private static HeadFit detectFit(ItemStack headStack) {
        if (headStack == null || headStack.isEmpty()) {
            return new HeadFit(1.0f, 0.0f, 0.0f);
        }
        var equippable = headStack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null && equippable.slot() == EquipmentSlot.HEAD) {
            return new HeadFit(1.25f, -0.070f, -0.005f);
        }
        if (headStack.isOf(Items.CARVED_PUMPKIN)) {
            return new HeadFit(1.28f, -0.075f, 0.0f);
        }
        if (headStack.isOf(Items.PLAYER_HEAD) || headStack.isOf(Items.SKELETON_SKULL)
                || headStack.isOf(Items.WITHER_SKELETON_SKULL) || headStack.isOf(Items.ZOMBIE_HEAD)
                || headStack.isOf(Items.CREEPER_HEAD) || headStack.isOf(Items.PIGLIN_HEAD)) {
            return new HeadFit(1.15f, -0.045f, 0.0f);
        }
        return new HeadFit(1.22f, -0.060f, 0.0f);
    }

    @Override
    public void render(MatrixStack stack, OrderedRenderCommandQueue queue, int light,
                       PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        Accessories acc = Accessories.getInstance();
        if (acc == null || !CosmeticView.visible(state, acc, acc.targets)) return;

        if ("Очки".equals(acc.head.getSelected())) {
            renderGlasses(stack, queue, light, state, acc);
        } else if (acc.head.isSelected("Маска клоуна")) {
            renderHeadMask(stack, queue, light, state, acc, AccessoryModel.CLOWN_MASK);
        } else if (acc.head.isSelected("Маска хакера")) {
            renderHeadMask(stack, queue, light, state, acc, AccessoryModel.HACKER_MASK);
        }

        if (!acc.back.isSelected("Нет")) {
            renderBackEvo(stack, queue, light, acc);
        }
        if (acc.wrist.isSelected("Омнитрикс")) {
            renderWatchEvo(stack, queue, light, acc);
        }
    }

    private void renderBackEvo(MatrixStack stack, OrderedRenderCommandQueue queue, int light, Accessories acc) {
        String sel = acc.back.getSelected();
        BackEntry entry = BACK_ENTRIES.get(sel);
        if (entry == null) return;
        EvoGeoModel model = EVO_CACHE.computeIfAbsent(entry.folder() + "/" + entry.geo() + ":" + entry.tex(), k -> EvoGeoModel.load(
                "/assets/axelotol/evocosmetic/" + entry.folder() + "/" + entry.geo() + ".geo.json",
                entry.animated() ? "/assets/axelotol/evocosmetic/" + entry.folder() + "/" + entry.geo() + ".animation.json" : null,
                Identifier.of("axelotol", "textures/evocosmetic/" + entry.folder() + "/" + entry.tex() + ".png")
        ));
        if (model == null) return;

        RenderLayer layer = RenderLayers.entityCutoutNoCull(model.getTexture());
        String anim = model.getFirstAnimationName();
        float timeSec = (System.currentTimeMillis() % 100_000L) / 1000.0f;
        float sc = acc.scale.getValue();

        boolean isWings = "wings".equals(entry.folder());
        float baseY = isWings ? -0.14f : 0.34f;
        float baseZ = isWings ? 0.08f : 0.14f;
        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        getContextModel().body.applyTransform(stack);
        stack.translate(0f, baseY + acc.yOffset.getValue(), baseZ + acc.zOffset.getValue());
        stack.scale(-sc, -sc, sc);
        if (Math.abs(model.getCenterY()) > 0.45f) {
            stack.translate(0f, -model.getCenterY(), 0f);
        }
        queue.submitCustom(stack, layer, (mEntry, consumer) -> {
            MatrixStack local = new MatrixStack();
            local.peek().getPositionMatrix().set(mEntry.getPositionMatrix());
            local.peek().getNormalMatrix().set(mEntry.getNormalMatrix());
            model.render(local, consumer, light, anim, timeSec, null);
        });
        stack.pop();
    }

    private void renderWatchEvo(MatrixStack stack, OrderedRenderCommandQueue queue, int light, Accessories acc) {
        EvoGeoModel model = EVO_CACHE.computeIfAbsent("watch/omnitrix", k -> EvoGeoModel.load(
                "/assets/axelotol/evocosmetic/watch/omnitrix.geo.json",
                null,
                Identifier.of("axelotol", "textures/evocosmetic/watch/omnitrix.png")
        ));
        if (model == null) return;

        RenderLayer layer = RenderLayers.entityCutoutNoCull(model.getTexture());
        float sc = acc.scale.getValue();
        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        getContextModel().leftArm.applyTransform(stack);
        stack.translate(0.06f, 0.56f + acc.yOffset.getValue(), 0.0f + acc.zOffset.getValue());
        stack.scale(-sc, -sc, sc);
        stack.translate(6.64f / 16f, -15.25f / 16f, 0f);
        queue.submitCustom(stack, layer, (mEntry, consumer) -> {
            MatrixStack local = new MatrixStack();
            local.peek().getPositionMatrix().set(mEntry.getPositionMatrix());
            local.peek().getNormalMatrix().set(mEntry.getNormalMatrix());
            model.render(local, consumer, light, null, 0f, null);
        });
        stack.pop();
    }

    private void renderHeadMask(MatrixStack stack, OrderedRenderCommandQueue queue, int light,
                                PlayerEntityRenderState state, Accessories acc, AccessoryModel model) {
        if (model == null) return;
        RenderLayer layer = RenderLayers.entityCutoutNoCull(model.getTexture());
        HeadFit fit = detectFit(state.equippedHeadStack);
        float scale = 0.072f * fit.scaleMul() * acc.scale.getValue();
        float lift = fit.liftAdd() + acc.yOffset.getValue();
        float forward = -0.045f + fit.forwardAdd() + acc.zOffset.getValue();

        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        getContextModel().head.applyTransform(stack);
        stack.translate(0f, -0.25f + lift, forward);
        stack.scale(-scale, -scale, scale);
        stack.translate(-8f, -8f, -8f);

        queue.submitCustom(stack, layer, (entry, consumer) -> model.render(entry, consumer, light));
        stack.pop();
    }

    private void renderGlasses(MatrixStack stack, OrderedRenderCommandQueue queue, int light,
                               PlayerEntityRenderState state, Accessories acc) {
        AccessoryModel model = AccessoryModel.GLASSES;
        if (model == null) return;
        RenderLayer layer = RenderLayers.entityCutoutNoCull(model.getTexture());

        HeadFit fit = detectFit(state.equippedHeadStack);
        float scale = 0.021f * fit.scaleMul() * acc.scale.getValue();
        float lift = fit.liftAdd() + acc.yOffset.getValue();
        float forward = -0.265f + fit.forwardAdd() + acc.zOffset.getValue();

        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        getContextModel().head.applyTransform(stack);
        stack.translate(0f, -0.225f + lift, forward);
        stack.scale(-scale, -scale, scale);
        stack.translate(0f, -2.5f, 0f);

        queue.submitCustom(stack, layer, (entry, consumer) -> model.render(entry, consumer, light));
        stack.pop();
    }
}
