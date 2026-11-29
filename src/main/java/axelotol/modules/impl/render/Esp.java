package axelotol.modules.impl.render;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.TypeFilter;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.impl.combat.AntiBot;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.modules.impl.render.esp.LabelLayout;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.menu.Brand;
import axelotol.screens.hud.HudKit;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.math.Projection;
import axelotol.util.network.AxelotolPresenceService;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.item.ItemRender;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import axelotol.util.voice.VoiceState;
import org.joml.Vector4d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@FunctionRegister(name = "Esp", category = ModuleCategory.RENDER, description = "Подсвечивает сущности и игроков")
public class Esp extends ModuleStructure {
    private static final float FONT_SIZE = 5.5f;
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final TypeFilter<Entity, ItemEntity> ITEMS = TypeFilter.instanceOf(ItemEntity.class);
    private static final Comparator<Target> PRIORITY = Comparator.comparing((Target t) -> !t.focused)
            .thenComparingInt(t -> (int) (t.distance * 0.5f)).thenComparingInt(t -> t.player.getId());
    private static final String[] HP_CACHE = new String[256];
    private static final String[] EXTRA_HP_CACHE = new String[128];
    private static final String[] METER_CACHE = new String[512];

    static {
        for (int i = 0; i < HP_CACHE.length; i++) HP_CACHE[i] = i + "hp";
        for (int i = 0; i < EXTRA_HP_CACHE.length; i++) EXTRA_HP_CACHE[i] = "+" + i;
        for (int i = 0; i < METER_CACHE.length; i++) METER_CACHE[i] = i + "m";
    }

    private final MultiSelectSetting entityType = new MultiSelectSetting("Тип сущности", "Сущности, которые будут отображаться")
            .value("Игроки", "Себя", "Предметы").alias("Игрок", "Игроки").alias("Предмет", "Предметы")
            .selected("Игроки", "Предметы").displayName("Сущности");
    private final MultiSelectSetting parts = new MultiSelectSetting("Настройки игрока", "Информация рядом с игроком")
            .value("Ники", "Здоровье", "Дистанция", "Броня", "Предметы в руках", "Зачарования", "Эффекты", "Потребление")
            .alias("Полоска здоровья", "Здоровье")
            .selected("Ники", "Здоровье", "Дистанция", "Потребление").visible(this::hasPlayers).displayName("Показывать");
    private final ColorSetting boxColor = new ColorSetting("Цвет бокса", "Основной цвет подсветки")
            .value(0xFF9664FF).setColorMode(ColorSetting.CLIENT_MODE).visible(this::hasPlayers).displayName("Цвет");
    private final SliderSettings textScale = new SliderSettings("Размер текста", "Базовый масштаб тегов и полосок")
            .range(0.65f, 2.0f).setValue(1.3f);
    private final BooleanSetting axelotolUsers = new BooleanSetting("Пользователи Axelotol", "Логотип перед ником пользователей с взаимной видимостью")
            .setValue(true).visible(() -> hasPlayers() && parts.isSelected("Ники")).displayName("Логотип Axelotol");
    private final BooleanSetting voiceUsers = new BooleanSetting("Голосовой чат", "Подключение и речь в Simple Voice Chat и Plasmo Voice; требуется соответствующий мод")
            .setValue(true).visible(this::hasPlayers);

    private final Map<UUID, Target> tracked = new HashMap<>();
    private final List<Target> targets = new ArrayList<>();
    private final List<ItemEntity> items = new ArrayList<>();
    private final Map<Integer, LabelLayout.Slot> itemSlots = new HashMap<>();
    private final LabelLayout layout = new LabelLayout();
    private final Vector4d projected = new Vector4d();
    private final Set<String> enchantNames = new LinkedHashSet<>();
    private int stamp;
    private long lastFrame;
    private float frameDelta;
    private boolean healthOn, distanceOn, namesOn, armorOn, handsOn, enchantsOn, effectsOn, consumeOn;
    private Target sample, focus;

    public Esp() {
        settings(entityType, parts, boxColor, textScale, axelotolUsers, voiceUsers);
    }

    public static Esp getInstance() {
        return Instance.get(Esp.class);
    }

    private boolean hasPlayers() {
        return entityType.isSelected("Игроки") || entityType.isSelected("Себя");
    }

    private void refreshFlags() {
        healthOn = parts.isSelected("Здоровье");
        distanceOn = parts.isSelected("Дистанция");
        namesOn = parts.isSelected("Ники");
        armorOn = parts.isSelected("Броня");
        handsOn = parts.isSelected("Предметы в руках");
        enchantsOn = parts.isSelected("Зачарования");
        effectsOn = parts.isSelected("Эффекты");
        consumeOn = parts.isSelected("Потребление");
    }

    @EventHandler
    public void onTick(TickEvent event) {
        refreshFlags();
        AxelotolPresenceService.getInstance().update(hasPlayers() && namesOn && axelotolUsers.isValue());
        items.clear();
        if (mc.world == null || mc.player == null) {
            clear();
            return;
        }
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        stamp++;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!shouldRender(player)) continue;
            Target target = tracked.get(player.getUuid());
            if (target == null || target.player != player) {
                target = new Target(player);
                tracked.put(player.getUuid(), target);
            }
            target.stamp = stamp;
            refresh(target);
            if ((stamp + player.getId()) % 5 == 0 || target.enchants == null) {
                target.enchants = enchantsOn ? enchantments(player) : "";
                target.effects = effectsOn ? effects(player) : "";
            }
        }
        tracked.values().removeIf(target -> target.stamp != stamp);
        if (entityType.isSelected("Предметы")) {
            double reach = maxReach();
            mc.world.collectEntitiesByType(ITEMS, new Box(camera.x - reach, camera.y - reach, camera.z - reach,
                    camera.x + reach, camera.y + reach, camera.z + reach),
                    item -> !item.isRemoved() && item.squaredDistanceTo(camera) <= reach * reach, items);
            items.sort(Comparator.comparingDouble(item -> item.squaredDistanceTo(camera)));
            itemSlots.keySet().removeIf(id -> !(mc.world.getEntityById(id) instanceof ItemEntity item)
                    || item.isRemoved() || !inRange(item));
        } else itemSlots.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        clear();
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        clear();
    }

    @Override
    public void activate() {
        clear();
    }

    @Override
    public void deactivate() {
        AxelotolPresenceService.getInstance().update(false);
        clear();
    }

    private void clear() {
        tracked.clear();
        targets.clear();
        items.clear();
        itemSlots.clear();
        layout.begin(0f, 0f, 1f);
        sample = focus = null;
        lastFrame = 0L;
    }

    private boolean shouldRender(PlayerEntity player) {
        if (player.isRemoved() || !player.isAlive() || player.isSpectator()) return false;
        if (player.getCustomName() != null && player.getCustomName().getString().startsWith("Ghost_")) return false;
        if (player == mc.player) {
            if (!entityType.isSelected("Себя") || mc.options.getPerspective().isFirstPerson()) return false;
        } else if (!entityType.isSelected("Игроки")) return false;
        return inRange(player);
    }

    private double maxReach() {
        int chunks = mc.options != null ? mc.options.getViewDistance().getValue() : 16;
        return Math.max(64.0, chunks * 16.0);
    }

    private boolean inRange(Entity entity) {
        if (entity instanceof PlayerEntity) return true;
        double reach = maxReach();
        return entity.squaredDistanceTo(mc.gameRenderer.getCamera().getCameraPos()) <= reach * reach;
    }

    public boolean hidesLabel(Entity entity) {
        if (!isState() || mc.options.hudHidden) return false;
        if (entity instanceof PlayerEntity player) return parts.isSelected("Ники") && shouldRender(player);
        return entity instanceof ItemEntity && entityType.isSelected("Предметы") && inRange(entity);
    }

    private void refresh(Target target) {
        PlayerEntity player = target.player;
        target.friend = FriendUtils.isFriend(player);
        AntiBot antiBot = AntiBot.getInstance();
        target.bot = antiBot != null && antiBot.isState() && antiBot.isBot(player);
        target.logo = axelotolUsers.isValue() && AxelotolPresenceService.getInstance().isAxelotolUser(player.getUuid());
        target.voice = voiceUsers.isValue() ? VoiceState.get(player.getUuid()) : VoiceState.Status.NONE;
        target.health = axelotol.util.math.HealthResolver.getHealth(player);
        target.maxHealth = Math.max(1f, player.getMaxHealth());
        int hp = (int) Math.ceil(target.health);
        target.hp = (hp >= 0 && hp < HP_CACHE.length) ? HP_CACHE[hp] : hp + "hp";
        target.absorption = Math.max(0f, player.getAbsorptionAmount());
        int extra = (int) Math.ceil(target.absorption);
        target.extraHp = target.absorption > 0f
                ? ((extra >= 0 && extra < EXTRA_HP_CACHE.length) ? EXTRA_HP_CACHE[extra] : "+" + extra)
                : "";
        ItemStack active = player.getActiveItem();
        if (active.isEmpty() && player.isUsingItem()) active = player.getStackInHand(player.getActiveHand());
        target.using = consumeOn && player.isUsingItem() && !active.isEmpty()
                && active.contains(DataComponentTypes.CONSUMABLE) ? active : ItemStack.EMPTY;
        String rawName = clean(player.getName().getString());
        if (NameProtect.isEnabled()) {
            boolean self = player == mc.player || (mc.player != null && player.getUuid().equals(mc.player.getUuid()));
            target.name = (self || (target.friend && NameProtect.protectsFriends()))
                    ? NameProtect.getProtectedName() : NameProtect.replace(rawName);
        } else {
            target.name = rawName;
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (mc.world == null || mc.player == null || mc.options.hudHidden) return;
        refreshFlags();
        DrawContext context = event.getDrawContext();
        context.getMatrices().pushMatrix();
        float guiScale = Render2D.getScaleMultiplier();
        context.getMatrices().scale(guiScale, guiScale);
        try {
            render(context, event.getPartialTicks());
        } finally {
            context.getMatrices().popMatrix();
            Render2D.flushBatches();
        }
    }

    private void render(DrawContext context, float tickDelta) {
        float screenW = Render2D.getFixedScaledWidth();
        float screenH = Render2D.getFixedScaledHeight();
        float scale = textScale.getValue();
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 1f / 60f : MathHelper.clamp((now - lastFrame) / 1_000_000_000f, 0f, 0.1f);
        lastFrame = now;
        frameDelta = dt;
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        targets.clear();
        Target candidate = null;
        float best = 144f, held = Float.MAX_VALUE;
        for (Target target : tracked.values()) {
            target.slot.visible = false;
            target.focused = false;
            if (!shouldRender(target.player) || Projection.getVector4D(target.player, tickDelta, target.box) == null) continue;
            double insetX = (target.box.z - target.box.x) * 0.10;
            target.box.x += insetX;
            target.box.z -= insetX;
            target.distance = (float) Math.sqrt(target.player.squaredDistanceTo(camera));
            targets.add(target);
            float dx = Math.max((float) target.box.x - screenW * 0.5f, Math.max(0f, screenW * 0.5f - (float) target.box.z));
            float dy = Math.max((float) target.box.y - screenH * 0.5f, Math.max(0f, screenH * 0.5f - (float) target.box.w));
            float score = dx * dx + dy * dy + target.distance * 0.05f;
            if (target.player == mc.targetedEntity) score = -1f;
            if (target == focus) held = score;
            if (score < best) {
                best = score;
                candidate = target;
            }
        }
        if (held > 225f || candidate != null && (best < 0f || best + 16f < held)) focus = candidate;
        if (focus != null) focus.focused = true;
        targets.sort(PRIORITY);
        layout.begin(screenW, screenH, scale);
        boolean motion = Ui.motion();
        for (Target target : targets) {
            if (motion) target.emphasis.toward(target.focused).update(dt);
            else target.emphasis.snap(target.focused ? 1f : 0f);
            float tScale = scale * MathHelper.clamp(1.04f - target.distance * 0.003f, 0.72f, 1.0f);
            target.scale = tScale;
            measure(target, tScale, Math.min(126f * tScale, screenW - 12f));
            layout.anchor(target.slot, (float) Projection.centerX(target.box), (float) target.box.y,
                    target.slot.width, target.slot.height);
        }
        for (int i = targets.size() - 1; i >= 0; i--) {
            Target target = targets.get(i);
            if (healthOn && (target.box.z - target.box.x) >= 1f && (target.box.w - target.box.y) >= 2f) {
                healthBar(target, 1f, 255);
            }
            consumeBadge(context, target, target.scale, tickDelta, 255);
            if (target.slot.visible) leader(target.slot, target.box, target.scale,
                    ColorUtil.applyAlpha(tone(target), target.focused ? 0.55f : 0.25f));
        }
        if (entityType.isSelected("Предметы")) renderItems(context, tickDelta, scale);
        for (int i = targets.size() - 1; i >= 0; i--) {
            Target target = targets.get(i);
            if (target.slot.visible) drawTag(context, target, target.scale, 255);
        }
    }

    private void measure(Target target, float scale, float maxWidth) {
        float size = FONT_SIZE * scale;
        float small = 4.9f * scale;
        float gap = 3f * scale;
        target.gear.clear();
        target.lines.clear();
        target.armorCount = 0;
        if (target.player != null) {
            if (armorOn) {
                for (EquipmentSlot slot : ARMOR) addGear(target, target.player.getEquippedStack(slot));
                target.armorCount = target.gear.size();
            }
            if (handsOn) {
                addGear(target, target.player.getMainHandStack());
                addGear(target, target.player.getOffHandStack());
            }
        }
        if (enchantsOn) addLine(target, target.enchants, small, maxWidth);
        if (effectsOn) addLine(target, target.effects, small, maxWidth);
        float meta = healthOn ? Fonts.CODE.getWidth(target.hp, small) : 0f;
        if (healthOn && !target.extraHp.isEmpty()) meta += Fonts.CODE.getWidth(target.extraHp, small) + 1.5f * scale;
        if (distanceOn) {
            int meters = Math.round(target.distance);
            target.meters = (meters >= 0 && meters < METER_CACHE.length) ? METER_CACHE[meters] : meters + "m";
            meta += Fonts.CODE.getWidth(target.meters, small) + (healthOn ? gap : 0f);
        } else {
            target.meters = "";
        }
        float logo = namesOn && target.logo ? 7.5f * scale : 0f;
        float relation = namesOn && (target.friend || target.bot) ? 7f * scale : 0f;
        float voice = voiceUsers.isValue() && target.voice != VoiceState.Status.NONE ? 7.5f * scale : 0f;
        target.clippedName = namesOn
                ? Fonts.MEDIUM.clip(target.name, Math.max(0f, maxWidth - meta - logo - relation - voice
                - 5.5f * scale - (meta > 0f ? 5f * scale : 0f)), size, "…") : "";
        target.nameW = Fonts.MEDIUM.getWidth(target.clippedName, size) + logo + relation + voice;
        float content = target.nameW + meta + (target.nameW > 0f && meta > 0f ? 5f * scale : 0f);
        target.tagW = content > 0f ? content + 5.5f * scale : 0f;
        target.tagH = content > 0f ? Math.max(7.2f * scale, Fonts.MEDIUM.getHeight(size)) + 2.4f * scale : 0f;
        boolean split = target.armorCount > 0 && target.gear.size() > target.armorCount;
        target.gearW = target.gear.isEmpty() ? 0f : (target.gear.size() * 7.6f + 2.2f + (split ? 2.2f : 0f)) * scale;
        target.gearH = target.gear.isEmpty() ? 0f : 9.8f * scale;
        target.rowH = Fonts.TEXT.getHeight(small) + 2.2f * scale;
        float width = Math.max(target.tagW, target.gearW);
        for (String line : target.lines) width = Math.max(width, Fonts.TEXT.getWidth(line, small) + 4.5f * scale);
        target.slot.width = width;
        target.slot.height = target.tagH + target.gearH + target.lines.size() * target.rowH;
    }

    private static void addGear(Target target, ItemStack stack) {
        if (!stack.isEmpty()) target.gear.add(stack);
    }

    private static void addLine(Target target, String text, float size, float width) {
        if (text != null && !text.isBlank()) target.lines.add(Fonts.TEXT.clip(clean(text), width - size, size, "…"));
    }

    private void consumeBadge(DrawContext context, Target target, float scale, float tickDelta, int alpha) {
        if (!consumeOn || target.using.isEmpty() || !target.player.isUsingItem()) return;
        float w = (float) (target.box.z - target.box.x), h = (float) (target.box.w - target.box.y);
        if (w < 4f || h < 4f) return;
        float r = 7.2f * scale;
        float cx = (float) (target.box.x + target.box.z) * 0.5f;
        float cy = (float) (target.box.y + target.box.w) * 0.5f;
        int a = (int) (alpha * 0.96f);
        Ui.fill(cx - r, cy - r, r * 2f, r * 2f, r, UiTheme.shade((int) (a * 0.75f)));
        Ui.fill(cx - r + 0.6f, cy - r + 0.6f, r * 2f - 1.2f, r * 2f - 1.2f, r - 0.6f, UiTheme.bg(a));
        int total = Math.max(1, target.using.getMaxUseTime(target.player));
        float elapsed = MathHelper.clamp(target.player.getItemUseTime() + tickDelta, 0f, total);
        float degrees = elapsed / total * 360f;
        Render2D.arc(cx - r, cy - r, r * 2f, 1.3f * scale, 360f, 0f, UiTheme.textGhost(a));
        if (degrees > 0.1f) Render2D.arc(cx - r, cy - r, r * 2f, 1.3f * scale, degrees,
                degrees * 0.5f + 90f, UiTheme.accent(a));
        ItemRender.drawModel(context, target.using, cx - 4.5f * scale, cy - 4.5f * scale, scale * 0.56f, a / 255f);
        int tenths = Math.max(1, (int) Math.ceil((total - elapsed) * 0.5f));
        String time = (tenths / 10) + "." + (tenths % 10) + "s";
        float tw = HudKit.mw(time, 5.2f * scale) + 4.5f * scale;
        float ty = cy + r + 1.5f * scale;
        HudKit.plate(cx - tw * 0.5f, ty, tw, 8f * scale, a, 1.8f * scale);
        HudKit.valueRow(time, cx - (tw - 4.5f * scale) * 0.5f, ty, 8f * scale, 5.2f * scale, UiTheme.text(a));
    }

    private void healthBar(Target target, float scale, int alpha) {
        float x = (float) target.box.x - 2.8f * scale;
        float y = (float) target.box.y;
        float h = (float) (target.box.w - target.box.y);
        float w = 1.5f * scale;
        if (h < 6f * scale) return;
        if (x < scale) x = (float) target.box.z + 1.5f * scale;
        if (x + w > Render2D.getFixedScaledWidth()) return;
        float ratio = MathHelper.clamp(target.health / target.maxHealth, 0f, 1f);
        if (target.visualHp < 0f) {
            target.visualHp = ratio;
            target.ghostHp = ratio;
        } else {
            target.visualHp = MathHelper.lerp(frameDelta * 12f, target.visualHp, ratio);
            if (target.ghostHp < target.visualHp) target.ghostHp = target.visualHp;
            else target.ghostHp = MathHelper.lerp(frameDelta * 4f, target.ghostHp, target.visualHp);
        }
        float r = w * 0.5f;
        Ui.fill(x - 0.5f * scale, y - 0.5f * scale, w + scale, h + scale, r + 0.5f * scale,
                UiTheme.shade((int) (alpha * 0.85f)));
        Ui.fill(x, y, w, h, r, UiTheme.inset(alpha));
        float ghostH = h * MathHelper.clamp(target.ghostHp, 0f, 1f);
        if (ghostH > 0.5f && target.ghostHp > target.visualHp + 0.005f) {
            Ui.fill(x, y + h - ghostH, w, ghostH, Math.min(r, ghostH * 0.5f), ColorUtil.applyAlpha(0xFFFF4860, (int) (alpha * 0.65f)));
        }
        float fillH = h * MathHelper.clamp(target.visualHp, 0f, 1f);
        if (fillH > 0.5f) {
            int top = ColorUtil.applyAlpha(healthColor(target.health, target.maxHealth), alpha);
            int bot = ColorUtil.applyAlpha(healthColor(Math.max(0f, target.health - 4f), target.maxHealth), alpha);
            float fillR = Math.min(r, fillH * 0.5f);
            Ui.gradientV(x, y + h - fillH, w, fillH, fillR, top, bot);
            Ui.sheen(x, y + h - fillH, w, fillH, fillR, (int) (alpha * 0.45f));
            if (ratio <= 0.25f) {
                Ui.fill(x, y + h - fillH, w, fillH, fillR, ColorUtil.applyAlpha(0xFFFFFFFF, (int) (alpha * 0.2f * Ease.pulse(750L, 0L))));
            }
        }
        if (h > 36f * scale) {
            for (int i = 1; i <= 3; i++) {
                Ui.fill(x, y + h * (i / 4f), w, 0.5f * scale, 0f, UiTheme.shade((int) (alpha * 0.4f)));
            }
        }
        if (target.absorption > 0f) {
            float extra = MathHelper.clamp(target.absorption / target.maxHealth, 0f, 1f);
            float extraH = h * extra;
            float aw = w * 0.85f;
            float ar = aw * 0.5f;
            float ax = (x < (float) target.box.x) ? x - (aw + 1.2f * scale) : x + w + 1.2f * scale;
            if (ax >= scale && ax + aw <= Render2D.getFixedScaledWidth()) {
                Ui.fill(ax - 0.5f * scale, y - 0.5f * scale, aw + scale, h + scale, ar + 0.5f * scale,
                        UiTheme.shade((int) (alpha * 0.85f)));
                Ui.fill(ax, y, aw, h, ar, UiTheme.inset(alpha));
                if (extraH > 0.5f) {
                    int goldTop = ColorUtil.applyAlpha(0xFFFFDF70, alpha);
                    int goldBot = ColorUtil.applyAlpha(0xFFFF9E00, alpha);
                    float extraR = Math.min(ar, extraH * 0.5f);
                    Ui.gradientV(ax, y + h - extraH, aw, extraH, extraR, goldTop, goldBot);
                    Ui.sheen(ax, y + h - extraH, aw, extraH, extraR, (int) (alpha * 0.45f));
                }
            }
        }
    }

    private void leader(LabelLayout.Slot slot, Vector4d box, float scale, int color) {
        float anchorX = MathHelper.clamp((float) Projection.centerX(box), 0f, Render2D.getFixedScaledWidth());
        float anchorY = MathHelper.clamp((float) (slot.below ? box.w : box.y), 0f, Render2D.getFixedScaledHeight());
        float endX = MathHelper.clamp(anchorX, slot.x + 2f * scale, slot.x + slot.width - 2f * scale);
        float endY = slot.below ? slot.y : slot.y + slot.height;
        if (Math.abs(anchorX - endX) < 2f * scale && Math.abs(anchorY - endY) < 4.5f * scale) return;
        float joint = (anchorY + endY) * 0.5f;
        Ui.fill(anchorX, Math.min(anchorY, joint), 0.5f * scale, Math.abs(anchorY - joint), 0f, color);
        Ui.fill(Math.min(anchorX, endX), joint, Math.abs(anchorX - endX) + 0.5f * scale, 0.5f * scale, 0f, color);
        Ui.fill(endX, Math.min(endY, joint), 0.5f * scale, Math.abs(endY - joint), 0f, color);
    }

    private void drawTag(DrawContext context, Target target, float scale, int alpha) {
        LabelLayout.Slot slot = target.slot;
        float center = slot.x + slot.width * 0.5f;
        float size = FONT_SIZE * scale;
        float small = 4.9f * scale;
        float y = slot.y;
        for (String line : target.lines) {
            float width = Fonts.TEXT.getWidth(line, small);
            float x = center - width * 0.5f;
            Ui.fill(x - 2.2f * scale, y, width + 4.4f * scale, target.rowH - 0.6f * scale, 1.8f * scale, UiTheme.bg((int) (alpha * 0.92f)));
            Fonts.TEXT.draw(line, x, y + scale, small, UiTheme.textDim(alpha));
            y += target.rowH;
        }
        float gearX = center - target.gearW * 0.5f + 1.4f * scale;
        boolean split = target.armorCount > 0 && target.gear.size() > target.armorCount;
        if (target.gearW > 0f) Ui.fill(center - target.gearW * 0.5f, y, target.gearW,
                target.gearH - 0.6f * scale, 1.8f * scale, UiTheme.bg((int) (alpha * 0.92f)));
        for (int i = 0; i < target.gear.size(); i++) {
            if (split && i == target.armorCount) gearX += 2.2f * scale;
            gear(context, target.gear.get(i), gearX, y + 1.1f * scale, 6.4f * scale, alpha);
            gearX += 7.6f * scale;
        }
        y += target.gearH;
        if (target.tagH == 0f) return;
        float x = center - target.tagW * 0.5f;
        int background = UiTheme.mix(UiTheme.bg(255), UiTheme.raised(255), target.emphasis.get() * 0.6f);
        Ui.fill(x, y, target.tagW, target.tagH, 2.2f * scale, UiTheme.alpha(background, (int) (alpha * 0.95f)));
        float cursor = x + 2.75f * scale;
        if (voiceUsers.isValue() && target.voice != VoiceState.Status.NONE) {
            int color = switch (target.voice) {
                case SPEAKING -> UiTheme.good(alpha);
                case MUTED -> UiTheme.warn(alpha);
                default -> UiTheme.textDim(alpha);
            };
            Icon.MEDIA_VOLUME.drawInRow(cursor, y, target.tagH, 6f * scale, color);
            cursor += 7.5f * scale;
        }
        if (namesOn && target.logo) {
            Brand.mark(cursor, y + (target.tagH - 6f * scale) * 0.5f, 6f * scale, alpha / 255f);
            cursor += 7.5f * scale;
        }
        if (namesOn) {
            int nameColor = target.friend ? UiTheme.good(255) : target.bot ? UiTheme.warn(255) : UiTheme.text(255);
            if (target.friend || target.bot) {
                (target.friend ? Icon.CHECK_CIRCLE : Icon.WARNING).drawInRow(cursor, y, target.tagH, 5.5f * scale,
                        ColorUtil.applyAlpha(nameColor, alpha));
                cursor += 7f * scale;
            }
            Fonts.MEDIUM.draw(target.clippedName, cursor, y + (target.tagH - Fonts.MEDIUM.getHeight(size)) * 0.5f,
                    size, ColorUtil.applyAlpha(nameColor, alpha));
            cursor += Fonts.MEDIUM.getWidth(target.clippedName, size);
        }
        if (target.nameW > 0f && (healthOn || distanceOn)) {
            Ui.fill(cursor + 2.2f * scale, y + 2.4f * scale, 0.5f * scale, target.tagH - 4.8f * scale,
                    0f, UiTheme.line((int) (alpha * 0.5f)));
            cursor += 5f * scale;
        }
        float textY = y + (target.tagH - Fonts.CODE.getHeight(small)) * 0.5f;
        if (healthOn) {
            Fonts.CODE.draw(target.hp, cursor, textY, small, ColorUtil.applyAlpha(healthColor(target.health, target.maxHealth), alpha));
            cursor += Fonts.CODE.getWidth(target.hp, small);
            if (!target.extraHp.isEmpty()) {
                cursor += 1.5f * scale;
                Fonts.CODE.draw(target.extraHp, cursor, textY, small, UiTheme.warn(alpha));
                cursor += Fonts.CODE.getWidth(target.extraHp, small);
            }
        }
        if (distanceOn) {
            if (healthOn) cursor += 3f * scale;
            Fonts.CODE.draw(target.meters, cursor, textY, small, UiTheme.textDim(alpha));
        }
    }

    private static void gear(DrawContext context, ItemStack stack, float x, float y, float size, int alpha) {
        ItemRender.drawItemWithContext(context, stack, x, y, size / 16f, alpha / 255f);
        if (!stack.isDamageable() || stack.getMaxDamage() <= 0) return;
        float ratio = MathHelper.clamp(1f - stack.getDamage() / (float) stack.getMaxDamage(), 0f, 1f);
        Render2D.rect(x, y + size + 0.4f, size, 0.6f, UiTheme.line(alpha));
        if (ratio > 0f) Render2D.rect(x, y + size + 0.4f, size * ratio, 0.6f,
                ColorUtil.applyAlpha(healthColor(ratio, 1f), alpha));
    }

    private void renderItems(DrawContext context, float tickDelta, float scale) {
        int count = 0;
        float size = 5.1f * scale;
        float small = 4.6f * scale;
        for (ItemEntity item : items) {
            if (count >= 16) break;
            ItemStack stack = item.getStack();
            if (item.isRemoved() || stack.isEmpty() || !inRange(item)) continue;
            if (Projection.getVector4D(item, tickDelta, projected) == null) continue;
            String total = stack.getCount() > 1 ? "×" + stack.getCount() : "";
            float countW = total.isEmpty() ? 0f : Fonts.CODE.getWidth(total, small) + 4f * scale;
            String name = Fonts.TEXT.clip(clean(stack.getName().getString()), 105f * scale - countW, size, "…");
            float height = Math.max(7.2f * scale, Fonts.TEXT.getHeight(size)) + 2.2f * scale;
            float width = Fonts.TEXT.getWidth(name, size) + 13f * scale + countW;
            LabelLayout.Slot slot = itemSlots.computeIfAbsent(item.getId(), id -> new LabelLayout.Slot());
            if (!layout.place(slot, (float) Projection.centerX(projected), (float) projected.y, (float) projected.w, width, height)) continue;
            count++;
            leader(slot, projected, scale, UiTheme.textDim(80));
            Ui.fill(slot.x, slot.y, width, height, 2.2f * scale, UiTheme.bg(238));
            ItemRender.drawItemWithContext(context, stack, slot.x + 2.2f * scale,
                    slot.y + (height - 6.4f * scale) * 0.5f, scale * 0.4f, 1f);
            Fonts.TEXT.draw(name, slot.x + 10f * scale, slot.y + (height - Fonts.TEXT.getHeight(size)) * 0.5f, size, UiTheme.text(255));
            if (!total.isEmpty()) Fonts.CODE.draw(total, slot.x + width - countW + 1.5f * scale,
                    slot.y + (height - Fonts.CODE.getHeight(small)) * 0.5f, small, UiTheme.textDim(255));
        }
    }

    public void preview(DrawContext context, float x, float y, float w, float h, float scale, int alpha, float maxWidth) {
        refreshFlags();
        if (!hasPlayers()) return;
        frameDelta = 1f / 60f;
        if (sample == null || sample.player != mc.player) sample = new Target(mc.player);
        if (mc.player != null) {
            refresh(sample);
            sample.enchants = enchantsOn ? enchantments(mc.player) : "";
            sample.effects = effectsOn ? effects(mc.player) : "";
        } else {
            sample.name = NameProtect.isEnabled() ? NameProtect.getProtectedName() : mc.getSession().getUsername();
            sample.health = 16f;
            sample.maxHealth = 20f;
            sample.absorption = 4f;
            sample.hp = "16hp";
            sample.extraHp = "+4";
        }
        sample.logo = axelotolUsers.isValue();
        sample.distance = 24f;
        sample.focused = true;
        sample.emphasis.snap(1f);
        sample.box.set(x, y, x + w, y + h);
        float text = scale * textScale.getValue();
        measure(sample, text, maxWidth);
        sample.slot.x = x + (w - sample.slot.width) * 0.5f;
        sample.slot.y = y - sample.slot.height - 3f * text;
        if (healthOn) healthBar(sample, scale, alpha);
        if (sample.slot.height > 0f) drawTag(context, sample, text, alpha);
    }

    private String enchantments(PlayerEntity player) {
        enchantNames.clear();
        for (EquipmentSlot slot : ARMOR) collectEnchants(player.getEquippedStack(slot));
        collectEnchants(player.getMainHandStack());
        collectEnchants(player.getOffHandStack());
        return String.join(" · ", enchantNames);
    }

    private void collectEnchants(ItemStack stack) {
        var enchants = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (enchants == null || enchants.isEmpty()) return;
        for (var entry : enchants.getEnchantments()) {
            enchantNames.add(Enchantment.getName(entry, enchants.getLevel(entry)).getString());
        }
    }

    private static String effects(PlayerEntity player) {
        StringBuilder text = new StringBuilder();
        for (StatusEffectInstance effect : player.getStatusEffects()) {
            if (!text.isEmpty()) text.append(" · ");
            text.append(effect.getEffectType().value().getName().getString());
            if (effect.getAmplifier() > 0) text.append(' ').append(effect.getAmplifier() + 1);
            if (effect.getDuration() > 0) text.append(' ').append(effect.getDuration() / 20).append('s');
        }
        return text.toString();
    }

    private static String clean(String text) {
        if (text.indexOf('§') >= 0) text = ColorUtil.FORMATTING_CODE_PATTERN.matcher(text).replaceAll("");
        return text.replace('\n', ' ').replace('\r', ' ').strip();
    }

    private static int healthColor(float health, float max) {
        float ratio = MathHelper.clamp(health / Math.max(1f, max), 0f, 1f);
        return ratio < 0.5f ? ColorUtil.interpolateColor(UiTheme.bad(255), UiTheme.warn(255), ratio * 2f)
                : ColorUtil.interpolateColor(UiTheme.warn(255), UiTheme.good(255), (ratio - 0.5f) * 2f);
    }

    private int tone(Target target) {
        return target.friend ? UiTheme.good(boxColor.getColor() >>> 24) : boxColor.getColor();
    }

    private static final class Target {
        private final PlayerEntity player;
        private final Vector4d box = new Vector4d();
        private final LabelLayout.Slot slot = new LabelLayout.Slot();
        private final Spring emphasis = new Spring(0f, 30f);
        private final List<ItemStack> gear = new ArrayList<>(6);
        private final List<String> lines = new ArrayList<>(2);
        private String name, clippedName, hp, extraHp, meters, enchants, effects;
        private ItemStack using = ItemStack.EMPTY;
        private VoiceState.Status voice = VoiceState.Status.NONE;
        private float distance, health, maxHealth, absorption, scale, nameW, tagW, tagH, gearW, gearH, rowH;
        private float visualHp = -1f, ghostHp = -1f;
        private int stamp, armorCount;
        private boolean friend, bot, logo, focused;

        private Target(PlayerEntity player) {
            this.player = player;
        }
    }
}
