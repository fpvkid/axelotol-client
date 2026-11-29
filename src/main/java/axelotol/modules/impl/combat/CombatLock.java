package axelotol.modules.impl.combat;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.api.types.EventListener;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.InputEvent;
import axelotol.modules.impl.combat.crystal.CrystalAntiCheat;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikeManager;
import axelotol.modules.impl.combat.kkkshkea.impl.LinearConstructor;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.impl.movement.GuiMove;
import axelotol.modules.impl.movement.WindHelper;
import axelotol.modules.impl.movement.WindPearl;
import axelotol.modules.impl.player.ClickPearl;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.IMinecraft;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.string.PlayerInteractionHelper;

public final class CombatLock implements IMinecraft {
    public static final RotateConstructor GRIM_ROTATION = new RotateConstructor("GrimBlock") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float yawDelta = delta.getYaw();
            float pitchDelta = delta.getPitch();
            float dist = (float) Math.hypot(yawDelta, pitchDelta);
            if (dist < 1e-3f) return targetAngle;
            float maxYaw = capStep(78f);
            float maxPitch = capStep(54f);
            boolean singleTickReachable = Math.abs(yawDelta) <= maxYaw && Math.abs(pitchDelta) <= maxPitch;
            float speed = singleTickReachable ? 1.0f : 0.94f;
            float stepYaw = clampToward(MathHelper.clamp(yawDelta, -maxYaw, maxYaw) * speed, yawDelta);
            float stepPitch = clampToward(MathHelper.clamp(pitchDelta, -maxPitch, maxPitch) * speed, pitchDelta);
            return new Angle(
                    MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f));
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    public static final RotateConstructor HARD_AC_ROTATION = new RotateConstructor("HardAcBlock") {
        private long stepCounter;

        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float yawDelta = delta.getYaw();
            float pitchDelta = delta.getPitch();
            float dist = (float) Math.hypot(yawDelta, pitchDelta);
            if (dist < 1e-3f) return targetAngle;
            long seed = (++stepCounter * 31L) ^ (mc.player != null ? mc.player.age * 131L : 0L);
            float[] step = CrystalAntiCheat.computeHardAcStep(yawDelta, pitchDelta, seed);
            float stepYaw = capStep(Math.abs(step[0])) * Math.signum(step[0]);
            float stepPitch = capStep(Math.abs(step[1])) * Math.signum(step[1]);
            stepYaw = clampToward(stepYaw, yawDelta);
            stepPitch = clampToward(stepPitch, pitchDelta);
            return new Angle(
                    MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f));
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    public static final AngleConfig LEGIT_CONFIG = new AngleConfig(GRIM_ROTATION, true, false);
    public static final AngleConfig GRIM_FREE_CONFIG = new AngleConfig(GRIM_ROTATION, true, true);
    public static final AngleConfig HARD_AC_CONFIG = new AngleConfig(HARD_AC_ROTATION, true, false);
    public static final AngleConfig PACKET_CONFIG = new AngleConfig(LinearConstructor.INSTANCE, true, true);

    private static final InputHook INPUT_HOOK = new InputHook();

    private static int rotationTick = Integer.MIN_VALUE;
    private static ModuleStructure rotationOwner;
    private static int prevRotationTick = Integer.MIN_VALUE;
    private static ModuleStructure prevRotationOwner;
    private static int actionTick = Integer.MIN_VALUE;
    private static ModuleStructure actionOwner;
    private static int meleeTick = Integer.MIN_VALUE;
    private static int pendingRestoreSlot = -1;
    private static DeferredHotbar deferredHotbar;
    private static DeferredInv deferredInv;
    private static InvLease activeLease;
    private static int sprintDropTicks;
    private static int lastSprintDropTick = Integer.MIN_VALUE;
    private static int silentMiningSlot = -1;
    private static ModuleStructure silentMiningOwner;
    private static boolean tickRestoreRegistered;
    private static ModuleStructure miningOwner;
    private static Vec3d sentPosition;
    private static boolean sentOnGround = true;
    private static float prevSentYaw = Float.NaN;
    private static float prevSentPitch = Float.NaN;
    private static float lastLookDeltaYaw = Float.NaN;
    private static float lastLookDeltaPitch = Float.NaN;
    private static int lastLookTick = Integer.MIN_VALUE;
    private static boolean inPostMoveWindow;

    private record DeferredHotbar(int baselineHotbar, int usedHotbar, boolean restoreClientHotbar) {}

    private record DeferredInv(int invSlot, int invHotbar, int offhandSpare, int offhandShelf, int createdTick) {}

    private static final class InvLease {
        final int invSlot;
        final int hotbarSlot;
        final Item leasedItem;
        final Item displacedItem;
        int lastUsedTick;

        InvLease(int invSlot, int hotbarSlot, Item leasedItem, Item displacedItem, int tick) {
            this.invSlot = invSlot;
            this.hotbarSlot = hotbarSlot;
            this.leasedItem = leasedItem;
            this.displacedItem = displacedItem;
            this.lastUsedTick = tick;
        }
    }

    public static final class InputHook {
        @EventHandler(Priority.LOWEST)
        public void onInput(InputEvent event) {
            if (mc.player == null || sprintDropTicks <= 0) return;
            if (mc.player.isUsingItem() || InventoryUtils.isScreenOpen()) {
                sprintDropTicks = 0;
                return;
            }
            event.inputNone();
            mc.player.setSprinting(false);
        }
    }

    private CombatLock() {}

    public static void reset() {
        rotationTick = Integer.MIN_VALUE;
        rotationOwner = null;
        prevRotationTick = Integer.MIN_VALUE;
        prevRotationOwner = null;
        actionTick = Integer.MIN_VALUE;
        actionOwner = null;
        meleeTick = Integer.MIN_VALUE;
        pendingRestoreSlot = -1;
        deferredHotbar = null;
        deferredInv = null;
        activeLease = null;
        sprintDropTicks = 0;
        lastSprintDropTick = Integer.MIN_VALUE;
        silentMiningSlot = -1;
        silentMiningOwner = null;
        miningOwner = null;
        sentPosition = null;
        sentOnGround = true;
        prevSentYaw = Float.NaN;
        prevSentPitch = Float.NaN;
        lastLookDeltaYaw = Float.NaN;
        lastLookDeltaPitch = Float.NaN;
        lastLookTick = Integer.MIN_VALUE;
        inPostMoveWindow = false;
    }

    public static void enterPostMoveWindow() {
        inPostMoveWindow = true;
    }

    public static void exitPostMoveWindow() {
        inPostMoveWindow = false;
    }

    public static boolean isInPostMoveWindow() {
        if (inPostMoveWindow) return true;
        Criticals criticals = Criticals.getInstance();
        return criticals != null && criticals.requiresPostMove();
    }

    public static boolean isUtilityBusy() {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && aura.hasPendingDeferredUse()) return true;
        ClickPearl pearl = ClickPearl.getInstance();
        if (pearl != null && pearl.isState() && pearl.isRunning()) return true;
        WindHelper wind = WindHelper.getInstance();
        if (wind != null && wind.isState() && wind.isRunning()) return true;
        WindPearl combo = WindPearl.getInstance();
        return combo != null && combo.isState() && combo.isRunning();
    }

    public static boolean isTotemBusy() {
        AutoTotem totem = AutoTotem.getInstance();
        return totem != null && totem.isState() && totem.isSwapping();
    }

    public static boolean isTotemDanger() {
        AutoTotem totem = AutoTotem.getInstance();
        return totem != null && totem.isState() && (totem.isDangerActive() || totem.isSwapping());
    }

    public static boolean isEating() {
        if (mc.player == null) return false;
        if (InventoryUtils.eating()) return true;
        if (mc.player.isUsingItem()) {
            ItemStack active = mc.player.getActiveItem();
            UseAction action = active.getUseAction();
            if (action == UseAction.EAT || action == UseAction.DRINK || action == UseAction.BOW
                    || action == UseAction.CROSSBOW || action == UseAction.SPEAR) {
                return true;
            }
        }
        AutoGApple gapple = AutoGApple.getInstance();
        return gapple != null && gapple.isState() && gapple.isEating();
    }

    public static boolean isInteractionBlocked() {
        if (mc.player == null || mc.interactionManager == null) return true;
        if (isAutomatedMining()) return true;
        if (InventoryUtils.isScreenOpen()) return true;
        if (mc.interactionManager.isBreakingBlock()) return true;
        return mc.player.isUsingItem();
    }

    public static boolean isMeleeUrgent() {
        if (mc.player == null || mc.world == null) return false;
        if (didMeleeAttackThisTick()) return true;
        StrikeManager strike = strikeManager();
        if (strike == null) return false;
        if (strike.hasPendingSlotRestore()) return true;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            if (aura.isMaceEquipPending() || strike.isMeleeActionImminent(aura.getConfig())) return true;
        }
        TriggerBot trigger = TriggerBot.getInstance();
        if (trigger != null && trigger.isState() && trigger.target != null && trigger.target.isAlive()) {
            return strike.isMeleeActionImminent(trigger.getConfig());
        }
        return false;
    }

    public static boolean isMaceEquipPending() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && aura.isMaceEquipPending();
    }

    public static boolean shouldPauseBlockModule(ModuleStructure module, boolean pauseOnEat) {
        if (mc.player == null || mc.world == null) return true;
        if (isUtilityBusy() || isTotemBusy() || isInteractionBlocked()) return true;
        if (pauseOnEat && isEating()) return true;
        if (didMeleeAttackThisTick()) return true;
        return isRotationLockedByOther(module) || isActionLockedByOther(module);
    }

    public static boolean tryAcquireRotation(ModuleStructure module) {
        if (mc.player == null) return false;
        int age = mc.player.age;
        if (isRotationLockedByOther(module)) return false;
        if (rotationTick != age && rotationOwner != null) {
            prevRotationOwner = rotationOwner;
            prevRotationTick = rotationTick;
        }
        rotationTick = age;
        rotationOwner = module;
        return true;
    }

    public static boolean ownedRotationRecently(ModuleStructure module, int maxAgeDelta) {
        if (mc.player == null || module == null) return false;
        int age = mc.player.age;
        if (rotationOwner == module && age - rotationTick <= maxAgeDelta) return true;
        return prevRotationOwner == module && age - prevRotationTick <= maxAgeDelta;
    }

    public static void release(ModuleStructure module) {
        if (rotationOwner == module) {
            prevRotationOwner = rotationOwner;
            prevRotationTick = rotationTick;
            rotationOwner = null;
            rotationTick = Integer.MIN_VALUE;
        }
        if (actionOwner == module) {
            actionOwner = null;
            actionTick = Integer.MIN_VALUE;
        }
    }

    public static boolean isRotationLockedByOther(ModuleStructure module) {
        if (mc.player == null || rotationTick != mc.player.age || rotationOwner == null || rotationOwner == module) return false;
        boolean meleeAim = rotationOwner instanceof kkkkk || rotationOwner instanceof TriggerBot;
        boolean committed = meleeTick == mc.player.age || actionTick == mc.player.age && actionOwner == rotationOwner;
        return !((module instanceof AutoCrystal || module instanceof WebAura) && meleeAim && !committed);
    }

    public static boolean tryLockAction(ModuleStructure module) {
        if (mc.player == null) return false;
        int age = mc.player.age;
        if (meleeTick == age) return false;
        if (actionTick == age && actionOwner != null && actionOwner != module) return false;
        actionTick = age;
        actionOwner = module;
        return true;
    }

    public static void lockAction(ModuleStructure module) {
        tryLockAction(module);
    }

    public static boolean isActionLocked() {
        return mc.player != null && (actionTick == mc.player.age || meleeTick == mc.player.age);
    }

    public static boolean isActionLockedByOther(ModuleStructure module) {
        if (mc.player == null) return false;
        if (meleeTick == mc.player.age) return true;
        return actionTick == mc.player.age && actionOwner != null && actionOwner != module;
    }

    public static void lockMeleeAttack() {
        if (mc.player == null) return;
        meleeTick = mc.player.age;
        actionTick = mc.player.age;
        actionOwner = kkkkk.getInstance();
    }

    public static boolean didMeleeAttackThisTick() {
        return mc.player != null && meleeTick == mc.player.age;
    }

    public static int lastMeleeTick() {
        return meleeTick;
    }

    public static String debugState() {
        int age = mc.player != null ? mc.player.age : Integer.MIN_VALUE;
        String rOwn = rotationOwner == null ? "-" : rotationOwner.getName() + "@" + (rotationTick == age ? "now" : String.valueOf(rotationTick));
        String aOwn = actionOwner == null ? "-" : actionOwner.getName() + "@" + (actionTick == age ? "now" : String.valueOf(actionTick));
        String angOwn = AngleConnection.INSTANCE.getActiveProvider() == null ? "-" : AngleConnection.INSTANCE.getActiveProvider().getName();
        return "rot=" + rOwn + " act=" + aOwn + " ang=" + angOwn
                + " meleeNow=" + (mc.player != null && meleeTick == age)
                + " util=" + isUtilityBusy() + " totBusy=" + isTotemBusy()
                + " totDng=" + isTotemDanger() + " eat=" + isEating()
                + " defHotbar=" + (deferredHotbar != null) + " defInv=" + (deferredInv != null)
                + " lease=" + (activeLease != null ? activeLease.hotbarSlot : -1);
    }

    public static void crystalAttack() {
        mc.player.resetTicksSinceLastAttack();
        StrikeManager strike = strikeManager();
        if (strike != null) strike.getClickScheduler().markAttack();
    }

    public static boolean shouldPauseMelee() {
        if (mc.player == null) return true;
        if (miningOwner != null && miningOwner.isState()) return true;
        AutoGApple apple = AutoGApple.getInstance();
        if (apple != null && apple.isState() && apple.isEating()) return true;
        if (isUtilityBusy() || isTotemBusy()) return true;
        if (actionTick == mc.player.age && actionOwner != null
                && !(actionOwner instanceof kkkkk) && !(actionOwner instanceof TriggerBot)) {
            return true;
        }
        return AngleConnection.INSTANCE.isControlledByOther(kkkkk.getInstance())
                && AngleConnection.INSTANCE.isControlledByOther(TriggerBot.getInstance())
                && AngleConnection.INSTANCE.isControlledByOther(AimBot.getInstance());
    }

    public static boolean isServerRotationSettled(Angle target, float maxDiff) {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null || target == null) return false;
        return AngleConnection.computeRotationDifference(target, server) <= maxDiff;
    }

    public static void setPendingRestoreSlot(int slot) {
        if (slot >= 0 && slot <= 8 && pendingRestoreSlot == -1) {
            pendingRestoreSlot = slot;
        }
    }

    public static void clearPendingRestoreSlot() {
        pendingRestoreSlot = -1;
    }

    public static void registerTickRestore() {
        if (tickRestoreRegistered) return;
        tickRestoreRegistered = true;
        EventManager.register(INPUT_HOOK);
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            inPostMoveWindow = false;
            flushDeferredSlotSwap();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> inPostMoveWindow = false);
    }

    public static boolean holdsSilentSlot() {
        if (deferredHotbar != null) return true;
        if (silentMiningSlot >= 0 && silentMiningOwner != null && silentMiningOwner.isState()) return true;
        var tool = axelotol.util.Instance.get(axelotol.modules.impl.player.AutoTool.class);
        return tool != null && tool.holdsSilentSlot();
    }

    public static void setSilentMiningSlot(ModuleStructure owner, int slot) {
        if (owner == null || slot < 0 || slot > 8) return;
        silentMiningOwner = owner;
        silentMiningSlot = slot;
    }

    public static void clearSilentMiningSlot(ModuleStructure owner, boolean deferRestore) {
        if (silentMiningOwner != owner) return;
        int used = silentMiningSlot;
        silentMiningSlot = -1;
        silentMiningOwner = null;
        if (deferRestore && mc.player != null) {
            int sel = mc.player.getInventory().getSelectedSlot();
            if (deferredHotbar == null) {
                deferredHotbar = new DeferredHotbar(sel, used >= 0 ? used : sel, false);
            }
        }
    }

    public static boolean acquireMining(ModuleStructure owner) {
        if (miningOwner != null && miningOwner != owner && miningOwner.isState()) return false;
        miningOwner = owner;
        return true;
    }

    public static boolean isAutomatedMining() {
        return miningOwner != null && miningOwner.isState();
    }

    public static void releaseMining(ModuleStructure owner) {
        if (miningOwner == owner) miningOwner = null;
        if (silentMiningOwner == owner) {
            silentMiningOwner = null;
            silentMiningSlot = -1;
        }
    }

    public static void noteSentPosition(Vec3d position) {
        sentPosition = position;
    }

    public static void noteSentMove(PlayerMoveC2SPacket move) {
        if (move == null || mc.player == null) return;
        sentOnGround = move.isOnGround();
        if (move.changesPosition()) {
            sentPosition = new Vec3d(move.getX(mc.player.getX()), move.getY(mc.player.getY()), move.getZ(mc.player.getZ()));
        }
        if (move.changesLook()) {
            float yaw = move.getYaw(mc.player.getYaw());
            float pitch = MathHelper.clamp(move.getPitch(mc.player.getPitch()), -90f, 90f);
            if (!Float.isNaN(prevSentYaw) && !Float.isNaN(prevSentPitch)) {
                lastLookDeltaYaw = MathHelper.wrapDegrees(yaw - prevSentYaw);
                lastLookDeltaPitch = pitch - prevSentPitch;
                lastLookTick = mc.player.age;
            }
            prevSentYaw = yaw;
            prevSentPitch = pitch;
        }
    }

    public static void noteServerTeleport() {
        sentPosition = null;
        prevSentYaw = Float.NaN;
        prevSentPitch = Float.NaN;
        lastLookDeltaYaw = Float.NaN;
        lastLookDeltaPitch = Float.NaN;
        lastLookTick = Integer.MIN_VALUE;
        inPostMoveWindow = false;
    }

    public static boolean lastSentOnGround() {
        return mc.player != null ? sentOnGround : true;
    }

    public static float lastLookDeltaYaw() {
        return lastLookDeltaYaw;
    }

    public static float lastLookDeltaPitch() {
        return lastLookDeltaPitch;
    }

    public static int lastLookTick() {
        return lastLookTick;
    }

    public static Vec3d lastSentEyePos() {
        if (mc.player == null) return Vec3d.ZERO;
        if (sentPosition == null || sentPosition.squaredDistanceTo(mc.player.getEntityPos()) > 64.0) {
            return mc.player.getEyePos();
        }
        return sentPosition.add(0, mc.player.getEyePos().y - mc.player.getY(), 0);
    }

    public static boolean isMovementCleanForInv() {
        if (mc.player == null) return false;
        return !mc.player.isSprinting()
                && !mc.player.isSneaking()
                && !EventListener.serverSprint
                && !EventListener.lastInputSprint
                && !EventListener.lastInputSneak
                && !EventListener.lastInputMove;
    }

    public static void requestSprintDrop(boolean hardAc) {
        if (mc.player == null) return;
        if (isMovementCleanForInv()) return;
        int since = lastSprintDropTick == Integer.MIN_VALUE ? 100 : mc.player.age - lastSprintDropTick;
        if (!CombatSlotPolicy.canDropSprintForInv(hardAc, mc.player.isUsingItem(),
                InventoryUtils.isScreenOpen(), isAutomatedMining(), since)) {
            return;
        }
        sprintDropTicks = 3;
        lastSprintDropTick = mc.player.age;
        mc.player.setSprinting(false);
    }

    public static void touchInvLease(int hotbarSlot) {
        if (mc.player != null && activeLease != null && activeLease.hotbarSlot == hotbarSlot) {
            activeLease.lastUsedTick = mc.player.age;
        }
    }

    public static int findBestHotbarSlot(Item item) {
        if (mc.player == null || item == null) return -1;
        int selected = mc.player.getInventory().getSelectedSlot();
        int serverSlot = PlayerInteractionHelper.serverSlot();
        int best = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !stack.isOf(item)) continue;
            int score = CombatSlotPolicy.scoreHotbarMatch(i == serverSlot, i == selected, stack.getCount());
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        if (best >= 0) touchInvLease(best);
        return best;
    }

    public static int findBestInventorySlot(Item item) {
        if (mc.player == null || item == null) return -1;
        int best = -1;
        int bestCount = -1;
        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !stack.isOf(item)) continue;
            if (stack.getCount() > bestCount) {
                bestCount = stack.getCount();
                best = i;
            }
        }
        return best;
    }

    public static int resolveItemSlot(Item item, boolean allowInv, boolean hardAc, boolean allowSprintDrop) {
        if (mc.player == null || item == null) return -1;
        int hotbar = findBestHotbarSlot(item);
        if (hotbar >= 0) return hotbar;
        if (!allowInv || hardAc) return -1;
        int inv = findBestInventorySlot(item);
        if (inv < 9) return -1;
        int bridge = pickBridgeHotbarSlot(mc.player.getInventory().getSelectedSlot(), item);
        if (canSafeInvSwap(inv, bridge)) return inv;
        if (allowSprintDrop && isInvStructurallySwappable(inv, bridge) && !isMovementCleanForInv()) {
            requestSprintDrop(false);
        }
        return -1;
    }

    public static boolean isInvStructurallySwappable(int slot, int hotbarButton) {
        if (mc.player == null || mc.interactionManager == null || mc.getNetworkHandler() == null) return false;
        if (slot < 9 || slot > 35 || hotbarButton < 0 || hotbarButton > 8) return false;
        if (mc.player.isUsingItem() || InventoryUtils.isScreenOpen()) return false;
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) return false;
        GuiMove gui = GuiMove.getInstance();
        if (gui != null && (gui.isBusy() || gui.hasSwap() || !gui.allowClick(SlotActionType.SWAP))) return false;
        return InventoryUtils.canSwap(mc.player.playerScreenHandler, slot, hotbarButton);
    }

    public static boolean canSafeInvSwap(int slot, int hotbarButton) {
        if (!isInvStructurallySwappable(slot, hotbarButton)) return false;
        if (!isMovementCleanForInv()) return false;
        if (activeLease != null && activeLease.invSlot != slot
                && mc.player.age - activeLease.lastUsedTick < 2) {
            return false;
        }
        return true;
    }

    public static boolean canSafeOffhandSwap(int hotbarButton) {
        if (mc.player == null || mc.interactionManager == null || mc.getNetworkHandler() == null) return false;
        if (hotbarButton < 0 || hotbarButton > 8) return false;
        if (mc.player.isUsingItem() || InventoryUtils.isScreenOpen() || !isMovementCleanForInv()) return false;
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) return false;
        GuiMove gui = GuiMove.getInstance();
        if (gui != null && (gui.isBusy() || gui.hasSwap() || !gui.allowClick(SlotActionType.SWAP))) return false;
        return InventoryUtils.canSwap(mc.player.playerScreenHandler, 45, hotbarButton);
    }

    public static int pickBridgeHotbarSlot(int fallbackSelected) {
        return pickBridgeHotbarSlot(fallbackSelected, null);
    }

    public static int pickBridgeHotbarSlot(int fallbackSelected, Item targetItem) {
        if (mc.player == null) return MathHelper.clamp(fallbackSelected, 0, 8);
        int fb = MathHelper.clamp(fallbackSelected, 0, 8);
        int best = fb;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            boolean sameLease = activeLease != null && activeLease.hotbarSlot == i
                    && (targetItem == null || activeLease.leasedItem == targetItem);
            int score = CombatSlotPolicy.scoreBridgeSlot(
                    stack.isEmpty(), sameLease, i == fb,
                    isCriticalHotbarItem(stack), isSecondaryTool(stack));
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    private static boolean isCriticalHotbarItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item == Items.TOTEM_OF_UNDYING || item == Items.ENDER_PEARL || item == Items.END_CRYSTAL
                || item == Items.MACE || item == Items.SHIELD || item == Items.WIND_CHARGE
                || item == Items.OBSIDIAN || item == Items.COBWEB) return true;
        if (stack.contains(DataComponentTypes.FOOD)) return true;
        String key = item.getTranslationKey();
        return key.contains("sword") || key.contains("axe") || key.contains("pickaxe");
    }

    private static boolean isSecondaryTool(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String key = stack.getItem().getTranslationKey();
        return key.contains("shovel") || key.contains("hoe") || key.contains("shears");
    }

    public static int stageInvItem(int invSlot, int preferredHotbar) {
        if (mc.player == null || mc.interactionManager == null || invSlot < 9 || invSlot > 35) return -1;
        ItemStack src = mc.player.getInventory().getStack(invSlot);
        if (src.isEmpty()) return -1;
        Item leasedItem = src.getItem();
        int hotbar = preferredHotbar >= 0 && preferredHotbar <= 8
                ? preferredHotbar : pickBridgeHotbarSlot(mc.player.getInventory().getSelectedSlot(), leasedItem);
        if (activeLease != null && activeLease.invSlot != invSlot) {
            if (!tryReleaseActiveLease()) return -1;
            return -1;
        }
        if (!canSafeInvSwap(invSlot, hotbar)) return -1;
        ItemStack expected = src.copy();
        ItemStack previous = mc.player.getInventory().getStack(hotbar).copy();
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, invSlot, hotbar, SlotActionType.SWAP, mc.player);
        if (!ItemStack.areEqual(expected, mc.player.getInventory().getStack(hotbar))) {
            if (!ItemStack.areEqual(previous, mc.player.getInventory().getStack(hotbar))) {
                deferredInv = new DeferredInv(invSlot, hotbar, -1, -1, mc.player.age);
            }
            return -1;
        }
        activeLease = new InvLease(invSlot, hotbar, leasedItem, previous.isEmpty() ? Items.AIR : previous.getItem(), mc.player.age);
        return hotbar;
    }

    public static boolean withSlotSwap(int slot, boolean legit, Runnable action) {
        if (mc.player == null || mc.interactionManager == null || mc.getNetworkHandler() == null) return false;
        if (slot > 35 || hasPendingSlotRestore()) return false;
        if (slot < 0) {
            action.run();
            return true;
        }
        int selected = mc.player.getInventory().getSelectedSlot();
        boolean inventory = slot >= 9;
        int hotbar;
        if (inventory) {
            int staged = stageInvItem(slot, -1);
            if (staged < 0) return false;
            hotbar = staged;
        } else {
            hotbar = slot;
            touchInvLease(hotbar);
        }
        if (inventory && mc.player.getInventory().getStack(hotbar).isEmpty()) return false;
        if (!inventory && hotbar == selected && PlayerInteractionHelper.serverSlot() == selected) {
            action.run();
            return true;
        }
        boolean legitSwitch = legit && hotbar != selected;
        if (legitSwitch) InventoryUtils.selectSlot(hotbar);
        PlayerInteractionHelper.silentSlot(hotbar);
        if (PlayerInteractionHelper.serverSlot() != hotbar) return false;
        if (hotbar != selected || PlayerInteractionHelper.serverSlot() != selected) {
            deferredHotbar = new DeferredHotbar(selected, hotbar, legitSwitch);
        }
        action.run();
        return true;
    }

    public static boolean withChainedSlotSwap(ModuleStructure owner, int slot, boolean legit, Runnable action) {
        if (mc.player == null || mc.interactionManager == null || mc.getNetworkHandler() == null) return false;
        if (!hasPendingSlotRestore()) {
            return withSlotSwap(slot, legit, action);
        }
        if (owner == null || actionTick != mc.player.age || actionOwner != owner) return false;
        if (deferredInv != null || pendingRestoreSlot >= 0) return false;
        StrikeManager strike = strikeManager();
        if (strike != null && strike.hasPendingSlotRestore()) return false;
        if (slot < 0) {
            action.run();
            return true;
        }
        if (slot > 8 || legit || deferredHotbar == null) return false;
        touchInvLease(slot);
        PlayerInteractionHelper.silentSlot(slot);
        if (PlayerInteractionHelper.serverSlot() != slot) return false;
        deferredHotbar = new DeferredHotbar(deferredHotbar.baselineHotbar(), slot, deferredHotbar.restoreClientHotbar());
        action.run();
        return true;
    }

    public static void armDeferredOffhandRestore(int baselineHotbar, int spare, int shelf) {
        int age = mc.player != null ? mc.player.age : 0;
        DeferredInv prev = deferredInv;
        if (prev != null) {
            deferredInv = new DeferredInv(prev.invSlot(), prev.invHotbar(), spare, shelf, age);
        } else {
            deferredInv = new DeferredInv(-1, -1, spare, shelf, age);
        }
        if (deferredHotbar == null && baselineHotbar >= 0 && baselineHotbar <= 8) {
            deferredHotbar = new DeferredHotbar(baselineHotbar, baselineHotbar, false);
        }
    }

    public static void deferMiningRestore(int baselineHotbar, int miningHotbar, int invSlot) {
        deferMiningRestore(baselineHotbar, miningHotbar, invSlot, true);
    }

    public static void deferMiningRestore(int baselineHotbar, int miningHotbar, int invSlot, boolean restoreClient) {
        if (baselineHotbar < 0 || baselineHotbar > 8) return;
        DeferredHotbar prev = deferredHotbar;
        int base = prev != null ? prev.baselineHotbar() : baselineHotbar;
        boolean client = restoreClient || (prev != null && prev.restoreClientHotbar());
        deferredHotbar = new DeferredHotbar(base, miningHotbar, client);
        if (invSlot >= 9) {
            int age = mc.player != null ? mc.player.age : 0;
            DeferredInv prevInv = deferredInv;
            int offSpare = prevInv != null ? prevInv.offhandSpare() : -1;
            int offShelf = prevInv != null ? prevInv.offhandShelf() : -1;
            deferredInv = new DeferredInv(invSlot, miningHotbar, offSpare, offShelf, age);
        }
    }

    private static boolean tryReleaseActiveLease() {
        InvLease lease = activeLease;
        if (lease == null || mc.player == null || mc.interactionManager == null) {
            activeLease = null;
            return true;
        }
        ItemStack hbStack = mc.player.getInventory().getStack(lease.hotbarSlot);
        ItemStack invStack = mc.player.getInventory().getStack(lease.invSlot);
        boolean invMatches = lease.displacedItem == Items.AIR ? invStack.isEmpty() : invStack.isOf(lease.displacedItem);
        if (!invMatches) {
            activeLease = null;
            return true;
        }
        if (hbStack.isEmpty() && lease.displacedItem == Items.AIR) {
            activeLease = null;
            return true;
        }
        if (!isInvStructurallySwappable(lease.invSlot, lease.hotbarSlot) || !isMovementCleanForInv()) {
            return false;
        }
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, lease.invSlot, lease.hotbarSlot,
                SlotActionType.SWAP, mc.player);
        activeLease = null;
        if (silentMiningSlot < 0) {
            PlayerInteractionHelper.silentSlot(mc.player.getInventory().getSelectedSlot());
        }
        return true;
    }

    public static void flushDeferredSlotSwap() {
        if (mc.player == null || mc.interactionManager == null || mc.getNetworkHandler() == null) {
            deferredHotbar = null;
            deferredInv = null;
            activeLease = null;
            sprintDropTicks = 0;
            silentMiningSlot = -1;
            silentMiningOwner = null;
            return;
        }
        if (sprintDropTicks > 0) sprintDropTicks--;
        if (silentMiningOwner != null && !silentMiningOwner.isState()) {
            silentMiningOwner = null;
            silentMiningSlot = -1;
        }
        if (deferredHotbar != null && silentMiningSlot < 0 && !isAutomatedMining()) {
            DeferredHotbar hb = deferredHotbar;
            deferredHotbar = null;
            if (hb.restoreClientHotbar() && mc.player.getInventory().getSelectedSlot() == hb.usedHotbar()) {
                InventoryUtils.selectSlot(hb.baselineHotbar());
            }
            PlayerInteractionHelper.silentSlot(mc.player.getInventory().getSelectedSlot());
        }
        if (isAutomatedMining() || mc.interactionManager.isBreakingBlock()) {
            return;
        }
        DeferredInv inv = deferredInv;
        if (inv != null) {
            if (mc.player.age - inv.createdTick() > 40) {
                deferredInv = null;
            } else if (mc.player.currentScreenHandler == mc.player.playerScreenHandler
                    && mc.player.playerScreenHandler.getCursorStack().isEmpty()
                    && isMovementCleanForInv() && !mc.player.isUsingItem()) {
                GuiMove gui = GuiMove.getInstance();
                if (gui == null || (!gui.isBusy() && !gui.hasSwap() && gui.allowClick(SlotActionType.SWAP))) {
                    deferredInv = null;
                    int syncId = mc.player.playerScreenHandler.syncId;
                    if (inv.offhandShelf() >= 0) {
                        if (InventoryUtils.canSwap(mc.player.playerScreenHandler, 45, inv.offhandShelf())) {
                            mc.interactionManager.clickSlot(syncId, 45, inv.offhandShelf(), SlotActionType.SWAP, mc.player);
                        }
                        if (inv.offhandSpare() >= 9
                                && InventoryUtils.canSwap(mc.player.playerScreenHandler, inv.offhandSpare(), inv.offhandShelf())) {
                            mc.interactionManager.clickSlot(syncId, inv.offhandSpare(), inv.offhandShelf(), SlotActionType.SWAP, mc.player);
                        }
                    }
                    if (inv.invSlot() >= 9 && inv.invHotbar() >= 0 && inv.invHotbar() <= 8
                            && InventoryUtils.canSwap(mc.player.playerScreenHandler, inv.invSlot(), inv.invHotbar())) {
                        mc.interactionManager.clickSlot(syncId, inv.invSlot(), inv.invHotbar(), SlotActionType.SWAP, mc.player);
                    }
                    if (silentMiningSlot < 0) {
                        PlayerInteractionHelper.silentSlot(mc.player.getInventory().getSelectedSlot());
                    }
                }
            }
            return;
        }
        InvLease lease = activeLease;
        if (lease != null) {
            int idle = mc.player.age - lease.lastUsedTick;
            if (idle > CombatSlotPolicy.LEASE_EXPIRE_TICKS) {
                activeLease = null;
                return;
            }
            AutoCrystal ac = AutoCrystal.getInstance();
            WebAura wa = WebAura.getInstance();
            boolean anyActive = (ac != null && ac.isState()) || (wa != null && wa.isState());
            boolean depleted = mc.player.getInventory().getStack(lease.hotbarSlot).isEmpty();
            if (CombatSlotPolicy.shouldReleaseLease(idle, depleted, anyActive)
                    && silentMiningSlot != lease.hotbarSlot
                    && mc.player.getInventory().getSelectedSlot() != lease.hotbarSlot) {
                tryReleaseActiveLease();
            }
        }
    }

    public static int meleeCooldownRemainingTicks() {
        StrikeManager strike = strikeManager();
        if (strike != null) return strike.ticksUntilFullCharge();
        if (mc.player == null) return 0;
        float cd = mc.player.getAttackCooldownProgressPerTick();
        float progress = mc.player.getAttackCooldownProgress(0f);
        return Math.max(0, Math.round((1f - progress) * cd));
    }

    public static boolean isHighValueMeleeImminent() {
        if (mc.player == null || mc.world == null) return false;
        StrikeManager strike = strikeManager();
        if (strike == null) return false;
        if (strike.hasPendingSlotRestore()) return true;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            if (aura.isMaceEquipPending()) return true;
            return strike.isHighValueStrikeImminent(aura.getConfig());
        }
        return false;
    }

    public static boolean hasPendingSlotRestore() {
        if (deferredHotbar != null || deferredInv != null || pendingRestoreSlot >= 0) return true;
        StrikeManager strike = strikeManager();
        return strike != null && strike.hasPendingSlotRestore();
    }

    public static int baselineSlot() {
        if (deferredHotbar != null && deferredHotbar.baselineHotbar() >= 0 && deferredHotbar.baselineHotbar() <= 8) {
            return deferredHotbar.baselineHotbar();
        }
        if (pendingRestoreSlot >= 0 && pendingRestoreSlot <= 8) return pendingRestoreSlot;
        StrikeManager strike = strikeManager();
        if (strike != null) {
            int strikeSlot = strike.resolveBaselineSlot();
            if (strikeSlot >= 0 && strikeSlot <= 8) return strikeSlot;
        }
        return mc.player != null ? mc.player.getInventory().getSelectedSlot() : 0;
    }

    public static LivingEntity resolveSharedTarget(float maxRange, boolean allowLastTarget) {
        if (mc.player == null || mc.world == null) return null;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            if (isValidEnemy(kkkkk.target, maxRange)) return kkkkk.target;
            if (allowLastTarget && isValidEnemy(aura.lastTarget, maxRange)
                    && System.currentTimeMillis() - aura.getLastTargetTimeMs() <= 2500L) {
                return aura.lastTarget;
            }
        }
        TriggerBot trigger = TriggerBot.getInstance();
        if (trigger != null && trigger.isState() && isValidEnemy(trigger.target, maxRange)) {
            return trigger.target;
        }
        MaceTarget mace = MaceTarget.getInstance();
        if (mace != null && mace.isState() && isValidEnemy(mace.getTarget(), maxRange)) {
            return mace.getTarget();
        }
        AutoCrystal crystal = AutoCrystal.getInstance();
        if (crystal != null && crystal.isState() && isValidEnemy(AutoCrystal.target, maxRange)) {
            return AutoCrystal.target;
        }
        return null;
    }

    public static LivingEntity findBestPlayerTarget(float maxRange) {
        if (mc.player == null || mc.world == null) return null;
        LivingEntity shared = resolveSharedTarget(maxRange, true);
        if (shared instanceof PlayerEntity) return shared;
        PlayerEntity best = null;
        float bestScore = Float.MAX_VALUE;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!isValidEnemy(player, maxRange)) continue;
            float dist = mc.player.distanceTo(player);
            float score = dist;
            if (WebAura.isEntityWebbed(player)) score -= 2.0f;
            if (player.getHealth() + player.getAbsorptionAmount() <= 10.0f) score -= 1.5f;
            if (score < bestScore) {
                bestScore = score;
                best = player;
            }
        }
        return best;
    }

    public static boolean isValidEnemy(LivingEntity entity, float maxRange) {
        if (entity == null || mc.player == null || entity == mc.player || !entity.isAlive()) return false;
        if (FriendUtils.isFriend(entity)) return false;
        if (entity instanceof PlayerEntity player && AntiBot.isBot(player)) return false;
        return mc.player.distanceTo(entity) <= maxRange;
    }

    private static StrikeManager strikeManager() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null || client.getCore().getAttackPerpetrator() == null) return null;
        return client.getCore().getAttackPerpetrator().getAttackHandler();
    }
}
