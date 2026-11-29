package axelotol.modules.impl.combat.macetarget.armor;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.MaceTarget;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.macetarget.state.MaceState.FireworkPhase;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.inventory.MovementController;
import axelotol.util.inventory.SwapSettings;
import axelotol.util.network.Outbox;
import axelotol.util.string.PlayerInteractionHelper;

@Getter
public class FireworkHandler {

    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private final MovementController movement = new MovementController();

    @Setter
    private FireworkPhase phase = FireworkPhase.IDLE;
    private int slot = -1;
    private int savedSlot = -1;
    private boolean fromInventory = false;
    private long phaseStartTime = 0;
    private int currentDelay = 0;

    private final SwapSettingsProvider settingsProvider;

    @FunctionalInterface
    public interface SwapSettingsProvider {
        SwapSettings get();
    }

    public FireworkHandler(SwapSettingsProvider settingsProvider) {
        this.settingsProvider = settingsProvider;
    }

    public boolean isActive() {
        return phase != FireworkPhase.IDLE;
    }

    public boolean hasFirework() {
        return mc.player != null
                && (mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)
                || InventoryUtils.findHotbarItem(Items.FIREWORK_ROCKET) != -1
                || InventoryUtils.findItemInInventory(Items.FIREWORK_ROCKET) != -1);
    }

    public void useFirework(boolean isSilent) {
        if (mc.player == null || !mc.player.isGliding()) return;
        if (CombatLock.isInteractionBlocked() || CombatLock.isActionLocked()) return;
        if (isSilent) {
            useSilent();
        } else {
            startLegit();
        }
    }

    private void useSilent() {
        MaceTarget owner = MaceTarget.getInstance();
        if (owner != null && !CombatLock.tryLockAction(owner)) return;

        Outbox.post(() -> {
            if (mc.player == null || mc.world == null || !mc.player.isGliding()) return;
            if (CombatLock.isInteractionBlocked() || CombatLock.didMeleeAttackThisTick()) return;

            if (mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
                Angle rotation = getRotation();
                sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(
                        Hand.OFF_HAND, sequence, rotation.getYaw(), rotation.getPitch()));
                mc.player.swingHand(Hand.OFF_HAND);
                return;
            }

            int hotbarSlot = InventoryUtils.findHotbarItem(Items.FIREWORK_ROCKET);
            if (hotbarSlot != -1) {
                int currentSlot = CombatLock.baselineSlot();
                if (hotbarSlot != currentSlot) {
                    PlayerInteractionHelper.silentSlot(hotbarSlot);
                }
                Angle rotation = getRotation();
                sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(
                        Hand.MAIN_HAND, sequence, rotation.getYaw(), rotation.getPitch()));
                mc.player.swingHand(Hand.MAIN_HAND);
                if (hotbarSlot != currentSlot) {
                    PlayerInteractionHelper.silentSlot(currentSlot);
                }
                return;
            }

            int invSlot = InventoryUtils.findItemInInventory(Items.FIREWORK_ROCKET);
            if (invSlot != -1) {
                int currentHotbarSlot = CombatLock.baselineSlot();
                int wrappedSlot = InventoryUtils.wrapSlot(invSlot);
                InventoryUtils.click(wrappedSlot, currentHotbarSlot, SlotActionType.SWAP);
                PlayerInteractionHelper.silentSlot(currentHotbarSlot);
                Angle rotation = getRotation();
                sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(
                        Hand.MAIN_HAND, sequence, rotation.getYaw(), rotation.getPitch()));
                mc.player.swingHand(Hand.MAIN_HAND);
                InventoryUtils.click(wrappedSlot, currentHotbarSlot, SlotActionType.SWAP);
                InventoryUtils.closeScreen();
            }
        });
    }

    private void startLegit() {
        if (mc.player == null) return;
        if (mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            useSilent();
            return;
        }

        savedSlot = CombatLock.baselineSlot();
        int hotbarSlot = InventoryUtils.findHotbarItem(Items.FIREWORK_ROCKET);
        if (hotbarSlot != -1) {
            slot = hotbarSlot;
            fromInventory = false;
            InventoryUtils.selectSlot(slot);
            PlayerInteractionHelper.silentSlot(slot);
            startPhase(FireworkPhase.AWAIT_ITEM, 0);
            return;
        }

        int invSlot = InventoryUtils.findItemInInventory(Items.FIREWORK_ROCKET);
        if (invSlot != -1) {
            slot = invSlot;
            fromInventory = true;
            SwapSettings settings = settingsProvider.get();
            if (settings.shouldStopMovement()) {
                startPhase(FireworkPhase.PRE_STOP, settings.randomPreStopDelay());
            } else {
                startPhase(FireworkPhase.SWAP_TO_HAND, 0);
            }
        }
    }

    public void processLoop() {
        if (phase == FireworkPhase.IDLE) return;
        boolean continueProcessing = true;
        int iterations = 0;
        while (continueProcessing && iterations < 10) {
            iterations++;
            continueProcessing = processTick();
        }
    }

    private boolean processTick() {
        if (mc.player == null) {
            reset();
            return false;
        }

        long elapsed = System.currentTimeMillis() - phaseStartTime;
        SwapSettings settings = settingsProvider.get();

        switch (phase) {
            case PRE_STOP -> {
                if (elapsed >= currentDelay) {
                    movement.saveState();
                    movement.block();
                    if (settings.shouldStopSprint()) {
                        movement.stopSprint();
                    }
                    startPhase(FireworkPhase.STOPPING, 0);
                    return true;
                }
            }
            case STOPPING -> {
                movement.block();
                if (settings.shouldStopSprint()) {
                    movement.stopSprint();
                }
                startPhase(FireworkPhase.WAIT_STOP, settings.randomWaitStopDelay());
                return currentDelay == 0;
            }
            case WAIT_STOP -> {
                movement.block();
                boolean stopped = movement.isPlayerStopped(settings.getVelocityThreshold());
                boolean timeout = elapsed >= currentDelay;
                if (stopped || timeout) {
                    startPhase(FireworkPhase.PRE_SWAP, settings.randomPreSwapDelay());
                    return currentDelay == 0;
                }
            }
            case PRE_SWAP -> {
                movement.block();
                if (elapsed >= currentDelay) {
                    startPhase(FireworkPhase.SWAP_TO_HAND, 0);
                    return true;
                }
            }
            case SWAP_TO_HAND -> {
                int hotbarSlot = mc.player.getInventory().getSelectedSlot();
                InventoryUtils.click(slot, hotbarSlot, SlotActionType.SWAP);
                startPhase(FireworkPhase.AWAIT_ITEM, 0);
                return true;
            }
            case AWAIT_ITEM -> {
                if (mc.player.getMainHandStack().getItem() == Items.FIREWORK_ROCKET) {
                    startPhase(FireworkPhase.USE, 0);
                    return false;
                }
            }
            case USE -> {
                if (CombatLock.isInteractionBlocked() || CombatLock.didMeleeAttackThisTick()) {
                    return false;
                }
                MaceTarget owner = MaceTarget.getInstance();
                if (owner != null) CombatLock.tryLockAction(owner);
                PlayerInteractionHelper.silentSlot(mc.player.getInventory().getSelectedSlot());
                Angle rotation = getRotation();
                sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(
                        Hand.MAIN_HAND, sequence, rotation.getYaw(), rotation.getPitch()));
                mc.player.swingHand(Hand.MAIN_HAND);
                startPhase(FireworkPhase.POST_USE, settings.randomPostSwapDelay());
                return currentDelay == 0;
            }
            case POST_USE -> {
                if (elapsed >= currentDelay) {
                    if (fromInventory) {
                        startPhase(FireworkPhase.SWAP_BACK, 0);
                        return true;
                    }
                    InventoryUtils.selectSlot(savedSlot);
                    PlayerInteractionHelper.silentSlot(savedSlot);
                    startPhase(FireworkPhase.RESUMING, settings.randomResumeDelay());
                    return currentDelay == 0;
                }
            }
            case SWAP_BACK -> {
                int hotbarSlot = mc.player.getInventory().getSelectedSlot();
                InventoryUtils.click(slot, hotbarSlot, SlotActionType.SWAP);
                InventoryUtils.selectSlot(savedSlot);
                PlayerInteractionHelper.silentSlot(savedSlot);
                if (settings.shouldCloseInventory()) {
                    InventoryUtils.closeScreen();
                }
                startPhase(FireworkPhase.RESUMING, settings.randomResumeDelay());
                return currentDelay == 0;
            }
            case RESUMING -> {
                if (elapsed >= currentDelay) {
                    movement.restoreFromCurrent();
                    reset();
                    return false;
                }
            }
        }
        return false;
    }

    private Angle getRotation() {
        Angle rotation = AngleConnection.INSTANCE.getServerAngle();
        if (rotation != null) return rotation;
        Angle current = AngleConnection.INSTANCE.getRotation();
        return current != null ? current : MathAngle.cameraAngle();
    }

    private void sendSequencedPacket(net.minecraft.client.network.SequencedPacketCreator packetCreator) {
        if (mc.player == null || mc.interactionManager == null || mc.world == null) return;
        ((axelotol.mixin.ClientPlayerInteractionManagerAccessor) mc.interactionManager)
                .axelotol$sendSequencedPacket(mc.world, packetCreator);
    }

    private void startPhase(FireworkPhase phase, int delay) {
        this.phase = phase;
        this.phaseStartTime = System.currentTimeMillis();
        this.currentDelay = delay;
    }

    public void reset() {
        movement.reset();
        phase = FireworkPhase.IDLE;
        slot = -1;
        savedSlot = -1;
        fromInventory = false;
        phaseStartTime = 0;
        currentDelay = 0;
    }

    public void forceRestore() {
        if (movement.isBlocked()) {
            movement.restoreFromCurrent();
        }
    }
}
