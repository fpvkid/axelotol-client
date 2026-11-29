package axelotol.modules.impl.player;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.Scroller;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.HandledScreenEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.ScreenMouseScrollEvent;
import axelotol.events.impl.SetScreenEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.impl.player.itemscroller.ScrollView;
import axelotol.modules.impl.player.itemscroller.Sweep;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashMap;
import java.util.function.BooleanSupplier;

@FunctionRegister(name = "ItemScroller", category = ModuleCategory.PLAYER, description = "Перемещение предметов скроллом мыши")
public final class ItemScroller extends ModuleStructure {
    private final SliderSettings delay = new SliderSettings("Задержка", "Интервал между действиями скролла")
            .setValue(65).range(0, 250);
    private final BooleanSetting moveAllDown = new BooleanSetting("Вниз — все", "Колесо вниз переносит все одинаковые стаки")
            .setValue(true);
    private final LinkedHashMap<Integer, ItemStack> pending = new LinkedHashMap<>();
    private SlotActionType action = SlotActionType.QUICK_MOVE;
    private final ScrollView view = new ScrollView();
    private final Sweep drag = new Sweep();
    private HandledScreen<?> screen;
    private Slot hovered;
    private ItemStack dragStack = ItemStack.EMPTY;
    private BooleanSupplier replay;
    private Scroller wheel = new Scroller();
    private int scrollSlot = -1;
    private long lastMove;
    private boolean dropHeld;

    public ItemScroller() {
        settings(delay, moveAllDown);
    }

    public static ItemScroller getInstance() {
        return Instance.get(ItemScroller.class);
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        reset();
    }

    @EventHandler
    public void onScreen(SetScreenEvent event) {
        if (event.getScreen() != screen) reset();
    }

    @EventHandler
    public void onWorld(WorldLoadEvent event) {
        reset();
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (event.type() == InputUtil.Type.KEYSYM && event.key() == GLFW.GLFW_KEY_Q && event.action() == GLFW.GLFW_RELEASE) {
            dropHeld = false;
        }
    }

    public boolean drop(KeyInput input, Slot slot) {
        if (dropHeld) return true;
        if (!input.hasShift()) return false;
        HandledScreen<?> shown = current();
        if (shown == null || !valid(shown.getScreenHandler(), slot)
                || !shown.getScreenHandler().getCursorStack().isEmpty()) return true;
        bind(shown);
        pending.clear();
        stopDrag();
        action = SlotActionType.THROW;
        lastMove = 0L;
        dropHeld = true;
        ItemStack reference = slot.getStack().copy();
        pending.put(slot.id, reference);
        for (Slot candidate : shown.getScreenHandler().slots) {
            if (candidate.inventory == slot.inventory && canMove(candidate)
                    && ItemStack.areItemsAndComponentsEqual(reference, candidate.getStack())) {
                pending.putIfAbsent(candidate.id, candidate.getStack().copy());
            }
        }
        move();
        return true;
    }

    public boolean press(Click click, Slot slot, BooleanSupplier original) {
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        HandledScreen<?> shown = current();
        if (shown == null || !valid(shown.getScreenHandler(), slot)
                || !shown.getScreenHandler().getCursorStack().isEmpty()) return false;
        bind(shown);
        pending.clear();
        action = SlotActionType.QUICK_MOVE;
        hovered = slot;
        dragStack = slot.getStack().copy();
        replay = original;
        drag.begin(slot.id, System.nanoTime(), click.hasShift());
        sweep(slot);
        move();
        return true;
    }

    public boolean drag(Click click, Slot slot) {
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || drag.source() < 0) return false;
        if (current() != screen || !screen.getScreenHandler().getCursorStack().isEmpty()) {
            pending.clear();
            stopDrag();
            return true;
        }
        hovered = slot;
        sweep(slot);
        move();
        return true;
    }

    public boolean release(Click click, Slot slot) {
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || drag.source() < 0) return false;
        if (current() != screen || !screen.getScreenHandler().getCursorStack().isEmpty()) {
            pending.clear();
            stopDrag();
            return true;
        }
        if (sweep(slot)) {
            move();
            stopDrag();
            return true;
        }
        ScreenHandler handler = screen.getScreenHandler();
        Slot source = handler.getSlot(drag.source());
        if (!canMove(source) || !ItemStack.areEqual(source.getStack(), dragStack)) {
            stopDrag();
            return true;
        }
        HandledScreen<?> shown = screen;
        BooleanSupplier original = replay;
        stopDrag();
        original.getAsBoolean();
        return current() != shown;
    }

    private boolean sweep(Slot slot) {
        if (!drag.update(slot == null ? -1 : slot.id, System.nanoTime())) return false;
        ScreenHandler handler = screen.getScreenHandler();
        Slot source = handler.getSlot(drag.source());
        if (canMove(source) && ItemStack.areEqual(source.getStack(), dragStack) && drag.visit(source.id)) {
            pending.putIfAbsent(source.id, dragStack.copy());
        }
        if (valid(handler, slot) && slot.id != source.id
                && sameRegion(source, slot, mc.player.getInventory(), handler instanceof PlayerScreenHandler)
                && drag.visit(slot.id)) {
            pending.putIfAbsent(slot.id, slot.getStack().copy());
        }
        return true;
    }

    private void stopDrag() {
        drag.clear();
        dragStack = ItemStack.EMPTY;
        replay = null;
        hovered = null;
    }

    @EventHandler
    public void onScroll(ScreenMouseScrollEvent event) {
        if (event.isCancelled() || event.getVertical() == 0 || !Double.isFinite(event.getVertical())) return;
        HandledScreen<?> shown = current();
        if (shown == null) {
            reset();
            return;
        }
        bind(shown);
        ScreenHandler handler = shown.getScreenHandler();
        if (!handler.getCursorStack().isEmpty()) {
            pending.clear();
            scrollSlot = -1;
            return;
        }
        Slot hovered = event.getSlot();
        if (!valid(handler, hovered)) {
            scrollSlot = -1;
            return;
        }
        if (scrollSlot != hovered.id) {
            wheel = new Scroller();
            scrollSlot = hovered.id;
        }
        event.cancel();
        int steps = wheel.update(0, event.getVertical()).y;
        if (steps == 0) return;
        stopDrag();
        if (action != SlotActionType.QUICK_MOVE) {
            pending.clear();
            action = SlotActionType.QUICK_MOVE;
        }
        ItemStack reference = hovered.getStack().copy();
        pending.putIfAbsent(hovered.id, reference);
        if (steps < 0 && moveAllDown.isValue()) {
            for (Slot slot : handler.slots) {
                if (sameRegion(hovered, slot, mc.player.getInventory(), handler instanceof PlayerScreenHandler) && canMove(slot)
                        && ItemStack.areItemsAndComponentsEqual(slot.getStack(), reference)) {
                    pending.putIfAbsent(slot.id, slot.getStack().copy());
                }
            }
        }
        move();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (screen == null) return;
        if (current() != screen) reset();
        else {
            if (GLFW.glfwGetKey(mc.getWindow().getHandle(), GLFW.GLFW_KEY_Q) != GLFW.GLFW_PRESS) dropHeld = false;
            if (drag.source() >= 0) {
                if (!mc.isWindowFocused()
                        || GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS
                        || !screen.getScreenHandler().getCursorStack().isEmpty()) {
                    pending.clear();
                    stopDrag();
                } else sweep(hovered);
            }
            move();
        }
    }

    private void move() {
        ScreenHandler handler = screen.getScreenHandler();
        if (!handler.getCursorStack().isEmpty()) {
            pending.clear();
            scrollSlot = -1;
            return;
        }
        for (int sent = 0; sent < 8 && !pending.isEmpty();) {
            if (current() != screen) {
                reset();
                return;
            }
            long now = System.nanoTime();
            if (action == SlotActionType.QUICK_MOVE && lastMove != 0L && now - lastMove < delay.getInt() * 1_000_000L) return;
            var next = pending.pollFirstEntry();
            if (next.getKey() >= handler.slots.size()) continue;
            Slot slot = handler.getSlot(next.getKey());
            if (!canMove(slot) || !ItemStack.areEqual(slot.getStack(), next.getValue())) continue;
            mc.interactionManager.clickSlot(handler.syncId, slot.id, action == SlotActionType.THROW ? 1 : 0, action, mc.player);
            lastMove = now;
            sent++;
        }
    }

    static boolean sameRegion(Slot from, Slot to, Inventory storage, boolean playerScreen) {
        if (from == to) return true;
        if (from.inventory != to.inventory) return false;
        if (from.inventory == storage) {
            int a = from.getIndex(), b = to.getIndex();
            if (a >= PlayerInventory.MAIN_SIZE || b >= PlayerInventory.MAIN_SIZE) return false;
            return !playerScreen || (a < PlayerInventory.HOTBAR_SIZE) == (b < PlayerInventory.HOTBAR_SIZE);
        }
        return true;
    }

    private boolean canMove(Slot slot) {
        return slot.isEnabled() && slot.hasStack() && slot.canTakeItems(mc.player);
    }

    private boolean valid(ScreenHandler handler, Slot slot) {
        return slot != null && slot.id >= 0 && slot.id < handler.slots.size()
                && handler.getSlot(slot.id) == slot && canMove(slot);
    }

    private HandledScreen<?> current() {
        if (mc.player == null || mc.interactionManager == null || mc.player.isSpectator()
                || !(mc.currentScreen instanceof HandledScreen<?> shown)
                || shown instanceof CreativeInventoryScreen
                || shown.getScreenHandler() != mc.player.currentScreenHandler) return null;
        return shown;
    }

    private void bind(HandledScreen<?> shown) {
        if (screen == shown) return;
        reset();
        screen = shown;
    }

    private void reset() {
        pending.clear();
        action = SlotActionType.QUICK_MOVE;
        screen = null;
        scrollSlot = -1;
        lastMove = 0L;
        dropHeld = false;
        stopDrag();
        view.reset();
    }

    @EventHandler
    public void onDraw(HandledScreenEvent event) {
        HandledScreen<?> shown = current();
        if (shown == null) return;
        bind(shown);
        hovered = event.getSlotHover();
        view.prepare(event);
    }

    public void renderOverlay(HandledScreen<?> shown) {
        if (shown != screen || current() != screen) return;
        long window = mc.getWindow().getHandle();
        boolean shift = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        view.draw(shown, shift, moveAllDown.isValue(), drag.source());
    }
}
