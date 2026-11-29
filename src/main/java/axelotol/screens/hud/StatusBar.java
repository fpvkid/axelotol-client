package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import axelotol.modules.impl.render.Hud;
import axelotol.util.lang.LangDict;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class StatusBar extends AbstractHudElement {

    private static final int EFFECT_WARN_TICKS = 120;
    private static final float ARMOR_WARN_RATIO = 0.14f;

    private static final EquipmentSlot[] ARMOR_SLOTS;

    static {
        Set<EquipmentSlot> armor = EnumSet.noneOf(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmorSlot()) armor.add(slot);
        }
        ARMOR_SLOTS = armor.toArray(new EquipmentSlot[0]);
    }

    private final boolean[] effectAlerted = new boolean[3];
    private final Set<EquipmentSlot> armorAlerted = EnumSet.noneOf(EquipmentSlot.class);
    private final Set<EquipmentSlot> worn = EnumSet.noneOf(EquipmentSlot.class);

    private String strengthLabel, speedLabel, resistanceLabel;

    private Hud cachedHud;
    private long lastHudCheck;

    public StatusBar() {
        super("StatusBar", 0, 4, 1, 1, false);
    }

    @Override
    public boolean visible() {
        return true;
    }

    @Override
    public void tick() {
        if (isChat(mc.currentScreen)) StatusBarCenter.get().chatHint();
        else StatusBarCenter.get().dismissChatHint();

        if (mc.player == null || mc.world == null) return;

        Hud hud = getHudCached();
        if (hud == null || !hud.isState()) return;

        if (hud.effectAlerts.isValue()) {
            if (strengthLabel == null) {
                strengthLabel = LangDict.tr("Сила");
                speedLabel = LangDict.tr("Скорость");
                resistanceLabel = LangDict.tr("Сопротивление");
            }
            checkEffect(StatusEffects.STRENGTH, 0, strengthLabel);
            checkEffect(StatusEffects.SPEED, 1, speedLabel);
            checkEffect(StatusEffects.RESISTANCE, 2, resistanceLabel);
        } else {
            effectAlerted[0] = false;
            effectAlerted[1] = false;
            effectAlerted[2] = false;
        }

        if (hud.armorAlerts.isValue()) monitorArmor();
        else armorAlerted.clear();
    }

    private void checkEffect(RegistryEntry<StatusEffect> effect, int index, String label) {
        StatusEffectInstance inst = mc.player.getStatusEffect(effect);
        if (inst == null || inst.getDuration() > EFFECT_WARN_TICKS) {
            effectAlerted[index] = false;
            return;
        }
        if (effectAlerted[index]) return;
        effectAlerted[index] = true;
        StatusBarCenter.get().effectExpiring(label);
    }

    private void monitorArmor() {
        worn.clear();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = mc.player.getEquippedStack(slot);
            if (stack.isEmpty() || !stack.isDamageable()) {
                armorAlerted.remove(slot);
                continue;
            }

            worn.add(slot);
            int max = stack.getMaxDamage();
            if (max <= 0) continue;

            int remaining = max - stack.getDamage();
            float ratio = remaining / (float) max;

            if (ratio > ARMOR_WARN_RATIO + 0.04f) {
                armorAlerted.remove(slot);
                continue;
            }

            if (armorAlerted.contains(slot)) continue;
            armorAlerted.add(slot);
            StatusBarCenter.get().armorLow(armorName(slot, stack));
        }

        if (!armorAlerted.isEmpty()) armorAlerted.retainAll(worn);
    }

    private static String armorName(EquipmentSlot slot, ItemStack stack) {
        Text name = stack.getName();
        if (name != null && !name.getString().isBlank()) return name.getString();
        return switch (slot) {
            case HEAD -> LangDict.tr("Шлем");
            case CHEST -> LangDict.tr("Нагрудник");
            case LEGS -> LangDict.tr("Поножи");
            case FEET -> LangDict.tr("Ботинки");
            default -> LangDict.tr("Броня");
        };
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = getHudCached();
        if (hud == null) return List.of();
        return List.of(
                new HudSetting("Оповещения об интернете",
                        () -> hud.netAlerts.isValue(), hud.netAlerts::setValue),
                new HudSetting("Слет эффектов",
                        () -> hud.effectAlerts.isValue(), hud.effectAlerts::setValue),
                new HudSetting("Износ брони",
                        () -> hud.armorAlerts.isValue(), hud.armorAlerts::setValue),
                new HudSetting("Звук оповещения",
                        () -> hud.statusSoundAlerts.isValue(), hud.statusSoundAlerts::setValue),
                new HudSetting("Сообщения Windows", "Discord", hud.statusDiscord::isValue, hud.statusDiscord::setValue),
                new HudSetting("Сообщения Windows", "Telegram", hud.statusTelegram::isValue, hud.statusTelegram::setValue),
                new HudSetting("Сообщения Windows", "Текст сообщений", hud.statusMessageText::isValue, hud.statusMessageText::setValue),
                HudSetting.action("Сообщения Windows", "Проверить подключение", axelotol.util.render.icon.Icon.INFO,
                        () -> StatusBarCenter.get().desktopStatus(axelotol.util.desktop.DesktopMessages.get().status()))
        );
    }

    private Hud getHudCached() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        StatusBarCenter center = StatusBarCenter.get();
        center.render(context);
        if (isChat(mc.currentScreen) && center.hitW() > 0f) {
            setX((int) center.hitX());
            setY((int) center.hitY());
            setWidth((int) Math.ceil(center.hitW()));
            setHeight((int) Math.ceil(center.hitH()));
        }
    }

    @Override
    public boolean hitTest(double mouseX, double mouseY) {
        if (isChat(mc.currentScreen)) {
            StatusBarCenter center = StatusBarCenter.get();
            if (center.hitW() > 0f) {
                return mouseX >= center.hitX() && mouseX <= center.hitX() + center.hitW()
                        && mouseY >= center.hitY() && mouseY <= center.hitY() + center.hitH();
            }
        }
        return super.hitTest(mouseX, mouseY);
    }

    @Override
    public String getDisplayName() {
        return LangDict.tr("Статус");
    }
}
