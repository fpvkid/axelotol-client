package axelotol.modules.impl.player;

import axelotol.mixin.ClientPlayerInteractionManagerAccessor;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.HotBarScrollEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.clickgui.impl.settingsrender.BindComponent;
import axelotol.util.client.ScreenUtil;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.inventory.MovementController;
import axelotol.util.inventory.SwapSettings;
import axelotol.cmd.Chat;
import axelotol.screens.hud.NotificationCenter;

import java.util.concurrent.ThreadLocalRandom;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "ClickPearl", category = ModuleCategory.PLAYER, description = "Быстрый бросок эндер-жемчуга при нажатии кнопки")
public class ClickPearl extends ModuleStructure {

    @Getter
    private static ClickPearl instance;

    final SelectSetting modeSetting = new SelectSetting("Режим", "Способ броска")
            .value("Instant", "Legit")
            .selected("Legit");

    final BindSetting keySetting = new BindSetting("Кнопка", "Кнопка для броска");

    enum Phase {
        IDLE, PRE_STOP, STOPPING, WAIT_STOP, PRE_SWAP, SWAP_TO_HAND, AWAIT_ITEM, THROW, POST_THROW, SWAP_BACK, RESUMING
    }

    final MovementController movement = new MovementController();

    Phase phase = Phase.IDLE;
    int savedSlot = -1;
    int pearlSlot = -1;
    boolean fromInventory = false;
    long phaseStartTime = 0;
    int currentDelay = 0;
    long lastThrowTime = 0;

    public ClickPearl() {
        super();
        instance = this;
        settings(modeSetting, keySetting);
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (ScreenUtil.isVanillaMenu(mc.currentScreen)) return;
        if (ClickGui.INSTANCE.blocksGameplayActions()) return;
        if (phase != Phase.IDLE) return;
        if (e.action() != 1) return;

        if (checkKeyMatch(e)) {
            if (isPickingBlock(e)) return;
            tryThrowPearl();
        }
    }

    private boolean isPickingBlock(KeyEvent e) {
        if (e.type() != InputUtil.Type.MOUSE || e.key() != GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return false;
        if (!mc.player.isCreative()) return false;
        return mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK;
    }

    private boolean checkKeyMatch(KeyEvent e) {
        int bindKey = keySetting.getKey();
        int bindType = keySetting.getType();
        if (bindKey == GLFW.GLFW_KEY_UNKNOWN || bindKey == -1) return false;

        if (e.type() == InputUtil.Type.MOUSE) {
            if (e.key() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && (bindKey == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || bindKey == BindComponent.MIDDLE_MOUSE_BIND)) {
                return true;
            }
            return bindType == 0 && e.key() == bindKey;
        } else if (e.type() == InputUtil.Type.KEYSYM) {
            return bindType == 1 && e.key() == bindKey;
        }
        return false;
    }

    @EventHandler
    public void onScroll(HotBarScrollEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (ScreenUtil.isVanillaMenu(mc.currentScreen)) return;
        if (phase != Phase.IDLE) return;
        if (keySetting.getType() != 2) return;

        int bindKey = keySetting.getKey();
        boolean matches = (bindKey == BindComponent.SCROLL_UP_BIND && e.getVertical() > 0)
                || (bindKey == BindComponent.SCROLL_DOWN_BIND && e.getVertical() < 0);

        if (matches) {
            e.setCancelled(true);
            tryThrowPearl();
        }
    }
    private void tryThrowPearl() {
        if (CombatLock.isUtilityBusy()) return;
        if (System.currentTimeMillis() - lastThrowTime < 100) return;
        if (mc.player.getItemCooldownManager().isCoolingDown(Items.ENDER_PEARL.getDefaultStack())) return;
        lastThrowTime = System.currentTimeMillis();
        startPearlProcess();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) {
            resetState();
            return;
        }

        if (phase != Phase.IDLE) {
            boolean continueProcessing = true;
            int iterations = 0;

            while (continueProcessing && iterations < 10) {
                iterations++;
                continueProcessing = processTick();
            }
        }
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.player == null) return;
        if (movement.isBlocked()) {
            e.setDirectionalLow(false, false, false, false);
            e.setJumping(false);
        }
    }

    private void startPearlProcess() {
        savedSlot = mc.player.getInventory().getSelectedSlot();

        int hotbarSlot = InventoryUtils.findItemInHotbar(Items.ENDER_PEARL);
        if (hotbarSlot != -1) {
            pearlSlot = hotbarSlot;
            fromInventory = false;
            InventoryUtils.selectSlot(pearlSlot);
            NotificationCenter.notifySwap("ClickPearl", "Свапнул на жемчуг");
            startPhase(Phase.AWAIT_ITEM, delay(25, 50));
            return;
        }

        int invSlot = InventoryUtils.findItemInInventory(Items.ENDER_PEARL);
        if (invSlot != -1) {
            pearlSlot = invSlot;
            fromInventory = true;
            NotificationCenter.notifySwap("ClickPearl", "Свапнул на жемчуг");

            SwapSettings settings = buildSettings();
            if (settings.shouldStopMovement()) {
                startPhase(Phase.PRE_STOP, delay(15, 35));
            } else {
                startPhase(Phase.SWAP_TO_HAND, 0);
            }
        } else {
            Chat.err("Нету жемчуга");
            resetState();
        }
    }

    private boolean processTick() {
        if (mc.player == null) {
            resetState();
            return false;
        }
        if (ScreenUtil.isVanillaMenu(mc.currentScreen) || ClickGui.INSTANCE.blocksGameplayActions()) {
            resetState();
            return false;
        }

        long elapsed = System.currentTimeMillis() - phaseStartTime;
        SwapSettings settings = buildSettings();

        switch (phase) {
            case PRE_STOP -> {
                if (elapsed >= currentDelay) {
                    movement.saveState();
                    movement.block();
                    if (settings.shouldStopSprint()) {
                        movement.stopSprint();
                    }
                    startPhase(Phase.STOPPING, 0);
                    return true;
                }
            }
            case STOPPING -> {
                movement.block();
                if (settings.shouldStopSprint()) {
                    movement.stopSprint();
                }
                startPhase(Phase.WAIT_STOP, delay(20, 45));
                return currentDelay == 0;
            }
            case WAIT_STOP -> {
                movement.block();
                boolean stopped = movement.isPlayerStopped(settings.getVelocityThreshold());
                boolean timeout = elapsed >= currentDelay;

                if (stopped || timeout) {
                    startPhase(Phase.PRE_SWAP, delay(20, 45));
                    return currentDelay == 0;
                }
            }
            case PRE_SWAP -> {
                movement.block();
                if (elapsed >= currentDelay) {
                    startPhase(Phase.SWAP_TO_HAND, 0);
                    return true;
                }
            }
            case SWAP_TO_HAND -> {
                int hotbarSlot = mc.player.getInventory().getSelectedSlot();
                InventoryUtils.click(pearlSlot, hotbarSlot, SlotActionType.SWAP);
                startPhase(Phase.AWAIT_ITEM, delay(25, 55));
                return currentDelay == 0;
            }
            case AWAIT_ITEM -> {
                if (elapsed >= currentDelay && mc.player.getMainHandStack().getItem() == Items.ENDER_PEARL) {
                    startPhase(Phase.THROW, 0);
                    return true;
                }
            }
            case THROW -> {
                throwPearl();
                startPhase(Phase.POST_THROW, delay(25, 55));
                return currentDelay == 0;
            }
            case POST_THROW -> {
                if (elapsed >= currentDelay) {
                    if (fromInventory) {
                        startPhase(Phase.SWAP_BACK, 0);
                        return true;
                    } else {
                        InventoryUtils.selectSlot(savedSlot);
                        startPhase(Phase.RESUMING, delay(30, 65));
                        return currentDelay == 0;
                    }
                }
            }
            case SWAP_BACK -> {
                int hotbarSlot = mc.player.getInventory().getSelectedSlot();
                InventoryUtils.click(pearlSlot, hotbarSlot, SlotActionType.SWAP);
                InventoryUtils.selectSlot(savedSlot);
                if (settings.shouldCloseInventory()) {
                    InventoryUtils.closeScreen();
                }
                startPhase(Phase.RESUMING, delay(30, 65));
                return currentDelay == 0;
            }
            case RESUMING -> {
                if (elapsed >= currentDelay) {
                    if (buildSettings().shouldStopMovement()) {
                        movement.restoreFromCurrent();
                    }
                    resetState();
                    return false;
                }
            }
        }
        return false;
    }
    private void throwPearl() {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.world == null) return;
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        SequencedPacketCreator creator = sequence -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, sequence, yaw, pitch);
        ((ClientPlayerInteractionManagerAccessor) mc.interactionManager)
                .axelotol$sendSequencedPacket(mc.world, creator);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private boolean isLegit() {
        return modeSetting.getSelected().equals("Legit");
    }

    private int delay(int min, int max) {
        if (!isLegit()) return 0;
        int spread = Math.max(2, (max - min) / 3);
        int jitter = ThreadLocalRandom.current().nextInt(-spread, spread + 1);
        return Math.max(min / 2, ThreadLocalRandom.current().nextInt(min, max + 1) + jitter);
    }

    private SwapSettings buildSettings() {
        if (!isLegit()) return SwapSettings.instant();
        return SwapSettings.legit()
                .preStopDelay(15, 35)
                .waitStopDelay(20, 45)
                .preSwapDelay(20, 45)
                .postSwapDelay(25, 55)
                .resumeDelay(30, 65);
    }

    private void startPhase(Phase newPhase, int delay) {
        this.phase = newPhase;
        this.phaseStartTime = System.currentTimeMillis();
        this.currentDelay = delay;
    }

    private void resetState() {
        movement.reset();
        phase = Phase.IDLE;
        savedSlot = -1;
        pearlSlot = -1;
        fromInventory = false;
        phaseStartTime = 0;
        currentDelay = 0;
    }

    public boolean isRunning() {
        return phase != Phase.IDLE;
    }

    @Override
    public void deactivate() {
        if (movement.isBlocked()) {
            movement.restoreFromCurrent();
        }
        resetState();
    }
}
