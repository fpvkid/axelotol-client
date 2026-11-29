package axelotol.modules.impl.movement;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.network.PendingUpdateManager;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.HotBarScrollEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.mixin.ClientWorldAccessor;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.clickgui.impl.settingsrender.BindComponent;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.inventory.MovementController;
import axelotol.util.inventory.SwapSettings;
import axelotol.util.math.TaskPriority;
import axelotol.cmd.Chat;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "WindJump", category = ModuleCategory.MOVEMENT, description = "Высокий прыжок с помощью ветрового заряда")
public class WindJump extends ModuleStructure {

    final SelectSetting modeSetting = new SelectSetting("Режим", "Способ броска")
            .value("Instant", "Legit")
            .selected("Legit");

    final BindSetting keySetting = new BindSetting("Кнопка", "Кнопка для заряда ветра");

    enum Phase {
        IDLE, PRE_STOP, STOPPING, WAIT_STOP, PRE_SWAP, SWAP_TO_HAND, AWAIT_ITEM, ROTATE_DOWN, THROW, POST_THROW, SWAP_BACK, RESUMING
    }

    final MovementController movement = new MovementController();
    final float THROW_PITCH = 90f;

    Phase phase = Phase.IDLE;
    int savedSlot = -1;
    int chargeSlot = -1;
    boolean fromInventory = false;
    long phaseStartTime = 0;
    int currentDelay = 0;
    long lastThrowTime = 0;
    int rotationTicks = 0;
    boolean pendingThrow = false;

    public WindJump() {
        super();
        settings(modeSetting, keySetting);
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen != null) return;
        if (phase != Phase.IDLE) return;
        if (e.action() != 1) return;

        int bindKey = keySetting.getKey();
        int bindType = keySetting.getType();

        if (bindKey == GLFW.GLFW_KEY_UNKNOWN || bindKey == -1) return;

        boolean matches = false;

        if (e.type() == InputUtil.Type.MOUSE) {
            if (e.key() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && (bindKey == GLFW.GLFW_MOUSE_BUTTON_MIDDLE || bindKey == BindComponent.MIDDLE_MOUSE_BIND)) {
                matches = true;
            } else if (bindType == 0 && e.key() == bindKey) {
                matches = true;
            }
        } else if (bindType == 1 && e.type() == InputUtil.Type.KEYSYM && e.key() == bindKey) {
            matches = true;
        }

        if (matches) {
            tryThrowCharge();
        }
    }

    @EventHandler
    public void onScroll(HotBarScrollEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen != null) return;
        if (phase != Phase.IDLE) return;

        int bindKey = keySetting.getKey();
        int bindType = keySetting.getType();

        if (bindType != 2) return;

        boolean matches = false;
        if (bindKey == BindComponent.SCROLL_UP_BIND && e.getVertical() > 0) {
            matches = true;
        } else if (bindKey == BindComponent.SCROLL_DOWN_BIND && e.getVertical() < 0) {
            matches = true;
        }

        if (matches) {
            e.setCancelled(true);
            tryThrowCharge();
        }
    }
    private void tryThrowCharge() {
        if (System.currentTimeMillis() - lastThrowTime < 100) return;
        lastThrowTime = System.currentTimeMillis();
        startChargeProcess();
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;

        if (event.getType() == EventType.PRE) {
            if (phase == Phase.ROTATE_DOWN || phase == Phase.THROW) {
                Angle throwAngle = new Angle(mc.player.getYaw(), THROW_PITCH);

                AngleConnection.INSTANCE.rotateTo(
                        throwAngle,
                        3,
                        AngleConfig.DEFAULT,
                        TaskPriority.HIGH_IMPORTANCE_1,
                        this
                );
            }
        }

        if (event.getType() == EventType.POST) {
            if (pendingThrow) {
                performThrow();
                pendingThrow = false;
            }
        }
    }
    private void performThrow() {
        if (mc.player == null) return;

        Angle rotation = AngleConnection.INSTANCE.getOutgoingAngle();
        if (rotation == null) {
            rotation = MathAngle.cameraAngle();
        }

        final Angle finalRotation = rotation;
        sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(
                Hand.MAIN_HAND,
                sequence,
                finalRotation.getYaw(),
                finalRotation.getPitch()
        ));

        mc.player.swingHand(Hand.MAIN_HAND);

        SwapSettings settings = buildSettings();
        startPhase(Phase.POST_THROW, settings.randomPostSwapDelay());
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
    private void startChargeProcess() {
        savedSlot = mc.player.getInventory().getSelectedSlot();

        int hotbarSlot = InventoryUtils.findItemInHotbar(Items.WIND_CHARGE);
        if (hotbarSlot != -1) {
            chargeSlot = hotbarSlot;
            fromInventory = false;
            InventoryUtils.selectSlot(chargeSlot);
            startPhase(Phase.AWAIT_ITEM, 0);
            return;
        }

        int invSlot = InventoryUtils.findItemInInventory(Items.WIND_CHARGE);
        if (invSlot != -1) {
            chargeSlot = invSlot;
            fromInventory = true;

            SwapSettings settings = buildSettings();
            if (settings.shouldStopMovement()) {
                startPhase(Phase.PRE_STOP, settings.randomPreStopDelay());
            } else {
                startPhase(Phase.SWAP_TO_HAND, 0);
            }
        } else {
            Chat.err("Нету заряда ветра");
            resetState();
        }
    }
    private boolean processTick() {
        if (mc.player == null || mc.currentScreen != null) {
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
                startPhase(Phase.WAIT_STOP, settings.randomWaitStopDelay());
                return currentDelay == 0;
            }
            case WAIT_STOP -> {
                movement.block();
                boolean stopped = movement.isPlayerStopped(settings.getVelocityThreshold());
                boolean timeout = elapsed >= currentDelay;

                if (stopped || timeout) {
                    startPhase(Phase.PRE_SWAP, settings.randomPreSwapDelay());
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
                InventoryUtils.click(chargeSlot, hotbarSlot, SlotActionType.SWAP);
                startPhase(Phase.AWAIT_ITEM, 0);
                return true;
            }
            case AWAIT_ITEM -> {
                if (mc.player.getMainHandStack().getItem() == Items.WIND_CHARGE) {
                    rotationTicks = 0;
                    startPhase(Phase.ROTATE_DOWN, 0);
                    return true;
                }
            }
            case ROTATE_DOWN -> {
                rotationTicks++;

                Angle currentRotation = AngleConnection.INSTANCE.getRotation();
                boolean rotationReady = currentRotation != null && currentRotation.getPitch() >= 80f;
                boolean waitedEnough = rotationTicks >= 2;

                if (rotationReady && waitedEnough) {
                    startPhase(Phase.THROW, 0);
                    return true;
                }

                if (rotationTicks > 10) {
                    resetState();
                    return false;
                }
            }
            case THROW -> {
                pendingThrow = true;
                return false;
            }
            case POST_THROW -> {
                if (elapsed >= currentDelay) {
                    if (fromInventory) {
                        startPhase(Phase.SWAP_BACK, 0);
                        return true;
                    } else {
                        InventoryUtils.selectSlot(savedSlot);
                        startPhase(Phase.RESUMING, settings.randomResumeDelay());
                        return currentDelay == 0;
                    }
                }
            }
            case SWAP_BACK -> {
                int hotbarSlot = mc.player.getInventory().getSelectedSlot();
                InventoryUtils.click(chargeSlot, hotbarSlot, SlotActionType.SWAP);
                InventoryUtils.selectSlot(savedSlot);
                if (settings.shouldCloseInventory()) {
                    InventoryUtils.closeScreen();
                }
                startPhase(Phase.RESUMING, settings.randomResumeDelay());
                return currentDelay == 0;
            }
            case RESUMING -> {
                if (elapsed >= currentDelay) {
                    if (buildSettings().shouldStopMovement()) {
                        movement.restoreFromCurrent();
                    }
                    AngleConnection.INSTANCE.startReturning();
                    resetState();
                    return false;
                }
            }
        }
        return false;
    }

    private void sendSequencedPacket(java.util.function.IntFunction<net.minecraft.network.packet.Packet<?>> packetCreator) {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.world == null) return;

        try {
            ClientWorldAccessor worldAccessor = (ClientWorldAccessor) mc.world;
            PendingUpdateManager pendingUpdateManager = worldAccessor.getPendingUpdateManager().incrementSequence();

            int sequence = pendingUpdateManager.getSequence();
            mc.getNetworkHandler().sendPacket(packetCreator.apply(sequence));

            pendingUpdateManager.close();
        } catch (Exception e) {
            mc.getNetworkHandler().sendPacket(packetCreator.apply(0));
        }
    }
    private SwapSettings buildSettings() {
        String mode = modeSetting.getSelected();
        return switch (mode) {
            case "Instant" -> SwapSettings.instant();
            default -> SwapSettings.legit();
        };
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
        chargeSlot = -1;
        fromInventory = false;
        phaseStartTime = 0;
        currentDelay = 0;
        rotationTicks = 0;
        pendingThrow = false;
    }

    public boolean isRunning() {
        return phase != Phase.IDLE;
    }

    @Override
    public void deactivate() {
        if (movement.isBlocked()) {
            movement.restoreFromCurrent();
        }
        AngleConnection.INSTANCE.startReturning();
        resetState();
    }
}
