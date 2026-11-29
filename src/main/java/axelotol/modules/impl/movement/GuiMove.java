package axelotol.modules.impl.movement;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.AbstractCommandBlockScreen;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.SignEditScreen;
import net.minecraft.client.gui.screen.ingame.StructureBlockScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.PlayerInput;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.ClickSlotEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.Instance;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "GuiMove", category = ModuleCategory.MOVEMENT, description = "Позволяет двигаться с открытым инвентарём")
public class GuiMove extends ModuleStructure {

    final SelectSetting mode = new SelectSetting("Режим", "Выберите режим передвижения в инвентаре")
            .value("Обычный", "Легитный", "Funtime")
            .selected("Легитный");

    final ArrayDeque<Packet<?>> clicks = new ArrayDeque<>();
    ClientPlayNetworkHandler connection;
    ClientPlayerEntity owner;
    int pause;
    boolean synced;
    String swapMode;
    boolean swapping;
    boolean bypassQueue;

    public static GuiMove getInstance() {
        return Instance.get(GuiMove.class);
    }

    public GuiMove() {
        super();
        settings(mode);
    }

    @Override
    public void deactivate() {
        syncQueue();
        if (mc.player != null && (!clicks.isEmpty() || synced)) pause = pauseTicks();
        resetMoveKeys();
        mc.options.sprintKey.setPressed(false);
        synced = true;

        if (mc.player != null) {
            mc.player.setSprinting(false);
        }
    }

    public void handleMovement() {
        syncQueue();
        if (mc.player == null) return;
        if (isSprintBlocked()) {
            resetMoveKeys();
            mc.options.sneakKey.setPressed(false);
            mc.options.sprintKey.setPressed(false);
            mc.player.setSprinting(false);
            if (!clicks.isEmpty() && mc.player.isUsingItem()) {
                var apple = axelotol.modules.impl.combat.AutoGApple.getInstance();
                if (apple != null) apple.pauseForTotem();
                if (mc.interactionManager != null) mc.interactionManager.stopUsingItem(mc.player);
                mc.options.useKey.setPressed(false);
            }
            synced = true;
            return;
        }
        if (!isState() || !canMove()) {
            if (synced) {
                resetMoveKeys();
                mc.options.sprintKey.setPressed(false);
                if (mc.currentScreen == null) syncMoveKeys();
                synced = false;
            }
            return;
        }
        syncMoveKeys();
        synced = true;
    }

    public boolean isSprintBlocked() {
        return pause > 0 || blocksInput();
    }

    public void finishMovement() {
        syncQueue();
        if (mc.player == null) return;
        if (!clicks.isEmpty() && pause == 0) {
            PlayerInput input = mc.player.input.playerInput;
            if (!isState() || !isNormalMode() || !canMove()
                    || !(mc.currentScreen instanceof HandledScreen<?>)
                    || !(input.forward() || input.backward() || input.left() || input.right() || input.jump() || input.sneak())) {
                pause = pauseTicks();
            }
        }
        if (pause <= 0) return;
        if (!mc.player.input.playerInput.equals(PlayerInput.DEFAULT) || mc.player.isSprinting() || mc.player.isUsingItem()) return;
        if (--pause > 0 || clicks.isEmpty()) return;
        boolean funtime = activeMode().equals("Funtime");
        int count = funtime ? ThreadLocalRandom.current().nextInt(2, 6) : clicks.size();
        while (count-- > 0 && !clicks.isEmpty()) connection.getConnection().send(clicks.removeFirst(), null);
        if (funtime) pause = clicks.isEmpty() ? ThreadLocalRandom.current().nextInt(1, 3) : 1;
    }

    public PlayerInput applyInput(PlayerInput input) {
        return isSprintBlocked() ? PlayerInput.DEFAULT : input;
    }

    public boolean isBusy() {
        syncQueue();
        return !clicks.isEmpty() || pause > 0 || swapping;
    }

    public boolean hasSwap() {
        syncQueue();
        return swapMode != null || swapping;
    }

    public boolean swap(Runnable action, String fallback) {
        syncQueue();
        if (mc.player == null || swapping || swapMode != null || !clicks.isEmpty() || pause > 0
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()) return false;
        swapMode = isState() ? mode.getSelected() : fallback;
        swapping = true;
        try {
            action.run();
            if (!clicks.isEmpty()) pause = pauseTicks();
        } finally {
            swapping = false;
            if (clicks.isEmpty() && pause == 0) swapMode = null;
        }
        return true;
    }

    public boolean swapUrgent(Runnable action, String fallback) {
        syncQueue();
        if (mc.player == null || swapping || swapMode != null || !clicks.isEmpty() || pause > 0
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()) return false;
        String resolvedMode = isState() ? mode.getSelected() : fallback;
        boolean inPostWindow = axelotol.modules.impl.combat.CombatLock.isInPostMoveWindow();
        if (!inPostWindow && mc.player.isUsingItem()) {
            var apple = axelotol.modules.impl.combat.AutoGApple.getInstance();
            if (apple != null) apple.pauseForTotem();
            if (mc.interactionManager != null) mc.interactionManager.stopUsingItem(mc.player);
            mc.options.useKey.setPressed(false);
        }
        boolean canSendZeroTick = !inPostWindow && !mc.player.isUsingItem()
                && ("Обычный".equals(resolvedMode)
                || (!"Funtime".equals(resolvedMode) && axelotol.modules.impl.combat.CombatLock.isMovementCleanForInv()));
        swapMode = resolvedMode;
        swapping = true;
        bypassQueue = canSendZeroTick;
        try {
            action.run();
            if (!clicks.isEmpty()) {
                boolean funtime = "Funtime".equals(resolvedMode);
                boolean cleanSprint = !mc.player.isSprinting() && !axelotol.events.api.types.EventListener.serverSprint;
                pause = funtime ? pauseTicks() : (cleanSprint ? 1 : 2);
            }
        } finally {
            bypassQueue = false;
            swapping = false;
            if (clicks.isEmpty() && pause == 0) swapMode = null;
        }
        return true;
    }

    private String activeMode() {
        return swapMode != null ? swapMode : mode.getSelected();
    }

    @EventHandler(Priority.LOWEST)
    public void onClick(ClickSlotEvent event) {
        if (!allowClick(event.getActionType())) event.setCancelled(true);
    }

    public boolean allowClick(net.minecraft.screen.slot.SlotActionType type) {
        syncQueue();
        return clicks.size() < 128 && (swapMode == null || swapping)
                && (!swapping || type == net.minecraft.screen.slot.SlotActionType.SWAP);
    }

    public boolean queue(Packet<?> packet) {
        if (bypassQueue || mc.player == null || !mc.isOnThread()) return false;
        syncQueue();
        if (packet instanceof PlayerInteractBlockC2SPacket) {
            if (clicks.isEmpty()) return false;
            clicks.addLast(packet);
            if (pause == 0) pause = pauseTicks();
            return true;
        }
        if (!(packet instanceof ClickSlotC2SPacket || packet instanceof CloseHandledScreenC2SPacket)) return false;
        if (!swapping && clicks.isEmpty() && pause == 0 && (!isState()
                || !(mc.currentScreen instanceof HandledScreen<?>))) return false;
        clicks.addLast(packet);
        if (pause == 0 && (!isNormalMode() || packet instanceof CloseHandledScreenC2SPacket || clicks.size() >= 64)) pause = pauseTicks();
        return true;
    }

    private void syncQueue() {
        if (connection != mc.getNetworkHandler() || owner != mc.player) {
            clicks.clear();
            pause = 0;
            connection = mc.getNetworkHandler();
            owner = mc.player;
            swapMode = null;
            swapping = false;
        }
        if (!clicks.isEmpty() && mc.player != null && mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            int id = mc.player.currentScreenHandler.syncId;
            clicks.removeIf(packet -> packet instanceof CloseHandledScreenC2SPacket close && close.getSyncId() != id
                    || packet instanceof ClickSlotC2SPacket click && click.syncId() != id);
        }
        if (!swapping && clicks.isEmpty() && pause == 0) swapMode = null;
    }

    private boolean canMove() {
        Screen screen = mc.currentScreen;
        return screen != null && !ClickGui.INSTANCE.capturesInput() && !isTypingScreen(screen)
                && (isNormalMode() || isOwnInventory());
    }

    private boolean isNormalMode() {
        return activeMode().equals("Обычный");
    }

    private boolean isOwnInventory() {
        return mc.player != null && mc.currentScreen instanceof InventoryScreen screen
                && mc.player.currentScreenHandler == mc.player.playerScreenHandler
                && screen.getScreenHandler() == mc.player.playerScreenHandler;
    }

    private boolean blocksInput() {
        return isState() && !isNormalMode() && mc.currentScreen != null && !isOwnInventory();
    }

    private int pauseTicks() {
        if (!activeMode().equals("Funtime")) return 2;
        return 2 + ThreadLocalRandom.current().nextInt(2) + (mc.player != null && !mc.player.isOnGround() ? 1 : 0);
    }

    private boolean isTypingScreen(Screen screen) {
        return screen instanceof ChatScreen
                || screen instanceof SignEditScreen
                || screen instanceof AnvilScreen
                || screen instanceof AbstractCommandBlockScreen
                || screen instanceof StructureBlockScreen;
    }

    private void syncMoveKeys() {
        press(mc.options.forwardKey);
        press(mc.options.backKey);
        press(mc.options.leftKey);
        press(mc.options.rightKey);
        press(mc.options.jumpKey);
        press(mc.options.sprintKey);
        if (mc.currentScreen == null) press(mc.options.sneakKey);
    }

    private void resetMoveKeys() {
        mc.options.forwardKey.setPressed(false);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    private void press(KeyBinding key) {
        InputUtil.Key bound = InputUtil.fromTranslationKey(key.getBoundKeyTranslationKey());
        boolean pressed = !key.isUnbound() && (bound.getCategory() == InputUtil.Type.MOUSE
                ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), bound.getCode()) == GLFW.GLFW_PRESS
                : InputUtil.isKeyPressed(mc.getWindow(), bound.getCode()));
        if (key == mc.options.sprintKey && mc.options.getSprintToggled().getValue()) {
            if (pressed && !sprintHeld) key.setPressed(true);
            sprintHeld = pressed;
        } else if (key != mc.options.sneakKey || !mc.options.getSneakToggled().getValue()) {
            key.setPressed(pressed);
        }
    }

    boolean sprintHeld;
}
