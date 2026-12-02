package axelotol.modules.impl.render;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.render.GlowSprites;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

@FunctionRegister(
        name = "HandSmoke",
        category = ModuleCategory.RENDER,
        description = "Плавный дым, пламя и искры от рук и оружия от первого лица"
)
public class HandSmoke extends ModuleStructure {
    private static final class SmokePuff {
        double x, y, z;
        double vx, vy, vz;
        float age, maxAge;
        float size;
        float seed;
        int col1, col2;
    }

    private final SelectSetting style = new SelectSetting("Стиль", "Вид шлейфа от руки")
            .value("Дым", "Пламя", "Неон", "Магия")
            .selected("Неон");

    private final ColorSetting color = new ColorSetting("Цвет", "Основной цвет дыма/искр")
            .value(0xFF60CDFF);

    private final ColorSetting color2 = new ColorSetting("Второй цвет", "Цвет затухания")
            .value(0xFFB366FF);

    private final SliderSettings density = new SliderSettings("Плотность", "Частота частиц от руки")
            .range(0.3f, 2.5f).setValue(1.0f);

    private final SliderSettings size = new SliderSettings("Размер", "Размер частиц")
            .range(0.5f, 2.0f).setValue(1.0f);

    private final BooleanSetting boostSwing = new BooleanSetting("Усиление при ударе", "Больше искр при взмахе рукой/ножом")
            .setValue(true);

    private final List<SmokePuff> puffs = new ArrayList<>();
    private final Random random = new Random();
    private long lastFrameNs;
    private float spawnAccum;

    public HandSmoke() {
        settings(style, color, color2, density, size, boostSwing);
    }

    @Override
    public void deactivate() {
        super.deactivate();
        puffs.clear();
        spawnAccum = 0f;
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || !mc.options.getPerspective().isFirstPerson()) return;
        long now = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016f : Math.min(0.05f, (now - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = now;

        var cam = mc.gameRenderer.getCamera();
        Vec3d camPos = cam.getCameraPos();
        Vec3d forward = Vec3d.fromPolar(cam.getPitch(), cam.getYaw()).normalize();
        Vec3d right = forward.crossProduct(new Vec3d(0, 1, 0)).normalize();
        Vec3d up = right.crossProduct(forward).normalize();

        float swing = mc.player.getHandSwingProgress(event.getPartialTicks());
        float swingMul = (boostSwing.isValue() && swing > 0.01f) ? 2.8f : 1.0f;
        spawnAccum += dt * 36f * density.getValue() * swingMul;

        while (spawnAccum >= 1f && puffs.size() < 280) {
            spawnAccum -= 1f;
            SmokePuff p = new SmokePuff();
            float swingX = (float) Math.sin(swing * Math.PI) * -0.22f;
            float swingY = (float) Math.sin(swing * Math.PI) * 0.14f;
            Vec3d origin = camPos
                    .add(forward.multiply(0.50))
                    .add(right.multiply(0.24 + swingX + (random.nextFloat() - 0.5f) * 0.05f))
                    .add(up.multiply(-0.18 + swingY + (random.nextFloat() - 0.5f) * 0.04f));

            p.x = origin.x;
            p.y = origin.y;
            p.z = origin.z;

            String mode = style.getSelected();
            float rise = "Пламя".equals(mode) ? 0.34f : ("Дым".equals(mode) ? 0.18f : 0.24f);
            p.vx = (random.nextFloat() - 0.5f) * 0.12f + forward.x * 0.05f;
            p.vy = rise * (0.7f + random.nextFloat() * 0.5f);
            p.vz = (random.nextFloat() - 0.5f) * 0.12f + forward.z * 0.05f;
            p.age = 0f;
            p.maxAge = "Дым".equals(mode) ? (0.95f + random.nextFloat() * 0.45f) : (0.60f + random.nextFloat() * 0.35f);
            p.size = (0.075f + random.nextFloat() * 0.055f) * size.getValue();
            p.seed = random.nextFloat() * 6.283f;
            if ("Пламя".equals(mode)) {
                p.col1 = 0xFFFFB74D;
                p.col2 = 0xFFFF3D00;
            } else {
                p.col1 = color.getColorNoAlpha();
                p.col2 = color2.getColorNoAlpha();
            }
            puffs.add(p);
        }

        if (puffs.isEmpty()) return;
        VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer vc = GlowSprites.consumer(consumers);
        Matrix4f base = event.getStack().peek().getPositionMatrix();
        Quaternionf camRot = cam.getRotation();

        Iterator<SmokePuff> it = puffs.iterator();
        while (it.hasNext()) {
            SmokePuff p = it.next();
            p.age += dt;
            if (p.age >= p.maxAge) {
                it.remove();
                continue;
            }
            float swirl = (float) Math.sin(p.age * 6.0f + p.seed) * 0.09f;
            p.x += (p.vx + right.x * swirl) * dt;
            p.y += p.vy * dt;
            p.z += (p.vz + right.z * swirl) * dt;
            p.vx *= 0.96;
            p.vz *= 0.96;

            float life = p.age / p.maxAge;
            float fade = (float) Math.sin(Math.min(1f, life) * Math.PI);
            int alpha = Math.max(0, Math.min(115, (int) (fade * 88f)));
            int r1 = (p.col1 >> 16) & 0xFF, g1 = (p.col1 >> 8) & 0xFF, b1 = p.col1 & 0xFF;
            int r2 = (p.col2 >> 16) & 0xFF, g2 = (p.col2 >> 8) & 0xFF, b2 = p.col2 & 0xFF;
            int rr = (int) (r1 + (r2 - r1) * life);
            int gg = (int) (g1 + (g2 - g1) * life);
            int bb = (int) (b1 + (b2 - b1) * life);
            int col = (alpha << 24) | (rr << 16) | (gg << 8) | bb;

            float sz = p.size * (0.65f + life * 1.15f);
            GlowSprites.billboard(base, vc, camPos, camRot, p.x, p.y, p.z, sz, col);
        }
        consumers.draw();
    }
}
