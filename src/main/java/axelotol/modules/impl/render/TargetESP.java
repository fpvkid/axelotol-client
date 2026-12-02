package axelotol.modules.impl.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import axelotol.util.IMinecraft;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.AimBot;
import axelotol.modules.impl.combat.AutoCrystal;
import axelotol.modules.impl.combat.ProjectileHelper;
import axelotol.modules.impl.combat.TriggerBot;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.theme.Palette;
import axelotol.util.ColorUtil;
import axelotol.util.animations.Animation;
import axelotol.util.animations.Direction;
import axelotol.util.animations.OutBack;
import axelotol.util.math.MathUtils;
import axelotol.util.render.GlowSprites;
import axelotol.util.render.clientpipeline.ClientPipelines;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "TargetEsp", category = ModuleCategory.RENDER, description = "Подсвечивает текущую цель")
public class TargetESP extends ModuleStructure implements IMinecraft {

    private static TargetESP instance;

    public static TargetESP getInstance() {
        return instance;
    }

    Animation espAnim = new OutBack().setMs(320).setValue(1);

    static final Identifier GHOST_TEXTURE = Identifier.of("axelotol", "images/particle/ghost-glow.png");
    static final Matrix4f BASE = new Matrix4f();
    static final Matrix4f MAT = new Matrix4f();
    static final float DEG = (float) (Math.PI / 180.0);
    static final int RING_SEG = 96;
    static final double[] RING_COS = new double[RING_SEG + 1];
    static final double[] RING_SIN = new double[RING_SEG + 1];
    static RenderLayer ghostLayer;
    float[] trailSin = new float[48];
    float[] trailCos = new float[48];

    static {
        for (int i = 0; i <= RING_SEG; i++) {
            double ang = i * MathUtils.PI2 / RING_SEG;
            RING_COS[i] = Math.cos(ang);
            RING_SIN[i] = -Math.sin(ang);
        }
    }

    SelectSetting mode = new SelectSetting("Режим", "Стиль подсветки цели")
            .value("Круг", "Призраки")
            .selected("Круг");
    SelectSetting circleStyle = new SelectSetting("Стиль круга", "Форма круговой ауры")
            .value("Волна", "Двойной", "Комета")
            .selected("Волна")
            .visible(() -> mode.isSelected("Круг"));
    SliderSettings glowSize = new SliderSettings("Размер", "Масштаб эффекта")
            .range(0.5f, 2.5f);
    SliderSettings trailLength = new SliderSettings("Шлейф", "Высота свечения за кольцом")
            .range(0.25f, 1.4f)
            .visible(() -> mode.isSelected("Круг"));
    SliderSettings animationSpeed = new SliderSettings("Скорость анимации", "Множитель скорости вращения и пульсации")
            .range(0.5f, 2.5f);

    Vec3d smoothedPos = null;
    LivingEntity lastTarget = null;
    float hurtProgress = 0;
    float ghostPhase = 0f;
    float circlePhase = 0f;
    double smoothHeight;
    boolean hasSmoothHeight;

    long lastFrameTime = System.currentTimeMillis();
    static final float TARGET_FPS = 60f;
    static final float TARGET_FRAME_TIME = 1000f / TARGET_FPS;

    public TargetESP() {
        super();
        instance = this;
        glowSize.setValue(1.0f);
        trailLength.setValue(0.85f);
        animationSpeed.setValue(1.0f);
        settings(mode, circleStyle, glowSize, trailLength, animationSpeed);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        smoothedPos = null;
        lastTarget = null;
        hurtProgress = 0.0F;
        ghostPhase = 0.0F;
        circlePhase = 0.0F;
        hasSmoothHeight = false;
    }

    private boolean isValidTarget(LivingEntity entity) {
        return entity != null && entity.isAlive() && !entity.isRemoved()
                && mc.world != null && mc.world.getEntityById(entity.getId()) == entity;
    }

    private float getDeltaTime() {
        long currentTime = System.currentTimeMillis();
        float deltaMs = currentTime - lastFrameTime;
        lastFrameTime = currentTime;
        deltaMs = Math.max(1f, Math.min(deltaMs, 100f));
        return deltaMs / TARGET_FRAME_TIME;
    }

    @EventHandler
    public void onRender3D(WorldRenderEvent e) {
        if (!isState() || mc.player == null || mc.world == null) return;

        float deltaTime = getDeltaTime();
        LivingEntity target = null;

        if (kkkkk.getInstance() != null && kkkkk.getInstance().isState() && isValidTarget(kkkkk.target)) {
            target = kkkkk.target;
        } else if (AutoCrystal.getInstance() != null && AutoCrystal.getInstance().isState() && isValidTarget(AutoCrystal.target)) {
            target = AutoCrystal.target;
        } else if (AimBot.getInstance() != null && AimBot.getInstance().isState() && isValidTarget(AimBot.getInstance().target)) {
            target = AimBot.getInstance().target;
        } else if (ProjectileHelper.getInstance() != null && ProjectileHelper.getInstance().isState() && isValidTarget(ProjectileHelper.getInstance().currentTarget)) {
            target = ProjectileHelper.getInstance().currentTarget;
        } else if (TriggerBot.getInstance() != null && TriggerBot.getInstance().isState() && isValidTarget(TriggerBot.getInstance().target)) {
            target = TriggerBot.getInstance().target;
        }

        if (target != null) {
            if (lastTarget != target) {
                smoothedPos = null;
                hasSmoothHeight = false;
            }
            espAnim.setDirection(Direction.FORWARDS);
            lastTarget = target;
        } else {
            espAnim.setDirection(Direction.BACKWARDS);
            if (lastTarget != null && (lastTarget.isRemoved() || mc.world.getEntityById(lastTarget.getId()) != lastTarget)) {
                lastTarget = null;
                smoothedPos = null;
                hasSmoothHeight = false;
                return;
            }
        }

        float alpha = espAnim.getOutput().floatValue();
        if (alpha <= 0.001f) {
            smoothedPos = null;
            lastTarget = null;
            hasSmoothHeight = false;
            return;
        }

        ghostPhase += deltaTime * animationSpeed.getValue() * 16f;
        if (ghostPhase > 100000f) ghostPhase = 0f;

        if (lastTarget != null) {
            float hurtDecay = 0.1f * deltaTime;
            hurtProgress = lastTarget.hurtTime > 0 ? (float) lastTarget.hurtTime / 10f : Math.max(0, hurtProgress - hurtDecay);
        }

        float partialTicks = e.getPartialTicks();
        Vec3d targetPos = (target != null) ? target.getLerpedPos(partialTicks) : (lastTarget != null ? lastTarget.getLerpedPos(partialTicks) : null);
        if (targetPos == null) return;

        if (smoothedPos == null) {
            smoothedPos = targetPos;
        } else {
            double lag = smoothedPos.distanceTo(targetPos);
            if (lag > 10.0) {
                smoothedPos = targetPos;
            } else {
                float responsiveness = 0.22f + (float) Math.min(0.55, lag * 0.30);
                float smoothingFactor = Math.min(1.0f, deltaTime * responsiveness * animationSpeed.getValue());
                smoothedPos = new Vec3d(
                        MathHelper.lerp(smoothingFactor, smoothedPos.x, targetPos.x),
                        MathHelper.lerp(smoothingFactor, smoothedPos.y, targetPos.y),
                        MathHelper.lerp(smoothingFactor, smoothedPos.z, targetPos.z)
                );
            }
        }

        MatrixStack stack = e.getStack();
        VertexConsumerProvider.Immediate provider = mc.getBufferBuilders().getEntityVertexConsumers();
        Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();
        if (mode.isSelected("Круг")) {
            circlePhase += deltaTime * animationSpeed.getValue() * 0.06f;
            if (circlePhase > (float) MathUtils.PI2 * 512f) circlePhase -= (float) MathUtils.PI2 * 512f;
            renderCircleMode(stack, provider, camPos, lastTarget, smoothedPos, alpha, deltaTime);
            return;
        }
        BASE.set(stack.peek().getPositionMatrix())
                .translate((float) (smoothedPos.x - camPos.x), (float) (smoothedPos.y - camPos.y), (float) (smoothedPos.z - camPos.z));
        renderGhost(provider, lastTarget, alpha, ghostPhase);
        provider.draw();
    }

    private static double wave01(double phase) {
        double s = 0.5 - 0.5 * Math.cos(phase);
        return 0.5 - 0.5 * Math.cos(s * Math.PI);
    }

    private static double waveVel(double phase) {
        double s = 0.5 - 0.5 * Math.cos(phase);
        double v = Math.sin(s * Math.PI) * Math.sin(phase);
        return Math.signum(v) * Math.pow(Math.abs(v), 0.72);
    }

    private void renderCircleMode(MatrixStack stack, VertexConsumerProvider.Immediate provider, Vec3d camPos,
                                  LivingEntity target, Vec3d pos, float alpha, float deltaTime) {
        double rawH = Math.max(0.6f, target != null ? target.getHeight() : 1.8f);
        if (!hasSmoothHeight) {
            smoothHeight = rawH;
            hasSmoothHeight = true;
        } else {
            double k = 1.0 - Math.pow(1.0 - 0.22, deltaTime);
            smoothHeight = MathHelper.lerp(k, smoothHeight, rawH);
        }
        float a = MathHelper.clamp(alpha, 0f, 1f);
        float hit = Math.min(hurtProgress * 2f, 1f);
        float punch = (float) Math.sin(hit * Math.PI);
        float size = glowSize.getValue();
        float r = Math.max(0.36f, (target != null ? target.getWidth() : 0.6f) * 0.80f) * size * a * (1f + punch * 0.14f);
        double ringY = (0.04 + 0.92 * wave01(circlePhase)) * smoothHeight;
        double vel = waveVel(circlePhase);
        float maxSpan = (float) (0.52 * smoothHeight * trailLength.getValue());
        float tailDy = (float) (-vel * maxSpan);
        float trailFade = MathHelper.clamp((float) Math.abs(vel) * 2.2f, 0f, 1f);
        boolean canSee = mc.player != null && target != null && mc.player.canSee(target);
        int c1 = ColorUtil.lerpColor(Palette.accent(), 0xFFFF2838, hurtProgress);
        int c2 = ColorUtil.lerpColor(Palette.accentSoft(), 0xFFFF5060, hurtProgress);

        RenderLayer quadLayer = canSee ? ClientPipelines.WORLD_PARTICLES_QUADS : ClientPipelines.CRYSTAL_GLOW;
        VertexConsumer quads = provider.getBuffer(quadLayer);
        Matrix4f mat = stack.peek().getPositionMatrix();
        drawStripedCircle(quads, mat, camPos, pos, r, ringY, tailDy, trailFade, c1, c2, a, size, circlePhase);
        if (circleStyle.isSelected("Двойной")) {
            drawStripedCircle(quads, mat, camPos, pos, r * 0.95f, smoothHeight - ringY, -tailDy,
                    trailFade, c2, c1, a * 0.82f, size * 0.92f, -circlePhase * 1.15f);
        }
        provider.draw(quadLayer);

        RenderLayer spriteLayer = canSee
                ? ClientPipelines.WORLD_PARTICLES_GLOW.apply(GlowSprites.GLOW)
                : ClientPipelines.BLOOM_ESP.apply(GlowSprites.GLOW);
        VertexConsumer sprites = provider.getBuffer(spriteLayer);
        Quaternionf camRot = mc.gameRenderer.getCamera().getRotation();
        for (int i = 0; i < 24; i++) {
            double ang = i * MathUtils.PI2 / 24.0;
            float gt = 0.5f - 0.5f * (float) Math.cos(ang + circlePhase * 1.4);
            int rgb = ColorUtil.lerpColor(c1, c2, gt);
            int col = ColorUtil.withAlpha(rgb, (int) (65f * a));
            GlowSprites.billboard(mat, sprites, camPos, camRot,
                    pos.x + Math.cos(ang) * r, pos.y + ringY, pos.z - Math.sin(ang) * r,
                    0.12f * size * a, col);
        }
        if (circleStyle.isSelected("Комета")) {
            for (int i = 0; i < 6; i++) {
                double ang = circlePhase * 1.6 + i * MathUtils.PI2 / 6.0;
                double ox = pos.x + Math.cos(ang) * r;
                double oz = pos.z - Math.sin(ang) * r;
                int col = ColorUtil.lerpColor(c1, c2, (i % 2 == 0) ? 0.2f : 0.85f);
                GlowSprites.billboard(mat, sprites, camPos, camRot, ox, pos.y + ringY, oz,
                        0.18f * size * a, ColorUtil.withAlpha(col, (int) (175f * a)));
                GlowSprites.billboard(mat, sprites, camPos, camRot, ox, pos.y + ringY, oz,
                        0.09f * size * a, ColorUtil.withAlpha(ColorUtil.lerpColor(col, 0xFFFFFFFF, 0.72f), (int) (225f * a)));
            }
        }
        provider.draw(spriteLayer);
    }

    private void drawStripedCircle(VertexConsumer quads, Matrix4f mat, Vec3d camPos, Vec3d worldPos, float radius,
                                   double ringY, float dy, float trailFade, int c1, int c2, float alpha, float size, float phase) {
        float cx = (float) (worldPos.x - camPos.x);
        float cy = (float) (worldPos.y + ringY - camPos.y);
        float cz = (float) (worldPos.z - camPos.z);

        float trailAlpha = alpha * trailFade;

        float rInGlow = radius * 0.84f, rOutGlow = radius * 1.16f;
        float rInMid = radius * 0.935f, rOutMid = radius * 1.065f;
        float rInCore = radius * 0.974f, rOutCore = radius * 1.026f;
        float vGlow = 0.045f * size * alpha;
        float vCore = 0.014f * size * alpha;

        float curtainMidY = cy + dy * 0.22f;
        float curtainTopY = cy + dy * 0.62f;

        for (int i = 0; i < RING_SEG; i++) {
            float cos0 = (float) RING_COS[i], sin0 = (float) RING_SIN[i];
            float cos1 = (float) RING_COS[i + 1], sin1 = (float) RING_SIN[i + 1];
            double a0 = i * MathUtils.PI2 / RING_SEG;
            float t0 = (float) i / RING_SEG, t1 = (float) (i + 1) / RING_SEG;
            float g0 = 0.5f - 0.5f * (float) Math.cos(t0 * MathUtils.PI2 + phase * 1.4);
            float g1 = 0.5f - 0.5f * (float) Math.cos(t1 * MathUtils.PI2 + phase * 1.4);
            int rgb0 = ColorUtil.lerpColor(c1, c2, g0);
            int rgb1 = ColorUtil.lerpColor(c1, c2, g1);
            int hot0 = ColorUtil.lerpColor(rgb0, 0xFFFFFFFF, 0.62f);
            int hot1 = ColorUtil.lerpColor(rgb1, 0xFFFFFFFF, 0.62f);

            ringSlice(quads, mat, cx, cy, cz, cos0, sin0, cos1, sin1, rInGlow, radius,
                    ColorUtil.withAlpha(rgb0, 0), ColorUtil.withAlpha(rgb1, 0),
                    ColorUtil.withAlpha(rgb0, (int) (80f * alpha)), ColorUtil.withAlpha(rgb1, (int) (80f * alpha)));
            ringSlice(quads, mat, cx, cy, cz, cos0, sin0, cos1, sin1, radius, rOutGlow,
                    ColorUtil.withAlpha(rgb0, (int) (80f * alpha)), ColorUtil.withAlpha(rgb1, (int) (80f * alpha)),
                    ColorUtil.withAlpha(rgb0, 0), ColorUtil.withAlpha(rgb1, 0));
            ringSlice(quads, mat, cx, cy, cz, cos0, sin0, cos1, sin1, rInMid, rOutMid,
                    ColorUtil.withAlpha(rgb0, (int) (175f * alpha)), ColorUtil.withAlpha(rgb1, (int) (175f * alpha)),
                    ColorUtil.withAlpha(rgb0, (int) (175f * alpha)), ColorUtil.withAlpha(rgb1, (int) (175f * alpha)));
            ringSlice(quads, mat, cx, cy, cz, cos0, sin0, cos1, sin1, rInCore, rOutCore,
                    ColorUtil.withAlpha(hot0, (int) (245f * alpha)), ColorUtil.withAlpha(hot1, (int) (245f * alpha)),
                    ColorUtil.withAlpha(hot0, (int) (245f * alpha)), ColorUtil.withAlpha(hot1, (int) (245f * alpha)));

            float wx0 = cx + cos0 * radius, wz0 = cz + sin0 * radius;
            float wx1 = cx + cos1 * radius, wz1 = cz + sin1 * radius;
            int gMid0 = ColorUtil.withAlpha(rgb0, (int) (95f * alpha));
            int gMid1 = ColorUtil.withAlpha(rgb1, (int) (95f * alpha));
            wallSlice(quads, mat, wx0, wz0, wx1, wz1, cy - vGlow, cy,
                    ColorUtil.withAlpha(rgb0, 0), ColorUtil.withAlpha(rgb1, 0), gMid0, gMid1);
            wallSlice(quads, mat, wx0, wz0, wx1, wz1, cy, cy + vGlow,
                    gMid0, gMid1, ColorUtil.withAlpha(rgb0, 0), ColorUtil.withAlpha(rgb1, 0));
            int vCoreCol0 = ColorUtil.withAlpha(hot0, (int) (240f * alpha));
            int vCoreCol1 = ColorUtil.withAlpha(hot1, (int) (240f * alpha));
            wallSlice(quads, mat, wx0, wz0, wx1, wz1, cy - vCore, cy + vCore,
                    vCoreCol0, vCoreCol1, vCoreCol0, vCoreCol1);

            if (trailAlpha <= 0.004f || Math.abs(dy) < 1e-4f) continue;

            int curBot0 = ColorUtil.withAlpha(rgb0, (int) (110f * trailAlpha));
            int curBot1 = ColorUtil.withAlpha(rgb1, (int) (110f * trailAlpha));
            int curMid0 = ColorUtil.withAlpha(rgb0, (int) (28f * trailAlpha));
            int curMid1 = ColorUtil.withAlpha(rgb1, (int) (28f * trailAlpha));
            wallSlice(quads, mat, wx0, wz0, wx1, wz1, cy, curtainMidY, curBot0, curBot1, curMid0, curMid1);
            wallSlice(quads, mat, wx0, wz0, wx1, wz1, curtainMidY, curtainTopY,
                    curMid0, curMid1, ColorUtil.withAlpha(rgb0, 0), ColorUtil.withAlpha(rgb1, 0));

            double w1 = 0.5 + 0.5 * Math.sin(a0 * 4.0 + phase * 2.4);
            double w2 = 0.5 + 0.5 * Math.cos(a0 * 11.0 - phase * 3.6);
            double w3 = 0.5 + 0.5 * Math.sin(i * 2.1 + phase * 5.0);
            double w4 = 0.5 + 0.5 * Math.cos(i * 3.4 - phase * 4.2);
            double hFactor = 0.22 + 0.86 * (w1 * 0.28 + w2 * 0.24 + w3 * 0.28 + w4 * 0.20);
            float tipY = cy + dy * (float) hFactor;
            float midY = cy + (tipY - cy) * 0.46f;

            float segDx = wx1 - wx0, segDz = wz1 - wz0;
            float gx0 = wx0 + segDx * 0.14f, gz0 = wz0 + segDz * 0.14f;
            float gx1 = wx0 + segDx * 0.86f, gz1 = wz0 + segDz * 0.86f;
            int barOutBot = ColorUtil.withAlpha(rgb0, (int) (140f * trailAlpha));
            int barOutMid = ColorUtil.withAlpha(rgb0, (int) (65f * trailAlpha));
            int barOutTip = ColorUtil.withAlpha(rgb0, 0);
            wallSlice(quads, mat, gx0, gz0, gx1, gz1, cy, midY, barOutBot, barOutBot, barOutMid, barOutMid);
            wallSlice(quads, mat, gx0, gz0, gx1, gz1, midY, tipY, barOutMid, barOutMid, barOutTip, barOutTip);

            float bx0 = wx0 + segDx * 0.30f, bz0 = wz0 + segDz * 0.30f;
            float bx1 = wx0 + segDx * 0.70f, bz1 = wz0 + segDz * 0.70f;
            int barCoreBot = ColorUtil.withAlpha(hot0, (int) (245f * trailAlpha));
            int barCoreMid = ColorUtil.withAlpha(ColorUtil.lerpColor(rgb0, 0xFFFFFFFF, 0.22f), (int) (175f * trailAlpha));
            wallSlice(quads, mat, bx0, bz0, bx1, bz1, cy, midY, barCoreBot, barCoreBot, barCoreMid, barCoreMid);
            wallSlice(quads, mat, bx0, bz0, bx1, bz1, midY, tipY, barCoreMid, barCoreMid, barOutTip, barOutTip);
        }
    }

    private static void ringSlice(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                  float cos0, float sin0, float cos1, float sin1, float rIn, float rOut,
                                  int ci0, int ci1, int co0, int co1) {
        vc.vertex(mat, cx + cos0 * rIn, cy, cz + sin0 * rIn).color(ci0);
        vc.vertex(mat, cx + cos1 * rIn, cy, cz + sin1 * rIn).color(ci1);
        vc.vertex(mat, cx + cos1 * rOut, cy, cz + sin1 * rOut).color(co1);
        vc.vertex(mat, cx + cos0 * rOut, cy, cz + sin0 * rOut).color(co0);
    }

    private static void wallSlice(VertexConsumer vc, Matrix4f mat, float x0, float z0, float x1, float z1,
                                  float y0, float y1, int cb0, int cb1, int ct0, int ct1) {
        vc.vertex(mat, x0, y0, z0).color(cb0);
        vc.vertex(mat, x1, y0, z1).color(cb1);
        vc.vertex(mat, x1, y1, z1).color(ct1);
        vc.vertex(mat, x0, y1, z0).color(ct0);
    }

    private void renderGhost(VertexConsumerProvider consumers, LivingEntity target, float alpha, float phase) {
        if (ghostLayer == null) ghostLayer = ClientPipelines.GHOSTS_ESP.apply(GHOST_TEXTURE);
        VertexConsumer consumer = consumers.getBuffer(ghostLayer);
        float targetHeight = target != null ? target.getHeight() : 1.8f;
        BASE.translate(0, targetHeight * 0.5f, 0);

        Quaternionf camRot = mc.gameRenderer.getCamera().getRotation();
        int count = Math.max(1, Math.round(32f * alpha));
        if (count > trailSin.length) {
            trailSin = new float[count];
            trailCos = new float[count];
        }
        for (int i = 0; i < count; i++) {
            double angle = 0.15 * ((phase * 0.5) - (i * 11.0)) / 30.0;
            trailSin[i] = (float) (Math.sin(angle) * 0.7f);
            trailCos[i] = (float) (Math.cos(angle) * 0.7f);
        }
        particle(consumer, camRot, alpha, 0, phase, count);
        particle(consumer, camRot, alpha, 1, phase, count);
        particle(consumer, camRot, alpha, 2, phase, count);
    }

    private void particle(VertexConsumer consumer, Quaternionf camRot, float alpha, int colorIndex, float phase, int count) {
        float particleSize = 0.5f * glowSize.getValue();
        float half = particleSize / 2f;

        int baseColor = switch (colorIndex) {
            case 0 -> Palette.accent();
            case 1 -> Palette.accentSoft();
            default -> ColorUtil.lerpColor(Palette.accent(), Palette.accentSoft(), 0.5f);
        };
        int nextColor = getNextColor(colorIndex);
        float hurt = hurtProgress;
        float invCount = 1f / count;

        for (int i = 0; i < count; i++) {
            float sin = trailSin[i];
            float cos = trailCos[i];

            float tx, ty, tz;
            switch (colorIndex) {
                case 0 -> { tx = sin; ty = cos; tz = -cos; }
                case 1 -> { tx = -sin; ty = sin; tz = -cos; }
                default -> { tx = -sin; ty = -sin; tz = cos; }
            }

            float spinRotation = (phase * 0.1f) - (i * 10f);
            MAT.set(BASE)
                    .translate(tx, ty, tz)
                    .rotate(camRot)
                    .rotateZ(spinRotation * DEG)
                    .translate(half, half, 0);

            float x = i * invCount;
            int lerpedColor = ColorUtil.lerpColor(baseColor, nextColor, x);
            if (hurt > 0) {
                lerpedColor = ColorUtil.lerpColor(lerpedColor, 0xFFFF0000, hurt);
            }

            int a = (int) (255f * (1f - x) * alpha);
            if (a < 0) a = 0;
            if (a > 255) a = 255;
            int c = ColorUtil.withAlpha(lerpedColor, a);

            consumer.vertex(MAT, 0, -particleSize, 0).texture(0, 0).color(c);
            consumer.vertex(MAT, -particleSize, -particleSize, 0).texture(0, 1).color(c);
            consumer.vertex(MAT, -particleSize, 0, 0).texture(1, 1).color(c);
            consumer.vertex(MAT, 0, 0, 0).texture(1, 0).color(c);
        }
    }

    private int getNextColor(int colorIndex) {
        return switch (colorIndex) {
            case 0 -> Palette.accentSoft();
            case 1 -> ColorUtil.lerpColor(Palette.accent(), Palette.accentSoft(), 0.5f);
            default -> Palette.accent();
        };
    }
}
