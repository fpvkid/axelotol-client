package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.AutoCrystal;
import axelotol.modules.impl.combat.TriggerBot;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.render.GlowSprites;
import axelotol.util.render.Render3D;
import axelotol.util.render.clientpipeline.ClientPipelines;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.theme.Palette;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "Trails", category = ModuleCategory.RENDER, description = "Светящийся шлейф за игроком в движении")
public class Trails extends ModuleStructure {
    static final RenderLayer SPRITE_LAYER = ClientPipelines.WORLD_PARTICLES_GLOW.apply(GlowSprites.GLOW);
    static final double BODY_CLEARANCE = 0.28;
    static final double BODY_FADE_SPAN = 0.27;

    final SelectSetting style = new SelectSetting("Стиль", "Вид шлейфа")
            .value("Лента", "Комета", "Импульс")
            .selected("Лента");
    final MultiSelectSetting targets = new MultiSelectSetting("Сущности", "У кого рисовать шлейф")
            .value("Себя", "Друзья", "Цель")
            .selected("Себя", "Цель");
    final BooleanSetting firstPerson = new BooleanSetting("От 1-го лица", "Показывать свой шлейф от первого лица")
            .setValue(false);
    final SelectSetting colorMode = new SelectSetting("Окраска", "Режим цвета шлейфа")
            .value("Тема", "Свой", "Радуга")
            .selected("Тема");
    final ColorSetting color1 = new ColorSetting("Цвет 1", "Основной цвет")
            .value(0xFF74E5FF)
            .visible(() -> colorMode.isSelected("Свой"));
    final ColorSetting color2 = new ColorSetting("Цвет 2", "Второй цвет")
            .value(0xFFC86BFF)
            .visible(() -> colorMode.isSelected("Свой"));
    final SliderSettings duration = new SliderSettings("Длительность", "Время жизни следа в мс")
            .range(250f, 2000f)
            .setValue(850f);
    final SliderSettings height = new SliderSettings("Высота", "Высота ленты шлейфа")
            .range(0.2f, 1.8f)
            .setValue(1.1f);

    final Map<Integer, Deque<Node>> trails = new HashMap<>();
    final Map<Integer, Vec3d> owners = new HashMap<>();
    final List<Node> buf = new ArrayList<>();

    public Trails() {
        super();
        settings(style, targets, firstPerson, colorMode, color1, color2, duration, height);
    }

    @Override
    public void deactivate() {
        trails.clear();
        owners.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        trails.clear();
        owners.clear();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        long life = (long) duration.getValue();
        float dt = event.getPartialTicks();
        boolean firstP = mc.options.getPerspective().isFirstPerson();
        LivingEntity combatTarget = findTarget();
        float bandH = height.getValue();

        if (targets.isSelected("Себя") && (!firstP || firstPerson.isValue())) {
            sample(mc.player, dt, bandH, now);
        }
        if (targets.isSelected("Цель") && combatTarget != null && combatTarget != mc.player) {
            sample(combatTarget, dt, Math.min(bandH, combatTarget.getHeight() * 0.85f), now);
        }
        if (targets.isSelected("Друзья")) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player || !player.isAlive() || !FriendUtils.isFriend(player)) continue;
                sample(player, dt, bandH, now);
            }
        }

        trails.entrySet().removeIf(entry -> {
            Deque<Node> nodes = entry.getValue();
            while (!nodes.isEmpty() && now - nodes.peekFirst().time > life) nodes.pollFirst();
            if (nodes.isEmpty()) {
                owners.remove(entry.getKey());
                return true;
            }
            return false;
        });
        if (trails.isEmpty()) return;

        Matrix4f mat = event.getStack().peek().getPositionMatrix();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Quaternionf camRot = mc.gameRenderer.getCamera().getRotation();
        VertexConsumerProvider.Immediate provider = mc.getBufferBuilders().getEntityVertexConsumers();
        String mode = style.getSelected();
        boolean ribbon = "Лента".equals(mode);
        boolean comet = "Комета".equals(mode);
        RenderLayer activeLayer = ribbon ? ClientPipelines.WORLD_PARTICLES_QUADS : SPRITE_LAYER;
        VertexConsumer buffer = provider.getBuffer(activeLayer);

        for (Map.Entry<Integer, Deque<Node>> entry : trails.entrySet()) {
            Deque<Node> deque = entry.getValue();
            if (deque.size() < 2) continue;
            Vec3d ownerPos = resolveOwnerPos(entry.getKey(), dt);
            buf.clear();
            buf.addAll(deque);
            int n = buf.size();
            if (ribbon) {
                drawRibbon(buffer, mat, cam, ownerPos, buf, n, now, life);
            } else if (comet) {
                drawComet(buffer, mat, cam, camRot, ownerPos, buf, n, now, life);
            } else {
                drawPulse(buffer, mat, cam, ownerPos, buf, n, now, life);
            }
        }
        provider.draw(activeLayer);
    }

    private Vec3d resolveOwnerPos(int id, float dt) {
        if (mc.world != null) {
            Entity ent = mc.world.getEntityById(id);
            if (ent != null) return ent.getLerpedPos(dt);
        }
        return owners.get(id);
    }

    private static float bodyFade(Vec3d ownerPos, double x, double z) {
        if (ownerPos == null) return 1f;
        double d = Math.hypot(x - ownerPos.x, z - ownerPos.z);
        if (d < BODY_CLEARANCE) return 0f;
        return MathHelper.clamp((float) ((d - BODY_CLEARANCE) / BODY_FADE_SPAN), 0f, 1f);
    }

    private void drawRibbon(VertexConsumer quads, Matrix4f mat, Vec3d cam, Vec3d ownerPos,
                            List<Node> nodes, int n, long now, long life) {
        float bx = (float) cam.x, by = (float) cam.y, bz = (float) cam.z;
        for (int i = 0; i < n - 1; i++) {
            Node a = nodes.get(i);
            Node b = nodes.get(i + 1);
            float va = bodyFade(ownerPos, a.x, a.z);
            float vb = bodyFade(ownerPos, b.x, b.z);
            if (va <= 0.01f || vb <= 0.01f) continue;
            float fa = MathHelper.clamp(1f - (now - a.time) / (float) life, 0f, 1f) * va;
            float fb = MathHelper.clamp(1f - (now - b.time) / (float) life, 0f, 1f) * vb;
            float t0 = (float) i / (n - 1);
            float t1 = (float) (i + 1) / (n - 1);
            int rgb0 = pickColor(t0, now);
            int rgb1 = pickColor(t1, now);
            int ca = ColorUtil.withAlpha(rgb0, (int) (fa * fa * 145f));
            int cb = ColorUtil.withAlpha(rgb1, (int) (fb * fb * 145f));
            float y0Top = (float) a.y + a.h * (0.25f + 0.75f * fa);
            float y1Top = (float) b.y + b.h * (0.25f + 0.75f * fb);
            float x0 = (float) a.x - bx, y0 = (float) a.y - by + 0.04f, z0 = (float) a.z - bz;
            float x1 = (float) b.x - bx, y1 = (float) b.y - by + 0.04f, z1 = (float) b.z - bz;
            float top0 = y0Top - by, top1 = y1Top - by;

            quads.vertex(mat, x0, y0, z0).color(ca);
            quads.vertex(mat, x1, y1, z1).color(cb);
            quads.vertex(mat, x1, top1, z1).color(ColorUtil.withAlpha(rgb1, (int) (fb * 42f)));
            quads.vertex(mat, x0, top0, z0).color(ColorUtil.withAlpha(rgb0, (int) (fa * 42f)));

            Render3D.drawLine(a.x, a.y + 0.04, a.z, b.x, b.y + 0.04, b.z,
                    ColorUtil.withAlpha(rgb0, (int) (fa * 225f)), ColorUtil.withAlpha(rgb1, (int) (fb * 225f)), 2.0f, true);
        }
    }

    private void drawComet(VertexConsumer sprites, Matrix4f mat, Vec3d cam, Quaternionf camRot,
                           Vec3d ownerPos, List<Node> nodes, int n, long now, long life) {
        Node lastDrawn = null;
        float lastF = 0f;
        int lastRgb = 0;
        for (int i = 0; i < n; i++) {
            Node node = nodes.get(i);
            float vf = bodyFade(ownerPos, node.x, node.z);
            if (vf <= 0.01f) continue;
            float f = MathHelper.clamp(1f - (now - node.time) / (float) life, 0f, 1f) * vf;
            float t = (float) i / Math.max(1, n - 1);
            int rgb = pickColor(t, now);
            int a = (int) (f * f * 205f);
            float sz = 0.08f + f * 0.12f;
            double cy = node.y + node.h * 0.45;
            GlowSprites.billboard(mat, sprites, cam, camRot, node.x, cy, node.z, sz * 1.45f,
                    ColorUtil.withAlpha(rgb, (int) (a * 0.45f)));
            GlowSprites.billboard(mat, sprites, cam, camRot, node.x, cy, node.z, sz * 0.72f,
                    ColorUtil.withAlpha(ColorUtil.lerpColor(rgb, 0xFFFFFFFF, 0.35f), a));
            if (lastDrawn != null) {
                double prevY = lastDrawn.y + lastDrawn.h * 0.45;
                Render3D.drawLine(lastDrawn.x, prevY, lastDrawn.z, node.x, cy, node.z,
                        ColorUtil.withAlpha(lastRgb, (int) (lastF * 175f)), ColorUtil.withAlpha(rgb, (int) (f * 175f)), 1.6f, true);
            }
            lastDrawn = node;
            lastF = f;
            lastRgb = rgb;
        }
    }

    private void drawPulse(VertexConsumer sprites, Matrix4f mat, Vec3d cam,
                           Vec3d ownerPos, List<Node> nodes, int n, long now, long life) {
        Node lastDrawn = null;
        float lastF = 0f;
        int lastRgb = 0;
        for (int i = 0; i < n; i++) {
            Node node = nodes.get(i);
            float vf = bodyFade(ownerPos, node.x, node.z);
            if (vf <= 0.01f) continue;
            float f = MathHelper.clamp(1f - (now - node.time) / (float) life, 0f, 1f) * vf;
            int rgb = pickColor((float) i / Math.max(1, n - 1), now);
            if (i % 3 == 0) {
                double topY = node.y + node.h * f;
                Render3D.drawLine(node.x, node.y + 0.04, node.z, node.x, topY, node.z,
                        ColorUtil.withAlpha(rgb, (int) (f * 215f)), ColorUtil.withAlpha(rgb, 0), 1.8f, true);
                GlowSprites.ground(mat, sprites, cam, node.x, node.y + 0.03, node.z, 0.14f * f,
                        ColorUtil.withAlpha(rgb, (int) (f * 160f)));
            }
            if (lastDrawn != null) {
                Render3D.drawLine(lastDrawn.x, lastDrawn.y + 0.04, lastDrawn.z, node.x, node.y + 0.04, node.z,
                        ColorUtil.withAlpha(lastRgb, (int) (lastF * 195f)), ColorUtil.withAlpha(rgb, (int) (f * 195f)), 1.6f, true);
            }
            lastDrawn = node;
            lastF = f;
            lastRgb = rgb;
        }
    }

    private void sample(Entity ent, float dt, float h, long now) {
        Vec3d pos = ent.getLerpedPos(dt);
        owners.put(ent.getId(), pos);
        Deque<Node> deque = trails.computeIfAbsent(ent.getId(), k -> new ArrayDeque<>());
        Node last = deque.peekLast();
        if (last == null || Math.hypot(pos.x - last.x, pos.z - last.z) >= 0.035 || Math.abs(pos.y - last.y) >= 0.04) {
            deque.addLast(new Node(pos.x, pos.y, pos.z, h, now));
        }
        while (deque.size() > 140) deque.pollFirst();
    }

    private LivingEntity findTarget() {
        if (kkkkk.getInstance() != null && kkkkk.getInstance().isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            return kkkkk.target;
        }
        if (AutoCrystal.getInstance() != null && AutoCrystal.getInstance().isState() && AutoCrystal.target != null && AutoCrystal.target.isAlive()) {
            return AutoCrystal.target;
        }
        if (TriggerBot.getInstance() != null && TriggerBot.getInstance().isState() && TriggerBot.getInstance().target != null && TriggerBot.getInstance().target.isAlive()) {
            return TriggerBot.getInstance().target;
        }
        return null;
    }

    private int pickColor(float t, long now) {
        if (colorMode.isSelected("Радуга")) {
            float hue = ((now % 2400L) / 2400f + t * 0.45f) % 1f;
            return Color.HSBtoRGB(hue, 0.78f, 1.0f);
        }
        int c1 = colorMode.isSelected("Свой") ? color1.getColor() : Palette.accent();
        int c2 = colorMode.isSelected("Свой") ? color2.getColor() : Palette.accentSoft();
        return ColorUtil.lerpColor(c1, c2, 0.5f + 0.5f * MathHelper.sin(t * 6.283f - (now % 2000L) * 0.00314f));
    }

    private record Node(double x, double y, double z, float h, long time) {}
}
