package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.math.MathUtils;
import axelotol.util.render.GlowSprites;
import axelotol.util.render.Render3D;
import axelotol.util.render.clientpipeline.ClientPipelines;
import axelotol.util.theme.Palette;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.awt.Color;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "Fireflies", category = ModuleCategory.RENDER, description = "Светящиеся светлячки и энергетические орбиты вокруг игрока")
public class Fireflies extends ModuleStructure {
    static final RenderLayer SPRITE_LAYER = ClientPipelines.WORLD_PARTICLES_GLOW.apply(GlowSprites.GLOW);
    static final int MAX_ORBS = 24;
    static final int TAIL_PTS = 12;

    final SelectSetting style = new SelectSetting("Стиль", "Траектория движения")
            .value("Светлячки", "Атомные орбиты", "Двойная спираль")
            .selected("Светлячки");
    final SliderSettings count = new SliderSettings("Количество", "Число светящихся сфер")
            .range(4f, 24f)
            .setValue(12f);
    final SliderSettings radius = new SliderSettings("Радиус", "Дистанция от игрока")
            .range(0.7f, 3.0f)
            .setValue(1.45f);
    final SliderSettings speed = new SliderSettings("Скорость", "Скорость полёта")
            .range(0.4f, 2.5f)
            .setValue(1.0f);
    final SliderSettings tail = new SliderSettings("Хвост", "Длина шлейфа за каждой сферой")
            .range(0.2f, 1.4f)
            .setValue(0.8f);
    final BooleanSetting firstPerson = new BooleanSetting("От 1-го лица", "Показывать эффект от первого лица")
            .setValue(true);
    final SelectSetting colorMode = new SelectSetting("Окраска", "Цветовая схема")
            .value("Тема", "Радуга", "Свой")
            .selected("Тема");
    final ColorSetting customColor = new ColorSetting("Цвет", "Основной цвет сфер")
            .value(0xFF64E8FF)
            .visible(() -> colorMode.isSelected("Свой"));

    final Orb[] orbs = new Orb[MAX_ORBS];
    Vec3d anchor;
    float simTime;
    long lastFrame = -1L;

    public Fireflies() {
        super();
        for (int i = 0; i < MAX_ORBS; i++) orbs[i] = new Orb();
        settings(style, count, radius, speed, tail, firstPerson, colorMode, customColor);
    }

    @Override
    public void deactivate() {
        resetState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        resetState();
    }

    private void resetState() {
        anchor = null;
        simTime = 0f;
        lastFrame = -1L;
        for (Orb orb : orbs) orb.reset();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (!isState() || mc.player == null || mc.world == null) return;
        if (mc.options.getPerspective().isFirstPerson() && !firstPerson.isValue()) return;

        long now = System.currentTimeMillis();
        float dtSec = lastFrame < 0L ? (1f / 60f) : MathHelper.clamp((now - lastFrame) / 1000f, 0.001f, 0.08f);
        lastFrame = now;
        simTime += dtSec * speed.getValue();

        Vec3d playerPos = mc.player.getLerpedPos(event.getPartialTicks());
        if (anchor == null || anchor.distanceTo(playerPos) > 8.0) {
            anchor = playerPos;
        } else {
            double k = 1.0 - Math.exp(-dtSec * 9.0);
            anchor = new Vec3d(
                    MathHelper.lerp(k, anchor.x, playerPos.x),
                    MathHelper.lerp(k, anchor.y, playerPos.y),
                    MathHelper.lerp(k, anchor.z, playerPos.z));
        }

        int n = MathHelper.clamp(Math.round(count.getValue()), 1, MAX_ORBS);
        float baseR = radius.getValue();
        float bodyH = mc.player.getHeight();
        float tailScale = tail.getValue();
        String mode = style.getSelected();
        long sampleMs = Math.max(12L, Math.round(24f / Math.max(0.4f, tailScale)));

        Matrix4f mat = event.getStack().peek().getPositionMatrix();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Quaternionf camRot = mc.gameRenderer.getCamera().getRotation();
        VertexConsumerProvider.Immediate provider = mc.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer sprites = provider.getBuffer(SPRITE_LAYER);

        for (int i = 0; i < n; i++) {
            Orb orb = orbs[i];
            Vec3d offset = computeOffset(mode, i, n, baseR, bodyH, simTime);
            double ox = anchor.x + offset.x;
            double oy = anchor.y + offset.y;
            double oz = anchor.z + offset.z;
            orb.record(ox, oy, oz, now, sampleMs);

            int rgb = pickColor(i, n, now);
            float pulse = 0.85f + 0.15f * MathHelper.sin(simTime * 3.4f + i * 1.1f);
            float outerSize = 0.16f * pulse;
            float midSize = 0.085f * pulse;
            float coreSize = 0.038f;
            int coreCol = ColorUtil.lerpColor(rgb, 0xFFFFFFFF, 0.55f);

            GlowSprites.billboard(mat, sprites, cam, camRot, ox, oy, oz, outerSize, ColorUtil.withAlpha(rgb, (int) (95f * pulse)));
            GlowSprites.billboard(mat, sprites, cam, camRot, ox, oy, oz, midSize, ColorUtil.withAlpha(rgb, (int) (185f * pulse)));
            GlowSprites.billboard(mat, sprites, cam, camRot, ox, oy, oz, coreSize, ColorUtil.withAlpha(coreCol, 245));

            drawTail(orb, rgb, tailScale);
        }
        provider.draw(SPRITE_LAYER);
    }

    private static Vec3d computeOffset(String mode, int idx, int count, float r, float h, float t) {
        double phase = idx * (MathUtils.PI2 / count);
        if ("Атомные орбиты".equals(mode)) {
            int plane = idx % 3;
            double ang = t * 1.9 + phase;
            double lx = Math.cos(ang) * r;
            double lz = Math.sin(ang) * r;
            double cy = h * 0.52;
            if (plane == 0) {
                return new Vec3d(lx, cy + lz * 0.62, lz * 0.78);
            } else if (plane == 1) {
                return new Vec3d(lx, cy - lz * 0.62, lz * 0.78);
            } else {
                return new Vec3d(lx * 0.94, cy + Math.sin(ang * 2.0) * 0.12, lz * 0.94);
            }
        }
        if ("Двойная спираль".equals(mode)) {
            double strand = (idx % 2) * Math.PI;
            double local = idx / (double) Math.max(1, count);
            double ang = t * 2.1 + local * MathUtils.PI2 + strand;
            double sy = 0.14 + (0.5 + 0.5 * Math.sin(t * 1.4 + local * MathUtils.PI2 + strand)) * (h - 0.05);
            double sr = r * (0.72 + 0.18 * Math.sin(local * Math.PI));
            return new Vec3d(Math.cos(ang) * sr, sy, Math.sin(ang) * sr);
        }
        double ang = t * (1.15 + (idx % 3) * 0.22) + phase;
        double wander = r * (0.82 + 0.24 * Math.sin(t * 1.4 + idx * 1.7));
        double py = 0.22 + (0.5 + 0.5 * Math.sin(t * 1.65 + idx * 2.1)) * (h - 0.1);
        return new Vec3d(Math.cos(ang) * wander, py, Math.sin(ang) * wander);
    }

    private static void drawTail(Orb orb, int rgb, float tailScale) {
        if (orb.count < 2) return;
        int len = orb.count;
        int oldest = (orb.head - len + TAIL_PTS) % TAIL_PTS;
        double px = 0, py = 0, pz = 0;
        float pf = 0f;
        for (int s = 0; s < len; s++) {
            int posIdx = (oldest + s) % TAIL_PTS;
            double x = orb.xs[posIdx];
            double y = orb.ys[posIdx];
            double z = orb.zs[posIdx];
            float f = (s + 1) / (float) len;
            if (s > 0) {
                double distSq = (x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz);
                if (distSq < 1.5) {
                    float w = (0.5f + 1.7f * f) * MathHelper.clamp(tailScale, 0.5f, 1.4f);
                    int c0 = ColorUtil.withAlpha(rgb, (int) (pf * pf * 195f));
                    int c1 = ColorUtil.withAlpha(rgb, (int) (f * f * 195f));
                    Render3D.drawLine(px, py, pz, x, y, z, c0, c1, w, true);
                }
            }
            px = x;
            py = y;
            pz = z;
            pf = f;
        }
    }

    private int pickColor(int idx, int n, long now) {
        if (colorMode.isSelected("Радуга")) {
            float hue = ((now % 3000L) / 3000f + idx / (float) Math.max(1, n)) % 1f;
            return Color.HSBtoRGB(hue, 0.72f, 1.0f);
        }
        if (colorMode.isSelected("Свой")) {
            int base = customColor.getColor();
            float mix = 0.5f + 0.5f * MathHelper.sin(simTime * 1.8f + idx * 0.7f);
            return ColorUtil.lerpColor(base, ColorUtil.lerpColor(base, 0xFFFFFFFF, 0.35f), mix * 0.5f);
        }
        float mix = 0.5f + 0.5f * MathHelper.sin(simTime * 1.6f + idx * (float) MathUtils.PI2 / Math.max(1, n));
        return ColorUtil.lerpColor(Palette.accent(), Palette.accentSoft(), mix);
    }

    private static final class Orb {
        final double[] xs = new double[TAIL_PTS];
        final double[] ys = new double[TAIL_PTS];
        final double[] zs = new double[TAIL_PTS];
        int head;
        int count;
        long lastSample;

        void reset() {
            head = 0;
            count = 0;
            lastSample = 0L;
        }

        void record(double x, double y, double z, long now, long intervalMs) {
            if (count > 0 && now - lastSample < intervalMs) {
                int prev = (head - 1 + TAIL_PTS) % TAIL_PTS;
                if (Math.abs(x - xs[prev]) + Math.abs(y - ys[prev]) + Math.abs(z - zs[prev]) < 0.025) return;
                xs[prev] = x;
                ys[prev] = y;
                zs[prev] = z;
                return;
            }
            xs[head] = x;
            ys[head] = y;
            zs[head] = z;
            head = (head + 1) % TAIL_PTS;
            if (count < TAIL_PTS) count++;
            lastSample = now;
        }
    }
}
