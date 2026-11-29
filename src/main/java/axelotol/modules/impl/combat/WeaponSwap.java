package axelotol.modules.impl.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.impl.movement.GuiMove;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.tps.TPSCalculate;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "WeaponSwap", category = ModuleCategory.COMBAT, description = "Свап лучшего талисмана/сферы в левую руку перед ударом")
public class WeaponSwap extends ModuleStructure {
    private static final Pattern FLAT_LORE =
            Pattern.compile("(?:урон|дамаг|dmg|damage|attack|атака)[^0-9+\\-]{0,12}([+\\-]?[0-9]+(?:[.,][0-9]+)?)");
    private static final Pattern FLAT_LORE_REVERSED =
            Pattern.compile("([+\\-]?[0-9]+(?:[.,][0-9]+)?)\\s*(?:ед\\.?\\s*)?(?:урон[а-я]*|дамаг[а-я]*|dmg|damage|attack)");
    private static final Pattern PERCENT_LORE =
            Pattern.compile("([+\\-]?[0-9]+(?:[.,][0-9]+)?)\\s*%\\s*(?:к\\s*)?(?:урон[а-я]*|дамаг[а-я]*|dmg|damage|attack|силе)?");
    private static final Pattern ROMAN_LORE =
            Pattern.compile("(?:урон|дамаг|dmg|damage|attack|атака)[^a-zа-я0-9]{0,6}\\b([ivx]+)\\b");
    private static final int OFFHAND_BUTTON = 40;
    private static final long MIN_SWAP_INTERVAL_MS = 280L;

    private final BooleanSetting revert = new BooleanSetting("Возвращать обратно", "Вернуть тотем/щит в левую руку после удара")
            .setValue(true);
    private final SliderSettings revertDelay = new SliderSettings("Задержка возврата", "Мс до возврата тотема/щита")
            .range(0, 400).setValue(90)
            .visible(revert::isValue);
    private final BooleanSetting onlyPlayers = new BooleanSetting("Только по игрокам", "Не свапать талисман на мобах")
            .setValue(false);
    private final SliderSettings minGain = new SliderSettings("Мин. выигрыш", "Минимальный бафф урона для свапа")
            .range(0.0f, 20.0f).setValue(1.0f);

    private int swappedSlot = -1;
    private ItemStack expected = ItemStack.EMPTY;
    private ItemStack equipped = ItemStack.EMPTY;
    private boolean hit;
    private long settleAt;
    private long revertAt;
    private long lastSwapMs;
    private int lastSwapTick = Integer.MIN_VALUE;

    public static WeaponSwap getInstance() {
        return Instance.get(WeaponSwap.class);
    }

    public String debugState() {
        long now = System.currentTimeMillis();
        GuiMove move = GuiMove.getInstance();
        String itemId = equipped.isEmpty() ? "-" : net.minecraft.registry.Registries.ITEM.getId(equipped.getItem()).getPath();
        return "on=" + isState() + " slot=" + swappedSlot + " hit=" + hit
                + " settleMs=" + Math.max(0L, settleAt - now)
                + " agoMs=" + (lastSwapMs == 0L ? -1L : now - lastSwapMs)
                + " age=" + (mc.player != null && lastSwapTick != Integer.MIN_VALUE ? mc.player.age - lastSwapTick : -1)
                + " guiBusy=" + (move != null && move.isBusy())
                + " eq=" + itemId;
    }

    public WeaponSwap() {
        super();
        settings(revert, revertDelay, onlyPlayers, minGain);
    }

    @Override
    public void deactivate() {
        restore();
        lastSwapMs = 0L;
        lastSwapTick = Integer.MIN_VALUE;
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent e) {
        clearSwap();
        lastSwapMs = 0L;
        lastSwapTick = Integer.MIN_VALUE;
    }

    @EventHandler
    public void onAttack(AttackEvent e) {
        triggerPreAttackSwap(e.getTarget());
        if (swappedSlot < 0) return;
        hit = true;
        revertAt = System.currentTimeMillis() + revertDelay.getInt();
    }

    public void triggerPreAttackSwap(Entity target) {
        prepare(target);
    }

    public boolean prepare(Entity target) {
        if (!isState() || !ready()) return true;
        if (onlyPlayers.isValue() && !(target instanceof PlayerEntity)) return true;
        if (CombatLock.isTotemDanger() || CombatLock.isUtilityBusy() || CombatLock.isEating()) return true;
        long now = System.currentTimeMillis();
        GuiMove move = GuiMove.getInstance();
        if (move != null && move.isBusy()) {
            settleAt = 0L;
            return false;
        }
        if (swappedSlot >= 0) {
            if (!ItemStack.areItemsAndComponentsEqual(mc.player.getOffHandStack(), equipped)) {
                clearSwap();
                return false;
            }
            if (settleAt == 0L) settleAt = now + settleDelay();
            return mc.player.age - lastSwapTick >= 2 && now >= settleAt;
        }
        int candidate = scan();
        if (candidate < 0) return true;
        if (now - lastSwapMs < MIN_SWAP_INTERVAL_MS) return false;
        ItemStack stack = mc.player.getInventory().getStack(candidate);
        expected = mc.player.getOffHandStack().copy();
        equipped = stack.copy();
        hit = false;
        swappedSlot = candidate;
        lastSwapMs = now;
        lastSwapTick = mc.player.age;
        settleAt = now + settleDelay();
        revertAt = now + 1500L + ping() * 2L;
        InventoryUtils.click(swappedSlot, OFFHAND_BUTTON, SlotActionType.SWAP);
        return false;
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (!ready() || swappedSlot < 0) return;
        if (CombatLock.isTotemDanger()) {
            restore();
        } else if (hit && !revert.isValue()) {
            clearSwap();
        } else if (System.currentTimeMillis() >= revertAt) {
            restore();
        }
    }

    private boolean ready() {
        return mc.player != null && mc.world != null && mc.interactionManager != null && mc.currentScreen == null
                && mc.player.currentScreenHandler == mc.player.playerScreenHandler;
    }

    private int ping() {
        var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : Math.max(0, entry.getLatency());
    }

    private long settleDelay() {
        TPSCalculate tps = TPSCalculate.getInstance();
        return Math.round(tps == null ? 100f : tps.getServerTickMs() * 2f) + ping();
    }

    private void clearSwap() {
        swappedSlot = -1;
        expected = ItemStack.EMPTY;
        equipped = ItemStack.EMPTY;
        hit = false;
        settleAt = 0L;
    }

    private void restore() {
        if (swappedSlot < 0) return;
        int slot = swappedSlot;
        ItemStack want = expected;
        if (!ready()) return;
        boolean unchanged = ItemStack.areItemsAndComponentsEqual(mc.player.getInventory().getStack(slot), want)
                && ItemStack.areItemsAndComponentsEqual(mc.player.getOffHandStack(), equipped);
        clearSwap();
        if (!unchanged) return;
        InventoryUtils.click(slot, OFFHAND_BUTTON, SlotActionType.SWAP);
    }

    private int scan() {
        double weapon = weaponDamage(mc.player.getMainHandStack());
        double best = rate(mc.player.getOffHandStack(), weapon) + minGain.getValue();
        int bestSlot = -1;
        int selected = mc.player.getInventory().getSelectedSlot();
        for (int i = 0; i < 36; i++) {
            if (i == selected) continue;
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || isWeapon(stack)) continue;
            double damage = rate(stack, weapon);
            if (damage > best) {
                best = damage;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static boolean isWeapon(ItemStack stack) {
        return stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES) || stack.isOf(Items.MACE);
    }

    private static double weaponDamage(ItemStack stack) {
        return 1d + attribute(stack, EntityAttributes.ATTACK_DAMAGE);
    }

    private double rate(ItemStack stack, double weapon) {
        if (stack.isEmpty()) return 0d;
        double flat = attribute(stack, EntityAttributes.ATTACK_DAMAGE);
        double percent = 0d;
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) {
                String text = line.getString().toLowerCase(Locale.ROOT);
                if (text.contains("%")) {
                    percent += match(PERCENT_LORE, text);
                } else {
                    double value = match(FLAT_LORE, text);
                    if (value == 0d) value = match(FLAT_LORE_REVERSED, text);
                    if (value == 0d) value = roman(text);
                    flat += value;
                }
            }
        }
        return flat + weapon * percent / 100d;
    }

    private static double attribute(ItemStack stack, RegistryEntry<EntityAttribute> attribute) {
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return 0d;
        double sum = 0d;
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (!entry.attribute().equals(attribute)) continue;
            if (entry.modifier().operation() != EntityAttributeModifier.Operation.ADD_VALUE) continue;
            sum += entry.modifier().value();
        }
        return sum;
    }

    private static double match(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        double best = 0d;
        while (matcher.find()) {
            try {
                double value = Double.parseDouble(matcher.group(1).replace(',', '.').replace("+", ""));
                if (Math.abs(value) > Math.abs(best)) best = value;
            } catch (NumberFormatException ignored) {
            }
        }
        return best;
    }

    private static double roman(String text) {
        Matcher matcher = ROMAN_LORE.matcher(text);
        if (!matcher.find()) return 0d;
        return switch (matcher.group(1)) {
            case "i" -> 1d;
            case "ii" -> 2d;
            case "iii" -> 3d;
            case "iv" -> 4d;
            case "v" -> 5d;
            case "vi" -> 6d;
            case "vii" -> 7d;
            case "viii" -> 8d;
            case "ix" -> 9d;
            case "x" -> 10d;
            default -> 0d;
        };
    }
}
