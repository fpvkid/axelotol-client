package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.Pair;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.MaceFlight;
import axelotol.modules.impl.combat.kkkshkea.MoveInput;
import axelotol.modules.impl.combat.kkkshkea.PearlHunter;
import axelotol.modules.impl.combat.kkkshkea.PearlFinish;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikeManager;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikerConstructor;
import axelotol.modules.impl.combat.kkkshkea.impl.LinearConstructor;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.impl.combat.kkkshkea.rotations.*;
import axelotol.modules.impl.combat.kkkshkea.target.MultiPoint;
import axelotol.modules.impl.combat.kkkshkea.target.TargetFinder;
import axelotol.modules.impl.movement.WindHelper;
import axelotol.modules.impl.movement.WindPearl;
import axelotol.modules.impl.player.ClickPearl;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.*;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.math.TaskPriority;

import java.util.Set;

@FunctionRegister(name = "KillAura", category = ModuleCategory.COMBAT, description = "Автоматическая атака целей")
public class kkkkk extends ModuleStructure {
    private Vec3d reachEye;
    private Object reachWorld;
    private int reachAge = -1;
    private boolean airPulse;
    @Getter
    private boolean attacking;
    private static final Set<Item> THROWABLE_ITEMS = Set.of(
            Items.WIND_CHARGE,
            Items.ENDER_PEARL,
            Items.SPLASH_POTION,
            Items.LINGERING_POTION,
            Items.EXPERIENCE_BOTTLE,
            Items.SNOWBALL,
            Items.EGG
    );
    private static final Set<Item> RANGED_USE_ITEMS = Set.of(
            Items.BOW,
            Items.CROSSBOW,
            Items.TRIDENT
    );
    private static final int PEARL_RELEASE_MIN_TICKS = 2;
    private static final int PEARL_RELEASE_MAX_TICKS = 6;
    private static final int PEARL_POST_TICKS = 1;
    private static final float PEARL_RELEASE_EPS = 0.75f;
    public static kkkkk getInstance() {
        return Instance.get(kkkkk.class);
    }

    private final SelectSetting mode = new SelectSetting("Режим наводки", "Алгоритм расчёта ротации")
            .value("Grim/Vulcan", "Matrix/Grim", "Beast/Grim", "ReallyWorld", "Funtime", "Snap").alias("Hybrid", "Snap").alias("FunTime", "Funtime").selected("Matrix/Grim");
    @Getter
    private final BooleanSetting beastAuto = new BooleanSetting("Авто Beast", "Применять профиль Beast для режимов Matrix/Grim и Grim/Vulcan на Beast")
            .setValue(true);
    private final SliderSettings snapFov = new SliderSettings("Fov", "Угол захвата цели")
            .range(10.0f, 360.0f)
            .setValue(360.0f)
            .visible(this::isSnapFovMode);

    @Getter
    public final SliderSettings attackRange = new SliderSettings("Дистанция удара", "Максимальная досягаемость атаки")
            .range(2.0f, 6.0f)
            .setValue(3.0f);
    @Getter
    private final SliderSettings lookRange = new SliderSettings("Дистанция поиска", "Дистанция предварительного захвата цели")
            .range(2.0f, 10.0f)
            .setValue(4.5f);
    @Getter
    private final MultiSelectSetting targetType = new MultiSelectSetting("Цели", "Фильтр атакуемых сущностей")
            .value("Игроки", "Мобы", "Животные", "Друзья", "Стойки для брони", "Голые инвинки", "Инвизки", "Стойки")
            .selected("Игроки", "Мобы", "Животные");
    @Getter
    private final SelectSetting targetPriority = new SelectSetting("Приоритет цели", "Критерий выбора основной цели")
            .value("Умная", "По взгляду", "Ближняя", "Слабейшая")
            .selected("Умная");

    @Getter
    private final SelectSetting attackSpeed = new SelectSetting("Тайминг удара", "Режим ожидания кулдауна")
            .value("Адаптивная", "Полный урон", "Стандартная", "Ускоренная")
            .selected("Адаптивная");
    @Getter
    private final BooleanSetting checkCrit = new BooleanSetting("Только криты", "Ждать падения для критического удара")
            .setValue(true);
    @Getter
    private final SelectSetting resetSprintMode = new SelectSetting("Сброс спринта", "Способ сброса спринта перед критом")
            .value("Легитный", "Funtime", "Пакетный")
            .selected("Легитный");
    @Getter
    private final SelectSetting moveFix = new SelectSetting("Коррекция движения", "Привязка движения к углу наводки")
            .value("Сфокусированная", "Свободная", "Таргет", "Отключена")
            .selected("Сфокусированная");
    @Getter
    private final SelectSetting strikeRandomization = new SelectSetting("Рандомизация", "Вариативность таймингов атаки")
            .value("Выключено", "Слабая", "Сильная", "Смешанная")
            .selected("Слабая")
;

    @Getter
    private final GroupSetting weaponGroup = new GroupSetting("Оружие и щиты", "Авто-свап булавы и пробитие щитов");
    @Getter
    private final BooleanSetting maceAttribute = new BooleanSetting("Атрибут булава", "Авто-свап на булаву при ударе и смэше")
            .setValue(true);
    private final BooleanSetting maceChest = new BooleanSetting("Нагрудник при снижении", "Снимать элитры при снижении рядом с целью для удара булавой; нужна булава в хотбаре")
            .setValue(false).visible(maceAttribute::isValue);
    private final BooleanSetting pearlFinishEnabled = new BooleanSetting("Добивание пёркой", "Если оба на элитрах: пёрка в цель, нагрудник, снижение и удар булавой")
            .setValue(false).visible(maceAttribute::isValue);
    private final SliderSettings pearlFinishHp = new SliderSettings("HP для добивания", "Здоровье цели с поглощением, 2 HP = 1 сердце")
            .range(1, 20).setValue(6).visible(() -> maceAttribute.isValue() && pearlFinishEnabled.isValue());
    private final SliderSettings pearlFinishRange = new SliderSettings("Дальность добивания", "Максимальная дистанция броска в летящую цель")
            .range(4, 40).setValue(24).visible(() -> maceAttribute.isValue() && pearlFinishEnabled.isValue());
    @Getter
    private final BooleanSetting shieldBreak = new BooleanSetting("Ломание щита", "Автоматически пробивать щит топором")
            .setValue(true);
    @Getter
    private final BooleanSetting smartShieldBreak = new BooleanSetting("Комбо после щита", "Добивать булавой сразу после пробития щита")
            .setValue(true)
            .visible(shieldBreak::isValue);
    @Getter
    private final SelectSetting swapMode = new SelectSetting("Режим свапа", "Способ переключения слота")
            .value("Пакетный", "Легитный")
            .selected("Пакетный")
            .visible(() -> maceAttribute.isValue() || shieldBreak.isValue());
    @Getter
    private final BooleanSetting shieldReset = new BooleanSetting("Сброс своего щита", "Отпускать свой щит перед ударом")
            .setValue(true);

    public final MultiSelectSetting options = new MultiSelectSetting("Опции", "Дополнительные параметры боя")
            .value(
                    "Умные криты",
                    "Комбо режим",
                    "Обход щита",
                    "Микро-остановка",
                    "Фиксация цели",
                    "Бить сквозь стены",
                    "Бить в инвентаре",
                    "Не бить если ешь",
                    "Не бить через игроков",
                    "Адаптив Буст",
                    "Упреждение удара",
                    "Пёрл адаптация",
                    "TPS Синхронизация"
            )
            .alias("Не бить в инвентаре", "Бить в инвентаре")
            .selected(
                    "Умные криты",
                    "Комбо режим",
                    "Обход щита",
                    "Микро-остановка",
                    "Фиксация цели",
                    "Бить сквозь стены",
                    "Бить в инвентаре",
                    "Не бить если ешь",
                    "Адаптив Буст",
                    "Упреждение удара",
                    "Пёрл адаптация"
            );

    @Getter
    private final GroupSetting pearlTarget = new GroupSetting("Пёрл таргет", "Авто-бросок жемчуга вслед за целью");
    @Getter
    private final BooleanSetting pearlTargetEnabled = new BooleanSetting("Включить", "Бросать жемчуг за улетающей целью")
            .setValue(true);
    @Getter
    private final SelectSetting pearlMode = new SelectSetting("Режим", "Способ броска жемчуга")
            .value("Легитный", "Пакетный")
            .selected("Легитный");
    @Getter
    private final SliderSettings pearlMinHp = new SliderSettings("Мин. HP", "Минимальное здоровье для преследования")
            .range(1.0f, 20.0f)
            .setValue(8.0f);
    @Getter
    private final SliderSettings pearlMaxDist = new SliderSettings("Дистанция", "Максимальная дальность полёта жемчуга цели")
            .range(5.0f, 50.0f)
            .setValue(35.0f);
    @Getter
    private final SliderSettings pearlDelay = new SliderSettings("Задержка", "Задержка перед ответным броском в тиках")
            .range(0.0f, 10.0f)
            .setValue(0.0f);
    @Getter
    private final BooleanSetting pearlFromInv = new BooleanSetting("Из инвентаря", "Брать жемчуг из основного инвентаря")
            .setValue(true);

    private final PearlHunter pearlHunter = new PearlHunter(this);
    private final PearlFinish pearlFinish = new PearlFinish(this);
    private final MaceFlight maceFlight = new MaceFlight(this);
    @Getter
    private StrikerConstructor.AttackPerpetratorConfigurable cachedConfig;
    private int configTickAge = Integer.MIN_VALUE;
    private boolean pearlThrowDetected;
    private int throwPauseTicks;
    @Getter
    private long lastTargetTimeMs;
    private Vec3d smoothTargetVel = Vec3d.ZERO;
    private LivingEntity leadTarget;

    private final RotateConstructor grimRotation = new GrimAngle();
    private final RotateConstructor matrixRotation = new MatrixAngle();
    private final RotateConstructor beastRotation = new BeastAngle();
    private final RotateConstructor reallyWorldRotation = new RWAngle();
    private final RotateConstructor funtimeRotation = new FTAngle();
    private final RotateConstructor linearRotation = LinearConstructor.INSTANCE;
    private final RotateConstructor snapRotation = new SnapAngle();

    public static LivingEntity target;
    public LivingEntity lastTarget;
    final TargetFinder targetSelector = new TargetFinder();
    final MultiPoint pointFinder = new MultiPoint();

    public kkkkk() {
        super();
        weaponGroup.settings(maceAttribute, shieldBreak, smartShieldBreak, swapMode, shieldReset);
        pearlTarget.settings(pearlTargetEnabled, pearlMode, pearlMinHp, pearlMaxDist, pearlDelay, pearlFromInv);
        lookRange.minSupplier(attackRange::getValue);
        attackRange.onChange(() -> {
            if (lookRange.getValue() < attackRange.getValue()) {
                lookRange.setValue(attackRange.getValue());
            }
        });
        settings(
                mode, beastAuto, snapFov,
                attackRange, lookRange, targetType, targetPriority,
                attackSpeed, checkCrit, resetSprintMode, moveFix, strikeRandomization,
                weaponGroup,
                options,
                pearlTarget
        );
    }

    public boolean isTargetLock() {
        return options.isSelected("Фиксация цели");
    }

    public boolean isStopMovement() {
        return options.isSelected("Микро-остановка");
    }

    public boolean isTpsSync() {
        return options.isSelected("TPS Синхронизация");
    }

    public boolean isPearlAdapt() {
        return options.isSelected("Пёрл адаптация");
    }

    public boolean isNoHitInInventory() {
        return !options.isSelected("Бить в инвентаре");
    }

    public boolean isSmartCrits() {
        return options.isSelected("Умные криты");
    }

    public boolean isComboModeEnabled() {
        return options.isSelected("Комбо режим");
    }

    public boolean isShieldBypassEnabled() {
        return options.isSelected("Обход щита");
    }

    public void noteCombatHit(LivingEntity entity) {
        targetSelector.noteCombatTarget(entity);
        pearlFinish.onHit(entity);
    }

    public static void clearStaleWorldCombatState() {
        target = null;
        CombatLock.reset();
        kkkkk inst = getInstance();
        if (inst == null) return;
        inst.pearlFinish.reset();
        inst.maceFlight.reset();
        inst.lastTarget = null;
        inst.lastTargetTimeMs = 0L;
        inst.cachedConfig = null;
        inst.configTickAge = Integer.MIN_VALUE;
        inst.pearlThrowDetected = false;
        inst.smoothTargetVel = Vec3d.ZERO;
        inst.leadTarget = null;
        inst.targetSelector.releaseTarget();
    }

    @Override
    public void setState(boolean state) {
        super.setState(state);
    }

    @Override
    public void setStateSilent(boolean state) {
        super.setStateSilent(state);
    }

    @Override
    public void deactivate() {
        fullReset();
    }

    private void fullReset() {
        resetReach();
        AngleConnection.INSTANCE.clear();
        AngleConnection.INSTANCE.reset();
        AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler().resetPendingState();
        targetSelector.releaseTarget();
        target = null;
        lastTarget = null;
        lastTargetTimeMs = 0L;
        cachedConfig = null;
        configTickAge = Integer.MIN_VALUE;
        pearlThrowDetected = false;
        throwPauseTicks = 0;
        smoothTargetVel = Vec3d.ZERO;
        leadTarget = null;
        pearlHunter.reset();
        pearlFinish.reset();
        maceFlight.reset();
    }

    private boolean isReadyThrowable(ItemStack stack) {
        if (stack == null || stack.isEmpty() || mc.player == null) return false;
        if (!THROWABLE_ITEMS.contains(stack.getItem())) return false;
        return !mc.player.getItemCooldownManager().isCoolingDown(stack);
    }

    private boolean isThrowingUtility() {
        if (mc.player == null) return false;
        if (mc.player.isUsingItem()) {
            Item active = mc.player.getActiveItem().getItem();
            return RANGED_USE_ITEMS.contains(active) || THROWABLE_ITEMS.contains(active);
        }
        return isReadyThrowable(mc.player.getMainHandStack())
                || (mc.player.getMainHandStack().isEmpty() && isReadyThrowable(mc.player.getOffHandStack()));
    }

    public boolean hasPendingDeferredUse() {
        return axelotol.modules.impl.combat.kkkshkea.UseAim.pending()
                || pearlThrowDetected || throwPauseTicks > 0 || pearlHunter.isBusy() || pearlFinish.pausesAttack();
    }

    public void noteItemUse() {
        if (mc.player == null || !isPearlAdapt()) return;
        if (isThrowingUtility()) triggerPearlPause(6);
    }

    public void triggerPearlPause(int ticks) {
        this.throwPauseTicks = Math.max(this.throwPauseTicks, ticks);
    }

    public void onPearlHunterStart() {
        StrikeManager attack = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        pearlThrowDetected = true;
        cachedConfig = null;
        configTickAge = Integer.MIN_VALUE;
        attack.triggerPearlPause();
        attack.resetPendingState();
    }

    private int resolvePearlReleaseTicks() {
        Angle current = AngleConnection.INSTANCE.getCurrentAngle();
        if (current == null || mc.player == null) return PEARL_RELEASE_MIN_TICKS;
        float offset = angularOffsetFromCamera(current);
        float perTick = humanReleaseStep();
        int ticks = (int) Math.ceil(offset / Math.max(1f, perTick)) + PEARL_POST_TICKS;
        return MathHelper.clamp(ticks, PEARL_RELEASE_MIN_TICKS, PEARL_RELEASE_MAX_TICKS);
    }

    private float humanReleaseStep() {
        return 24f;
    }

    private float angularOffsetFromCamera(Angle angle) {
        if (mc.player == null) return 0f;
        float dy = MathHelper.wrapDegrees(angle.getYaw() - mc.player.getYaw());
        float dp = angle.getPitch() - mc.player.getPitch();
        return (float) Math.hypot(dy, dp);
    }

    private boolean releaseAimToCamera() {
        if (mc.player == null) return false;
        Angle current = AngleConnection.INSTANCE.getCurrentAngle();
        if (current == null) current = AngleConnection.INSTANCE.getOutgoingAngle();
        if (current == null) current = MathAngle.cameraAngle();
        Angle destination = axelotol.modules.impl.combat.kkkshkea.UseAim.pending()
                ? axelotol.modules.impl.combat.kkkshkea.UseAim.angle() : MathAngle.cameraAngle();
        float dy = MathHelper.wrapDegrees(destination.getYaw() - current.getYaw());
        float dp = destination.getPitch() - current.getPitch();
        float offset = (float) Math.hypot(dy, dp);
        boolean corr = !moveFix.isSelected("Отключена");
        if (offset <= PEARL_RELEASE_EPS) {
            if (axelotol.modules.impl.combat.kkkshkea.UseAim.pending()) {
                AngleConnection.INSTANCE.rotateTo(destination, 1,
                        new AngleConfig(linearRotation, corr, corr),
                        TaskPriority.HIGH_IMPORTANCE_1, this);
            } else AngleConnection.INSTANCE.startReturning();
            return false;
        }
        float scale = Math.min(1f, humanReleaseStep() / Math.max(1e-4f, offset));
        Angle next = new Angle(
                current.getYaw() + dy * scale,
                MathHelper.clamp(current.getPitch() + dp * scale, -90f, 90f));
        AngleConnection.INSTANCE.rotateTo(next, 1,
                new AngleConfig(linearRotation, corr, corr),
                TaskPriority.HIGH_IMPORTANCE_1, this);
        return true;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (isState()) pearlFinish.onPacket(event);
        if (!event.isSend() || mc.player == null || !isState()) return;
        if (!(event.getPacket() instanceof PlayerInteractItemC2SPacket packet)) return;
        ItemStack stack = mc.player.getStackInHand(packet.getHand());
        if (isReadyThrowable(stack) && isPearlAdapt()) {
            triggerPearlPause(6);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState()) return;
        pearlFinish.tick(target, maceAttribute.isValue() && pearlFinishEnabled.isValue()
                && !pearlHunter.isBusy() && !shouldYieldToMaceTarget(),
                pearlFinishHp.getValue(), pearlFinishRange.getValue(), pearlMinHp.getValue());
        if (!pearlFinish.busy()) pearlHunter.tick();
        maceFlight.tick(target, maceAttribute.isValue() && maceChest.isValue()
                && !pearlFinish.busy() && !pearlHunter.isBusy() && !shouldYieldToMaceTarget(),
                Math.max(attackRange.getValue() + 2, lookRange.getValue()));
    }

    public boolean isMaceEquipPending() {
        return maceFlight.pending();
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!isState()) return;
        pearlFinish.onSpawn(event);
        if (!pearlFinish.busy()) pearlHunter.onEntitySpawn(event);
    }

    private boolean shouldPauseForPearl() {
        if (mc.player == null) return false;
        if (axelotol.modules.impl.combat.kkkshkea.UseAim.pending()) return true;
        if (pearlFinish.busy()) {
            throwPauseTicks = 0;
            return pearlFinish.pausesAttack();
        }
        if (pearlHunter.isActive()) return true;

        WindHelper windHelper = WindHelper.getInstance();
        boolean windRunning = windHelper != null && windHelper.isState() && windHelper.isRunning();
        WindPearl windPearl = WindPearl.getInstance();
        windRunning |= windPearl != null && windPearl.isState() && windPearl.isRunning();
        ClickPearl clickPearl = ClickPearl.getInstance();
        boolean pearlRunning = clickPearl != null && clickPearl.isState() && clickPearl.isRunning();
        boolean manualThrow = isPearlAdapt() && isThrowingUtility()
                && (mc.player.isUsingItem() || mc.options.useKey.isPressed());

        if (windRunning || pearlRunning || manualThrow) {
            throwPauseTicks = Math.max(throwPauseTicks, resolvePearlReleaseTicks());
        }
        if (throwPauseTicks > 0) {
            throwPauseTicks--;
            return true;
        }
        return false;
    }

    private boolean shouldYieldToMaceTarget() {
        MaceTarget mace = MaceTarget.getInstance();
        return mace != null && mace.isState() && mace.getTarget() != null && mace.getTarget().isAlive();
    }

    @EventHandler(axelotol.events.api.types.Priority.HIGHEST)
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (!isState()) {
            if (target != null || cachedConfig != null || lastTarget != null) fullReset();
            return;
        }
        if (e.getType() != EventType.PRE) return;
        StrikeManager attack = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        if (shouldYieldToMaceTarget()) {
            cachedConfig = null;
            configTickAge = Integer.MIN_VALUE;
            return;
        }
        if (isNoHitInInventory() && mc.currentScreen != null) {
            if (target != null) {
                target = null;
                cachedConfig = null;
                configTickAge = Integer.MIN_VALUE;
                attack.resetPendingState();
                AngleConnection.INSTANCE.startReturning();
            }
            return;
        }
        LivingEntity previousTarget = target;
        target = pearlFinish.busy() ? pearlFinish.target() : updateTarget();
        if (target != null && !validTarget(target)) target = null;
        if (previousTarget != target) softResetRotations(target != null);
        if (previousTarget != null && target == null && !pearlHunter.isActive()) {
            attack.resetPendingState();
            AngleConnection.INSTANCE.startReturning();
        }
        if (shouldPauseForPearl()) {
            if (!pearlThrowDetected) {
                pearlThrowDetected = true;
                attack.triggerPearlPause();
                attack.resetPendingState();
            }
            cachedConfig = null;
            configTickAge = Integer.MIN_VALUE;
            if (pearlHunter.isActive()) {
                pearlHunter.onRotationUpdate();
            } else {
                releaseAimToCamera();
            }
            return;
        }
        pearlThrowDetected = false;
        if (target == null) {
            cachedConfig = null;
            configTickAge = Integer.MIN_VALUE;
            return;
        }
        lastTarget = target;
        lastTargetTimeMs = System.currentTimeMillis();
        cachedConfig = buildConfig();
        configTickAge = mc.player != null ? mc.player.age : Integer.MIN_VALUE;
        rotateToTarget(cachedConfig);
    }

    public void resetRotations() {
        grimRotation.reset();
        matrixRotation.reset();
        beastRotation.reset();
        reallyWorldRotation.reset();
        funtimeRotation.reset();
        snapRotation.reset();
    }

    private void softResetRotations(boolean hasTarget) {
        grimRotation.reset();
        matrixRotation.reset();
        beastRotation.reset();
        reallyWorldRotation.reset();
        funtimeRotation.reset();
        snapRotation.reset();
    }

    public void pulse() {
        if (!isState() || mc.player == null || mc.world == null) return;
        StrikeManager attack = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        Criticals criticals = Criticals.getInstance();
        if (!airPulse && mc.player.isGliding()) {
            ElytraTarget elytra = ElytraTarget.getInstance();
            if (elytra != null) elytra.afterMove();
        }
        if (!airPulse && criticals != null && criticals.requiresPostMove()) {
            return;
        }
        if (target == null || shouldYieldToMaceTarget()) {
            return;
        }
        if (!validTarget(target)) {
            target = null;
            lastTarget = null;
            cachedConfig = null;
            configTickAge = Integer.MIN_VALUE;
            targetSelector.releaseTarget();
            softResetRotations(false);
            attack.resetPendingState();
            AngleConnection.INSTANCE.startReturning();
            return;
        }
        if (pearlThrowDetected || pearlHunter.isBusy() || pearlFinish.pausesAttack() || CombatLock.shouldPauseMelee()) {
            return;
        }
        if (options.isSelected("Не бить если ешь") && InventoryUtils.eating()) {
            return;
        }
        if (isNoHitInInventory() && mc.currentScreen != null) {
            return;
        }
        if (cachedConfig == null || cachedConfig.getTarget() != target || configTickAge != mc.player.age) {
            cachedConfig = buildConfig();
            configTickAge = mc.player.age;
        }
        if (cachedConfig == null || cachedConfig.getTarget() != target) return;
        attacking = true;
        try {
            AxelotolClient.getInstance().getCore().getAttackPerpetrator().performAttack(cachedConfig);
        } finally {
            attacking = false;
        }
    }
    public StrikerConstructor.AttackPerpetratorConfigurable getConfig() {
        return cachedConfig != null ? cachedConfig : buildConfig();
    }

    private StrikerConstructor.AttackPerpetratorConfigurable buildConfig() {
        LivingEntity currentTarget = target;
        ClientPlayerEntity player = mc.player;
        if (currentTarget == null || player == null) {
            Angle camera = player != null ? MathAngle.cameraAngle() : new Angle(0f, 0f);
            return new StrikerConstructor.AttackPerpetratorConfigurable(
                    null, camera, attackRange.getValue(), options.getSelected(), mode, null);
        }

        boolean gliding = player.isGliding();
        float baseRange = effectiveReach();
        Vec3d computedPoint;
        Box hitbox;
        Vec3d aimEye = player.getEyePos();
        if (currentTarget.isGliding() || gliding) {
            if (gliding) {
                if (!airPulse) aimEye = aimEye.add(player.getVelocity());
                hitbox = currentTarget.getBoundingBox();
                ElytraTarget elytra = ElytraTarget.getInstance();
                computedPoint = !airPulse && elytra != null && elytra.active()
                        ? elytra.aim(currentTarget, aimEye, baseRange)
                        : axelotol.modules.impl.combat.kkkshkea.FlightPath.point(hitbox, aimEye);
                if (!airPulse && aimEye.distanceTo(hitbox.getCenter()) <= baseRange - 0.25) {
                    computedPoint = computedPoint.lerp(hitbox.getCenter(), 0.35);
                }
            } else {
                aimEye = airPulse ? player.getEyePos() : nextTickEye(player);
                hitbox = currentTarget.getBoundingBox();
                Vec3d basePt = axelotol.modules.impl.combat.kkkshkea.FlightPath.point(hitbox, aimEye).lerp(hitbox.getCenter(), 0.65);
                Vec3d glideVel = currentTarget.getEntityPos().subtract(currentTarget.getLerpedPos(0f));
                if (glideVel.lengthSquared() < 1.0E-4) glideVel = currentTarget.getVelocity();
                computedPoint = clampToBox(basePt.add(glideVel.multiply(0.45)), hitbox.contract(0.06));
            }
        } else {
            Pair<Vec3d, Box> pointData = pointFinder.computeVector(currentTarget, baseRange, resolvePointFinderAngle(),
                    getSmoothMode().randomValue(), options.isSelected("Бить сквозь стены"));
            computedPoint = pointData.getLeft();
            hitbox = pointData.getRight();
            aimEye = airPulse ? player.getEyePos() : nextTickEye(player);
            Vec3d lead = aimLead(currentTarget);
            if (lead != null) {
                if (isBeastMode()) lead = lead.multiply(0.55);
                computedPoint = clampToBox(computedPoint.add(lead), hitbox.contract(0.07));
            }
        }
        Vec3d aimVec = computedPoint.subtract(aimEye);
        if (aimVec.lengthSquared() < 1.0E-4) aimVec = computedPoint.subtract(player.getEyePos());
        Angle angle = MathAngle.fromVec3d(aimVec);
        return new StrikerConstructor.AttackPerpetratorConfigurable(
                currentTarget, angle, baseRange, options.getSelected(), mode, hitbox);
    }

    private Vec3d clampToBox(Vec3d point, Box box) {
        return new Vec3d(
                MathHelper.clamp(point.x, Math.min(box.minX, box.maxX), Math.max(box.minX, box.maxX)),
                MathHelper.clamp(point.y, Math.min(box.minY, box.maxY), Math.max(box.minY, box.maxY)),
                MathHelper.clamp(point.z, Math.min(box.minZ, box.maxZ), Math.max(box.minZ, box.maxZ))
        );
    }

    private Vec3d nextTickEye(ClientPlayerEntity player) {
        Vec3d prevStep = player.getEntityPos().subtract(player.getLerpedPos(0f));
        Vec3d vel = player.getVelocity();
        boolean hasKeys = player.input != null && player.input.playerInput != null
                && (player.input.playerInput.forward() || player.input.playerInput.backward()
                || player.input.playerInput.left() || player.input.playerInput.right());
        double sx = player.isOnGround()
                ? (hasKeys ? prevStep.x * 0.65 + vel.x * 0.35 : vel.x * 0.5)
                : (prevStep.x * 0.45 + vel.x * 0.55);
        double sz = player.isOnGround()
                ? (hasKeys ? prevStep.z * 0.65 + vel.z * 0.35 : vel.z * 0.5)
                : (prevStep.z * 0.45 + vel.z * 0.55);
        double sy = player.isOnGround() ? 0.0
                : (vel.y < 0.0 ? MathHelper.clamp(vel.y * (player.fallDistance > 1.2f ? 0.72 : 0.45), player.fallDistance > 1.2f ? -0.95 : -0.32, 0.0)
                : MathHelper.clamp(vel.y, 0.0, 0.50));
        if (isBeastMode()) {
            sx *= 0.55;
            sz *= 0.55;
            sy *= 0.55;
        }
        double hSq = sx * sx + sz * sz;
        if (hSq > 0.2025) {
            double scale = 0.45 / Math.sqrt(hSq);
            sx *= scale;
            sz *= scale;
        }
        return player.getEyePos().add(sx, sy, sz);
    }

    private Vec3d aimLead(LivingEntity target) {
        if (mc.player == null) return null;
        Vec3d rawVel = target.getEntityPos().subtract(target.getLerpedPos(0f));
        if (target != leadTarget || rawVel.lengthSquared() > 4.0) {
            leadTarget = target;
            smoothTargetVel = rawVel;
        } else {
            smoothTargetVel = smoothTargetVel.multiply(0.35).add(rawVel.multiply(0.65));
        }
        if (smoothTargetVel.lengthSquared() <= 1.0E-4) return null;
        boolean strikeImminent = AxelotolClient.getInstance().getCore()
                .getAttackPerpetrator().getAttackHandler().isStrikeImminent();
        float lead = isEarlyTappingActive() ? (strikeImminent ? 0.92f : 0.78f) : 0.68f;
        Vec3d toPlayer = mc.player.getEntityPos().subtract(target.getEntityPos());
        if (isEarlyTappingActive() && toPlayer.lengthSquared() >= 0.01) {
            double dot = toPlayer.normalize().dotProduct(smoothTargetVel.normalize());
            if (dot < -0.20) lead = strikeImminent ? 1.08f : 0.90f;
            else if (Math.abs(dot) <= 0.25) lead = strikeImminent ? 0.96f : 0.82f;
        }
        return new Vec3d(smoothTargetVel.x * lead, MathHelper.clamp(smoothTargetVel.y * 0.55, -0.45, 0.45), smoothTargetVel.z * lead);
    }

    private Angle resolvePointFinderAngle() {
        return AngleConnection.INSTANCE.getRotation();
    }

    public AngleConfig getRotationConfig() {
        boolean freeCorrection = moveFix.isSelected("Свободная");
        boolean moveCorrection = moveFix.isSelected("Сфокусированная") || moveFix.isSelected("Таргет") || freeCorrection;
        return new AngleConfig(getSmoothMode(), moveCorrection, freeCorrection);
    }

    private void rotateToTarget(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (CombatLock.isRotationLockedByOther(this)) {
            return;
        }
        CombatLock.tryAcquireRotation(this);
        Angle.VecRotation rotation = new Angle.VecRotation(config.getAngle(), config.getAngle().toVector());
        AngleConnection.INSTANCE.rotateTo(rotation, target, 12, getRotationConfig(), TaskPriority.HIGH_IMPORTANCE_1, this);
    }

    public boolean isNeuroMode() {
        return false;
    }

    public boolean isBeastMode() {
        if (mode.isSelected("Beast/Grim")) return true;
        if (!beastAuto.isValue() || !(mode.isSelected("Matrix/Grim") || mode.isSelected("Grim/Vulcan"))) return false;
        var handler = mc.getNetworkHandler();
        return handler != null && handler.getServerInfo() != null
                && handler.getServerInfo().address.toLowerCase(java.util.Locale.ROOT).contains("beast");
    }

    public boolean isEarlyTappingActive() {
        return options.isSelected("Упреждение удара");
    }

    public boolean isAdaptiveBoostActive() {
        return options.isSelected("Адаптив Буст");
    }

    public boolean isNoHitThroughPlayers() {
        return options.isSelected("Не бить через игроков");
    }

    public float effectiveReach() {
        float reach = attackRange.getValue();
        if (mc.player != null && (isBeastMode() || mc.player.isGliding() || target != null && target.isGliding())) {
            reach = Math.min(reach, (float) mc.player.getEntityInteractionRange());
        }
        return reach;
    }

    public void afterMove() {
        if (!isState() || mc.player == null) {
            resetReach();
            return;
        }
        reachEye = mc.player.getEyePos();
        reachWorld = mc.world;
        reachAge = mc.player.age;
    }

    public void postMovePulse() {
        if (!isState() || mc.player == null || mc.world == null) return;
        airPulse = true;
        try {
            configTickAge = Integer.MIN_VALUE;
            pulse();
        } finally {
            airPulse = false;
        }
    }

    @EventHandler
    public void onWorld(axelotol.events.impl.WorldChangeEvent event) {
        resetReach();
    }

    @EventHandler
    public void onLeave(axelotol.events.impl.GameLeftEvent event) {
        resetReach();
    }

    private void resetReach() {
        reachEye = null;
        reachWorld = null;
        reachAge = -1;
        airPulse = false;
    }

    public Vec3d getRecentSentEye() {
        if (mc.player == null || reachWorld != mc.world || reachEye == null) return null;
        return mc.player.age >= reachAge && mc.player.age - reachAge <= 1 ? reachEye : null;
    }

    public boolean reachReady(LivingEntity entity) {
        if (mc.player == null || entity == null) return false;
        Vec3d eye = mc.player.getEyePos();
        Vec3d sentEye = reachWorld == mc.world && reachEye != null && mc.player.age >= reachAge && mc.player.age - reachAge <= 1
                ? reachEye : eye;
        Vec3d outLook = AngleConnection.INSTANCE.getOutgoingAngle().toVector();
        if (mc.player.isGliding()) {
            return axelotol.modules.impl.combat.kkkshkea.attack.ReachWindow.flight(effectiveReach(),
                    mc.player.getEntityInteractionRange(), sentEye, eye,
                    outLook, entity.getBoundingBox());
        }
        if (isBeastMode()) {
            if (axelotol.modules.impl.combat.kkkshkea.attack.ReachWindow.flight(effectiveReach(),
                    mc.player.getEntityInteractionRange(), sentEye, eye,
                    outLook, entity.getBoundingBox())) {
                return true;
            }
            return axelotol.modules.impl.combat.kkkshkea.attack.ReachWindow.flight(effectiveReach(),
                    mc.player.getEntityInteractionRange(), sentEye, eye,
                    AngleConnection.INSTANCE.getServerAngle().toVector(), entity.getBoundingBox());
        }
        if (entity.isGliding()) {
            Box glideBox = entity.getBoundingBox().expand(0.08);
            return axelotol.modules.impl.combat.kkkshkea.attack.ReachWindow.flight(effectiveReach(),
                    mc.player.getEntityInteractionRange(), eye, eye, outLook, glideBox)
                    || axelotol.modules.impl.combat.kkkshkea.attack.ReachWindow.allows(effectiveReach(),
                    mc.player.getEntityInteractionRange(), sentEye, eye, outLook, glideBox);
        }
        if (attackRange.getValue() <= 3.0f) return true;
        Box box = entity.getBoundingBox().expand(0.09);
        Vec3d pos = entity.getTrackedPosition().getPos();
        if (pos.squaredDistanceTo(entity.getEntityPos()) <= 4.0) {
            double half = entity.getWidth() * 0.5;
            Box tracked = new Box(pos.x - half, pos.y, pos.z - half, pos.x + half, pos.y + entity.getHeight(), pos.z + half).expand(0.09);
            box = box.union(tracked);
        }
        return axelotol.modules.impl.combat.kkkshkea.attack.ReachWindow.allows(effectiveReach(),
                mc.player.getEntityInteractionRange(), sentEye, eye, outLook, box);
    }

    public String getEffectiveAttackSpeed() {
        return attackSpeed.getSelected();
    }

    public boolean isSnapMode() {
        return isSnapFovMode();
    }

    private boolean isSnapFovMode() {
        return mode.isSelected("Snap");
    }

    @EventHandler(Priority.LOW)
    public void onInput(InputEvent event) {
        if (mc.player == null || mc.world == null || !isState()) return;
        if (pearlFinish.busy()) {
            pearlFinish.onInput(event);
            return;
        }
        PlayerInput input = event.getInput();
        StrikeManager attackHandler = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        if (input == null || target == null || !target.isAlive() || shouldYieldToMaceTarget()) {
            if (input != null && attackHandler.shouldBlockSprintInput()) {
                attackHandler.handleSprintPreparationInput(event, false, false);
            }
            return;
        }
        if (pearlThrowDetected || pearlHunter.isActive() || AngleConnection.INSTANCE.isReturning()) {
            if (attackHandler.shouldBlockSprintInput()) {
                attackHandler.handleSprintPreparationInput(event, false, false);
            }
            return;
        }

        boolean shouldReset = cachedConfig != null && attackHandler.shouldResetSprinting(cachedConfig);
        Angle rotation = AngleConnection.INSTANCE.getCurrentAngle();
        boolean moveFixActive = rotation != null && !moveFix.isSelected("Отключена");

        if (moveFixActive && !event.isMoveHandled() && isShieldBypassEnabled()
                && attackHandler.shouldBypassShieldWithMovement(target)
                && applyShieldBypassInput(event, attackHandler)) {
            attackHandler.handleSprintPreparationInput(event, shouldReset, isStopMovement());
            return;
        }

        if (moveFixActive && !event.isMoveHandled() && !moveFix.isSelected("Свободная")) {
            int forwardKey = input.forward() ? 1 : input.backward() ? -1 : 0;
            int sideKey = input.left() ? 1 : input.right() ? -1 : 0;
            if (forwardKey != 0 || sideKey != 0) {
                boolean tooClose = mc.player.distanceTo(target) < 0.62f;
                if (moveFix.isSelected("Таргет")) {
                    if (tooClose && forwardKey > 0 && sideKey != 0) {
                        event.setDirectionalLow(false, false, sideKey > 0, sideKey < 0);
                    }
                    event.markMoveHandled();
                } else {
                    float inputHeading = (float) Math.toDegrees(Math.atan2(-sideKey, forwardKey));
                    float desiredWorldYaw = mc.player.getYaw() + inputHeading;
                    applyWorldYawInput(event, desiredWorldYaw, forwardKey > 0 && !tooClose, tooClose && forwardKey > 0 ? sideKey : 0);
                }
            }
        }
        attackHandler.handleSprintPreparationInput(event, shouldReset, isStopMovement());
    }

    private boolean applyShieldBypassInput(InputEvent event, StrikeManager attackHandler) {
        if (mc.player == null || target == null || mc.player.isSneaking()) return false;
        Vec3d playerPos = mc.player.getEntityPos();
        Vec3d targetPos = target.getEntityPos();
        Vec3d toPlayer = new Vec3d(playerPos.x - targetPos.x, 0.0, playerPos.z - targetPos.z);
        double dist = toPlayer.length();
        if (dist > 4.1) return false;

        float targetYaw = target.getHeadYaw();
        float backYaw = targetYaw + 180.0f;
        boolean insideArc = attackHandler.isInsideBlockArcPublic(target);

        Vec3d goal;
        if (insideArc) {
            if (dist <= 2.35 || !mc.player.isOnGround()) {
                Vec3d backDir = Vec3d.fromPolar(0.0f, backYaw);
                goal = targetPos.add(backDir.x * 1.35, 0.0, backDir.z * 1.35);
            } else {
                float playerYawFromTarget = (float) Math.toDegrees(Math.atan2(-toPlayer.x, toPlayer.z));
                float rel = MathHelper.wrapDegrees(playerYawFromTarget - targetYaw);
                float sideSign = rel >= 0.0f ? 1.0f : -1.0f;
                Vec3d flankDir = Vec3d.fromPolar(0.0f, targetYaw + sideSign * 140.0f);
                goal = targetPos.add(flankDir.x * 1.4, 0.0, flankDir.z * 1.4);
            }
            if (mc.player.isOnGround() && dist <= 3.35) {
                event.setJumping(true);
            }
        } else {
            Vec3d backDir = Vec3d.fromPolar(0.0f, backYaw);
            goal = targetPos.add(backDir.x * 1.45, 0.0, backDir.z * 1.45);
        }

        Vec3d moveVec = goal.subtract(playerPos);
        if (moveVec.horizontalLengthSquared() < 1.0E-4) return false;
        float desiredWorldYaw = (float) Math.toDegrees(Math.atan2(-moveVec.x, moveVec.z));
        applyWorldYawInput(event, desiredWorldYaw, false, 0);
        return true;
    }

    private void applyWorldYawInput(InputEvent event, float desiredWorldYaw, boolean keepSprint, int orbitSide) {
        float refYaw = AngleConnection.INSTANCE.correctedMoveYaw();
        float diff = MathHelper.wrapDegrees(desiredWorldYaw - refYaw);
        if (orbitSide != 0 && Math.abs(diff) <= 90f) {
            diff = orbitSide > 0 ? -90f : 90f;
        } else if (keepSprint && Math.abs(diff) <= 105f) {
            diff = MathHelper.clamp(diff, -45f, 45f);
        }
        MoveInput out = MoveInput.rotate(1, 0, refYaw + diff, refYaw);
        event.setDirectionalLow(out.forward() > 0, out.forward() < 0, out.sideways() > 0, out.sideways() < 0);
        event.markMoveHandled();
    }

    private boolean validTarget(LivingEntity entity) {
        return new TargetFinder.EntityFilter(targetType.getSelected()).isValid(entity);
    }

    private LivingEntity updateTarget() {
        if (mc.player == null || mc.world == null) return null;
        TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(targetType.getSelected());
        float range = resolveSearchRange();
        Iterable<? extends Entity> pool = filter.playersOnly() ? mc.world.getPlayers() : mc.world.getEntities();
        return targetSelector.findTarget(pool, range,
                options.isSelected("Бить сквозь стены"), entity -> filter.isValid(entity) && isWithinSnapFov(entity));
    }

    private float resolveSearchRange() {
        ElytraTarget elytra = ElytraTarget.getInstance();
        boolean elytraActive = elytra != null && elytra.active();
        float range = elytraActive
                ? elytra.elytraFindRange.getValue()
                : Math.max(attackRange.getValue() + 0.25f, lookRange.getValue());
        if (!elytraActive) {
            boolean gliderNearby = target != null && target.isAlive() && target.isGliding();
            if (!gliderNearby && mc.world != null && mc.player != null) {
                float scan = range + 2.5f;
                for (var player : mc.world.getPlayers()) {
                    if (player != mc.player && player.isAlive() && player.isGliding() && mc.player.distanceTo(player) <= scan) {
                        gliderNearby = true;
                        break;
                    }
                }
            }
            if (gliderNearby) range += 2.0f;
        } else if (isTargetLock() && target != null && target.isAlive() && target.isGliding()) {
            range += 0.75f;
        }
        return range;
    }

    private boolean isWithinSnapFov(LivingEntity entity) {
        if (!isSnapFovMode() || mc.player == null || entity == null) return true;
        float fov = snapFov.getValue();
        if (fov >= 359.5f) return true;
        Angle targetAngle = MathAngle.calculateAngle(entity.getBoundingBox().getCenter());
        float yawDiff = Math.abs(MathHelper.wrapDegrees(targetAngle.getYaw() - mc.player.getYaw()));
        return yawDiff <= fov * 0.5f;
    }

    public String getStrikeRandomizationMode() {
        return strikeRandomization.getSelected();
    }

    public RotateConstructor getSmoothMode() {
        ElytraTarget elytra = ElytraTarget.getInstance();
        if (elytra != null && elytra.active()) return elytra.rotation();
        if (isBeastMode()) return beastRotation;
        return switch (mode.getSelected()) {
            case "Grim/Vulcan" -> grimRotation;
            case "ReallyWorld" -> reallyWorldRotation;
            case "Funtime" -> funtimeRotation;
            case "Snap" -> snapRotation;
            default -> matrixRotation;
        };
    }
}
