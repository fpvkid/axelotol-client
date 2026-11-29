package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.render.GlowSprites;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "HitEffect", category = ModuleCategory.RENDER, description = "Световой эффект попадания: вспышка, волна и искры")
public class HitEffect extends ModuleStructure {

    private static final Identifier GLOW = Identifier.of("axelotol", "images/particle/glow.png");
    private static final int MAX_IMPACTS = 6;
    private static final BlockPos.Mutable POS = new BlockPos.Mutable();

    final List<Impact> impacts = new ArrayList<>();

    float frameRadius, frameDensity;
    int frameColor, frameSecondary;

    public SelectSetting style = new SelectSetting("Стиль", "Композиция эффекта попадания")
            .value("Волна", "Вспышка", "Искры")
            .selected("Волна");

    public ColorSetting color = new ColorSetting("Основной цвет", "Цвет ядра вспышки")
            .value(0xFF59C7FF);

    public ColorSetting secondaryColor = new ColorSetting("Второй цвет", "Цвет внешних частиц")
            .value(0xFFC86BFF);

    public SliderSettings radius = new SliderSettings("Размер", "Максимальный размер эффекта")
            .range(0.8F, 4.0F)
            .setValue(1.9F);

    public SliderSettings duration = new SliderSettings("Длительность", "Время жизни эффекта")
            .range(260, 1100)
            .setValue(560);

    public SliderSettings density = new SliderSettings("Частицы", "Количество искр и сегментов волны")
            .range(0.5F, 1.6F)
            .setValue(1.0F);

    GroupSetting composition = new GroupSetting("Композиция", "Стиль, размер и длительность")
            .setValue(true)
            .settings(style, radius, duration, density);

    GroupSetting palette = new GroupSetting("Палитра", "Цвета эффекта")
            .setValue(true)
            .settings(color, secondaryColor);

    public static HitEffect getInstance() {
        return Instance.get(HitEffect.class);
    }

    public HitEffect() {
        super();
        settings(composition, palette);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        impacts.clear();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        Entity target = event.getTarget();
        if (target == null || mc.world == null) return;

        Vec3d center = target.getBoundingBox().getCenter();
        impacts.add(new Impact(center, findGroundY(center), System.currentTimeMillis(),
                ThreadLocalRandom.current().nextFloat() * MathHelper.TAU));
        while (impacts.size() > MAX_IMPACTS) impacts.remove(0);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || impacts.isEmpty()) return;

        long now = System.currentTimeMillis();
        float life = duration.getValue();
        for (int i = impacts.size() - 1; i >= 0; i--) {
            if (now - impacts.get(i).startedAt >= life) impacts.remove(i);
        }
        if (impacts.isEmpty()) return;

        VertexConsumerProvider.Immediate provider = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer consumer = GlowSprites.consumer(provider);

        var camera = mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        Quaternionf camRot = camera.getRotation();
        Matrix4f base = event.getStack().peek().getPositionMatrix();

        frameRadius = radius.getValue();
        frameDensity = density.getValue();
        frameColor = color.getColor();
        frameSecondary = secondaryColor.getColor();
        String selected = style.getSelected();

        for (int i = 0, n = impacts.size(); i < n; i++) {
            Impact impact = impacts.get(i);
            float progress = MathHelper.clamp((now - impact.startedAt) / life, 0f, 1f);
            float fade = 1f - progress;
            fade *= fade;

            switch (selected) {
                case "Вспышка" -> {
                    flash(base, consumer, cam, camRot, impact, progress, fade);
                    sparks(base, consumer, cam, camRot, impact, progress, fade, 0.45f);
                }
                case "Искры" -> {
                    flash(base, consumer, cam, camRot, impact, progress, fade * 0.55f);
                    sparks(base, consumer, cam, camRot, impact, progress, fade, 1f);
                }
                default -> {
                    flash(base, consumer, cam, camRot, impact, progress, fade * 0.8f);
                    wave(base, consumer, cam, impact, progress, fade);
                    sparks(base, consumer, cam, camRot, impact, progress, fade, 0.6f);
                }
            }
        }

        provider.draw();
    }

    private void flash(Matrix4f base, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                       Impact impact, float progress, float fade) {
        float pop = progress < 0.16f ? progress / 0.16f : 1f;
        float grow = easeOut(Math.min(1f, progress * 2.4f));
        float size = frameRadius * (0.42f + grow * 0.5f);
        int core = ColorUtil.withAlpha(mix(0.15f), (int) (fade * pop * 235f));
        int halo = ColorUtil.withAlpha(mix(0.6f), (int) (fade * pop * 110f));

        Vec3d center = impact.center;
        GlowSprites.billboard(base, consumer, cam, camRot, center.x, center.y, center.z, size * 1.9f, halo);
        GlowSprites.billboard(base, consumer, cam, camRot, center.x, center.y, center.z, size, core);
    }

    private void wave(Matrix4f base, VertexConsumer consumer, Vec3d cam, Impact impact,
                      float progress, float fade) {
        int segments = Math.max(18, (int) (30 * frameDensity));
        float step = MathHelper.TAU / segments;

        for (int ring = 0; ring < 2; ring++) {
            float delayed = MathHelper.clamp(progress * 1.25f - ring * 0.18f, 0f, 1f);
            if (delayed <= 0f) continue;

            float eased = easeOut(delayed);
            float ringRadius = frameRadius * 1.35f * eased * (1f - ring * 0.22f);
            float blob = frameRadius * (0.30f - 0.12f * delayed) * (1f - ring * 0.2f);
            float ringFade = fade * (1f - delayed * 0.35f) * (ring == 0 ? 1f : 0.55f);
            if (ringFade <= 0.01f || blob <= 0.01f) continue;

            int alpha = (int) (ringFade * 170f);
            float phase = impact.phase + delayed * 0.7f;

            for (int index = 0; index < segments; index++) {
                float angle = phase + index * step;
                double x = impact.center.x + Math.cos(angle) * ringRadius;
                double z = impact.center.z + Math.sin(angle) * ringRadius;
                double y = surfaceY(x, z, impact.groundY) + 0.03;

                float chroma = 0.5f + 0.5f * MathHelper.sin(angle * 2f - progress * 6f);
                GlowSprites.ground(base, consumer, cam, x, y, z, blob, ColorUtil.withAlpha(mix(chroma), alpha));
            }
        }
    }

    private void sparks(Matrix4f base, VertexConsumer consumer, Vec3d cam, Quaternionf camRot,
                        Impact impact, float progress, float fade, float amount) {
        int count = Math.max(4, (int) (14 * frameDensity * amount));
        float travel = easeOut(Math.min(1f, progress * 1.3f));
        float step = MathHelper.TAU / count;
        Vec3d center = impact.center;

        for (int index = 0; index < count; index++) {
            float seed = hash(index * 17.31f + impact.phase * 9.7f);
            float seed2 = hash(index * 8.13f + 3.7f);
            float angle = impact.phase + index * step + (seed - 0.5f) * 0.55f;
            float reach = frameRadius * (0.55f + seed2 * 0.75f);
            float lift = 0.35f + seed * 1.15f;

            double headX = center.x + Math.cos(angle) * reach * travel;
            double headZ = center.z + Math.sin(angle) * reach * travel;
            double headY = center.y + lift * travel - 1.7f * travel * travel * (0.35f + seed2 * 0.5f);

            float size = frameRadius * (0.13f + seed * 0.07f) * (1f - travel * 0.55f);
            if (size <= 0.005f) continue;

            int tintBase = mix(seed);
            for (int tail = 2; tail >= 0; tail--) {
                float t = Math.max(0f, 1f - tail * 0.16f);
                double px = center.x + (headX - center.x) * t;
                double py = center.y + (headY - center.y) * t;
                double pz = center.z + (headZ - center.z) * t;
                float alpha = fade * (tail == 0 ? 210f : 70f / tail);
                GlowSprites.billboard(base, consumer, cam, camRot, px, py, pz,
                        size * (tail == 0 ? 1f : 0.72f), ColorUtil.withAlpha(tintBase, (int) alpha));
            }
        }
    }

    private int mix(float amount) {
        return ColorUtil.lerpColor(frameColor, frameSecondary, MathHelper.clamp(amount, 0f, 1f));
    }

    private static float easeOut(float t) {
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private double findGroundY(Vec3d position) {
        int x = MathHelper.floor(position.x);
        int y = MathHelper.floor(position.y);
        int z = MathHelper.floor(position.z);
        for (int offset = 0; offset <= 8; offset++) {
            double surface = blockSurface(x, y - offset, z);
            if (!Double.isNaN(surface)) return surface;
        }
        return position.y;
    }

    private double surfaceY(double x, double z, double expectedY) {
        int bx = MathHelper.floor(x);
        int by = MathHelper.floor(expectedY + 2.0);
        int bz = MathHelper.floor(z);
        for (int offset = 0; offset <= 4; offset++) {
            double surface = blockSurface(bx, by - offset, bz);
            if (!Double.isNaN(surface)) return surface;
        }
        return expectedY;
    }

    private double blockSurface(int x, int y, int z) {
        if (mc.world == null) return Double.NaN;
        POS.set(x, y, z);
        if (!mc.world.isInBuildLimit(POS)) return Double.NaN;
        BlockState state = mc.world.getBlockState(POS);
        if (state.isAir()) return Double.NaN;
        VoxelShape shape = state.getCollisionShape(mc.world, POS);
        if (shape.isEmpty()) return Double.NaN;
        return y + shape.getMax(Direction.Axis.Y);
    }

    private float hash(float value) {
        return MathHelper.fractionalPart((float) Math.sin(value * 12.9898F) * 43758.5453F);
    }

    private record Impact(Vec3d center, double groundY, long startedAt, float phase) {
    }
}
