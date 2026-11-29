package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.movement.GuiMove;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.string.PlayerInteractionHelper;

@Getter
@FunctionRegister(name = "AutoGApple", category = ModuleCategory.COMBAT, description = "Ест золотые яблоки по здоровью, сохраняя выбранный предмет в скрытом режиме")
public class AutoGApple extends ModuleStructure {
    private final SliderSettings healthThreshold = new SliderSettings("Здоровье", "Порог здоровья для еды")
            .range(3, 20).setValue(16);
    private final SelectSetting mode = new SelectSetting("Режим", "Скрытый сохраняет выбранный слот и предмет на экране")
            .value("Скрытый", "Обычный").selected("Скрытый");
    private final BooleanSetting smartMode = new BooleanSetting("Умный", "Использовать яблоки из хотбара и левой руки").setValue(true);
    private final BooleanSetting goldenHearts = new BooleanSetting("Золотые сердца", "Учитывать поглощение при оценке здоровья").setValue(true);
    private final BooleanSetting returnSlot = new BooleanSetting("Возвращать слот", "Возвращать выбранный слот после обычного поедания")
            .setValue(true).visible(() -> mode.isSelected("Обычный"));
    private ClientPlayerEntity player;
    private ItemStack food = ItemStack.EMPTY;
    private Hand hand;
    private boolean isEating, hidden, stopping;
    private int source = -1, previousSlot = -1, started, nextUse;
    private long deadline;

    public AutoGApple() {
        settings(healthThreshold, mode, smartMode, goldenHearts, returnSlot);
    }

    public static AutoGApple getInstance() {
        return Instance.get(AutoGApple.class);
    }

    @Override
    public void activate() {
        reset();
        nextUse = 0;
    }

    @Override
    public void deactivate() {
        stop();
    }

    @EventHandler(Priority.HIGHEST)
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || player != null && player != mc.player) {
            reset();
            return;
        }
        if (isEating) {
            if (!mc.player.isAlive() || inventoryBusy() || mc.player.hasVehicle()
                    || mc.options.attackKey.isPressed() || CombatLock.isTotemBusy() || CombatLock.isUtilityBusy()
                    || selectedChanged() || System.nanoTime() >= deadline) {
                stop();
                return;
            }
            CombatLock.tryLockAction(this);
            ItemStack stack = source < 0 ? player.getOffHandStack() : player.getInventory().getStack(source);
            if (!ItemStack.areItemsAndComponentsEqual(stack, food) || stack.getCount() != food.getCount()) {
                stop();
                return;
            }
            if (mc.player.age > started + 1 && (!player.isUsingItem() || !isGapple(player.getActiveItem()))) stop();
            return;
        }
        if (!mc.player.isAlive() || mc.player.isSpectator() || mc.player.isCreative() || mc.player.hasVehicle()
                || inventoryBusy() || mc.player.age < nextUse || mc.player.isUsingItem()
                || mc.options.useKey.isPressed() || mc.options.attackKey.isPressed()
                || mc.interactionManager.isBreakingBlock() || CombatLock.isTotemBusy()
                || (CombatLock.isTotemDanger() && !mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING))
                || CombatLock.isUtilityBusy() || CombatLock.hasPendingSlotRestore()) return;
        float health = mc.player.getHealth() + (goldenHearts.isValue() ? mc.player.getAbsorptionAmount() : 0);
        if (health > healthThreshold.getValue()) return;
        Hand useHand = available(mc.player.getOffHandStack()) ? Hand.OFF_HAND : Hand.MAIN_HAND;
        int slot = useHand == Hand.OFF_HAND ? -1 : find();
        if (useHand == Hand.MAIN_HAND && (!smartMode.isValue() || slot < 0)) return;
        if (!CombatLock.tryLockAction(this)) return;
        begin(useHand, slot);
    }

    private boolean selectedChanged() {
        int expected = hidden || source < 0 ? previousSlot : source;
        return mc.player.getInventory().getSelectedSlot() != expected;
    }

    private boolean inventoryBusy() {
        GuiMove gui = GuiMove.getInstance();
        return mc.currentScreen != null || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty() || gui != null && gui.isBusy();
    }

    private boolean available(ItemStack stack) {
        return isGapple(stack) && !mc.player.getItemCooldownManager().isCoolingDown(stack);
    }

    private int find() {
        int enchanted = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!available(stack)) continue;
            if (stack.isOf(Items.GOLDEN_APPLE)) return i;
            if (enchanted < 0) enchanted = i;
        }
        return enchanted;
    }

    private void begin(Hand useHand, int slot) {
        player = mc.player;
        hand = useHand;
        source = slot;
        food = (source < 0 ? player.getOffHandStack() : player.getInventory().getStack(source)).copy();
        previousSlot = player.getInventory().getSelectedSlot();
        hidden = mode.isSelected("Скрытый") && hand == Hand.MAIN_HAND && source != previousSlot;
        isEating = true;
        started = player.age;
        deadline = System.nanoTime() + 8_000_000_000L;
        if (hand == Hand.MAIN_HAND) {
            if (!hidden) player.getInventory().setSelectedSlot(source);
            PlayerInteractionHelper.silentSlot(source);
        }
        if (hidden) {
            PlayerInteractionHelper.interactItem(hand, AngleConnection.INSTANCE.getOutgoingAngle());
            player.setCurrentHand(hand);
        } else if (!mc.interactionManager.interactItem(player, hand).isAccepted()) {
            stop();
        }
    }

    public boolean silent() {
        return isEating && hidden && player == mc.player && source >= 0;
    }

    public boolean holdsUse() {
        return isEating && !stopping && player == mc.player && player != null && player.isUsingItem();
    }

    public void pauseForTotem() {
        if (isEating) {
            stop();
        }
    }

    public ItemStack useStack() {
        return player.getInventory().getStack(source);
    }

    public void useStack(ItemStack stack) {
        player.getInventory().setStack(source, stack);
    }

    private static boolean isGapple(ItemStack stack) {
        return stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private void stop() {
        if (isEating && player != null && player == mc.player && mc.interactionManager != null) {
            stopping = true;
            try {
                mc.interactionManager.stopUsingItem(player);
                if (!hidden && source >= 0 && returnSlot.isValue() && player.getInventory().getSelectedSlot() == source) {
                    player.getInventory().setSelectedSlot(previousSlot);
                }
                PlayerInteractionHelper.silentSlot(player.getInventory().getSelectedSlot());
            } finally {
                stopping = false;
            }
            nextUse = player.age + 10;
        }
        reset();
    }

    private void reset() {
        isEating = hidden = stopping = false;
        player = null;
        food = ItemStack.EMPTY;
        hand = null;
        source = previousSlot = -1;
    }

    @EventHandler
    public void onWorld(WorldChangeEvent event) {
        reset();
        nextUse = 0;
    }

    @EventHandler
    public void onLeft(GameLeftEvent event) {
        reset();
        nextUse = 0;
    }
}
