package axelotol.modules.impl.combat;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.target.TargetFinder;
import axelotol.modules.impl.combat.macetarget.armor.ArmorSwapHandler;
import axelotol.modules.impl.combat.macetarget.armor.FireworkHandler;
import axelotol.modules.impl.combat.macetarget.attack.AttackHandler;
import axelotol.modules.impl.combat.macetarget.flight.FlightController;
import axelotol.modules.impl.combat.macetarget.prediction.TargetPredictor;
import axelotol.modules.impl.combat.macetarget.stage.StageHandler;
import axelotol.modules.impl.combat.macetarget.state.MaceState.Stage;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.inventory.SwapSettings;
import axelotol.util.math.TaskPriority;
import axelotol.util.timer.StopWatch;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "MaceTarget", category = ModuleCategory.COMBAT, description = "Помогает использовать булаву по целям")
public class MaceTarget extends ModuleStructure {
    private static final int[] FORWARD_STEPS = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] SIDE_STEPS = {0, -1, -1, -1, 0, 1, 1, 1};

    public static MaceTarget getInstance() {
        return Instance.get(MaceTarget.class);
    }

    final SelectSetting serverMode = new SelectSetting("Сервер", "Режим работы под сервер")
            .value("Обычный", "ReallyWorld")
            .selected("Обычный");

    final SelectSetting modeSetting = new SelectSetting("Режим", "Способ свапа")
            .value("Silent", "Legit")
            .selected("Silent");

    final MultiSelectSetting targetType = new MultiSelectSetting("Цели", "Типы целей")
            .value("Игроки", "Мобы", "Животные")
            .selected("Игроки");

    final GroupSetting mainGroup = new GroupSetting("Основные", "Сервер, режим и типы целей")
            .setValue(true)
            .settings(serverMode, modeSetting, targetType);

    final SliderSettings height = new SliderSettings("Высота", "Высота полёта над целью")
            .range(11.0f, 60.0f)
            .setValue(30.0f);

    final BooleanSetting autoEquipChest = new BooleanSetting("Авто-нагрудник", "Одевать нагрудник при выключении")
            .setValue(true);

    final BooleanSetting predictMovement = new BooleanSetting("Предугадывание", "Предугадывать позицию убегающей цели")
            .setValue(true);

    final BooleanSetting roofSafety = new BooleanSetting("Защита от крыши", "Прерывать пикирование, если цель скрылась под деревьями или крышей")
            .setValue(true);

    final GroupSetting flightGroup = new GroupSetting("Полёты и высота", "Высота набора, нагрудник и защита от крыши")
            .setValue(true)
            .settings(height, autoEquipChest, predictMovement, roofSafety);

    final BooleanSetting shieldBreak = new BooleanSetting("Слом щита топором", "Сбивать щит топором перед ударом булавой")
            .setValue(true);

    final SliderSettings attackDistance = new SliderSettings("Дистанция атаки", "Дистанция совершения удара по цели")
            .range(3.0f, 6.0f)
            .setValue(4.5f);

    final GroupSetting combatGroup = new GroupSetting("Боевой режим", "Слом щита и дистанция удара")
            .setValue(true)
            .settings(shieldBreak, attackDistance);

    final TargetPredictor predictor = new TargetPredictor();
    final FlightController flightController;
    final ArmorSwapHandler armorSwapHandler;
    final FireworkHandler fireworkHandler;
    final AttackHandler attackHandler = new AttackHandler();
    final StageHandler stageHandler;
    final TargetFinder targetFinder = new TargetFinder();
    final StopWatch fireworkTimer = new StopWatch();

    LivingEntity target;

    public MaceTarget() {
        super();
        settings(mainGroup, flightGroup, combatGroup);
        flightController = new FlightController(predictor);
        armorSwapHandler = new ArmorSwapHandler(this::buildSettings);
        fireworkHandler = new FireworkHandler(this::buildSettings);
        stageHandler = new StageHandler(armorSwapHandler, fireworkHandler, attackHandler, fireworkTimer);
    }
    private boolean isSilentMode() {
        return modeSetting.getSelected().equals("Silent");
    }
    private boolean isReallyWorldMode() {
        return serverMode.getSelected().equals("ReallyWorld");
    }

    private SwapSettings buildSettings() {
        return isSilentMode() ? SwapSettings.instant() : SwapSettings.legit();
    }
    private void updateHandlers() {
        stageHandler.setSilentMode(isSilentMode());
        stageHandler.setReallyWorldMode(isReallyWorldMode());
        stageHandler.setHeight(height.getValue());
        stageHandler.setAttackDistance(attackDistance.getValue());
        stageHandler.setRoofSafety(roofSafety.isValue());
        flightController.setPredictionEnabled(predictMovement.isValue());
        flightController.setHeight(height.getValue());
    }

    @Override
    public void activate() {
        stageHandler.reset();
        target = null;
        attackHandler.reset();
        armorSwapHandler.reset();
        fireworkHandler.reset();
        predictor.reset();
        fireworkTimer.reset();
    }

    @Override
    public void deactivate() {
        attackHandler.tickRestore(isSilentMode());
        if (autoEquipChest.isValue() && mc.player != null) {
            equipChestplateOnDisable();
        }
        armorSwapHandler.forceRestore();
        fireworkHandler.forceRestore();
        target = null;
        targetFinder.releaseTarget();
        attackHandler.reset();
        armorSwapHandler.reset();
        fireworkHandler.reset();
        predictor.reset();
        AngleConnection.INSTANCE.startReturning();
    }
    private void equipChestplateOnDisable() {
        if (InventoryUtils.hasElytra()) {
            int slot = InventoryUtils.findChestArmorSlot();
            if (slot != -1) {
                int wrappedSlot = InventoryUtils.wrapSlot(slot);
                InventoryUtils.swap(wrappedSlot, 6);
                InventoryUtils.closeScreen();
            }
        }
    }

    @EventHandler(Priority.HIGH)
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null || !isState()) return;

        if (event.getType() == EventType.PRE) {
            attackHandler.tickRestore(isSilentMode());
            if (CombatLock.isUtilityBusy() || CombatLock.isTotemBusy()) return;

            updateHandlers();
            if (target == null || !target.isAlive()) {
                findTarget();
            }
            if (target == null) return;

            predictor.update(target);
            Stage currentStage = stageHandler.getStage();

            switch (currentStage) {
                case FLYING_UP -> {
                    if (InventoryUtils.hasElytra() && (mc.player.isGliding() || !mc.player.isOnGround())) {
                        Angle targetAngle = flightController.calculateAngle(target, currentStage);
                        rotateTo(targetAngle);
                    }
                }
                case TARGETTING, ATTACKING -> {
                    Angle targetAngle = flightController.calculateAngle(target, currentStage);
                    rotateTo(targetAngle);
                }
                default -> {}
            }
        }

        if (event.getType() == EventType.ON) {
            handlePostRotation();
        }
    }
    private void handlePostRotation() {
        if (!attackHandler.isPendingAttack() && !attackHandler.isPendingMaceFollowUp()) return;
        if (target == null || !target.isAlive()) {
            attackHandler.reset();
            return;
        }
        boolean completed = attackHandler.performAttack(target, shieldBreak.isValue(), isSilentMode(), attackDistance.getValue());
        if (completed) {
            attackHandler.setPendingAttack(false);
            stageHandler.onAttackComplete();
            if (attackHandler.isShouldDisableAfterAttack()) {
                attackHandler.setShouldDisableAfterAttack(false);
                setState(false);
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || !isState()) {
            resetAllStates();
            return;
        }
        if (CombatLock.isUtilityBusy() || CombatLock.isTotemBusy()) return;

        if (!isSilentMode()) {
            armorSwapHandler.processLoop();
            fireworkHandler.processLoop();
        }
        if (armorSwapHandler.isActive() || fireworkHandler.isActive()) {
            return;
        }
        if (target == null || !target.isAlive()) {
            findTarget();
            if (target == null) return;
        }

        predictor.update(target);
        processStage();
        if (attackHandler.isPendingAttack() || attackHandler.isPendingMaceFollowUp()) {
            handlePostRotation();
        }
    }
    private void processStage() {
        boolean hasElytra = InventoryUtils.hasElytra();
        Stage currentStage = stageHandler.getStage();

        if (currentStage == Stage.FLYING_UP && !fireworkHandler.hasFirework()) {
            setState(false);
            return;
        }

        switch (currentStage) {
            case PREPARE -> stageHandler.handlePrepare(target, hasElytra);
            case FLYING_UP -> stageHandler.handleFlyingUp(target, hasElytra);
            case TARGETTING -> stageHandler.handleTargetting(target);
            case ATTACKING -> stageHandler.handleAttacking(target, hasElytra);
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null || !isState()) return;

        if (armorSwapHandler.getMovement().isBlocked() || fireworkHandler.getMovement().isBlocked()) {
            event.setDirectionalLow(false, false, false, false);
            event.setJumping(false);
            return;
        }

        if (target == null || !target.isAlive()) return;
        Stage stage = stageHandler.getStage();

        if (InventoryUtils.hasElytra() && stage == Stage.FLYING_UP) {
            if (mc.player.isOnGround()) {
                event.setJumping(true);
            } else if (!mc.player.isGliding() && !mc.player.getAbilities().flying) {
                event.setJumping(true);
            }
            return;
        }

        if ((stage == Stage.TARGETTING || stage == Stage.ATTACKING)
                && !mc.player.isOnGround() && !mc.player.isGliding()) {
            Vec3d goal = flightController.getTargetPosition(target, stage);
            Vec3d delta = goal.subtract(mc.player.getEntityPos());
            if (delta.horizontalLengthSquared() > 0.04) {
                float desiredYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
                float refYaw = AngleConnection.INSTANCE.correctedMoveYaw();
                float diff = MathHelper.wrapDegrees(desiredYaw - refYaw);
                int index = ((Math.round(diff / 45f) % 8) + 8) % 8;
                event.setDirectionalLow(
                        FORWARD_STEPS[index] > 0,
                        FORWARD_STEPS[index] < 0,
                        SIDE_STEPS[index] > 0,
                        SIDE_STEPS[index] < 0
                );
            }
        }
    }
    private void findTarget() {
        LivingEntity shared = CombatLock.resolveSharedTarget(96.0f, true);
        if (shared != null) {
            target = shared;
            return;
        }
        TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(targetType.getSelected());
        Iterable<? extends Entity> pool = filter.playersOnly() ? mc.world.getPlayers() : mc.world.getEntities();
        target = targetFinder.findTarget(pool, 128.0f, true, filter::isValid);
    }
    private void rotateTo(Angle angle) {
        if (!CombatLock.tryAcquireRotation(this)) return;
        AngleConfig cfg = isSilentMode() ? CombatLock.PACKET_CONFIG : CombatLock.LEGIT_CONFIG;
        if (isSilentMode()) {
            AngleConnection.INSTANCE.setRampUpFactor(1.0f);
        }
        Angle.VecRotation rotation = new Angle.VecRotation(angle, angle.toVector());
        AngleConnection.INSTANCE.rotateTo(rotation, target, 2, cfg, TaskPriority.CRUCIAL_FOR_PLAYER_LIFE, this);
    }
    private void resetAllStates() {
        armorSwapHandler.reset();
        fireworkHandler.reset();
        attackHandler.reset();
        predictor.reset();
        target = null;
        stageHandler.reset();
    }
}
