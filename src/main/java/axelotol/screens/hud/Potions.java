package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import axelotol.util.render.icon.Icon;
import axelotol.util.animations.Direction;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public class Potions extends AbstractHudElement {

    private static final float ICON_SZ = 7f;
    private static final float MIN_WIDTH = 78f;
    private static final Identifier FALLBACK = Identifier.ofVanilla("textures/mob_effect/speed.png");
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private static final class Info {
        StatusEffectInstance effect;
        String name;
        float nameW;
        boolean harmful;
        Identifier texture;
        int amplifier = Integer.MIN_VALUE;
        String level = "";
        float levelW;
        int seconds = Integer.MIN_VALUE;
        String time = "";

        Info(StatusEffectInstance effect) {
            bind(effect);
        }

        void bind(StatusEffectInstance value) {
            RegistryEntry<StatusEffect> type = value.getEffectType();
            if (effect == null || effect.getEffectType() != type) {
                name = type.value().getName().getString();
                nameW = HudKit.w(name, HudKit.TEXT);
                harmful = harmful(type);
                texture = texture(type);
            }
            effect = value;

            int level = value.getAmplifier() + 1;
            if (level != amplifier) {
                amplifier = level;
                this.level = level > 1 ? roman(level) : "";
                levelW = level > 1 ? Ui.titleWidth(this.level, HudKit.LABEL) + HudKit.GAP_SM : 0f;
            }
        }

        private static String roman(int level) {
            return level <= ROMAN.length ? ROMAN[level - 1] : String.valueOf(level);
        }

        String time() {
            int duration = effect.getDuration();
            if (effect.isInfinite() || duration == -1) {
                if (seconds != -1) {
                    seconds = -1;
                    time = "∞";
                }
                return time;
            }
            int value = duration / 20;
            if (value != seconds) {
                seconds = value;
                int minutes = value / 60;
                int rest = value % 60;
                time = rest < 10 ? minutes + ":0" + rest : minutes + ":" + rest;
            }
            return time;
        }

        private static boolean harmful(RegistryEntry<StatusEffect> type) {
            try {
                return !type.value().isBeneficial();
            } catch (Throwable ignored) {
                return false;
            }
        }

        private static Identifier texture(RegistryEntry<StatusEffect> type) {
            return type.getKey()
                    .map(RegistryKey::getValue)
                    .map(id -> Identifier.of(id.getNamespace(), "textures/mob_effect/" + id.getPath() + ".png"))
                    .orElse(FALLBACK);
        }
    }

    private final Map<String, Info> cached = new LinkedHashMap<>();
    private final Map<RegistryEntry<StatusEffect>, String> ids = new IdentityHashMap<>();
    private final Map<String, Float> reveal = new LinkedHashMap<>();
    private final Set<String> active = new HashSet<>();
    private final List<String> removals = new ArrayList<>();
    private final Spring width = new Spring(MIN_WIDTH, 16f);
    private long lastTime = System.currentTimeMillis();

    public Potions() {
        super("Potions", Anchor.TOP_RIGHT, 20, 110, (int) MIN_WIDTH, (int) HudKit.HEAD, true);
        stopAnimation();
    }

    @Override
    protected boolean shouldShow() {
        if (isChatEditMode()) return true;
        return !scaleAnimation.isFinished(Direction.BACKWARDS);
    }

    @Override
    public boolean visible() {
        return shouldShow();
    }

    @Override
    public void tick() {
        if (mc.player == null) {
            active.clear();
            stopAnimation();
            return;
        }
        active.clear();
        for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
            if (effect == null || (effect.getDuration() <= 0 && !effect.isInfinite())) continue;
            String id = id(effect);
            active.add(id);
            Info info = cached.get(id);
            if (info == null) cached.put(id, new Info(effect));
            else info.bind(effect);
            reveal.putIfAbsent(id, 0f);
        }
        updateVisibility(!active.isEmpty() || !reveal.isEmpty() || isChat(mc.currentScreen));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;

        removals.clear();
        for (Map.Entry<String, Float> entry : reveal.entrySet()) {
            float target = active.contains(entry.getKey()) ? 1f : 0f;
            float value = Ease.damp(entry.getValue(), target, dt, 13f);
            if (value <= 0.01f && target == 0f) removals.add(entry.getKey());
            else entry.setValue(value);
        }
        for (String id : removals) {
            reveal.remove(id);
            cached.remove(id);
        }

        float maxName = 0f;
        float maxTime = 0f;
        float extent = 0f;
        for (Map.Entry<String, Float> entry : reveal.entrySet()) {
            extent += entry.getValue();
            if (entry.getValue() <= 0f) continue;
            Info info = cached.get(entry.getKey());
            if (info == null) continue;
            maxName = Math.max(maxName, info.nameW + info.levelW);
            maxTime = Math.max(maxTime, Ui.titleWidth(info.time(), HudKit.TEXT));
        }

        float target = Math.max(HudKit.headWidth(Icon.SCIENCE, "Effects", null),
                HudKit.PAD * 2f + ICON_SZ + HudKit.GAP + maxName + HudKit.GAP * 2f + maxTime);
        width.set(Math.max(MIN_WIDTH, target)).update(dt);

        float w = width.get();
        boolean empty = reveal.isEmpty() && isChatEditMode();
        float bodyH = empty ? HudKit.ROW_SM : extent * HudKit.ROW_SM;
        float totalH = HudKit.listHeight(bodyH);

        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(totalH));

        float x = getX();
        float y = getY();

        HudKit.Panel panel = HudKit.beginPanel(x, y, w, bodyH, Icon.SCIENCE, "Effects", null, alpha);
        if (!panel.hasBody()) return;
        if (empty) HudKit.row("Нет эффектов", x + HudKit.PAD, panel.rowY, HudKit.ROW_SM,
                HudKit.LABEL, UiTheme.textFaint(alpha));

        float rowY = panel.rowY;
        for (Map.Entry<String, Float> entry : reveal.entrySet()) {
            float fade = entry.getValue();
            if (fade <= 0f) continue;
            Info info = cached.get(entry.getKey());
            if (info == null) continue;
            row(x, rowY, w, info, HudKit.rowAlpha(alpha, fade));
            rowY += HudKit.rowStep(fade);
        }
        panel.end();
    }

    private void row(float x, float y, float w, Info info, int alpha) {
        StatusEffectInstance effect = info.effect;
        boolean infinite = effect.isInfinite();
        int duration = effect.getDuration();
        boolean expiring = !infinite && duration <= 100;
        int rowAlpha = expiring && Ui.motion()
                ? HudKit.fade(alpha, 0.55f + 0.45f * Ease.pulse(600L, 0L))
                : alpha;

        float iconX = x + HudKit.PAD;
        Render2D.texture(info.texture, iconX,
                y + (HudKit.ROW_SM - ICON_SZ) * 0.5f, ICON_SZ, ICON_SZ, UiTheme.sheen(rowAlpha));

        float nameX = iconX + ICON_SZ + HudKit.GAP;
        String time = info.time();
        float timeW = Ui.titleWidth(time, HudKit.TEXT);
        float nameMax = x + w - HudKit.PAD - timeW - HudKit.GAP - info.levelW - nameX;

        String label = info.name;
        float labelW = info.nameW;
        if (labelW > nameMax) {
            label = HudKit.clip(label, nameMax, HudKit.TEXT);
            labelW = Ui.textWidth(label, HudKit.TEXT);
        }
        int nameColor = info.harmful ? UiTheme.bad(rowAlpha) : UiTheme.text(rowAlpha);
        Ui.textRow(label, nameX, y, HudKit.ROW_SM, HudKit.TEXT, nameColor);

        if (info.amplifier > 1) {
            Ui.titleRow(info.level, nameX + labelW + HudKit.GAP_SM, y, HudKit.ROW_SM, HudKit.LABEL,
                    info.harmful ? UiTheme.bad(rowAlpha) : UiTheme.accent(rowAlpha));
        }

        int timeColor = expiring ? UiTheme.bad(rowAlpha)
                : infinite ? UiTheme.accent(rowAlpha) : UiTheme.textDim(rowAlpha);
        Ui.titleRightRow(time, x + w - HudKit.PAD, y, HudKit.ROW_SM, HudKit.TEXT, timeColor);
    }

    private String id(StatusEffectInstance effect) {
        RegistryEntry<StatusEffect> type = effect.getEffectType();
        String hit = ids.get(type);
        if (hit == null) {
            hit = type.getKey().map(key -> key.getValue().toString()).orElse("u_" + effect.hashCode());
            ids.put(type, hit);
        }
        return hit;
    }

    @Override
    public String getDisplayName() {
        return "Effects";
    }
}
