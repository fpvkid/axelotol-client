package axelotol.modules.impl.combat.kkkshkea.attack;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.UsingItemEvent;
import axelotol.modules.impl.combat.TriggerBot;
import axelotol.modules.impl.combat.WeaponSwap;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.target.RaycastAngle;
import axelotol.modules.impl.combat.kkkshkea.target.TargetRules;
import axelotol.modules.impl.combat.kkkshkea.target.TargetFinder;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.IMinecraft;
import axelotol.util.string.PlayerInteractionHelper;
import axelotol.util.timer.StopWatch;

import java.util.concurrent.ThreadLocalRandom;

@Setter
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StrikeManager implements IMinecraft {
    private static final float VANILLA_SMASH_FALL = 1.5f;
    private static final double SMASH_MIN_DESCENT = -0.08;
    private static final double GROUND_SCAN_DEPTH = 6.0;
    private static final int SMASH_LOOKAHEAD = 3;
    private static final int SMASH_LOOKAHEAD_WIND = 4;
    private static final long BLOCKING_MEMORY_MS = 220L;
    private static final long URGENT_ATTACK_MS = 230L;
    private static final long CRIT_STARVE_EXTRA_MS = 110L;
    private static final long SHIELD_BREAK_IDLE_MS = 260L;
    private static final long SHIELD_BREAK_SMASH_MS = 45L;
    private static final int SHIELD_LOWER_WINDOW = 4;
    private static final int SHIELD_LOWER_GUARD = 1;
    private static final double BLOCK_ARC_SLACK = 0.14;
    private static final float DEFAULT_BLOCK_ARC = 90.0f;
    private static final long ML_HOLD_MIN_MS = 65L;
    private static final long ML_HOLD_MAX_MS = 135L;
    private static final long COMBO_WINDOW_MS = 1650L;
    private static final int COMBO_CRIT_WAIT = 2;
    private static final int APPROACH_LOOKAHEAD = 6;
    private static final double APPROACH_AIM_COS = 0.25;
    private static final float SMASH_PIERCE_DAMAGE = 12.0f;
    private static final int HURT_LOCK_TICKS = 1;
    private static final int MOTION_LATCH = 6;
    private static final int MOTION_ARM = 2;
    private static final int SILENT_SWAP_MAX_TICKS = 6;
    private static final float REACH_SAFETY = 0.01f;
    private static final double HITBOX_MARGIN = 0.09;

    final Pressing clickScheduler = new Pressing();
    final StopWatch attackTimer = new StopWatch();
    final StopWatch shieldBreakCooldown = new StopWatch();
    final SprintResetController sprintController = new SprintResetController();
    final CritSolver critSolver = new CritSolver();

    int comboHits;
    long lastComboHitMs;
    long lastSelfHurtMs;
    LivingEntity comboTarget;
    boolean smashPierceUsed;
    boolean smashUsedInFall;
    float lastSmashFallDistance;
    int escapeLatch;
    int retreatLatch;
    int motionTick = Integer.MIN_VALUE;
    LivingEntity motionTarget;
    int floorSerial = Integer.MIN_VALUE;
    float floorJitter;

    int count;
    int ticksOnBlock;
    int airborneTicks;
    int recritGraceTicks;
    int shieldBreakSlotRestore = -1;
    int shieldBreakRestoreTicks;
    int shieldBreakFollowUpTicks;
    int shieldBreakFollowUpDelay;
    int shieldBreakFollowUpSlot = -1;
    int shieldBreakFollowUpOriginalSlot = -1;
    LivingEntity shieldBreakFollowUpTarget;
    int silentMaceRestoreSlot = -1;
    int silentMaceRestoreTicks;
    boolean pearlPauseActive;
    long pearlPauseEndTime;
    long mlHoldStartMs;
    long mlHoldTargetMs;
    long lastBlockingMs;
    LivingEntity blockingTarget;
    int silentSwapAgeTicks;
    int shieldLowerTicks;
    int shieldLowerGuardTicks;
    int internalTick;
    int lastAttackTick = Integer.MIN_VALUE;
    int silentSwapTick = Integer.MIN_VALUE;
    int shieldRestoreTick = Integer.MIN_VALUE;
    long lastSuccessAttackMs;
    LivingEntity hurtTrackedTarget;
    int lastObservedTargetHurtTime;
    float lastObservedTargetTotalHp;
    boolean externalLowDamageHurt;
    int lastAttackedTargetId = Integer.MIN_VALUE;
    int targetHurtTrackedTick = Integer.MIN_VALUE;

    public boolean shouldBlockRightClickInCombat() {
        if (mc.player == null) return false;
        return shieldLowerTicks > 0 || shieldLowerGuardTicks > 0 || lastAttackTick == internalTick
                || axelotol.modules.impl.combat.CombatLock.didMeleeAttackThisTick();
    }

    private void pollPendingRestores() {
        tickShieldBreakRestore();
        tickSilentMaceRestore();
    }

    void tick() {
        critSolver.invalidate();
        if (mc.player != null) {
            long now = System.currentTimeMillis();
            if (mc.player.hurtTime > 0) {
                lastSelfHurtMs = now;
            }
            boolean onGround = mc.player.isOnGround();
            boolean allowGraceArm = critSolver.isNatural()
                    && (isJumpPressed() || recritGraceTicks > 0 || (mc.player.hurtTime == 0 && !isDebuffed()));
            recritGraceTicks = RecritGate.updateGraceTicks(
                    onGround,
                    allowGraceArm,
                    recritGraceTicks,
                    airborneTicks
            );
            if (onGround && isDebuffed() && !isJumpPressed() && mc.player.hurtTime > 0) {
                recritGraceTicks = 0;
            }
            if (onGround) {
                ticksOnBlock++;
                airborneTicks = 0;
                smashPierceUsed = false;
                smashUsedInFall = false;
                lastSmashFallDistance = 0f;
            } else {
                ticksOnBlock = 0;
                airborneTicks++;
                if (isInWater() || mc.player.isGliding() || mc.player.getVelocity().y > 0.12 || mc.player.fallDistance < 1.0f) {
                    smashUsedInFall = false;
                    lastSmashFallDistance = 0f;
                } else if (smashUsedInFall && mc.player.fallDistance >= lastSmashFallDistance + 3.0f && attackTimer.finished(420L)) {
                    smashUsedInFall = false;
                }
            }
        }

        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            clickScheduler.setTpsSyncEnabled(aura.isTpsSync());
            clickScheduler.setSpeedMode(aura.getEffectiveAttackSpeed());
        } else {
            clickScheduler.setTpsSyncEnabled(false);
            clickScheduler.setSpeedMode("Адаптивная");
        }
        clickScheduler.setCritMode(areCriticalHitsRequired() && !critSolver.cannotCritEvenFalling()
                && !isHoldingMace() && !isMaceShieldFollowUpReady() && !isArmedMaceSwapWindow());

        sprintController.setAttackCycleTicks(resolveAttackCycleTicks());
        sprintController.tick(shouldHoldSprintSuppressedForCrit(), isGroundJumpStarting());
        prearmSprintReset();
        tickShieldBreakRestore();
        tickShieldBreakFollowUp();
        tickSilentMaceRestore();
        tickPearlPause();
        tickShieldLower();
        internalTick++;
    }

    private int resolveAttackCycleTicks() {
        if (mc.player == null) return 12;
        kkkkk aura = kkkkk.getInstance();
        float cooldown = clickScheduler.cooldownTicksOf(mc.player.getMainHandStack());
        return Math.round(cooldown * resolveCooldownThreshold(aura == null ? null : aura.getCachedConfig()));
    }

    private void tickShieldLower() {
        if (shieldLowerTicks > 0) shieldLowerTicks--;
        if (shieldLowerGuardTicks > 0) shieldLowerGuardTicks--;
    }

    private void prearmSprintReset() {
        if (mc.player == null) return;
        if (shouldWaitForEating() || shouldWaitForInventory() || pearlPauseActive) return;

        kkkkk aura = kkkkk.getInstance();
        TriggerBot trigger = TriggerBot.getInstance();
        StrikerConstructor.AttackPerpetratorConfigurable config = null;
        boolean crits = false;
        if (aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            config = aura.getCachedConfig();
            crits = isAuraCritsEnabled() || (!mc.player.isOnGround() && isJumpPressed());
        } else if (trigger != null && trigger.isState() && trigger.target != null && trigger.target.isAlive()) {
            config = trigger.getConfig();
            crits = trigger.isOnlyCrits() || (!mc.player.isOnGround() && isJumpPressed());
        }
        if (config == null || config.getTarget() == null || !shouldResetSprintForCrit(crits)) return;
        if (!shouldBreakShield(config) && !canPierceHurtLock(config) && isTargetHurtLocked(config) && config.getTarget().hurtTime > 2) {
            return;
        }
        if (!isMaceCritWindow() && !isCritCooldownSoon(3) && !clickScheduler.isCooldownComplete(3)) return;

        boolean triggerOwned = trigger != null && trigger.isState()
                && (aura == null || !aura.isState())
                && trigger.target != null && trigger.target.isAlive();
        if (!isTargetClosing(config)) return;
        if (triggerOwned ? !hasTriggerApproachAim(config) : !hasApproachAim(config)) return;

        sprintController.prearm(
                getSprintResetMode(),
                allowForwardTapFor(isForwardTapSettingEnabled()),
                isCritStrikeImminent()
        );
    }

    private boolean isGroundJumpStarting() {
        return mc.player != null && mc.player.isOnGround() && isJumpPressed();
    }

    private boolean isCritCooldownSoon(int ticks) {
        if (mc.player == null) return false;
        float threshold = requiresFullCharge() ? Pressing.FULL_CHARGE_FLOOR : Pressing.CRIT_CHARGE_FLOOR;
        return clickScheduler.isAttackProgressAtLeast(threshold, ticks);
    }

    private boolean isForwardTapSettingEnabled() {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            return aura.isNeuroMode() || aura.isStopMovement();
        }
        TriggerBot trigger = TriggerBot.getInstance();
        return trigger != null && trigger.isState() && trigger.getStopMovement().isValue();
    }

    private boolean allowForwardTapFor(boolean modeSettingAllows) {
        return getSprintResetMode() != SprintResetController.Mode.PACKET
                && canUseForwardTap()
                && modeSettingAllows;
    }

    private boolean shouldHoldSprintSuppressedForCrit() {
        if (mc.player == null || shouldWaitForEating() || shouldWaitForInventory() || pearlPauseActive) {
            return false;
        }
        kkkkk aura = kkkkk.getInstance();
        TriggerBot trigger = TriggerBot.getInstance();
        StrikerConstructor.AttackPerpetratorConfigurable config = null;
        boolean crits = false;
        if (aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive()) {
            config = aura.getCachedConfig();
            crits = isAuraCritsEnabled() || (!mc.player.isOnGround() && isJumpPressed());
        } else if (trigger != null && trigger.isState() && trigger.target != null && trigger.target.isAlive()) {
            config = trigger.getConfig();
            crits = trigger.isOnlyCrits() || (!mc.player.isOnGround() && isJumpPressed());
        }
        if (config == null || config.getTarget() == null) return false;
        if (!shouldBreakShield(config) && !canPierceHurtLock(config) && isTargetHurtLocked(config) && config.getTarget().hurtTime > 2) {
            return false;
        }
        if (!shouldResetSprintForCrit(crits)) return false;
        if (!isCritCooldownSoon(3)) return false;
        return isTargetClosing(config);
    }

    private boolean isTargetClosing(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        if (isTargetAttackable(config)) return true;
        double gap = getDistance(config.getTarget()) - config.getMaximumRange();
        if (gap <= 0.32) return true;
        Vec3d delta = config.getTarget().getEntityPos().subtract(mc.player.getEntityPos());
        if (delta.lengthSquared() < 1.0E-4) return true;
        Vec3d targetVel = config.getTarget().getEntityPos().subtract(config.getTarget().getLerpedPos(0f));
        double closing = mc.player.getVelocity().subtract(targetVel).dotProduct(delta.normalize());
        return closing > 0.015 && gap <= closing * 3;
    }

    private boolean hasApproachAim(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (hasAttackAim(config)) return true;
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && getDistance(config.getTarget()) <= config.getMaximumRange() + 0.9f) {
            return true;
        }
        Angle sent = AngleConnection.INSTANCE.getServerAngle();
        if (sent == null) sent = AngleConnection.INSTANCE.getCurrentAngle();
        if (sent == null) return false;
        Vec3d toTarget = config.getTarget().getBoundingBox().getCenter().subtract(mc.player.getEyePos());
        if (toTarget.lengthSquared() < 1.0E-6) return true;
        return sent.toVector().dotProduct(toTarget.normalize()) >= APPROACH_AIM_COS;
    }

    private boolean isCritStrikeImminent() {
        return sprintController.serverSeesSprint()
                && (critSolver.isCritPositionNow()
                || willBeCritInTicks(1)
                || willBeCritInTicks(2)
                || (getSprintResetMode() != SprintResetController.Mode.PACKET && willBeCritInTicks(3)));
    }

    private boolean isMaceCritWindow() {
        if (mc.player == null) return false;
        if (!isHoldingMace() && !isMaceShieldFollowUpReady() && !isArmedMaceSwapWindow()) return false;
        return critSolver.isCritPositionNow() || willBeCritInTicks(1) || isSmashDamageReady();
    }

    void onUsingItem(UsingItemEvent e) {
        if (e.getType() != EventType.START || shieldLowerTicks <= 0 || mc.player == null) return;
        if (pearlPauseActive || mc.player.getMainHandStack().isOf(Items.ENDER_PEARL)) return;
        if (mc.player.getMainHandStack().getItem() == Items.SHIELD
                || mc.player.getOffHandStack().getItem() == Items.SHIELD) {
            e.cancel();
        }
    }

    void onPacket(PacketEvent e) {
        Packet<?> packet = e.getPacket();
        if (packet instanceof HandSwingC2SPacket) {
            clickScheduler.recalculate();
        } else if (packet instanceof UpdateSelectedSlotC2SPacket) {
            clickScheduler.invalidateFloor();
        }
    }

    public void resetPendingState() {
        sprintController.cancelAndRestore();
        shieldBreakFollowUpTarget = null;
        shieldBreakSlotRestore = -1;
        shieldBreakRestoreTicks = 0;
        shieldBreakFollowUpTicks = 0;
        shieldBreakFollowUpDelay = 0;
        shieldBreakFollowUpSlot = -1;
        shieldBreakFollowUpOriginalSlot = -1;
        finalizeSilentMaceRestore();
        mlHoldStartMs = 0L;
        mlHoldTargetMs = 0L;
        clickScheduler.clearRequiredProgress();
        pearlPauseActive = false;
        pearlPauseEndTime = 0L;
        count = 0;
        ticksOnBlock = 0;
        airborneTicks = 0;
        recritGraceTicks = 0;
        smashPierceUsed = false;
        smashUsedInFall = false;
        lastSmashFallDistance = 0f;
        shieldLowerTicks = 0;
        shieldLowerGuardTicks = 0;
        lastAttackTick = Integer.MIN_VALUE;
        silentSwapTick = Integer.MIN_VALUE;
        shieldRestoreTick = Integer.MIN_VALUE;
        hurtTrackedTarget = null;
        lastObservedTargetHurtTime = 0;
        lastObservedTargetTotalHp = 0f;
        externalLowDamageHurt = false;
        lastAttackedTargetId = Integer.MIN_VALUE;
        targetHurtTrackedTick = Integer.MIN_VALUE;
    }

    public void discardSprintState() {
        sprintController.reset();
    }

    private boolean isHoldingMace() {
        if (silentMaceRestoreSlot >= 0 || shieldBreakSlotRestore >= 0) return false;
        return clickScheduler.isHoldingMace();
    }

    private boolean isPlayerEating() {
        if (mc.player == null || !mc.player.isUsingItem()) return false;
        ItemStack activeItem = mc.player.getActiveItem();
        if (activeItem.isEmpty()) return false;
        UseAction useAction = activeItem.getUseAction();
        return useAction == UseAction.EAT || useAction == UseAction.DRINK;
    }

    private boolean shouldWaitForEating() {
        var apple = axelotol.modules.impl.combat.AutoGApple.getInstance();
        if (apple != null && apple.isState() && apple.isEating()) return true;
        if (shouldWaitForInventory()) return true;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && aura.options.isSelected("Не бить если ешь") && isPlayerEating()) {
            return true;
        }
        TriggerBot tb = TriggerBot.getInstance();
        return tb != null && tb.isState() && tb.attackSetting.isSelected("Не бить если ешь") && isPlayerEating();
    }

    private boolean shouldWaitForInventory() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && aura.isNoHitInInventory() && mc.currentScreen != null;
    }

    private boolean isInWater() {
        return critSolver.isInWater();
    }

    public boolean cannotCritDueToEnvironment() {
        return critSolver.cannotCritHere();
    }

    private boolean isReadyForCriticalHit() {
        return critSolver.isCritPositionNow();
    }

    private boolean isMaceShieldFollowUpReady() {
        return mc.player != null && !mc.player.isGliding() && shieldBreakFollowUpTicks > 0
                && shieldBreakFollowUpTarget != null && shieldBreakFollowUpTarget.isAlive()
                && shieldBreakFollowUpSlot >= 0
                && mc.player.getInventory().getStack(shieldBreakFollowUpSlot).isOf(Items.MACE);
    }

    private void clearShieldBreakFollowUp() {
        shieldBreakFollowUpTarget = null;
        shieldBreakFollowUpTicks = 0;
        shieldBreakFollowUpDelay = 0;
        shieldBreakFollowUpSlot = -1;
        shieldBreakFollowUpOriginalSlot = -1;
    }

    private boolean willBeCritInTicks(int ticks) {
        return critSolver.willBeCritIn(ticks);
    }

    private boolean isKnockbackHurtRecently() {
        return mc.player != null
                && (mc.player.hurtTime > 0 || System.currentTimeMillis() - lastSelfHurtMs <= 450L);
    }

    private boolean isAuraControlling() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && kkkkk.target != null && kkkkk.target.isAlive();
    }

    private boolean isSmartCritsAllowedNow() {
        if (isAuraControlling()) {
            kkkkk aura = kkkkk.getInstance();
            return !aura.getCheckCrit().isValue() || aura.isSmartCrits();
        }
        TriggerBot trigger = TriggerBot.getInstance();
        if (trigger != null && trigger.isState()) {
            return !trigger.isOnlyCrits() || trigger.isSmartCrits();
        }
        kkkkk aura = kkkkk.getInstance();
        return aura == null || !aura.isState() || !aura.getCheckCrit().isValue() || aura.isSmartCrits();
    }

    private boolean isKnockbackCounterAllowed() {
        if (mc.player == null) return false;
        if (RecritGate.canKnockbackCounterHit(
                !mc.player.isOnGround(),
                isJumpPressed(),
                isKnockbackHurtRecently(),
                isSmartCritsAllowedNow(),
                critSolver.isCritPositionNow(),
                critSolver.canRecoverFall(),
                critSolver.ticksUntilCrit()
        )) {
            return true;
        }
        return !mc.player.isOnGround() && isDebuffed() && isKnockbackHurtRecently()
                && isSmartCritsAllowedNow() && !critSolver.isCritPositionNow()
                && !willBeCritInTicks(1) && clickScheduler.attackProgress() >= Pressing.CRIT_CHARGE_FLOOR;
    }

    private boolean shouldResetSprintForCrit(boolean criticalsEnabled) {
        if (mc.player == null || !criticalsEnabled || isPlayerEating()) return false;
        if (kkkkk.target != null && kkkkk.target.isGliding()) return false;
        if (critSolver.cannotCritEvenFalling() && !willBeCritInTicks(1) && !willBeCritInTicks(2)) return false;
        if (isArmedMaceSwapWindow() || isMaceShieldFollowUpReady()) return false;
        if (isHoldingMace() && isSmashDamageReady()) return false;
        if (isKnockbackCounterAllowed()) return false;
        if (isReadyForCriticalHit() || willBeCritInTicks(1)) {
            return true;
        }
        if (getSprintResetMode() != SprintResetController.Mode.PACKET
                && willBeCritInTicks(2) && isCritCooldownSoon(2)) {
            return true;
        }
        return !mc.player.isOnGround() && !critSolver.isRisingPhase()
                && critSolver.ticksUntilCrit() >= 0 && critSolver.ticksUntilCrit() <= 1;
    }

    private boolean isAuraCritsEnabled() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && aura.getCheckCrit().isValue();
    }

    private String getSprintResetModeName() {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) return aura.getResetSprintMode().getSelected();
        TriggerBot tb = TriggerBot.getInstance();
        if (tb != null && tb.isState()) return tb.getResetSprintMode().getSelected();
        return "Легитный";
    }

    private SprintResetController.Mode getSprintResetMode() {
        return SprintResetController.Mode.fromSetting(getSprintResetModeName());
    }

    private boolean canUseForwardTap() {
        if (mc.player == null || !critSolver.isNatural()) return false;
        if (mc.player.horizontalCollision || mc.player.hasStatusEffect(StatusEffects.SLOWNESS)) return false;
        return mc.player.getVelocity().horizontalLengthSquared() > 0.0036
                && mc.player.input != null
                && mc.player.input.playerInput != null
                && mc.player.input.playerInput.forward()
                && !mc.player.input.playerInput.backward();
    }

    public int getComboHits() {
        if (System.currentTimeMillis() - lastComboHitMs > COMBO_WINDOW_MS) {
            comboHits = 0;
            comboTarget = null;
        }
        return comboHits;
    }

    private void noteComboHit(LivingEntity target) {
        long now = System.currentTimeMillis();
        boolean chained = target != null && target == comboTarget && now - lastComboHitMs <= COMBO_WINDOW_MS;
        comboHits = chained ? Math.min(99, comboHits + 1) : 1;
        comboTarget = target;
        lastComboHitMs = now;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null) aura.noteCombatHit(target);
    }

    public boolean isComboModeActive() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && aura.isComboModeEnabled();
    }

    public boolean canBreakShieldWithAxe() {
        kkkkk aura = kkkkk.getInstance();
        if (aura == null || !aura.isState() || !aura.getShieldBreak().isValue()) return false;
        return clickScheduler.isHoldingAxe() || clickScheduler.findBestAxeInHotbar() >= 0;
    }

    public boolean shouldBypassShieldWithMovement(LivingEntity target) {
        if (mc.player == null || target == null || !target.isAlive()) return false;
        if (!isShieldRaised(target)) return false;
        return !canBreakShieldWithAxe();
    }

    public boolean isInsideBlockArcPublic(LivingEntity target) {
        return target != null && isInsideBlockArc(target);
    }

    private boolean isArmedMaceSwapWindow() {
        if (mc.player == null || isInWater() || mc.player.isOnGround() || mc.player.isGliding()) return false;
        if (smashUsedInFall || mc.player.fallDistance <= VANILLA_SMASH_FALL) return false;

        kkkkk aura = kkkkk.getInstance();
        TriggerBot tb = TriggerBot.getInstance();
        boolean allowMace = (aura != null && aura.isState() && aura.getMaceAttribute().isValue())
                || (tb != null && tb.isState() && tb.getMaceAttribute().isValue());
        if (!allowMace) return false;

        int maceSlot = clickScheduler.findMaceInHotbar();
        if (maceSlot < 0) return false;
        float effFall = (float) mc.player.fallDistance;
        int baseSlot = resolveSwapBaselineSlot();
        if (baseSlot < 0) baseSlot = mc.player.getInventory().getSelectedSlot();
        return maceOutperforms(maceSlot, baseSlot, effFall);
    }

    private boolean willSmashNextTick() {
        if (mc.player == null || isInWater() || mc.player.isOnGround() || mc.player.isGliding() || smashUsedInFall) return false;
        if (mc.player.fallDistance > VANILLA_SMASH_FALL) return true;
        if (mc.player.getVelocity().y > SMASH_MIN_DESCENT) return false;
        float nextFall = (float) (mc.player.fallDistance - mc.player.getVelocity().y);
        return nextFall > VANILLA_SMASH_FALL + 0.04f && distanceToGround() > 0.14;
    }

    private float effectiveSmashFall(ItemStack maceStack) {
        if (mc.player == null || mc.player.isOnGround() || mc.player.isGliding() || isInWater()) return 0f;
        return (float) mc.player.fallDistance;
    }

    private boolean isLandingNextTick() {
        if (mc.player == null || mc.player.isOnGround()) return false;
        double vy = mc.player.getVelocity().y;
        if (vy >= 0.0) return false;
        return distanceToGround() <= (-vy) * 1.18 + 0.06;
    }

    private boolean isDebuffed() {
        if (mc.player == null) return false;
        return mc.player.hasStatusEffect(StatusEffects.SLOWNESS)
                || mc.player.hasStatusEffect(StatusEffects.WEAKNESS)
                || mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                || mc.player.hasStatusEffect(StatusEffects.MINING_FATIGUE)
                || mc.player.hasStatusEffect(StatusEffects.NAUSEA)
                || mc.player.hasStatusEffect(StatusEffects.POISON)
                || mc.player.hasStatusEffect(StatusEffects.WITHER)
                || mc.player.isOnFire();
    }

    private void updateTargetHurtTracker(LivingEntity target) {
        if (targetHurtTrackedTick == internalTick && hurtTrackedTarget == target) return;
        int ht = target.hurtTime;
        float totalHp = target.getHealth() + target.getAbsorptionAmount();
        if (hurtTrackedTarget != target) {
            hurtTrackedTarget = target;
            lastObservedTargetHurtTime = ht;
            lastObservedTargetTotalHp = totalHp;
            externalLowDamageHurt = false;
            targetHurtTrackedTick = internalTick;
            return;
        }
        float hpDrop = lastObservedTargetTotalHp - totalHp;
        if (ht <= HURT_LOCK_TICKS || hpDrop >= 2.2f) {
            externalLowDamageHurt = false;
        }
        boolean recentOwnHit = target.getId() == lastAttackedTargetId && internalTick - lastAttackTick <= 4;
        if (RecritGate.isLowDamageHurtSpike(ht, lastObservedTargetHurtTime, totalHp, lastObservedTargetTotalHp, recentOwnHit)) {
            externalLowDamageHurt = true;
        }
        lastObservedTargetHurtTime = ht;
        lastObservedTargetTotalHp = totalHp;
        targetHurtTrackedTick = internalTick;
    }

    private boolean isTargetHurtLocked(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (config == null || config.getTarget() == null) return false;
        LivingEntity target = config.getTarget();
        if (target.isGliding()) return false;
        updateTargetHurtTracker(target);
        int ht = target.hurtTime;
        boolean landingCrit = !isHoldingMace() && !isArmedMaceSwapWindow()
                && critSolver.isCritPositionNow() && isLandingNextTick();
        return !RecritGate.shouldAllowThroughHurtLock(
                ht,
                HURT_LOCK_TICKS,
                externalLowDamageHurt,
                clickScheduler.attackProgress(),
                isAttackUrgent(config),
                isTargetLeavingRange(config),
                isComboModeActive() || isDebuffed(),
                landingCrit
        );
    }

    private boolean canPierceHurtLock(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null || smashPierceUsed) return false;
        if (isMaceShieldFollowUpReady()) return true;
        if (!isSmashDamageReady() && !isArmedMaceSwapWindow()) return false;
        ItemStack mace = getMaceStack();
        float fall = effectiveSmashFall(mace);
        return !mace.isEmpty() && calculateWeaponDamage(mace, fall) >= SMASH_PIERCE_DAMAGE;
    }

    private boolean isJumpPressed() {
        boolean inputJump = mc.player != null && mc.player.input != null && mc.player.input.playerInput != null
                && mc.player.input.playerInput.jump();
        boolean liveJump = mc.options != null && mc.options.jumpKey.isPressed();
        return RecritGate.resolveJumpPressed(mc.currentScreen == null, liveJump, inputJump);
    }

    private boolean isJumpCritIntended() {
        if (mc.player == null) return false;
        axelotol.modules.impl.combat.Criticals crits = axelotol.modules.impl.combat.Criticals.getInstance();
        boolean externalCrit = crits != null && crits.isState() && crits.isBuildingCrit();
        return RecritGate.isJumpCritIntended(
                mc.player.isOnGround(),
                isJumpPressed(),
                recritGraceTicks,
                externalCrit,
                critSolver.cannotCritEvenFalling()
        );
    }

    private boolean isSmartGroundCritAllowed() {
        if (mc.player == null || !mc.player.isOnGround()) return false;
        if (isJumpCritIntended() && !(isDebuffed() && !isJumpPressed() && clickScheduler.lastClickPassed() >= 450L)) {
            return false;
        }
        if (isAuraControlling()) {
            kkkkk aura = kkkkk.getInstance();
            return aura.isSmartCrits();
        }
        TriggerBot trigger = TriggerBot.getInstance();
        if (trigger != null && trigger.isState()) {
            return trigger.isSmartCrits();
        }
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && aura.isSmartCrits();
    }

    private boolean isTargetAirborneForCombo(LivingEntity target) {
        if (mc.player == null || target == null) return false;
        if (!target.isOnGround() && target.getY() - mc.player.getY() >= -0.15) return true;
        return target.getY() - mc.player.getY() >= 0.22;
    }

    private boolean isComboUrgent(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (config == null || config.getTarget() == null || mc.player == null) return false;
        LivingEntity target = config.getTarget();
        if (target.hurtTime > HURT_LOCK_TICKS) return false;
        if (areCriticalHitsRequired() || isJumpCritIntended() || !mc.player.isOnGround()) {
            if (critSolver.cannotCritEvenFalling()) return mc.player.isOnGround();
            if (critSolver.isRisingPhase()) return false;
            return critSolver.isCritPositionNow();
        }
        if (critSolver.isCritPositionNow() && isLandingNextTick()) return true;
        if (isSmartGroundCritAllowed()) return true;

        boolean comboJuggle = isComboModeActive()
                && (getComboHits() >= 1 || System.currentTimeMillis() - lastSelfHurtMs > 600L)
                && isTargetAirborneForCombo(target)
                && target.hurtTime <= 1
                && clickScheduler.attackProgress() >= Pressing.CRIT_CHARGE_FLOOR
                && !willBeCritInTicks(1);
        if (comboJuggle) return true;

        if (!isComboChase(config) || isCritImminent()) return false;
        return mc.player.isOnGround() || critSolver.isCritPositionNow() || isTargetEscaping(config);
    }

    private boolean isCritImminent() {
        if (!areCriticalHitsRequired() || critSolver.cannotCritEvenFalling() || critSolver.isCritPositionNow()) {
            return false;
        }
        int ticks = critSolver.ticksUntilCrit();
        return ticks > 0 && ticks <= COMBO_CRIT_WAIT;
    }

    private boolean isComboChase(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (config == null || config.getTarget() == null || mc.player == null) return false;
        if (getComboHits() <= 0 || comboTarget != config.getTarget()) return false;
        return !config.getTarget().isOnGround() || config.getTarget().hurtTime > 0 || isTargetEscaping(config);
    }

    private boolean isFullChargeComboReady(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        LivingEntity target = config.getTarget();
        if (target.hurtTime > HURT_LOCK_TICKS) return false;
        if (areCriticalHitsRequired() || isJumpCritIntended() || !mc.player.isOnGround()) {
            return !critSolver.cannotCritEvenFalling() && critSolver.isCritPositionNow();
        }
        if (isSmartGroundCritAllowed() && isPrimaryCooldownReady(config)) return true;
        if (clickScheduler.attackProgress() < Pressing.FULL_CHARGE_FLOOR) return false;

        boolean smartCrits = isSmartCritsAllowedNow();
        if (isComboModeActive() && isTargetAirborneForCombo(target) && !willBeCritInTicks(1) && !critSolver.isCritPositionNow() && smartCrits) {
            return true;
        }
        if (!mc.player.isOnGround() || !smartCrits) return false;
        return critSolver.ticksUntilCrit() < 0;
    }

    private boolean isPrimaryCooldownReady(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null) return false;
        if (isMaceShieldFollowUpReady()) {
            clickScheduler.clearRequiredProgress();
            if (!mc.player.isOnGround() || isSmashDamageReady()) return true;
            return clickScheduler.attackProgress() >= 0.35f || shieldBreakFollowUpTicks <= 5;
        }
        if (isArmedMaceSwapWindow()) {
            clickScheduler.clearRequiredProgress();
            if (isLandingNextTick() || isTargetLeavingRange(config) || mc.player.fallDistance >= 2.2f) {
                return true;
            }
            float minCharge = 0.35f;
            return clickScheduler.attackProgress() >= minCharge
                    && clickScheduler.isServerChargeReady(minCharge);
        }
        if (isHoldingMace()) {
            clickScheduler.clearRequiredProgress();
            if (isSmashDamageReady()) return true;
            return clickScheduler.attackProgress() >= 0.88f;
        }
        float required = resolveCooldownThreshold(config);
        clickScheduler.setRequiredProgress(required);
        float progress = requiresFullCharge() ? clickScheduler.trueProgress() : clickScheduler.attackProgress();
        if (!requiresFullCharge() && critSolver.isCritPositionNow() && isLandingNextTick() && progress >= Pressing.CRIT_CHARGE_FLOOR) {
            return true;
        }
        return progress >= required && clickScheduler.isServerChargeReady(required);
    }

    private boolean requiresFullCharge() {
        kkkkk aura = kkkkk.getInstance();
        var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
        return aura != null && aura.isState() && ("Полный урон".equals(aura.getEffectiveAttackSpeed())
                || criticals != null && criticals.isState());
    }

    private float resolveCooldownThreshold(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (requiresFullCharge()) return 1.0f;
        kkkkk aura = kkkkk.getInstance();
        String speedMode = aura != null && aura.isState() ? aura.getEffectiveAttackSpeed() : "Адаптивная";
        boolean crits = !critSolver.cannotCritEvenFalling()
                && (areCriticalHitsRequired() || isJumpCritIntended() || (mc.player != null && !mc.player.isOnGround()));
        boolean leaving = isTargetLeavingRange(config);
        boolean escaping = isTargetEscaping(config);
        boolean retreating = isTargetRetreating(config);
        boolean fast = "Ускоренная".equals(speedMode) || isNeuroFast(aura);

        float required = switch (speedMode) {
            case "Полный урон" -> 1.0f;
            case "Ускоренная" -> crits ? Pressing.CRIT_CHARGE_FLOOR : 0.885f;
            case "Стандартная" -> crits ? Pressing.CRIT_CHARGE_FLOOR : 0.912f;
            default -> {
                if (crits) yield Pressing.CRIT_CHARGE_FLOOR;
                if (retreating) yield 0.895f;
                yield leaving ? 0.905f : 0.912f;
            }
        };

        if (!crits && !"Полный урон".equals(speedMode)) {
            required -= clickScheduler.humanizationSlack();
        }
        float recorded = recordedChargeFloor(aura, fast);
        if (recorded > 0f && !leaving) {
            float capped = Math.min(recorded, 0.915f);
            required = crits ? Math.max(Pressing.CRIT_CHARGE_FLOOR, capped)
                    : MathHelper.clamp(capped, 0.87f, 0.915f);
        }

        if (crits) {
            required = Math.max(required, Pressing.CRIT_CHARGE_FLOOR);
        }
        if (critSolver.isCritPositionNow()) {
            return Pressing.CRIT_CHARGE_FLOOR;
        }
        if (checkElytraMode(config)) {
            if (config != null && config.getTarget() != null && config.getTarget().isGliding() && !critSolver.isCritPositionNow()) {
                return leaving ? 0.62f : 0.76f;
            }
            if (!crits) {
                required = Math.min(required, leaving ? 0.82f : 0.86f);
            }
        }
        if (isComboModeActive() && !crits && config != null && config.getTarget() != null
                && (leaving || escaping || retreating || isTargetAirborneForCombo(config.getTarget()))) {
            required = Math.min(required, 0.885f);
        }
        if (isDebuffed() && !crits) {
            required = Math.min(required, 0.90f);
        }
        return Math.min(1.0f, Math.max(0.82f, required));
    }

    private boolean isTargetRetreating(StrikerConstructor.AttackPerpetratorConfigurable config) {
        refreshMotion(config);
        return retreatLatch >= MOTION_ARM;
    }

    private void refreshMotion(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) {
            escapeLatch = 0;
            retreatLatch = 0;
            motionTarget = null;
            return;
        }
        if (motionTarget != config.getTarget()) {
            motionTarget = config.getTarget();
            escapeLatch = 0;
            retreatLatch = 0;
        }
        if (motionTick == mc.player.age) return;
        motionTick = mc.player.age;
        escapeLatch = MathHelper.clamp(escapeLatch + (rawEscaping(config) ? 2 : -1), 0, MOTION_LATCH);
        retreatLatch = MathHelper.clamp(retreatLatch + (rawRetreating(config) ? 2 : -1), 0, MOTION_LATCH);
    }

    private boolean rawRetreating(StrikerConstructor.AttackPerpetratorConfigurable config) {
        Vec3d toTarget = config.getTarget().getEntityPos().subtract(mc.player.getEntityPos());
        if (toTarget.lengthSquared() < 0.01) return false;
        Vec3d targetVel = config.getTarget().getEntityPos().subtract(config.getTarget().getLerpedPos(0f));
        Vec3d relative = targetVel.subtract(mc.player.getVelocity());
        return relative.dotProduct(toTarget.normalize()) > 0.075;
    }

    private boolean rawEscaping(StrikerConstructor.AttackPerpetratorConfigurable config) {
        Vec3d delta = config.getTarget().getEntityPos().subtract(mc.player.getEntityPos());
        if (delta.lengthSquared() <= 1.0E-4) return false;
        Vec3d targetVel = config.getTarget().getEntityPos().subtract(config.getTarget().getLerpedPos(0f));
        Vec3d relative = targetVel.subtract(mc.player.getVelocity());
        return relative.dotProduct(delta.normalize()) > 0.05;
    }

    private boolean isNeuroFast(kkkkk aura) {
        return aura != null && aura.isState() && aura.isAdaptiveBoostActive();
    }

    private float recordedTargetDelayTicks(kkkkk aura, boolean fast) {
        return 0f;
    }

    private float recordedChargeFloor(kkkkk aura, boolean fast) {
        return 0f;
    }

    private boolean areCriticalHitsRequired() {
        if (isAuraControlling()) {
            kkkkk aura = kkkkk.getInstance();
            return aura.getCheckCrit().isValue();
        }
        TriggerBot trigger = TriggerBot.getInstance();
        if (trigger != null && trigger.isState()) {
            return trigger.isOnlyCrits();
        }
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && aura.getCheckCrit().isValue();
    }

    public boolean isTargetLeavingRange(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        if (getDistance(config.getTarget()) >= config.getMaximumRange() - 0.28f) return true;
        return isTargetEscaping(config);
    }

    private boolean isTargetEscaping(StrikerConstructor.AttackPerpetratorConfigurable config) {
        refreshMotion(config);
        return escapeLatch >= MOTION_ARM;
    }

    private boolean canCritNow() {
        if (isMaceShieldFollowUpReady() || isArmedMaceSwapWindow()) return true;
        boolean wantsCrit = areCriticalHitsRequired() || (!mc.player.isOnGround() && isJumpCritIntended());
        if (!wantsCrit || critSolver.cannotCritEvenFalling()) return true;
        return isReadyForCriticalHit();
    }

    private boolean isCritGateSatisfied(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (config != null && config.getTarget() != null && config.getTarget().isGliding()) return true;
        boolean critsRequired = isAuraCritsEnabled();
        boolean jumping = isJumpCritIntended() || (mc.player != null && !mc.player.isOnGround());
        if ((!critsRequired && !jumping) || critSolver.cannotCritEvenFalling()) return true;
        return canCritNow()
                || isSmartGroundCritAllowed()
                || isKnockbackCounterAllowed()
                || isCritStarved()
                || isComboUrgent(config)
                || isFullChargeComboReady(config);
    }

    private boolean isCritWindowNow(boolean critsEnabled) {
        return critsEnabled && !critSolver.cannotCritEvenFalling() && critSolver.isCritPositionNow();
    }

    private boolean shouldHoldForFallingCrit(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (!areCriticalHitsRequired() || isMaceShieldFollowUpReady() || isHoldingMace() || isArmedMaceSwapWindow()) {
            return false;
        }
        if (mc.player == null || mc.player.isOnGround()) return false;
        if (critSolver.cannotCritEvenFalling() || critSolver.isCritPositionNow()) return false;
        if (config != null && config.getTarget() != null && getDistance(config.getTarget()) > config.getMaximumRange()) return false;
        if (critSolver.isRisingPhase()) return true;
        return critSolver.ticksUntilCrit() >= 0;
    }

    private boolean isCritReachable() {
        if (mc.player == null) return false;
        if (critSolver.isCritPositionNow()) return true;
        return critSolver.canRecoverFall() && critSolver.ticksUntilCrit() >= 0;
    }

    private boolean isCritStarved() {
        if (mc.player == null) return false;
        kkkkk aura = kkkkk.getInstance();
        TriggerBot trigger = TriggerBot.getInstance();
        boolean ownerActive = (aura != null && aura.isState()) || (trigger != null && trigger.isState());
        if (!ownerActive) return false;
        float cooldownMs = clickScheduler.cooldownTicksOf(mc.player.getMainHandStack()) * 50f;
        boolean smartCrits = isSmartCritsAllowedNow();
        boolean critsRequired = areCriticalHitsRequired();
        boolean cannotCrit = critSolver.cannotCritEvenFalling();
        boolean maceOrShield = isHoldingMace() || isMaceShieldFollowUpReady() || isArmedMaceSwapWindow();
        boolean chargeReady = clickScheduler.attackProgress() >= Pressing.FULL_CHARGE_FLOOR;
        if (RecritGate.canCritStarveBypass(
                critsRequired,
                cannotCrit,
                maceOrShield,
                isJumpCritIntended(),
                isCritReachable(),
                mc.player.isOnGround(),
                smartCrits,
                critSolver.isRisingPhase(),
                chargeReady,
                clickScheduler.lastClickPassed(),
                cooldownMs,
                CRIT_STARVE_EXTRA_MS
        )) {
            return true;
        }
        if (RecritGate.canStallStarveBypass(
                critsRequired,
                cannotCrit,
                maceOrShield,
                smartCrits,
                critSolver.isRisingPhase(),
                mc.player.isOnGround(),
                chargeReady,
                clickScheduler.lastClickPassed(),
                cooldownMs
        )) {
            return true;
        }
        return critsRequired && !cannotCrit && !maceOrShield
                && (isDebuffed() || isKnockbackHurtRecently()) && smartCrits
                && !critSolver.isCritPositionNow() && !willBeCritInTicks(1)
                && chargeReady && clickScheduler.lastClickPassed() >= cooldownMs + CRIT_STARVE_EXTRA_MS + 100L;
    }

    private boolean isAttackUrgent(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        if (isArmedMaceSwapWindow() && isLandingNextTick()) return true;
        kkkkk aura = kkkkk.getInstance();
        TriggerBot trigger = TriggerBot.getInstance();
        boolean ownerActive = (aura != null && aura.isState()) || (trigger != null && trigger.isState());
        if (!ownerActive) return false;
        if (isHoldingMace() || isMaceShieldFollowUpReady()) return false;
        if (mc.player.getAttackCooldownProgress(0f) < 1.0f) return false;
        return clickScheduler.lastClickPassed() >= URGENT_ATTACK_MS;
    }

    private boolean isTargetBlocking(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (config == null || config.getTarget() == null) return false;
        if (!isInsideBlockArc(config.getTarget())) {
            forgetBlockingTarget();
            return false;
        }
        boolean blocking = isShieldRaised(config.getTarget());
        long now = System.currentTimeMillis();
        if (blocking) {
            blockingTarget = config.getTarget();
            lastBlockingMs = now;
            return true;
        }
        return blockingTarget == config.getTarget() && now - lastBlockingMs <= BLOCKING_MEMORY_MS;
    }

    private void forgetBlockingTarget() {
        blockingTarget = null;
        lastBlockingMs = 0L;
    }

    private BlocksAttacksComponent blockComponentOf(LivingEntity target) {
        if (target == null || !target.isUsingItem()) return null;
        ItemStack active = target.getActiveItem();
        if (active.isEmpty()) return null;
        return active.get(DataComponentTypes.BLOCKS_ATTACKS);
    }

    private boolean isShieldRaised(LivingEntity target) {
        if (target.isBlocking()) return true;
        if (target.isUsingItem() && target.getActiveItem().isOf(Items.SHIELD)) {
            if (target.getItemUseTime() >= 1) return true;
            if (mc.player != null && !mc.player.isOnGround() && mc.player.fallDistance > 1.0f) return true;
        }
        BlocksAttacksComponent blocks = blockComponentOf(target);
        return blocks != null && target.getItemUseTime() + 1 >= blocks.getBlockDelayTicks();
    }

    private boolean isInsideBlockArc(LivingEntity target) {
        if (mc.player == null) return true;
        Vec3d toAttacker = mc.player.getEntityPos().subtract(target.getEntityPos());
        toAttacker = new Vec3d(toAttacker.x, 0.0, toAttacker.z);
        if (toAttacker.lengthSquared() < 1.0E-6) return true;
        Vec3d facing = target.getRotationVector(0.0f, target.getHeadYaw());
        double dot = MathHelper.clamp(toAttacker.normalize().dotProduct(facing), -1.0, 1.0);
        return Math.acos(dot) <= blockArcRadians(target) + BLOCK_ARC_SLACK;
    }

    private double blockArcRadians(LivingEntity target) {
        BlocksAttacksComponent blocks = blockComponentOf(target);
        float widest = 0f;
        if (blocks != null) {
            for (BlocksAttacksComponent.DamageReduction reduction : blocks.damageReductions()) {
                widest = Math.max(widest, reduction.horizontalBlockingAngle());
            }
        }
        if (widest <= 0f) widest = DEFAULT_BLOCK_ARC;
        return Math.toRadians(widest);
    }

    private long shieldBreakGapMs(boolean smashWindow) {
        return smashWindow ? SHIELD_BREAK_SMASH_MS : SHIELD_BREAK_IDLE_MS;
    }

    private boolean shouldBreakShield(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (isMaceShieldFollowUpReady() || lastAttackTick == internalTick) return false;
        kkkkk aura = kkkkk.getInstance();
        if (aura == null || !aura.isState()) return false;
        boolean smashWindow = aura.getMaceAttribute().isValue() && isMaceSmashScenario(aura);
        if (!aura.getShieldBreak().isValue() && !smashWindow) return false;
        if (!isTargetBlocking(config)) return false;
        if (!shieldBreakCooldown.finished(shieldBreakGapMs(smashWindow))) return false;
        return clickScheduler.isHoldingAxe() || clickScheduler.findBestAxeInHotbar() >= 0;
    }

    private int resolveSwapBaselineSlot() {
        if (shieldBreakSlotRestore >= 0) return shieldBreakSlotRestore;
        if (silentMaceRestoreSlot >= 0) return silentMaceRestoreSlot;
        return mc.player == null ? -1 : mc.player.getInventory().getSelectedSlot();
    }

    public int resolveBaselineSlot() {
        if (shieldBreakSlotRestore >= 0) return shieldBreakSlotRestore;
        if (silentMaceRestoreSlot >= 0) return silentMaceRestoreSlot;
        if (isMaceShieldFollowUpReady() && shieldBreakFollowUpOriginalSlot >= 0) return shieldBreakFollowUpOriginalSlot;
        return mc.player == null ? -1 : mc.player.getInventory().getSelectedSlot();
    }

    public boolean hasPendingSlotRestore() {
        return shieldBreakSlotRestore >= 0 || silentMaceRestoreSlot >= 0;
    }

    public boolean isMeleeActionImminent(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null || !config.getTarget().isAlive()) return false;
        if (shouldWaitForEating() || pearlPauseActive) return false;
        if (hasPendingSlotRestore() || isMaceShieldFollowUpReady()) return true;
        if (!isTargetAttackable(config) || !hasApproachAim(config)) return false;
        if (shouldBreakShield(config)) return true;
        if (isTargetHurtLocked(config) && !canPierceHurtLock(config)) return false;
        return canAttack(config, 1);
    }

    private void applySlotSwap(int slot, boolean packetSwap) {
        if (mc.player == null || slot < 0 || slot > 8) return;
        int currentSlot = mc.player.getInventory().getSelectedSlot();
        if (slot == currentSlot) return;
        mc.player.getInventory().setSelectedSlot(slot);
        if (mc.getNetworkHandler() != null) {
            PlayerInteractionHelper.silentSlot(slot);
        }
        clickScheduler.invalidateFloor();
    }

    private void finalizeSlotRestore(int slot, boolean packetSwap) {
        if (mc.player == null || slot < 0 || slot > 8) return;
        if (mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
            if (mc.getNetworkHandler() != null) {
                PlayerInteractionHelper.silentSlot(slot);
            }
            clickScheduler.invalidateFloor();
        }
        shieldBreakSlotRestore = -1;
        shieldBreakRestoreTicks = 0;
    }

    private void scheduleSlotRestore(int slot, boolean packetSwap) {
        if (mc.player == null || slot < 0 || slot > 8) return;
        if (packetSwap) {
            finalizeSlotRestore(slot, true);
            return;
        }
        shieldBreakSlotRestore = slot;
        shieldBreakRestoreTicks = 1;
        shieldRestoreTick = internalTick;
    }

    private int resolveShieldBreakFollowUpSlot(kkkkk aura, int originalSlot) {
        if (mc.player == null || mc.player.isGliding()) return -1;
        int maceSlot = clickScheduler.findMaceInHotbar();
        if (maceSlot >= 0 && !isInWater()) {
            if (!mc.player.isOnGround() && !mc.player.isGliding()) {
                boolean windBurst = hasWindBurst(mc.player.getInventory().getStack(maceSlot));
                float fall = Math.max((float) mc.player.fallDistance, predictedFallDistance(windBurst ? SMASH_LOOKAHEAD_WIND : SMASH_LOOKAHEAD));
                if (fall > VANILLA_SMASH_FALL
                        && (maceSlot == originalSlot || calculateWeaponDamage(mc.player.getInventory().getStack(maceSlot), fall)
                        > calculateWeaponDamage(mc.player.getInventory().getStack(originalSlot), fall))) {
                    return maceSlot;
                }
            }
            if (aura != null && aura.isState() && aura.getSmartShieldBreak().isValue() && aura.getMaceAttribute().isValue()) {
                return maceSlot;
            }
            TriggerBot tb = TriggerBot.getInstance();
            if (tb != null && tb.isState() && tb.getSmartShieldBreak().isValue() && tb.getMaceAttribute().isValue()) {
                return maceSlot;
            }
        }
        return -1;
    }

    private void scheduleShieldBreakFollowUp(LivingEntity target, int followUpSlot, int originalSlot) {
        shieldBreakFollowUpTarget = target;
        shieldBreakFollowUpSlot = followUpSlot;
        shieldBreakFollowUpOriginalSlot = originalSlot;
        shieldBreakFollowUpDelay = 0;
        shieldBreakFollowUpTicks = 8;
    }

    private void refreshShieldBreakFollowUpSlot() {
        if (shieldBreakFollowUpTicks <= 0 || mc.player == null) return;
        kkkkk aura = kkkkk.getInstance();
        int base = shieldBreakFollowUpOriginalSlot >= 0
                ? shieldBreakFollowUpOriginalSlot
                : mc.player.getInventory().getSelectedSlot();
        int resolved = resolveShieldBreakFollowUpSlot(aura, base);
        if (resolved >= 0) shieldBreakFollowUpSlot = resolved;
        else clearShieldBreakFollowUp();
    }

    void executeShieldBreak(StrikerConstructor.AttackPerpetratorConfigurable config,
                            boolean smartBreak, boolean usePacketSwap, int originalSlot) {
        executeShieldBreak(config, smartBreak, usePacketSwap, originalSlot, false);
    }

    void executeShieldBreak(StrikerConstructor.AttackPerpetratorConfigurable config,
                            boolean smartBreak, boolean usePacketSwap, int originalSlot, boolean cameraAim) {
        if (mc.getNetworkHandler() == null || !hasLiveTarget(config)) return;
        if (isPacketOrderBlocked()) return;
        if (!isTargetAttackable(config)) return;
        if (cameraAim ? !isLookingAtTargetCamera(config) : !hasAttackAim(config)) return;
        int axeSlot = clickScheduler.isHoldingAxe()
                ? mc.player.getInventory().getSelectedSlot()
                : clickScheduler.findBestAxeInHotbar();
        if (axeSlot < 0) return;
        kkkkk aura = kkkkk.getInstance();
        int followUpSlot = smartBreak ? resolveShieldBreakFollowUpSlot(aura, originalSlot) : -1;
        boolean smashCombo = followUpSlot >= 0 && (isSmashDamageReady() || willSmashNextTick() || isMaceSmashScenario(aura));
        if (!smashCombo && (mc.player.isOnGround() || mc.player.fallDistance < 0.8f)
                && !clickScheduler.isShieldBreakReady(mc.player.getInventory().getStack(axeSlot))) {
            return;
        }
        if (!prepareOffhand(config)) return;
        boolean needsSwap = axeSlot != mc.player.getInventory().getSelectedSlot();
        if (needsSwap) applySlotSwap(axeSlot, usePacketSwap);
        mc.interactionManager.attackEntity(mc.player, config.getTarget());
        mc.player.swingHand(Hand.MAIN_HAND);
        clickScheduler.recalculate();
        lastAttackTick = internalTick;
        lastSuccessAttackMs = System.currentTimeMillis();
        axelotol.modules.impl.combat.CombatLock.lockMeleeAttack();
        shieldBreakCooldown.reset();
        attackTimer.reset();
        count++;
        forgetBlockingTarget();
        if (followUpSlot >= 0) {
            scheduleShieldBreakFollowUp(config.getTarget(), followUpSlot, originalSlot);
            if (smashCombo) {
                if (isLandingNextTick()) {
                    executeAttack(config, true);
                }
                if (usePacketSwap && mc.player.getInventory().getSelectedSlot() != followUpSlot) {
                    applySlotSwap(followUpSlot, true);
                }
                shieldBreakSlotRestore = originalSlot;
                shieldBreakRestoreTicks = 3;
                shieldRestoreTick = internalTick;
                return;
            }
        }
        if (needsSwap) {
            scheduleSlotRestore(originalSlot, usePacketSwap);
        }
    }

    private void tickShieldBreakRestore() {
        if (shieldRestoreTick == internalTick) return;
        if (shieldBreakRestoreTicks > 0) {
            shieldBreakRestoreTicks--;
            if (shieldBreakRestoreTicks <= 0 && shieldBreakSlotRestore >= 0) {
                finalizeSlotRestore(shieldBreakSlotRestore, false);
            }
        }
    }

    private void tickShieldBreakFollowUp() {
        if (mc.player != null && mc.player.isGliding()) {
            clearShieldBreakFollowUp();
            return;
        }
        if (shieldBreakFollowUpDelay > 0) {
            shieldBreakFollowUpDelay--;
        }
        if (shieldBreakFollowUpTicks > 0) {
            shieldBreakFollowUpTicks--;
            refreshShieldBreakFollowUpSlot();
            if (shieldBreakFollowUpTicks <= 0) {
                clearShieldBreakFollowUp();
            }
        }
    }

    private void tickSilentMaceRestore() {
        if (silentMaceRestoreSlot < 0) {
            silentMaceRestoreTicks = 0;
            silentSwapAgeTicks = 0;
            return;
        }
        if (silentSwapTick == internalTick) return;
        silentSwapAgeTicks++;
        if (silentMaceRestoreTicks > 0) silentMaceRestoreTicks--;
        if (silentMaceRestoreTicks > 0 && silentSwapAgeTicks < SILENT_SWAP_MAX_TICKS) return;
        finalizeSilentMaceRestore();
    }

    private void finalizeSilentMaceRestore() {
        int slot = silentMaceRestoreSlot;
        silentMaceRestoreSlot = -1;
        silentMaceRestoreTicks = 0;
        silentSwapAgeTicks = 0;
        if (slot >= 0) applySlotSwap(slot, false);
    }

    public boolean isPearlPaused() {
        return pearlPauseActive;
    }

    public void triggerPearlPause() {
        pearlPauseActive = true;
        pearlPauseEndTime = System.currentTimeMillis() + 300;
        shieldLowerTicks = 0;
        shieldLowerGuardTicks = 0;
    }

    private void tickPearlPause() {
        if (pearlPauseActive && System.currentTimeMillis() >= pearlPauseEndTime) {
            pearlPauseActive = false;
        }
    }

    private StrikerConstructor.AttackPerpetratorConfigurable resolveEffectiveConfig(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (config == null || config.getTarget() == null) return config;
        kkkkk aura = kkkkk.getInstance();
        if (aura == null || !aura.isState() || !aura.isNoHitThroughPlayers()) return config;
        PlayerEntity intercept = findInterceptingPlayer(config, aura);
        return intercept != null ? config.withTarget(intercept) : config;
    }

    private PlayerEntity findInterceptingPlayer(StrikerConstructor.AttackPerpetratorConfigurable config, kkkkk aura) {
        if (mc.player == null || mc.world == null || config == null || config.getTarget() == null) return null;
        LivingEntity mainTarget = config.getTarget();
        Vec3d eye = mc.player.getEyePos();
        double reach = getAttackRayLength(config);
        double mainDist = getDistance(mainTarget);

        Angle sent = AngleConnection.INSTANCE.getServerAngle();
        if (sent == null) sent = AngleConnection.INSTANCE.getCurrentAngle();
        if (sent == null) sent = config.getAngle();
        Vec3d look = sent != null ? sent.toVector() : MathAngle.cameraAngle().toVector();
        Vec3d rayEnd = eye.add(look.multiply(reach));

        Vec3d toTarget = mainTarget.getBoundingBox().getCenter().subtract(eye);
        double targetDist = toTarget.length();
        Vec3d directEnd = eye.add((targetDist > 1e-4 ? toTarget.normalize() : look).multiply(Math.min(reach, targetDist)));

        TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(aura.getTargetType().getSelected());
        PlayerEntity best = null;
        double bestDist = Double.MAX_VALUE;

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player || player == mainTarget || !filter.isValid(player)) continue;

            Box box = player.getBoundingBox();
            Box prev = previousTickBox(player);
            Box swept = prev != null ? box.union(prev).expand(0.08) : box.expand(0.08);

            Double hitDist = null;
            if (swept.contains(eye)) {
                hitDist = 0.0;
            } else {
                var rayHit = swept.raycast(eye, rayEnd);
                if (rayHit.isPresent()) {
                    hitDist = eye.distanceTo(rayHit.get());
                } else {
                    var directHit = swept.raycast(eye, directEnd);
                    if (directHit.isPresent()) hitDist = eye.distanceTo(directHit.get());
                }
            }

            if (hitDist == null && mc.targetedEntity == player) {
                double dist = getDistance(player);
                if (dist <= reach) hitDist = dist;
            }

            if (hitDist == null || hitDist > reach) continue;
            if (hitDist >= mainDist - 0.05 && hitDist >= targetDist - 0.05) continue;
            if (!config.isIgnoreWalls() && isWallBetween(eye, player, hitDist)) continue;

            if (hitDist < bestDist) {
                bestDist = hitDist;
                best = player;
            }
        }
        return best;
    }

    private boolean isWallBetween(Vec3d eye, Entity target, double maxDist) {
        if (mc.world == null) return false;
        Vec3d dir = target.getBoundingBox().getCenter().subtract(eye);
        if (dir.lengthSquared() < 1e-4) return false;
        Vec3d end = eye.add(dir.normalize().multiply(maxDist));
        BlockHitResult hit = RaycastAngle.raycastBlocking(eye, end, mc.player);
        return hit != null && hit.getType() != HitResult.Type.MISS && eye.distanceTo(hit.getPos()) < maxDist - 0.1;
    }

    void handleAttack(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (!hasLiveTarget(config)) {
            resetPendingState();
            return;
        }
        if (shouldWaitForEating()) return;
        if (shouldWaitForInventory()) return;
        if (pearlPauseActive) return;
        if (axelotol.modules.impl.combat.CombatLock.shouldPauseMelee()) return;
        if (lastAttackTick == internalTick) return;
        pollPendingRestores();
        config = resolveEffectiveConfig(config);
        if (shieldBreakFollowUpTarget != null && shieldBreakFollowUpTarget != config.getTarget()) {
            clearShieldBreakFollowUp();
        }
        kkkkk aura = kkkkk.getInstance();
        boolean shieldBreakPending = shouldBreakShield(config);
        if (isOwnShieldRaised() && isAttackImminent(config) && lowerOwnShield()) return;
        if (!shieldBreakPending && !canPierceHurtLock(config) && isTargetHurtLocked(config)) {
            return;
        }
        if (isMeleeActionImminent(config) && !prepareOffhand(config)) return;
        boolean usePacketSwap = aura == null || aura.getSwapMode().isSelected("Пакетный");
        if (!hasAttackAim(config)) {
            return;
        }
        if (!isTargetAttackable(config)) {
            return;
        }
        if (shieldBreakPending) {
            if (!preAttackEntity(config)) return;
            boolean smartBreak = aura == null || aura.getSmartShieldBreak().isValue()
                    || (aura.getMaceAttribute().isValue() && isMaceSmashScenario(aura));
            int originalSlot = resolveSwapBaselineSlot();
            if (originalSlot < 0) originalSlot = mc.player.getInventory().getSelectedSlot();
            executeShieldBreak(config, smartBreak, usePacketSwap, originalSlot);
            return;
        }
        if (isMaceShieldFollowUpReady()) {
            if (!isPrimaryCooldownReady(config)) return;
            if (!preAttackEntity(config)) return;
            if (executeAttack(config)) {
                clearShieldBreakFollowUp();
            }
            return;
        }
        if (isHoldingMace()) {
            handleMaceAttack(config);
            return;
        }
        if (!isPrimaryCooldownReady(config)) return;
        if (!clickScheduler.isServerTickStable() && !isAttackUrgent(config) && !isArmedMaceSwapWindow()) return;
        var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
        if (criticals != null && criticals.isState() && !criticals.prepare(config.getTarget())) return;
        if (!isCritGateSatisfied(config)) return;
        if (!preAttackEntity(config)) return;
        executeAttack(config);
    }

    private boolean preAttackEntity(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (!hasLiveTarget(config) || isPacketOrderBlocked() || lowerOwnShield()) return false;
        var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
        return criticals == null || !criticals.isState() || criticals.prepare(config.getTarget());
    }

    private boolean lowerOwnShield() {
        if (!isOwnShieldRaised() || shieldLowerTicks > 0) return false;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && !aura.getShieldReset().isValue()) return false;
        shieldLowerTicks = SHIELD_LOWER_WINDOW;
        shieldLowerGuardTicks = SHIELD_LOWER_GUARD;
        mc.interactionManager.stopUsingItem(mc.player);
        return true;
    }

    private boolean isPacketOrderBlocked() {
        if (shieldLowerGuardTicks > 0) return true;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && aura.isMaceEquipPending()) return true;
        return mc.interactionManager != null && mc.interactionManager.isBreakingBlock();
    }

    private boolean isOwnShieldRaised() {
        return mc.player != null
                && mc.player.isUsingItem()
                && mc.player.getActiveItem().getItem() == Items.SHIELD;
    }

    private boolean isAttackImminent(StrikerConstructor.AttackPerpetratorConfigurable config) {
        config = resolveEffectiveConfig(config);
        if (mc.player == null || !isTargetAttackable(config) || !hasAttackAim(config)) return false;
        if (shouldBreakShield(config)) return true;
        if (isTargetHurtLocked(config) && !canPierceHurtLock(config)) return false;
        if (isArmedMaceSwapWindow() || isMaceShieldFollowUpReady()) return true;
        if (!clickScheduler.isAttackProgressAtLeast(resolveCooldownThreshold(config), 1)) return false;
        if (!isAuraCritsEnabled() || critSolver.cannotCritEvenFalling()) return true;
        return canCritNow() || willBeCritInTicks(1) || isCritStarved() || isComboUrgent(config) || isFullChargeComboReady(config);
    }

    private int enchantLevel(ItemStack stack, RegistryKey<Enchantment> key) {
        if (stack == null || stack.isEmpty()) return 0;
        ItemEnchantmentsComponent enchants = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (enchants == null || enchants.isEmpty()) return 0;
        for (RegistryEntry<Enchantment> entry : enchants.getEnchantments()) {
            if (entry.matchesKey(key)) return enchants.getLevel(entry);
        }
        return 0;
    }

    private boolean hasWindBurst(ItemStack stack) {
        return enchantLevel(stack, Enchantments.WIND_BURST) > 0;
    }

    private int getSharpnessLevel(ItemStack stack) {
        return enchantLevel(stack, Enchantments.SHARPNESS);
    }

    private int getDensityLevel(ItemStack stack) {
        return enchantLevel(stack, Enchantments.DENSITY);
    }

    private int getBreachLevel(ItemStack stack) {
        return enchantLevel(stack, Enchantments.BREACH);
    }

    private ItemStack getMaceStack() {
        if (mc.player == null) return ItemStack.EMPTY;
        if (mc.player.getMainHandStack().getItem() == Items.MACE) {
            return mc.player.getMainHandStack();
        }
        int maceSlot = clickScheduler.findMaceInHotbar();
        return maceSlot >= 0 ? mc.player.getInventory().getStack(maceSlot) : ItemStack.EMPTY;
    }

    private boolean isMaceSmashScenario(kkkkk a) {
        if (mc.player == null || smashUsedInFall) return false;
        TriggerBot tb = TriggerBot.getInstance();
        boolean auraEnabled = a != null && a.isState();
        boolean tbEnabled = tb != null && tb.isState();
        if (!auraEnabled && !tbEnabled) return false;
        if (mc.player.isOnGround() || isInWater() || mc.player.isGliding() || mc.player.hasVehicle()) return false;
        if (mc.player.getVelocity().y > SMASH_MIN_DESCENT && !isSmashDamageReady()) return false;

        ItemStack mace = getMaceStack();
        if (mace.isEmpty()) return false;

        boolean windBurst = hasWindBurst(mace);
        float fall = Math.max(effectiveSmashFall(mace), predictedFallDistance(windBurst ? SMASH_LOOKAHEAD_WIND : SMASH_LOOKAHEAD));
        if (fall <= VANILLA_SMASH_FALL) return false;

        Entity smashTarget = auraEnabled ? kkkkk.target : mc.targetedEntity;
        return isSmashTargetInRange(smashTarget, fall, windBurst);
    }

    private float predictedFallDistance(int ticks) {
        if (mc.player == null || mc.player.isOnGround() || mc.player.isGliding()) return 0f;
        float fall = (float) mc.player.fallDistance;
        double vy = mc.player.getVelocity().y;
        if (vy >= 0.0) return fall;

        float ratio = clickScheduler.tpsRatio();
        int steps = ratio > 1.05f ? Math.max(1, Math.round(ticks / ratio)) : ticks;
        double headroom = distanceToGround();
        double dropped = 0.0;
        for (int i = 0; i < steps; i++) {
            double step = -vy;
            if (dropped + step >= headroom) {
                fall += (float) (headroom - dropped);
                break;
            }
            dropped += step;
            fall += (float) step;
            vy = (vy - 0.08) * 0.98;
            if (vy < -3.92) vy = -3.92;
        }
        return fall;
    }

    private double distanceToGround() {
        if (mc.player == null || mc.world == null) return GROUND_SCAN_DEPTH;
        Box body = mc.player.getBoundingBox();
        Box sweep = body.stretch(0.0, -GROUND_SCAN_DEPTH, 0.0).contract(1.0E-3, 0.0, 1.0E-3);
        double highestFloor = Double.NEGATIVE_INFINITY;
        for (VoxelShape shape : mc.world.getBlockCollisions(mc.player, sweep)) {
            if (shape.isEmpty()) continue;
            double top = shape.getBoundingBox().maxY;
            if (top <= body.minY + 1.0E-3 && top > highestFloor) {
                highestFloor = top;
            }
        }
        if (highestFloor == Double.NEGATIVE_INFINITY) return GROUND_SCAN_DEPTH;
        return Math.max(0.0, body.minY - highestFloor);
    }

    private boolean isSmashDamageReady() {
        return mc.player != null && !mc.player.isGliding() && !mc.player.isOnGround()
                && !smashUsedInFall && mc.player.fallDistance > VANILLA_SMASH_FALL;
    }

    private boolean isSmashTargetInRange(Entity tgt, float fall, boolean windBurst) {
        if (tgt == null || mc.player == null) return false;
        double diffY = mc.player.getY() - tgt.getY();
        if (!windBurst && diffY < -1.8) return false;
        if (diffY > 4.5 + fall) return false;
        if (getDistance(tgt) > getMaceReachMax(kkkkk.getInstance())) return false;
        return mc.player.getVelocity().y <= SMASH_MIN_DESCENT || isSmashDamageReady();
    }

    private float getMaceReachMax(kkkkk a) {
        if (a == null || !a.isState()) {
            TriggerBot trigger = TriggerBot.getInstance();
            return (trigger != null ? trigger.effectiveReach() : 3.0f) - REACH_SAFETY;
        }
        return a.effectiveReach() - REACH_SAFETY;
    }

    private float calculateWeaponDamage(ItemStack stack, double fallDistanceDouble) {
        if (stack == null || stack.isEmpty()) return 1.0f;
        float damage = 1.0f;
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers != null) {
            for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
                if (!entry.attribute().matches(EntityAttributes.ATTACK_DAMAGE)) continue;
                AttributeModifierSlot slot = entry.slot();
                if (slot != AttributeModifierSlot.ANY && slot != AttributeModifierSlot.HAND && slot != AttributeModifierSlot.MAINHAND) {
                    continue;
                }
                if (entry.modifier().operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                    damage += (float) entry.modifier().value();
                }
            }
        }

        float fall = (float) fallDistanceDouble;
        if (stack.isOf(Items.MACE)) {
            int breachLevel = getBreachLevel(stack);
            if (breachLevel > 0) {
                damage += breachLevel * 2.2f;
            }
            if (fall > VANILLA_SMASH_FALL) {
                float smashBonus;
                if (fall <= 3.0f) {
                    smashBonus = 4.0f * fall;
                } else if (fall <= 8.0f) {
                    smashBonus = 12.0f + 2.0f * (fall - 3.0f);
                } else {
                    smashBonus = 22.0f + (fall - 8.0f);
                }
                damage += smashBonus;
                int densityLevel = getDensityLevel(stack);
                if (densityLevel > 0) {
                    damage += fall * 0.5f * densityLevel;
                }
            }
            return damage;
        }

        int sharpness = getSharpnessLevel(stack);
        if (sharpness > 0) {
            damage += 0.5f * sharpness + 0.5f;
        }
        return damage;
    }

    private float getDistance(Entity entity) {
        if (mc.player == null || entity == null) return 1000f;
        Vec3d eye = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        double dx = Math.max(0.0, Math.max(box.minX - eye.x, eye.x - box.maxX));
        double dy = Math.max(0.0, Math.max(box.minY - eye.y, eye.y - box.maxY));
        double dz = Math.max(0.0, Math.max(box.minZ - eye.z, eye.z - box.maxZ));
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private boolean handleMaceAttack(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (shouldWaitForEating() || lastAttackTick == internalTick) return false;
        boolean followUp = isMaceShieldFollowUpReady();
        if (!isTargetAttackable(config)) return false;
        if (!hasAttackAim(config)) return false;
        boolean smashReady = isSmashDamageReady();
        if (!followUp && !smashReady && clickScheduler.attackProgress() < 0.88f) return false;
        if (!preAttackEntity(config)) return false;
        boolean attacked = executeAttack(config);
        if (attacked && followUp) clearShieldBreakFollowUp();
        return attacked;
    }

    private int resolveAttackSlot(boolean allowMaceAttribute, LivingEntity target) {
        if (mc.player == null) return -1;
        int currentSlot = mc.player.getInventory().getSelectedSlot();
        if (mc.player.isGliding()) return currentSlot;
        if (isMaceShieldFollowUpReady() && shieldBreakFollowUpTarget == target) return shieldBreakFollowUpSlot;
        if (isInWater() || !allowMaceAttribute) return currentSlot;
        int maceSlot = clickScheduler.findMaceInHotbar();
        if (maceSlot < 0 || maceSlot == currentSlot) return currentSlot;
        if (isArmedMaceSwapWindow()) return maceSlot;
        ItemStack maceStack = mc.player.getInventory().getStack(maceSlot);
        float currentFall = (float) mc.player.fallDistance;
        if (target != null && target.getArmor() >= 10 && getBreachLevel(maceStack) >= 2
                && maceOutperforms(maceSlot, currentSlot, currentFall)) {
            return maceSlot;
        }
        return currentSlot;
    }

    private boolean maceOutperforms(int maceSlot, int currentSlot, float fall) {
        if (mc.player == null) return false;
        if (maceSlot == currentSlot) return true;
        float maceDamage = calculateWeaponDamage(mc.player.getInventory().getStack(maceSlot), fall);
        float currentDamage = calculateWeaponDamage(mc.player.getInventory().getStack(currentSlot), fall);
        return maceDamage > currentDamage + 1.5f;
    }

    private void notifyWeaponHit(LivingEntity target, int slot, boolean swapped, boolean followUp) {
        if (slot < 0 || !mc.player.getInventory().getStack(slot).isOf(Items.MACE)) return;
        if (followUp && shieldBreakFollowUpTarget == target) {
            NotificationCenter.notifySwap("Aura", "Комбинация: Топор > Булава");
        } else if (swapped) {
            NotificationCenter.get().auraSwap("Булава");
        }
    }

    private boolean swapToSlot(int slot, boolean packetSwap) {
        if (mc.player == null || slot < 0 || slot > 8) return false;
        int currentSlot = mc.player.getInventory().getSelectedSlot();
        if (slot == currentSlot) return false;
        applySlotSwap(slot, packetSwap);
        return true;
    }

    private void scheduleSilentMaceRestore(int slot, boolean packetSwap) {
        if (mc.player == null || slot < 0 || slot > 8) return;
        silentMaceRestoreSlot = slot;
        silentMaceRestoreTicks = packetSwap ? 1 : (1 + ThreadLocalRandom.current().nextInt(2));
        silentSwapAgeTicks = 0;
        silentSwapTick = internalTick;
    }

    private boolean hasLiveTarget(StrikerConstructor.AttackPerpetratorConfigurable config) {
        return mc.player != null && mc.world != null && config != null
                && TargetRules.valid(config.getTarget(), mc.player, mc.world::getEntityById);
    }

    private boolean isTargetAttackable(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (!hasLiveTarget(config)) return false;
        kkkkk aura = kkkkk.getInstance();
        TriggerBot trigger = TriggerBot.getInstance();
        float hardCap;
        boolean triggerOwned = false;
        if (isAuraControlling()) {
            if (!new TargetFinder.EntityFilter(aura.getTargetType().getSelected()).isValid(config.getTarget())) return false;
            if (!aura.reachReady(config.getTarget())) return false;
            hardCap = aura.effectiveReach();
        } else if (trigger != null && trigger.isState()) {
            hardCap = trigger.effectiveReach();
            triggerOwned = true;
        } else if (aura != null && aura.isState()) {
            if (!new TargetFinder.EntityFilter(aura.getTargetType().getSelected()).isValid(config.getTarget())) return false;
            if (!aura.reachReady(config.getTarget())) return false;
            hardCap = aura.effectiveReach();
        } else {
            hardCap = config.getMaximumRange();
        }
        if (checkElytraMode(config)) hardCap = Math.min(hardCap, (float) mc.player.getEntityInteractionRange());
        if (triggerOwned) {
            float limit = mc.targetedEntity == config.getTarget() ? hardCap + 0.05f : hardCap;
            return getDistance(config.getTarget()) <= limit;
        }
        hardCap -= REACH_SAFETY;
        return getDistance(config.getTarget()) <= hardCap;
    }

    private boolean checkElytraMode(StrikerConstructor.AttackPerpetratorConfigurable config) {
        return mc.player != null && (mc.player.isGliding()
                || config != null && config.getTarget() != null && config.getTarget().isGliding());
    }

    private boolean executeAttack(StrikerConstructor.AttackPerpetratorConfigurable config) {
        return executeAttack(config, false);
    }

    private boolean prepareOffhand(StrikerConstructor.AttackPerpetratorConfigurable config) {
        WeaponSwap swap = WeaponSwap.getInstance();
        return swap == null || swap.prepare(config.getTarget());
    }

    private boolean executeAttack(StrikerConstructor.AttackPerpetratorConfigurable config, boolean shieldCombo) {
        if (isPacketOrderBlocked()) return false;
        boolean followUpSwap = isMaceShieldFollowUpReady() && shieldBreakFollowUpTarget == config.getTarget();
        if (lastAttackTick == internalTick && !(shieldCombo && followUpSwap && isSmashDamageReady())) return false;
        kkkkk aura = kkkkk.getInstance();
        boolean maceAttribute = aura != null && aura.getMaceAttribute().isValue();
        boolean usePacketSwap = aura == null || aura.getSwapMode().isSelected("Пакетный");

        if (!isTargetAttackable(config)) return false;
        if (!hasAttackAim(config)) return false;

        int currentSlot = resolveSwapBaselineSlot();
        if (currentSlot < 0 && mc.player != null) {
            currentSlot = mc.player.getInventory().getSelectedSlot();
        }
        if (followUpSwap && shieldBreakFollowUpOriginalSlot >= 0) {
            currentSlot = shieldBreakFollowUpOriginalSlot;
        }
        int attackSlot = resolveAttackSlot(maceAttribute, config.getTarget());
        boolean isMaceStrike = attackSlot >= 0
                && mc.player.getInventory().getStack(attackSlot).isOf(Items.MACE)
                && effectiveSmashFall(mc.player.getInventory().getStack(attackSlot)) > VANILLA_SMASH_FALL;

        boolean urgent = isAttackUrgent(config) || isComboUrgent(config)
                || isMaceStrike || isLandingNextTick() || followUpSwap;
        if (isMlAcOpeningLocked(config) && !urgent && !isFallStrikeWindow(config)) return false;
        if (!prepareOffhand(config)) return false;

        boolean knockbackCounter = isKnockbackCounterAllowed();
        boolean onlyCrits = isAuraCritsEnabled();
        boolean smartLandingBypass = RecritGate.allowSmartLandingBypass(
                isSmartCritsAllowedNow(),
                onlyCrits,
                isLandingNextTick(),
                sprintController.serverSeesSprint(),
                isTargetLeavingRange(config)
        );
        boolean isCritRequired = critSolver.isCritPositionNow()
                && (onlyCrits || isJumpCritIntended() || !mc.player.isOnGround())
                && !isMaceStrike && !followUpSwap && !knockbackCounter && !smartLandingBypass;
        boolean sprintResetRequired = shouldResetSprintForCrit(isCritRequired);
        SprintResetController.Mode sprintMode = getSprintResetMode();
        boolean bypassDefer = isMaceStrike || followUpSwap || isArmedMaceSwapWindow()
                || (config.getTarget() != null && config.getTarget().isGliding() && !critSolver.isCritPositionNow());

        if (!bypassDefer && sprintController.shouldDeferAttack(
                sprintMode,
                sprintResetRequired,
                urgent,
                allowForwardTapFor(aura == null || aura.isNeuroMode() || aura.isStopMovement()))) {
            return false;
        }
        SprintResetController.Snapshot sprintSnapshot = sprintController.beforeAttack(sprintMode, sprintResetRequired, urgent, isCritRequired);

        boolean hitCrit = critSolver.isCritPositionNow() || isMaceStrike;
        boolean pierced = config.getTarget().hurtTime > HURT_LOCK_TICKS;

        boolean usedSwap = swapToSlot(attackSlot, usePacketSwap);
        mc.interactionManager.attackEntity(mc.player, config.getTarget());
        lastAttackedTargetId = config.getTarget().getId();
        externalLowDamageHurt = false;
        notifyWeaponHit(config.getTarget(), attackSlot, usedSwap, followUpSwap);
        mc.player.swingHand(Hand.MAIN_HAND);
        lastAttackTick = internalTick;
        lastSuccessAttackMs = System.currentTimeMillis();
        if (mc.player.isOnGround() && !hitCrit && !isJumpPressed()) {
            recritGraceTicks = 0;
        }
        axelotol.modules.impl.combat.CombatLock.lockMeleeAttack();

        if (isMaceStrike && !shieldCombo) {
            lastSmashFallDistance = (float) mc.player.fallDistance;
            smashUsedInFall = true;
        }
        smashPierceUsed |= pierced;
        shieldLowerTicks = 0;

        if (followUpSwap && !shieldCombo) {
            scheduleSlotRestore(currentSlot, usePacketSwap);
            clearShieldBreakFollowUp();
        } else if (usedSwap && !shieldCombo) {
            scheduleSilentMaceRestore(currentSlot, usePacketSwap);
        }

        sprintController.afterAttack(sprintSnapshot);
        if (!hitCrit && !isMaceStrike && getDistance(config.getTarget()) <= 2.75f
                && isComboModeActive()) {
            boolean allowForwardTap = allowForwardTapFor(aura == null || aura.isStopMovement())
                    && getDistance(config.getTarget()) <= 2.55f;
            sprintController.afterComboHit(sprintMode, allowForwardTap);
        }
        clickScheduler.recalculate();
        attackTimer.reset();
        mlHoldStartMs = 0L;
        mlHoldTargetMs = 0L;
        count++;
        noteComboHit(config.getTarget());
        return true;
    }

    void handleTriggerAttack(StrikerConstructor.AttackPerpetratorConfigurable config, TriggerBot triggerBot) {
        if (shouldWaitForEating() || axelotol.modules.impl.combat.CombatLock.shouldPauseMelee()) return;
        if (lastAttackTick == internalTick) return;
        pollPendingRestores();
        if (config != null && shieldBreakFollowUpTarget != null && shieldBreakFollowUpTarget != config.getTarget()) {
            clearShieldBreakFollowUp();
        }
        if (!isLookingAtTargetCamera(config)) return;
        if (!config.isIgnoreWalls() && mc.targetedEntity != config.getTarget()
                && !RaycastAngle.rayTraceCamera(config)
                && isWallBetween(mc.player.getEyePos(), config.getTarget(), getDistance(config.getTarget()))) {
            return;
        }
        if (shouldBreakShieldTrigger(config, triggerBot)) {
            if (!preAttackEntity(config)) return;
            performShieldBreakTrigger(config, triggerBot);
            return;
        }
        if (!canPierceHurtLock(config) && isTargetHurtLocked(config)) return;
        if (!isPrimaryCooldownReady(config)) return;
        if (!canAttackTrigger(config, triggerBot)) return;
        if (!preAttackEntity(config)) return;
        executeTriggerAttack(config, triggerBot);
    }

    private boolean shouldBreakShieldTrigger(StrikerConstructor.AttackPerpetratorConfigurable config, TriggerBot tb) {
        if (isMaceShieldFollowUpReady() || lastAttackTick == internalTick || tb == null || config == null || config.getTarget() == null) return false;
        boolean smashWindow = tb.getMaceAttribute().isValue() && isMaceSmashScenario(kkkkk.getInstance());
        if (!tb.getShieldBreak().isValue() && !smashWindow) return false;
        if (!isTargetBlocking(config)) return false;
        if (!shieldBreakCooldown.finished(shieldBreakGapMs(smashWindow))) return false;
        return clickScheduler.isHoldingAxe() || clickScheduler.findBestAxeInHotbar() >= 0;
    }

    private void performShieldBreakTrigger(StrikerConstructor.AttackPerpetratorConfigurable config, TriggerBot tb) {
        boolean smartBreak = tb == null || tb.getSmartShieldBreak().isValue()
                || (tb.getMaceAttribute().isValue() && isMaceSmashScenario(kkkkk.getInstance()));
        boolean usePacketSwap = tb == null || tb.getSwapMode().isSelected("Пакетный");
        int originalSlot = resolveSwapBaselineSlot();
        if (originalSlot < 0) originalSlot = mc.player.getInventory().getSelectedSlot();
        executeShieldBreak(config, smartBreak, usePacketSwap, originalSlot, true);
    }

    private void executeTriggerAttack(StrikerConstructor.AttackPerpetratorConfigurable config, TriggerBot tb) {
        if (tb == null || config == null || config.getTarget() == null || mc.player == null) return;
        if (isPacketOrderBlocked() || !isTargetAttackable(config) || !tb.canHit(config.getTarget()) || lastAttackTick == internalTick) return;
        boolean followUpSwap = isMaceShieldFollowUpReady();

        boolean maceAttribute = tb.getMaceAttribute().isValue();
        boolean usePacketSwap = tb.getSwapMode().isSelected("Пакетный");
        int currentSlot = resolveSwapBaselineSlot();
        if (currentSlot < 0) currentSlot = mc.player.getInventory().getSelectedSlot();
        if (followUpSwap && shieldBreakFollowUpOriginalSlot >= 0) {
            currentSlot = shieldBreakFollowUpOriginalSlot;
        }
        int attackSlot = resolveAttackSlot(maceAttribute, config.getTarget());
        boolean isMaceStrike = attackSlot >= 0
                && mc.player.getInventory().getStack(attackSlot).isOf(Items.MACE)
                && effectiveSmashFall(mc.player.getInventory().getStack(attackSlot)) > VANILLA_SMASH_FALL;

        boolean isCritRequired = critSolver.isCritPositionNow()
                && (tb.isOnlyCrits() || isJumpCritIntended() || !mc.player.isOnGround())
                && !isMaceStrike && !followUpSwap && !isKnockbackCounterAllowed();
        if (!prepareOffhand(config)) return;
        boolean sprintResetRequired = shouldResetSprintForCrit(isCritRequired);
        SprintResetController.Mode sprintMode = getSprintResetMode();
        boolean urgent = isAttackUrgent(config) || isComboUrgent(config) || isMaceStrike || isLandingNextTick() || followUpSwap;
        boolean bypassDefer = !sprintResetRequired
                || isMaceStrike
                || followUpSwap
                || isArmedMaceSwapWindow()
                || isLandingNextTick()
                || !willBeCritInTicks(1)
                || isTargetLeavingRange(config)
                || (config.getTarget() != null && config.getTarget().isGliding() && !critSolver.isCritPositionNow());
        if (!bypassDefer && sprintController.shouldDeferAttack(
                sprintMode,
                sprintResetRequired,
                urgent,
                allowForwardTapFor(tb.getStopMovement().isValue()))) return;
        SprintResetController.Snapshot sprintSnapshot = sprintController.beforeAttack(sprintMode, sprintResetRequired, urgent, isCritRequired);

        boolean hitCrit = critSolver.isCritPositionNow() || isMaceStrike;
        boolean pierced = config.getTarget().hurtTime > HURT_LOCK_TICKS;

        boolean usedSwap = swapToSlot(attackSlot, usePacketSwap);
        mc.interactionManager.attackEntity(mc.player, config.getTarget());
        lastAttackedTargetId = config.getTarget().getId();
        externalLowDamageHurt = false;
        notifyWeaponHit(config.getTarget(), attackSlot, usedSwap, followUpSwap);
        mc.player.swingHand(Hand.MAIN_HAND);
        lastAttackTick = internalTick;
        lastSuccessAttackMs = System.currentTimeMillis();
        if (mc.player.isOnGround() && !hitCrit && !isJumpPressed()) {
            recritGraceTicks = 0;
        }
        axelotol.modules.impl.combat.CombatLock.lockMeleeAttack();

        if (isMaceStrike) {
            lastSmashFallDistance = (float) mc.player.fallDistance;
            smashUsedInFall = true;
        }
        smashPierceUsed |= pierced;
        shieldLowerTicks = 0;

        if (followUpSwap) {
            scheduleSlotRestore(currentSlot, usePacketSwap);
            clearShieldBreakFollowUp();
        } else if (usedSwap) {
            scheduleSilentMaceRestore(currentSlot, usePacketSwap);
        }

        sprintController.afterAttack(sprintSnapshot);
        if (!hitCrit && !isMaceStrike) {
            sprintController.afterComboHit(sprintMode, false);
        }
        clickScheduler.recalculate();
        attackTimer.reset();
        count++;
        noteComboHit(config.getTarget());
    }

    private boolean canAttackTrigger(StrikerConstructor.AttackPerpetratorConfigurable config, TriggerBot triggerBot) {
        if (triggerBot == null || config == null || config.getTarget() == null || mc.player == null) return false;
        if (shouldWaitForEating()) return false;
        if (isArmedMaceSwapWindow() || isMaceShieldFollowUpReady()
                || (isHoldingMace() && isSmashDamageReady())
                || !triggerBot.isOnlyCrits()
                || critSolver.cannotCritEvenFalling()) {
            return true;
        }
        return isReadyForCriticalHit()
                || isSmartGroundCritAllowed()
                || isKnockbackCounterAllowed()
                || isCritStarved()
                || isFullChargeComboReady(config)
                || isComboUrgent(config);
    }

    public boolean shouldResetSprinting(StrikerConstructor.AttackPerpetratorConfigurable config) {
        config = resolveEffectiveConfig(config);
        if (config == null || config.getTarget() == null || shouldWaitForEating()) return false;
        if (!shouldBreakShield(config) && !canPierceHurtLock(config) && isTargetHurtLocked(config) && config.getTarget().hurtTime > 2) {
            return false;
        }
        if (!shouldResetSprintForCrit(isAuraCritsEnabled() || (!mc.player.isOnGround() && isJumpPressed()))) return false;
        if (!hasApproachAim(config) || (!isTargetAttackable(config) && !isTargetClosing(config))) return false;
        if (willAttackThisTick(config) || sprintController.isInFlight()) return true;
        boolean threeTickWindow = getSprintResetMode() != SprintResetController.Mode.PACKET && willBeCritInTicks(3);
        return isMaceCritWindow()
                || (isCritCooldownSoon(3)
                && (critSolver.isCritPositionNow() || willBeCritInTicks(1) || willBeCritInTicks(2) || threeTickWindow));
    }

    public boolean shouldResetSprintingForTrigger(StrikerConstructor.AttackPerpetratorConfigurable config,
                                                  TriggerBot triggerBot) {
        if (config == null || config.getTarget() == null || shouldWaitForEating()) return false;
        if (!shouldBreakShieldTrigger(config, triggerBot) && !canPierceHurtLock(config) && isTargetHurtLocked(config) && config.getTarget().hurtTime > 2) {
            return false;
        }
        boolean crits = (triggerBot != null && triggerBot.isOnlyCrits())
                || (mc.player != null && !mc.player.isOnGround() && isJumpPressed());
        if (!shouldResetSprintForCrit(crits)) return false;
        if (!hasTriggerApproachAim(config)) return false;
        boolean threeTickWindow = getSprintResetMode() != SprintResetController.Mode.PACKET && willBeCritInTicks(3);
        return canAttackTrigger(config, triggerBot)
                || sprintController.isInFlight()
                || (isCritCooldownSoon(3) && (willBeCritInTicks(1) || willBeCritInTicks(2) || threeTickWindow));
    }

    public boolean canAttack(StrikerConstructor.AttackPerpetratorConfigurable config, int ticks) {
        if (shouldWaitForEating() || pearlPauseActive) return false;
        if (isArmedMaceSwapWindow() || isMaceShieldFollowUpReady() || (ticks > 0 && willSmashNextTick())) return true;
        if (isHoldingMace()) {
            return isSmashDamageReady() || (ticks > 0 && willSmashNextTick()) || clickScheduler.attackProgress() >= 0.88f;
        }
        boolean critWindowSoon = ticks > 0 && critRequiredWithin(ticks);
        if (!clickScheduler.isCooldownComplete(ticks) && !(critWindowSoon && isCritCooldownSoon(ticks))) {
            return false;
        }
        if (ticks == 0 && !isPrimaryCooldownReady(config)) return false;
        if (ticks > 0) {
            boolean crits = areCriticalHitsRequired() || isJumpCritIntended() || (mc.player != null && !mc.player.isOnGround());
            if (!crits || critSolver.cannotCritEvenFalling() || isSmartGroundCritAllowed()) return true;
            if (critWindowSoon) return true;
            if (clickScheduler.attackProgress() >= Pressing.CRIT_CHARGE_FLOOR) return true;
            if (isComboChase(config) || isFullChargeComboReady(config) || isCritReachable()) return true;
            for (int i = 0; i <= ticks; i++) {
                if (willBeCritInTicks(i)) return true;
            }
            return false;
        }
        return isPrimaryCooldownReady(config) && isCritGateSatisfied(config);
    }

    public boolean canSwingSoon(int ticks) {
        if (mc.player == null || shouldWaitForEating() || pearlPauseActive) return false;
        if (isHoldingMace() || isArmedMaceSwapWindow() || willSmashNextTick()) return true;
        return clickScheduler.isCooldownComplete(ticks);
    }

    public boolean isStrikeImminent() {
        return mc.player != null && (isArmedMaceSwapWindow() || willSmashNextTick() || clickScheduler.isAttackProgressAtLeast(0.90f, 3));
    }

    public boolean isHighValueStrikeImminent(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        if (shouldWaitForEating() || pearlPauseActive) return false;
        return isArmedMaceSwapWindow() || isMaceShieldFollowUpReady() || willSmashNextTick()
                || shouldBreakShield(config) || (isHoldingMace() && isSmashDamageReady())
                || (isStrikeImminent() && canAttack(config, 1));
    }

    public int ticksUntilFullCharge() {
        if (mc.player == null) return 99;
        float cd = clickScheduler.cooldownTicksOf(mc.player.getMainHandStack());
        return Math.max(0, Math.round((1f - clickScheduler.attackProgress()) * cd));
    }

    public boolean canCrit(StrikerConstructor.AttackPerpetratorConfigurable config, int ticks) {
        if (isHoldingMace() || isMaceShieldFollowUpReady() || isArmedMaceSwapWindow()) return true;
        if (shouldWaitForEating()) return false;
        if (!areCriticalHitsRequired() || critSolver.cannotCritEvenFalling()) return true;
        if (ticks > 0) {
            for (int i = 0; i <= ticks; i++) {
                if (willBeCritInTicks(i)) return true;
            }
            return false;
        }
        return canCritNow();
    }

    public boolean critRequiredWithin(int ticks) {
        if (!areCriticalHitsRequired() || critSolver.cannotCritEvenFalling()) return false;
        if (critSolver.isCritPositionNow()) return true;
        for (int i = 1; i <= Math.max(0, ticks); i++) {
            if (willBeCritInTicks(i)) return true;
        }
        return false;
    }

    public boolean shouldBlockSprintInput() {
        return sprintController.blocksSprint();
    }

    public boolean shouldSuppressAutoSprint() {
        var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
        return sprintController.blocksSprint() || criticals != null && criticals.isState() && criticals.isBuildingCrit();
    }

    public void handleSprintPreparationInput(InputEvent event, boolean shouldReset, boolean allowForwardTap) {
        sprintController.applyInput(
                event,
                getSprintResetMode(),
                shouldReset,
                allowForwardTapFor(allowForwardTap)
        );
    }

    private boolean willMaceAttackThisTick(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (!isHoldingMace() && !isMaceShieldFollowUpReady() && !isArmedMaceSwapWindow()) return false;
        if (config == null || config.getTarget() == null || !config.getTarget().isAlive()) return false;
        boolean followUp = isMaceShieldFollowUpReady();
        if (!isTargetAttackable(config) || !hasAttackAim(config)) return false;
        if (isArmedMaceSwapWindow() || isSmashDamageReady()) return true;
        return followUp || clickScheduler.attackProgress() >= 0.88f;
    }

    private boolean willAttackThisTick(StrikerConstructor.AttackPerpetratorConfigurable config) {
        config = resolveEffectiveConfig(config);
        if (config == null || config.getTarget() == null || !config.getTarget().isAlive()) return false;
        if (shouldWaitForEating() || pearlPauseActive) return false;
        if (!shouldBreakShield(config) && !canPierceHurtLock(config) && isTargetHurtLocked(config)) return false;
        if (willMaceAttackThisTick(config)) return true;
        if (!hasAttackAim(config) || isMlAcOpeningLocked(config) || !isPrimaryCooldownReady(config)) return false;
        return isCritGateSatisfied(config);
    }

    private boolean isMlAcOpeningLocked(StrikerConstructor.AttackPerpetratorConfigurable config) {
        return false;
    }

    private boolean hasAttackAim(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (!hasLiveTarget(config)) return false;
        TriggerBot trigger = TriggerBot.getInstance();
        if (trigger != null && trigger.isState() && !isAuraControlling()) return trigger.canHit(config.getTarget());
        double rayLength = getAttackRayLength(config);
        Angle sent = AngleConnection.INSTANCE.getOutgoingAngle();
        kkkkk aura = kkkkk.getInstance();
        Vec3d eye = mc.player.getEyePos();
        Box targetBox = config.getTarget().getBoundingBox();
        if (checkElytraMode(config)) {
            Vec3d look = sent.toVector();
            if (mc.player.isGliding()) {
                return boxRayHit(targetBox, eye, look, rayLength, 0);
            }
            if (boxRayHit(targetBox, eye, look, rayLength, HITBOX_MARGIN)) return true;
            Box prevBox = previousTickBox(config.getTarget());
            return prevBox != null && boxRayHit(prevBox, eye, look, rayLength, HITBOX_MARGIN);
        }
        if (config.getTarget() instanceof net.minecraft.entity.mob.MobEntity) {
            if (aura != null && aura.isState() && aura.isBeastMode()) {
                sent = AngleConnection.INSTANCE.getServerAngle();
            }
            Vec3d look = sent.toVector();
            return boxRayHit(targetBox, eye, look, rayLength, 0)
                    && (config.isIgnoreWalls() || RaycastAngle.hasLineOfSight(config, look));
        }
        if (aura != null && aura.isState() && aura.isBeastMode()) {
            Vec3d outLook = sent.toVector();
            if (boxRayHit(targetBox, eye, outLook, rayLength, 0)
                    && (config.isIgnoreWalls() || RaycastAngle.hasLineOfSight(config, outLook))) {
                return true;
            }
            Vec3d srvLook = AngleConnection.INSTANCE.getServerAngle().toVector();
            return boxRayHit(targetBox, eye, srvLook, rayLength, 0)
                    && (config.isIgnoreWalls() || RaycastAngle.hasLineOfSight(config, srvLook));
        }
        Vec3d look = sent.toVector();
        if (boxRayHit(targetBox, eye, look, rayLength, HITBOX_MARGIN)) return true;
        Box prevBox = previousTickBox(config.getTarget());
        if (prevBox != null && boxRayHit(prevBox, eye, look, rayLength, HITBOX_MARGIN)) return true;
        if (!mc.player.isOnGround() && Math.abs(mc.player.getVelocity().y) > 0.15) {
            Vec3d nextEye = eye.add(0.0, MathHelper.clamp(mc.player.getVelocity().y * 0.35, -0.25, 0.25), 0.0);
            return boxRayHit(targetBox, nextEye, look, rayLength, HITBOX_MARGIN);
        }
        return false;
    }

    private Box previousTickBox(LivingEntity target) {
        Box box = target.getBoundingBox();
        double dx = target.lastX - target.getX();
        double dy = target.lastY - target.getY();
        double dz = target.lastZ - target.getZ();
        if (dx * dx + dy * dy + dz * dz < 1.0E-8) return null;
        return box.offset(dx, dy, dz);
    }

    private boolean boxRayHit(Box box, Vec3d eye, Vec3d look, double rayLength, double expansion) {
        Box expanded = expansion > 0.0 ? box.expand(expansion) : box;
        if (expanded.contains(eye)) return true;
        return expanded.raycast(eye, eye.add(look.multiply(rayLength))).isPresent();
    }

    private boolean isFallStrikeWindow(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        return isMaceShieldFollowUpReady() || isArmedMaceSwapWindow() || (isHoldingMace() && isSmashDamageReady());
    }

    private double getAttackRayLength(StrikerConstructor.AttackPerpetratorConfigurable config) {
        double rayLength = config.getMaximumRange();
        kkkkk aura = kkkkk.getInstance();
        TriggerBot trigger = TriggerBot.getInstance();
        boolean triggerOwned = false;
        if (isAuraControlling()) {
            rayLength = Math.min(rayLength, aura.effectiveReach());
        } else if (trigger != null && trigger.isState()) {
            rayLength = Math.min(rayLength, trigger.effectiveReach());
            triggerOwned = true;
        } else if (aura != null && aura.isState()) {
            rayLength = Math.min(rayLength, aura.effectiveReach());
        }
        if (checkElytraMode(config)) rayLength = Math.min(rayLength, mc.player.getEntityInteractionRange());
        rayLength = Math.max(0.5, triggerOwned ? rayLength : rayLength - REACH_SAFETY);
        return rayLength;
    }

    private boolean isLookingAtTargetCamera(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (config == null || config.getTarget() == null || mc.player == null) return false;
        TriggerBot trigger = TriggerBot.getInstance();
        return trigger != null && trigger.canHit(config.getTarget());
    }

    private boolean hasTriggerApproachAim(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null) return false;
        if (mc.targetedEntity == config.getTarget() || isLookingAtTargetCamera(config)) return true;
        Vec3d eye = mc.player.getEyePos();
        Vec3d toTarget = config.getTarget().getBoundingBox().getCenter().subtract(eye);
        if (toTarget.lengthSquared() < 1.0E-6) return true;
        return MathAngle.cameraAngle().toVector().dotProduct(toTarget.normalize()) >= APPROACH_AIM_COS;
    }
}
