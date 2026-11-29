package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Fonts;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "DamageNumbers", category = ModuleCategory.RENDER, description = "Показывает всплывающие цифры урона и лечения над сущностями")
public class DamageNumbers extends ModuleStructure {

    private static final int MAX_LABELS = 48;
    private static final TypeFilter<Entity, LivingEntity> LIVING = TypeFilter.instanceOf(LivingEntity.class);
    private static final Predicate<LivingEntity> ALIVE = LivingEntity::isAlive;

    final Map<Integer, Tracked> lastHealth = new HashMap<>();
    final List<Label> labels = new ArrayList<>();
    final List<LivingEntity> scanBuffer = new ArrayList<>();
    int stamp;
    long lastFrame;

    ColorSetting damageColor = new ColorSetting("Цвет урона", "Цвет цифр урона")
            .value(0xFFFF6B6B);

    ColorSetting healColor = new ColorSetting("Цвет лечения", "Цвет цифр лечения")
            .value(0xFF74E58C);

    SliderSettings maxDistance = new SliderSettings("Дальность", "Максимальная дистанция до сущности")
            .range(8, 96)
            .setValue(40);

    SliderSettings duration = new SliderSettings("Длительность", "Сколько живёт подпись, мс")
            .range(400, 2000)
            .setValue(950);

    BooleanSetting onlyPlayers = new BooleanSetting("Только игроки", "Игнорировать мобов и животных")
            .setValue(false);

    BooleanSetting showHeal = new BooleanSetting("Лечение", "Показывать восстановленное здоровье")
            .setValue(true);

    public static DamageNumbers getInstance() {
        return Instance.get(DamageNumbers.class);
    }

    public DamageNumbers() {
        super();
        settings(damageColor, healColor, maxDistance, duration, onlyPlayers, showHeal);
    }

    @Override
    public void deactivate() {
        reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        reset();
    }

    private void reset() {
        lastHealth.clear();
        labels.clear();
        scanBuffer.clear();
        stamp = 0;
        lastFrame = 0L;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) return;

        double maxDist = maxDistance.getValue();
        double maxDistSq = maxDist * maxDist;
        boolean players = onlyPlayers.isValue();
        boolean heals = showHeal.isValue();
        stamp++;

        scanBuffer.clear();
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        mc.world.collectEntitiesByType(LIVING, new Box(
                px - maxDist, py - maxDist, pz - maxDist,
                px + maxDist, py + maxDist, pz + maxDist), ALIVE, scanBuffer);

        for (int i = 0, n = scanBuffer.size(); i < n; i++) {
            LivingEntity living = scanBuffer.get(i);
            if (players && !(living instanceof PlayerEntity)) continue;
            if (living.squaredDistanceTo(mc.player) > maxDistSq) continue;

            float health = living.getHealth() + living.getAbsorptionAmount();
            Tracked tracked = lastHealth.get(living.getId());
            if (tracked == null) {
                lastHealth.put(living.getId(), new Tracked(health, stamp));
                continue;
            }

            float delta = tracked.health - health;
            tracked.health = health;
            tracked.stamp = stamp;

            if (delta > 0.06f) {
                spawn(living, delta, false, tracked.count++);
            } else if (delta < -0.06f && heals) {
                spawn(living, -delta, true, tracked.count++);
            }
        }

        if (!lastHealth.isEmpty()) {
            lastHealth.values().removeIf(tracked -> tracked.stamp != stamp);
        }
    }

    private void spawn(LivingEntity entity, float amount, boolean heal, int count) {
        int lane = switch (count % 3) {
            case 1 -> -1;
            case 2 -> 1;
            default -> 0;
        };
        Vec3d origin = entity.getEntityPos().add(0, entity.getHeight() * 0.8f + 0.1f, 0);
        labels.add(new Label(origin, amount, heal, lane));
        if (labels.size() > MAX_LABELS) labels.removeFirst();
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (labels.isEmpty() || mc.player == null || mc.world == null) {
            lastFrame = 0L;
            return;
        }
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 1f / 60f : Math.min(0.2f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        float life = duration.getValue();
        int damage = damageColor.getColor();
        int heal = healColor.getColor();
        boolean motion = Ui.motion();
        int expired = 0;
        for (int i = 0, n = labels.size(); i < n; i++) {
            Label label = labels.get(i);
            float age = (now - label.startedAt) / 1_000_000f;
            if (age >= life) {
                expired = i + 1;
                continue;
            }
            label.pop.toward(true).update(Math.min(dt, age / 1000f));
            draw(label, age, life, label.heal ? heal : damage, motion);
        }
        if (expired > 0) labels.subList(0, expired).clear();
    }

    private void draw(Label label, float age, float life, int base, boolean motion) {
        float travel = Ease.outCubic(age / life);
        float exit = Ease.smoothStep(Ease.ramp(age, life - Math.min(200f, life * 0.35f), life));
        float reveal = label.pop.get();
        float opacity = Ease.outCubic(reveal) * (1f - exit);
        int alpha = Math.round((base >>> 24) * opacity);
        if (alpha <= 2) return;
        Vec3d position = motion ? label.origin.add(0, (0.22f + label.weight * 0.14f) * travel, 0) : label.origin;
        Vec3d screen = Projection.worldSpaceToScreenSpace(position);
        if (screen.z <= 0.0 || screen.z >= 1.0) return;
        float distance = (float) Math.sqrt(mc.player.squaredDistanceTo(label.origin));
        float scale = Math.clamp(1.08f - distance / 160f, 0.8f, 1f);
        if (motion) scale *= (0.94f + Ease.outBackSoft(reveal) * 0.06f) * (1f - exit * 0.03f);
        float size = (7.2f + label.weight * 2.8f) * scale;
        float badge = 7.5f * scale;
        float pad = Ui.PAD * scale;
        float gap = Ui.GAP * scale;
        float textH = Fonts.BOLD.getHeight(size);
        float width = pad * 2f + badge + gap + Fonts.BOLD.getWidth(label.text, size);
        float height = Math.max(textH, badge) + 5f * scale;
        float cx = (float) screen.x + label.lane * (motion ? 14f + travel * 9f : 14f);
        float cy = (float) screen.y - (motion ? travel * 12f : 0f) - Math.abs(label.lane) * 3f;
        float x = cx - width * 0.5f;
        float y = cy - height * 0.5f;
        if (x + width < 0 || y + height < 0 || x > Render2D.getFixedScaledWidth() || y > Render2D.getFixedScaledHeight()) return;

        float flash = motion ? 1f - Ease.outCubic(age / 160f) : 0f;
        float radius = Ui.R * scale;
        int tint = UiTheme.alpha(UiTheme.mix(base, UiTheme.sheen(255), 0.18f + flash * 0.18f), alpha);
        int surface = UiTheme.mix(UiTheme.shade(255), base, 0.1f);
        Ui.shadow(x, y, width, height, radius, Math.round(alpha * 0.65f));
        Ui.fill(x, y, width, height, radius, UiTheme.alpha(surface, Math.round(alpha * 0.9f)));
        Ui.gradientV(x, y, width, height * 0.65f, radius,
                UiTheme.alpha(base, Math.round(alpha * 0.12f)), UiTheme.alpha(base, 0));
        Ui.hairline(x, y, width, height, radius,
                UiTheme.alpha(base, Math.round(alpha * (0.28f + label.weight * 0.12f + flash * 0.25f))));
        float markX = x + pad + badge * 0.5f;
        Ui.fill(x + pad, cy - badge * 0.5f, badge, badge, Ui.R_SM * scale,
                UiTheme.alpha(base, Math.round(alpha * 0.2f)));
        float stroke = 0.9f * scale;
        float arm = 3.5f * scale;
        Ui.fill(markX - arm * 0.5f, cy - stroke * 0.5f, arm, stroke, stroke * 0.5f, tint);
        if (label.heal) Ui.fill(markX - stroke * 0.5f, cy - arm * 0.5f, stroke, arm, stroke * 0.5f, tint);
        Fonts.BOLD.draw(label.text, x + pad + badge + gap, cy - textH * 0.5f, size, tint);
    }

    private static String format(float amount) {
        return amount >= 10f
                ? String.valueOf(Math.round(amount))
                : String.format(Locale.ROOT, "%.1f", amount);
    }

    private static final class Tracked {
        float health;
        int stamp, count;

        Tracked(float health, int stamp) {
            this.health = health;
            this.stamp = stamp;
        }
    }

    private static final class Label {
        final Vec3d origin;
        final boolean heal;
        final long startedAt = System.nanoTime();
        final Spring pop = new Spring(0f, 32f);
        final int lane;
        final float weight;
        final String text;

        Label(Vec3d origin, float amount, boolean heal, int lane) {
            this.origin = origin;
            this.heal = heal;
            this.lane = lane;
            weight = (float) Math.sqrt(Ease.clamp01(amount / 12f));
            text = format(amount);
        }
    }
}
