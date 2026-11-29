package axelotol.modules.impl.movement;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.network.SequencedPacketCreator;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import axelotol.mixin.ClientPlayerInteractionManagerAccessor;
import org.lwjgl.glfw.GLFW;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.HotBarScrollEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.clickgui.impl.settingsrender.BindComponent;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.inventory.MovementController;
import axelotol.util.inventory.SwapSettings;
import axelotol.util.math.TaskPriority;
import axelotol.cmd.Chat;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "WindHelper", category = ModuleCategory.MOVEMENT, description = "Помощник ветровых зарядов и комбо с жемчугом")
public class WindHelper extends ModuleStructure {

    @Getter
    private static WindHelper instance;

    final SelectSetting rotMode = new SelectSetting("Ротация", "Режим поворота головы при броске")
            .value("Silent", "Client", "Нет")
            .selected("Silent");

    final SelectSetting modeSetting = new SelectSetting("Режим свапа", "Способ переключения предметов")
            .value("Instant", "Legit")
            .selected("Legit");

    final BindSetting keySetting = new BindSetting("Кнопка WindJump", "Кнопка для обычного ветрового прыжка");
    final BindSetting comboKeySetting = new BindSetting("Кнопка Wind+Pearl", "Кнопка для комбо Заряд Ветра + Жемчуг");

    final SliderSettings comboDelay = new SliderSettings("Задержка комбо (мс)", "Задержка перед броском жемчуга после ветрового заряда")
            .range(50f, 500f)
            .setValue(180f);

    enum Phase {
        IDLE, PRE_STOP, STOPPING, WAIT_STOP, PRE_SWAP, SWAP_TO_HAND, AWAIT_ITEM, ROTATE_AIM, THROW, POST_THROW, COMBO_AWAIT_PEARL, COMBO_ROTATE_PEARL, COMBO_THROW_PEARL, SWAP_BACK, RESUMING
    }

    enum ActionType {
        WIND_JUMP,
        WIND_PEARL_COMBO
    }

    final MovementController movement = new MovementController();
    Phase phase = Phase.IDLE;
    ActionType currentAction = ActionType.WIND_JUMP;

    int savedSlot = -1;
    int chargeSlot = -1;
    int pearlSlot = -1;
    boolean fromInventory = false;
    long phaseStartTime = 0;
    int currentDelay = 0;
    long lastThrowTime = 0;
    int rotationTicks = 0;
    float targetPitch = 90f;

    public WindHelper() {
        super();
        instance = this;
        settings(rotMode, modeSetting, keySetting, comboKeySetting, comboDelay);
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen != null) return;
        if (phase != Phase.IDLE) return;
        if (e.action() != 1) return;

        if (checkKeyMatch(keySetting, e)) {
            tryStartAction(ActionType.WIND_JUMP);
        } else if (checkKeyMatch(comboKeySetting, e)) {
            tryStartAction(ActionType.WIND_PEARL_COMBO);
        }
    }

    private boolean checkKeyMatch(BindSetting setting, KeyEvent e) {
        int bindKey = setting.getKey();
        int bindType = setting.getType();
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
        if (mc.currentScreen != null) return;
        if (phase != Phase.IDLE) return;

        if (checkScrollMatch(keySetting, e)) {
            e.setCancelled(true);
            tryStartAction(ActionType.WIND_JUMP);
        } else if (checkScrollMatch(comboKeySetting, e)) {
            e.setCancelled(true);
            tryStartAction(ActionType.WIND_PEARL_COMBO);
        }
    }

    private boolean checkScrollMatch(BindSetting setting, HotBarScrollEvent e) {
        if (setting.getType() != 2) return false;
        int bindKey = setting.getKey();
        if (bindKey == BindComponent.SCROLL_UP_BIND && e.getVertical() > 0) return true;
        return bindKey == BindComponent.SCROLL_DOWN_BIND && e.getVertical() < 0;
    }

    private void tryStartAction(ActionType type) {
        if (CombatLock.isUtilityBusy()) return;
        if (System.currentTimeMillis() - lastThrowTime < 150) return;
        lastThrowTime = System.currentTimeMillis();
        currentAction = type;
        targetPitch = type == ActionType.WIND_JUMP ? 90f : -85f;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            aura.triggerPearlPause(12);
        }
        startChargeProcess();
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;

        String rotationType = rotMode.getSelected();
        if (event.getType() == EventType.PRE) {
            if (phase == Phase.ROTATE_AIM || phase == Phase.THROW || phase == Phase.COMBO_ROTATE_PEARL || phase == Phase.COMBO_THROW_PEARL) {
                if ("Silent".equals(rotationType)) {
                    Angle throwAngle = new Angle(mc.player.getYaw(), targetPitch);
                    AngleConnection.INSTANCE.rotateTo(
                            throwAngle,
                            3,
                            AngleConfig.DEFAULT,
                            TaskPriority.HIGH_IMPORTANCE_1,
                            this
                    );
                } else if ("Client".equals(rotationType)) {
                    mc.player.setPitch(targetPitch);
                }
            }
        }
    }

    private void performThrowItem(Hand hand) {
        if (mc.player == null) return;

        String rotationType = rotMode.getSelected();
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();

        if ("Silent".equals(rotationType)) {
            Angle rotation = AngleConnection.INSTANCE.getRotation();
            if (rotation != null) {
                yaw = rotation.getYaw();
                pitch = rotation.getPitch();
            } else {
                pitch = targetPitch;
            }
        } else if ("Client".equals(rotationType)) {
            pitch = targetPitch;
        }

        final float finalYaw = yaw;
        final float finalPitch = pitch;
        sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(
                hand,
                sequence,
                finalYaw,
                finalPitch
        ));

        mc.player.swingHand(hand);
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
        String rotationType = rotMode.getSelected();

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
                    startPhase(Phase.ROTATE_AIM, 0);
                    return true;
                }
            }
            case ROTATE_AIM -> {
                rotationTicks++;
                kkkkk aura = kkkkk.getInstance();
                if (aura != null && aura.isState()) {
                    aura.triggerPearlPause(6);
                }
                if ("Нет".equals(rotationType)) {
                    startPhase(Phase.THROW, 0);
                    return true;
                }
                Angle currentRotation = AngleConnection.INSTANCE.getRotation();
                boolean rotationReady = ("Client".equals(rotationType)) || (currentRotation != null && (targetPitch > 0 ? currentRotation.getPitch() >= 80f : currentRotation.getPitch() <= -75f));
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
                kkkkk aura = kkkkk.getInstance();
                if (aura != null && aura.isState()) {
                    aura.triggerPearlPause(6);
                }
                performThrowItem(Hand.MAIN_HAND);
                if (currentAction == ActionType.WIND_PEARL_COMBO) {
                    startPhase(Phase.COMBO_AWAIT_PEARL, (int) comboDelay.getValue());
                } else {
                    startPhase(Phase.POST_THROW, settings.randomPostSwapDelay());
                }
                return false;
            }
            case COMBO_AWAIT_PEARL -> {
                kkkkk aura = kkkkk.getInstance();
                if (aura != null && aura.isState()) {
                    aura.triggerPearlPause(6);
                }
                if (elapsed >= currentDelay) {
                    pearlSlot = InventoryUtils.findItemInHotbar(Items.ENDER_PEARL);
                    if (pearlSlot != -1) {
                        InventoryUtils.selectSlot(pearlSlot);
                        rotationTicks = 0;
                        targetPitch = -85f;
                        startPhase(Phase.COMBO_ROTATE_PEARL, 0);
                        return true;
                    } else {
                        startPhase(Phase.POST_THROW, 0);
                        return true;
                    }
                }
            }
            case COMBO_ROTATE_PEARL -> {
                rotationTicks++;
                kkkkk aura = kkkkk.getInstance();
                if (aura != null && aura.isState()) {
                    aura.triggerPearlPause(6);
                }
                if (rotationTicks >= 2 || "Нет".equals(rotationType)) {
                    startPhase(Phase.COMBO_THROW_PEARL, 0);
                    return true;
                }
            }
            case COMBO_THROW_PEARL -> {
                kkkkk aura = kkkkk.getInstance();
                if (aura != null && aura.isState()) {
                    aura.triggerPearlPause(6);
                }
                performThrowItem(Hand.MAIN_HAND);
                startPhase(Phase.POST_THROW, settings.randomPostSwapDelay());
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
                    if ("Silent".equals(rotationType)) {
                        AngleConnection.INSTANCE.startReturning();
                    }
                    resetState();
                    return false;
                }
            }
        }
        return false;
    }

    private void sendSequencedPacket(SequencedPacketCreator packetCreator) {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.world == null) return;
        ((ClientPlayerInteractionManagerAccessor) mc.interactionManager)
                .axelotol$sendSequencedPacket(mc.world, packetCreator);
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
        currentAction = ActionType.WIND_JUMP;
        savedSlot = -1;
        chargeSlot = -1;
        pearlSlot = -1;
        fromInventory = false;
        phaseStartTime = 0;
        currentDelay = 0;
        rotationTicks = 0;
        targetPitch = 90f;
    }

    public boolean isRunning() {
        return phase != Phase.IDLE;
    }

    @Override
    public void deactivate() {
        if (movement.isBlocked()) {
            movement.restoreFromCurrent();
        }
        if ("Silent".equals(rotMode.getSelected())) {
            AngleConnection.INSTANCE.startReturning();
        }
        resetState();
    }
}
