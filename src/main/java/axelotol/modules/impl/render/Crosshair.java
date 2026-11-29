package axelotol.modules.impl.render;

import net.minecraft.client.gui.hud.debug.DebugHudEntries;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.render.Render2D;
import axelotol.util.render.studio.CustomCrosshairStore;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

@FunctionRegister(name = "Crosshair", category = ModuleCategory.RENDER, description = "Прицел с реакцией на цель, разбросом и индикатором удара")
public class Crosshair extends ModuleStructure {
    private final SelectSetting style = new SelectSetting("Форма", "Как выглядит прицел")
            .value("Крест", "Т-образный", "Точка", "Кольцо", "Скобки", "Дуги", "Кастомный").selected("Крест");
    private final ColorSetting color = new ColorSetting("Цвет", "Основной цвет")
            .value(0xFFF4F6FA).presets(0xFFF4F6FA, 0xFF75E6B0, 0xFF7EDCFA, 0xFFF4CA70);
    private final SliderSettings customSize = new SliderSettings("Размер рисунка", "Размер кастомного прицела из Студии")
            .range(8f, 48f).setValue(18f).visible(this::isCustom);
    private final BooleanSetting customTint = new BooleanSetting("Красить рисунок", "Перекрашивать кастомный прицел в выбранный цвет")
            .setValue(false).visible(this::isCustom);
    private final SliderSettings length = new SliderSettings("Длина", "Длина штрихов")
            .range(1f, 12f).setValue(4f).visible(this::hasStrokes);
    private final SliderSettings gap = new SliderSettings("Отступ", "Свободное пространство вокруг точки прицеливания")
            .range(0f, 10f).setValue(3f).visible(this::hasStrokes);
    private final SliderSettings thickness = new SliderSettings("Толщина", "Толщина линий")
            .range(0.5f, 3f).setValue(1f).visible(() -> !style.isSelected("Точка") && !isCustom());
    private final SliderSettings radius = new SliderSettings("Радиус", "Радиус кольца или дуг")
            .range(2f, 12f).setValue(4f).visible(() -> style.isSelected("Кольцо") || style.isSelected("Дуги"));
    private final BooleanSetting centerDot = new BooleanSetting("Центральная точка", "Точка внутри выбранной формы")
            .setValue(false).visible(() -> !style.isSelected("Точка") && !isCustom());
    private final SliderSettings dotSize = new SliderSettings("Размер точки", "Диаметр центральной точки")
            .range(0.5f, 4f).setValue(1.5f).visible(() -> !isCustom() && (style.isSelected("Точка") || centerDot.isValue()));
    private final BooleanSetting outline = new BooleanSetting("Обводка", "Тёмный контур для читаемости")
            .setValue(true).visible(() -> !isCustom());
    private final SliderSettings outlineWidth = new SliderSettings("Толщина обводки", "Контрастный край на светлом и тёмном фоне")
            .range(0.5f, 2f).setValue(0.75f).visible(() -> !isCustom() && outline.isValue());
    private final SliderSettings alpha = new SliderSettings("Прозрачность", "Насыщенность прицела")
            .range(0.25f, 1f).setValue(1f);
    private final BooleanSetting dynamic = new BooleanSetting("Разброс", "Небольшое расширение при движении или атаке").setValue(false);
    private final SelectSetting spreadSource = new SelectSetting("Источник разброса", "Действия, которые расширяют прицел")
            .value("Движение", "Атака", "Оба").selected("Оба").visible(dynamic::isValue);
    private final SliderSettings spreadLimit = new SliderSettings("Сила разброса", "Максимальное расширение прицела")
            .range(0.5f, 6f).setValue(2.5f).visible(dynamic::isValue);
    private final BooleanSetting targetTint = new BooleanSetting("Реакция на цель", "Меняет цвет при наведении на живую цель").setValue(true);
    private final ColorSetting targetColor = new ColorSetting("Цвет цели", "Цвет прицела на противнике")
            .value(0xFFFF8D9B).visible(targetTint::isValue);
    private final SelectSetting cooldown = new SelectSetting("Индикатор удара", "Готовность следующей атаки")
            .value("Нет", "Полоска", "Кольцо").selected("Полоска");
    private final BooleanSetting hitMarker = new BooleanSetting("Маркер попадания", "Короткая отметка после урона по атакованной цели")
            .setValue(true);
    private final SliderSettings hitTime = new SliderSettings("Время маркера", "Длительность отметки попадания в миллисекундах")
            .range(80, 300).setValue(160).visible(hitMarker::isValue);
    private final BooleanSetting hideVanilla = new BooleanSetting("Скрыть ванильный", "Убрать стандартный прицел").setValue(true);

    private final Spring spread = new Spring(0f, 26f);
    private final Spring enemyTint = new Spring(0f, 30f);
    private final Spring friendTint = new Spring(0f, 30f);
    private LivingEntity pendingHit;
    private float hitHealth;
    private int hurtTime;
    private long attackAt, hitAt, lastFrame;

    public Crosshair() {
        settings(style, color,
                new GroupSetting("Геометрия", "Форма, размер и центральная точка").setValue(true)
                        .settings(customSize, customTint, length, gap, thickness, radius, centerDot, dotSize),
                new GroupSetting("Читаемость", "Контраст и прозрачность прицела").settings(outline, outlineWidth, alpha),
                new GroupSetting("Динамика", "Умеренная реакция на движение и атаку").settings(dynamic, spreadSource, spreadLimit)
                        .visible(() -> !style.isSelected("Точка")),
                new GroupSetting("Обратная связь", "Цель, готовность атаки и подтверждение попадания")
                        .settings(targetTint, targetColor, cooldown, hitMarker, hitTime),
                new GroupSetting("Отображение", "Поведение стандартного прицела").settings(hideVanilla));
    }

    public static Crosshair getInstance() {
        return Instance.get(Crosshair.class);
    }

    public boolean isCustom() {
        return style.isSelected("Кастомный");
    }

    public void selectCustom() {
        style.setSelected("Кастомный");
        if (!isState()) setState(true);
    }

    private boolean hasStrokes() {
        return style.isSelected("Крест") || style.isSelected("Т-образный") || style.isSelected("Скобки");
    }

    private boolean visible() {
        return mc.player != null && mc.world != null && !mc.options.hudHidden
                && mc.options.getPerspective().isFirstPerson() && !mc.player.isSpectator() && !mc.player.isUsingSpyglass()
                && (mc.currentScreen == null || mc.currentScreen instanceof ChatScreen)
                && !mc.debugHudEntryList.isEntryVisible(DebugHudEntries.THREE_DIMENSIONAL_CROSSHAIR);
    }

    public boolean hidesVanilla() {
        return hideVanilla.isValue() && visible();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (!hitMarker.isValue() || !(event.getTarget() instanceof LivingEntity target)) return;
        pendingHit = target;
        hitHealth = target.getHealth() + target.getAbsorptionAmount();
        hurtTime = target.hurtTime;
        attackAt = System.nanoTime();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (pendingHit == null) return;
        long now = System.nanoTime();
        if (!hitMarker.isValue() || mc.world == null || pendingHit.getEntityWorld() != mc.world
                || now - attackAt > 750_000_000L) {
            pendingHit = null;
            return;
        }
        float health = pendingHit.getHealth() + pendingHit.getAbsorptionAmount();
        if (pendingHit.hurtTime > hurtTime || health < hitHealth) {
            hitAt = now;
            pendingHit = null;
        } else {
            hurtTime = pendingHit.hurtTime;
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        reset();
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        reset();
    }

    private void reset() {
        spread.snap(0f);
        enemyTint.snap(0f);
        friendTint.snap(0f);
        pendingHit = null;
        hitAt = lastFrame = 0L;
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (!visible()) {
            lastFrame = 0L;
            return;
        }
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0f : MathHelper.clamp((now - lastFrame) / 1_000_000_000f, 0f, 0.1f);
        float charge = MathHelper.clamp(mc.player.getAttackCooldownProgress(event.getPartialTicks()), 0f, 1f);
        float expansion = 0f;
        if (dynamic.isValue() && !style.isSelected("Точка") && Ui.motion()) {
            float movement = spreadSource.isSelected("Атака") ? 0f
                    : (float) Math.min(1.0, mc.player.getVelocity().horizontalLength() / 0.28);
            float swing = spreadSource.isSelected("Движение") ? 0f : 1f - charge;
            expansion = Math.max(movement, swing) * spreadLimit.getValue();
        }
        boolean aimed = targetTint.isValue() && mc.targetedEntity instanceof LivingEntity living && living.isAlive();
        boolean friend = aimed && mc.targetedEntity instanceof PlayerEntity player && FriendUtils.isFriend(player);
        if (lastFrame == 0L) {
            spread.snap(expansion);
            enemyTint.snap(aimed && !friend ? 1f : 0f);
            friendTint.snap(friend ? 1f : 0f);
        }
        lastFrame = now;
        float offset = spread.set(expansion).update(dt);
        float enemy = enemyTint.toward(aimed && !friend).update(dt);
        float friendly = friendTint.toward(friend).update(dt);
        int tint = ColorUtil.interpolateColor(color.getColor(), targetColor.getColor(), enemy);
        tint = ColorUtil.interpolateColor(tint, UiTheme.good(ColorUtil.alpha(tint)), friendly);
        float hit = hitMarker.isValue() && hitAt != 0L
                ? MathHelper.clamp(1f - (now - hitAt) / (hitTime.getValue() * 1_000_000f), 0f, 1f) : 0f;
        float cx = mc.getWindow().getFramebufferWidth() / (2f * Render2D.getFixedGuiScale());
        float cy = mc.getWindow().getFramebufferHeight() / (2f * Render2D.getFixedGuiScale());
        draw(cx, cy, 1f, offset, charge, hit, tint, enemy, friendly, 255);
    }

    public void preview(float cx, float cy, float scale, int state, int alpha) {
        float expansion = state == 1 && dynamic.isValue() && Ui.motion() ? spreadLimit.getValue() : 0f;
        float charge = state == 2 ? 0.4f : 1f;
        float hit = state == 2 && hitMarker.isValue() ? 1f : 0f;
        float enemy = state == 2 && targetTint.isValue() ? 1f : 0f;
        int tint = state == 2 && targetTint.isValue() ? targetColor.getColor() : color.getColor();
        draw(cx, cy, scale, expansion, charge, hit, tint, enemy, 0f, alpha);
    }

    private void draw(float cx, float cy, float scale, float expansion, float charge, float hit,
                      int tint, float enemy, float friendly, int opacity) {
        int indicator = switch (cooldown.getSelected()) {
            case "Полоска" -> 1;
            case "Кольцо" -> 2;
            default -> 0;
        };
        int main = ColorUtil.applyAlpha(tint, alpha.getValue() * opacity / 255f);
        if (isCustom()) {
            CustomCrosshairStore.ensureUploaded();
            float size = (customSize.getValue() + expansion * 2.2f) * scale;
            int baseColor = customTint.isValue() ? tint : 0xFFFFFFFF;
            if (!customTint.isValue()) {
                if (enemy > 0.01f) baseColor = ColorUtil.interpolateColor(baseColor, targetColor.getColor(), enemy);
                if (friendly > 0.01f) baseColor = ColorUtil.interpolateColor(baseColor, UiTheme.good(255), friendly);
            }
            int drawCol = ColorUtil.applyAlpha(baseColor, alpha.getValue() * opacity / 255f);
            Render2D.textureNearest(CustomCrosshairStore.TEXTURE_ID, cx - size * 0.5f, cy - size * 0.5f, size, size, drawCol);
            if (indicator > 0 || hit > 0.01f) {
                Render2D.crosshair(cx, cy, scale, 1, 0f, 0f,
                        (gap.getValue() + expansion) * scale, size * 0.5f + 2.5f * scale,
                        0f, 0f, indicator, charge, hit, main);
            }
            return;
        }
        int form = switch (style.getSelected()) {
            case "Точка" -> 1;
            case "Кольцо" -> 2;
            case "Дуги" -> 3;
            case "Скобки" -> 4;
            case "Т-образный" -> 5;
            default -> 0;
        };
        float dot = form == 1 || centerDot.isValue() ? dotSize.getValue() * scale : 0f;
        Render2D.crosshair(cx, cy, scale, form, length.getValue() * scale,
                thickness.getValue() * scale, (gap.getValue() + expansion) * scale,
                (radius.getValue() + expansion) * scale, dot,
                outline.isValue() ? outlineWidth.getValue() * scale : 0f, indicator, charge, hit, main);
    }
}
