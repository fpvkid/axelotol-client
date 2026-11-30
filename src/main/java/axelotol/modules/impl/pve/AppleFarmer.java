package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.autobrew.AStarPathfinder;
import axelotol.util.autobrew.BlockInteractionHelper;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.autobrew.BotMovementController.MoveResult;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.move.MoveUtil;
import axelotol.util.render.Render3D;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

@FunctionRegister(name = "AppleFarmer", category = ModuleCategory.PVE, description = "Фулл авто-ферма яблок: сундуки, посадка, костная мука, плавная вырубка и подбор")
public class AppleFarmer extends ModuleStructure {
    private enum TreeScanPhase {
        LEAVES,
        LOGS
    }

    private enum AimMode {
        DROP,
        CHEST,
        BREAK,
        PLACE
    }

    private static final class ServerBypassConfig {
        final double maxReach;
        final float aimToleranceDeg;
        final boolean strictServerRaycast;
        final long minBreakDelayMs;
        final long maxBreakDelayMs;
        final long minInteractDelayMs;
        final long maxInteractDelayMs;
        final float arcStrength;
        final float noiseAmp;
        final float jitterAmp;
        final float yawSpeedMul;
        final boolean stopBeforeInvSwap;
        final float moveNoiseDeg;

        ServerBypassConfig(
                double maxReach,
                float aimToleranceDeg,
                boolean strictServerRaycast,
                long minBreakDelayMs,
                long maxBreakDelayMs,
                long minInteractDelayMs,
                long maxInteractDelayMs,
                float arcStrength,
                float noiseAmp,
                float jitterAmp,
                float yawSpeedMul,
                boolean stopBeforeInvSwap,
                float moveNoiseDeg
        ) {
            this.maxReach = maxReach;
            this.aimToleranceDeg = aimToleranceDeg;
            this.strictServerRaycast = strictServerRaycast;
            this.minBreakDelayMs = minBreakDelayMs;
            this.maxBreakDelayMs = maxBreakDelayMs;
            this.minInteractDelayMs = minInteractDelayMs;
            this.maxInteractDelayMs = maxInteractDelayMs;
            this.arcStrength = arcStrength;
            this.noiseAmp = noiseAmp;
            this.jitterAmp = jitterAmp;
            this.yawSpeedMul = yawSpeedMul;
            this.stopBeforeInvSwap = stopBeforeInvSwap;
            this.moveNoiseDeg = moveNoiseDeg;
        }

        static ServerBypassConfig resolve(String selected) {
            String key = selected == null ? "" : selected.toLowerCase(Locale.ROOT);
            if (key.contains("funtime") || key.contains("spooky") || key.contains("ft")) {
                return new ServerBypassConfig(
                        4.25, 2.8F, true,
                        50L, 85L,
                        80L, 130L,
                        0.14F, 0.30F, 0.15F, 1.18F,
                        true, 3.5F
                );
            }
            if (key.contains("holy") || key.contains("really") || key.contains("rw") || key.contains("hw")) {
                return new ServerBypassConfig(
                        4.20, 2.5F, true,
                        60L, 100L,
                        90L, 145L,
                        0.17F, 0.36F, 0.19F, 1.08F,
                        true, 4.5F
                );
            }
            if (key.contains("matrix") || key.contains("intave") || key.contains("polar")) {
                return new ServerBypassConfig(
                        4.18, 2.3F, true,
                        70L, 115L,
                        105L, 165L,
                        0.21F, 0.42F, 0.21F, 0.98F,
                        true, 5.5F
                );
            }
            if (key.contains("grim") || key.contains("vulcan") || key.contains("ncp") || key.contains("aac") || key.contains("spartan")) {
                return new ServerBypassConfig(
                        4.25, 2.6F, true,
                        55L, 90L,
                        85L, 135L,
                        0.15F, 0.32F, 0.17F, 1.12F,
                        true, 4.0F
                );
            }
            return new ServerBypassConfig(
                    4.35, 3.4F, false,
                    40L, 70L,
                    65L, 110L,
                    0.10F, 0.22F, 0.10F, 1.28F,
                    false, 2.5F
            );
        }

        long nextBreakDelayMs(Random rng) {
            return gaussianRange(rng, minBreakDelayMs, maxBreakDelayMs);
        }

        long nextInteractDelayMs(Random rng, PveBypass.Profile profile) {
            long base = gaussianRange(rng, minInteractDelayMs, maxInteractDelayMs);
            return Math.max(profile.minDelayMs, base);
        }

        private static long gaussianRange(Random rng, long min, long max) {
            if (max <= min) return min;
            double g = 0.5 + rng.nextGaussian() * 0.22;
            double clamped = MathHelper.clamp(g, 0.0, 1.0);
            return min + Math.round((max - min) * clamped);
        }
    }

    private static final long TREE_SCAN_INTERVAL_MS = 320L;
    private static final long IDLE_TREE_SCAN_INTERVAL_MS = 600L;
    private static final long UNREACHABLE_IGNORE_MS = 60_000L;
    private static final long ROLLBACK_WINDOW_MS = 2500L;
    private static final long DROP_STUCK_MS = 1800L;
    private static final long DROP_IGNORE_MS = 20_000L;
    private static final int TREE_SCAN_RAYCAST_BUDGET = 12;
    private static final int MAX_UNREACHABLE_SKIP_PER_TICK = 16;
    private static final int TREE_SCAN_MIN_DY = -3;
    private static final int TREE_SCAN_MAX_DY = 14;
    private static final int MAX_AIM_LOSS_TICKS = 3;
    private static final int MAX_CLIMB_SETTLE_TICKS = 14;
    private static final int MAX_ROTATION_WAIT_TICKS = 10;
    private static final double STAND_ARRIVAL_RADIUS = 0.85;
    private static final double DROP_ARRIVAL_RADIUS = 0.55;

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final SelectSetting saplingType = new SelectSetting("Саженец", "Какое дерево сажать")
            .value("Дуб", "Тёмный дуб", "Любой")
            .selected("Дуб");

    public final BooleanSetting silent = new BooleanSetting("Сайлент", "Серверная наводка без поворота камеры")
            .setValue(true);

    public final BooleanSetting useBoneMeal = new BooleanSetting("Костная мука", "Автоматически растить саженец костной мукой")
            .setValue(true);

    public final BooleanSetting chopLogs = new BooleanSetting("Рубить ствол", "Срубать ствол дерева для нового цикла")
            .setValue(true);

    public final BooleanSetting pickupDrops = new BooleanSetting("Подбирать дроп", "Подбирать выпавшие яблоки, саженцы и древесину")
            .setValue(true);

    public final BooleanSetting takeFromChests = new BooleanSetting("Брать из сундуков", "Забирать саженцы и муку из ближайших сундуков")
            .setValue(true);

    public final BooleanSetting takeTools = new BooleanSetting("Брать инструменты", "Забирать топор и мотыгу из сундуков, если их нет в инвентаре")
            .setValue(false);

    public final SliderSettings radius = new SliderSettings("Радиус", "Радиус поиска дерева, сундуков и дропа")
            .range(4, 24)
            .setValue(12);

    public final BooleanSetting autoTool = new BooleanSetting("Авто-инструмент", "Выбирать топор для брёвен и мотыгу для листвы")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать текущую цель")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final Random random = new Random();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch breakCooldownTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();
    private final StopWatch treeScanTimer = new StopWatch();
    private final StopWatch dirtPlacementTimer = new StopWatch();
    private final StopWatch saplingSearchTimer = new StopWatch();
    private final StopWatch dropStuckTimer = new StopWatch();
    private final StopWatch chestStuckTimer = new StopWatch();
    private final StopWatch breakStuckTimer = new StopWatch();
    private final StopWatch notifyTimer = new StopWatch();
    private final Map<BlockPos, Long> ignoredUntil = new HashMap<>();
    private final Map<BlockPos, Long> recentlyBroken = new HashMap<>();
    private final Map<BlockPos, Integer> rollbackCounts = new HashMap<>();
    private final Map<Integer, Long> ignoredDrops = new HashMap<>();
    private final Map<BlockPos, Long> checkedChests = new HashMap<>();
    private final List<BlockPos> breakStandCandidates = new ArrayList<>();

    private final float noiseSeedA = random.nextFloat() * 100.0F;
    private final float noiseSeedB = random.nextFloat() * 100.0F;
    private final float moveSeed = random.nextFloat() * 100.0F;

    private BlockPos farmSpot;
    private BlockPos lastSaplingPos;
    private BlockPos breakTarget;
    private BlockPos lastBreakingPos;
    private BlockPos breakStandOwner;
    private BlockPos activeBreakStand;
    private BlockPos climbStandTarget;
    private int climbStandTicks;
    private int breakStandIndex;
    private int aimLossTicks;
    private int walkScanTick;
    private int rotationWaitTicks;
    private BlockPos placeTarget;
    private BlockPos dirtPlacementTarget;
    private BlockPos cachedExistingSapling;
    private BlockPos chestTarget;
    private Item neededFromChest;
    private Class<? extends Item> neededToolFromChest;
    private Vec3d aimPoint;
    private BlockPos aimBlock;
    private AimMode aimMode;
    private ItemEntity aimEntity;
    private boolean aimPointFallback;
    private float turnTotalDeg = 1.0F;
    private float turnArcSign = 1.0F;
    private ItemEntity dropTarget;
    private boolean directDropWalk;
    private double lastDropDistanceSq = Double.MAX_VALUE;
    private int cachedSaplingRadius = -1;
    private boolean noTreeFound;
    private TreeScanPhase treeScanPhase = TreeScanPhase.LEAVES;
    private long nextDelayMs = 100L;
    private long nextBreakDelayMs = 60L;
    private long lastFrameNs = 0L;
    private boolean cameraAimInitialized = false;
    private float rawCameraYaw = 0.0F;
    private float rawCameraPitch = 0.0F;
    private float lastAppliedCameraYaw = 0.0F;
    private float lastAppliedCameraPitch = 0.0F;
    private boolean isBreaking = false;

    public AppleFarmer() {
        super();
        settings(bypass, saplingType, silent, useBoneMeal, chopLogs, pickupDrops, takeFromChests, takeTools, radius, autoTool, highlight);
    }

    public static AppleFarmer getInstance() {
        return Instance.get(AppleFarmer.class);
    }

    @Override
    public void activate() {
        farmSpot = null;
        lastSaplingPos = null;
        breakTarget = null;
        lastBreakingPos = null;
        aimLossTicks = 0;
        walkScanTick = 0;
        rotationWaitTicks = 0;
        resetBreakNavigation();
        placeTarget = null;
        chestTarget = null;
        neededFromChest = null;
        neededToolFromChest = null;
        clearAimPoint();
        dropTarget = null;
        directDropWalk = false;
        lastFrameNs = 0L;
        cameraAimInitialized = false;
        isBreaking = false;
        noTreeFound = false;
        ignoredUntil.clear();
        recentlyBroken.clear();
        rollbackCounts.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        lastDropDistanceSq = Double.MAX_VALUE;
        treeScanPhase = TreeScanPhase.LEAVES;
        treeScanTimer.setMs(IDLE_TREE_SCAN_INTERVAL_MS);
        breakCooldownTimer.setMs(200L);
        actionTimer.setMs(200L);
        dirtPlacementTarget = null;
        dirtPlacementTimer.setMs(500L);
        cachedExistingSapling = null;
        cachedSaplingRadius = -1;
        saplingSearchTimer.setMs(250L);
        dropStuckTimer.reset();
        chestStuckTimer.reset();
        breakStuckTimer.reset();
    }

    @Override
    public void deactivate() {
        movement.halt();
        stopBreaking();
        lastSaplingPos = null;
        breakTarget = null;
        lastBreakingPos = null;
        aimLossTicks = 0;
        walkScanTick = 0;
        rotationWaitTicks = 0;
        resetBreakNavigation();
        placeTarget = null;
        chestTarget = null;
        neededFromChest = null;
        neededToolFromChest = null;
        clearAimPoint();
        dropTarget = null;
        directDropWalk = false;
        lastDropDistanceSq = Double.MAX_VALUE;
        lastFrameNs = 0L;
        cameraAimInitialized = false;
        noTreeFound = false;
        ignoredUntil.clear();
        recentlyBroken.clear();
        rollbackCounts.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        dirtPlacementTarget = null;
        cachedExistingSapling = null;
        cachedSaplingRadius = -1;
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    private ServerBypassConfig currentBypassConfig() {
        return ServerBypassConfig.resolve(bypass.getSelected());
    }

    private double effectiveReach(PveBypass.Profile profile, ServerBypassConfig cfg) {
        return Math.min(profile.reach, cfg.maxReach);
    }

    private void stopBreaking() {
        aimLossTicks = 0;
        if (isBreaking) {
            isBreaking = false;
            lastBreakingPos = null;
            if (mc.interactionManager != null) {
                mc.interactionManager.cancelBlockBreaking();
            }
        }
    }

    private void resetBreakNavigation() {
        breakStandOwner = null;
        breakStandCandidates.clear();
        breakStandIndex = 0;
        activeBreakStand = null;
        climbStandTarget = null;
        climbStandTicks = 0;
    }

    private boolean isRotationBlockingMove() {
        if (!silent.isValue()) return false;
        AngleConnection ac = AngleConnection.INSTANCE;
        return ac.getCurrentAngle() != null
                && ac.isLastMoveCorrection()
                && (ac.isReturning() || ac.isControlledBy(this));
    }

    private boolean waitForRotationReturnTick() {
        if (!isRotationBlockingMove()) {
            rotationWaitTicks = 0;
            return false;
        }
        rotationWaitTicks++;
        if (rotationWaitTicks > MAX_ROTATION_WAIT_TICKS) {
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return false;
        }
        return true;
    }

    private boolean isPlayerStopped() {
        if (mc.player == null) return true;
        Vec3d vel = mc.player.getVelocity();
        return (vel.x * vel.x + vel.z * vel.z) < 0.003;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        if (isRotationBlockingMove() && rotationWaitTicks <= MAX_ROTATION_WAIT_TICKS) return;

        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        ServerBypassConfig cfg = currentBypassConfig();
        double reach = effectiveReach(profile, cfg);

        if (dropTarget != null && dropTarget.isAlive()) {
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                event.setInput(applyOrganicPathInput(event.getInput(), cfg));
            } else if (directDropWalk || canWalkDirectlyTo(dropTarget.getEntityPos())) {
                event.setInput(walkDirectlyTo(dropTarget.getEntityPos(), event.getInput(), cfg, true));
            }
            return;
        }

        if (climbStandTarget != null && breakTarget != null) {
            event.setInput(walkDirectlyTo(Vec3d.ofBottomCenter(climbStandTarget), event.getInput(), cfg, true));
            return;
        }

        BlockPos target = chestTarget != null ? chestTarget : (breakTarget != null ? breakTarget : placeTarget);
        if (target != null) {
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                event.setInput(applyOrganicPathInput(event.getInput(), cfg));
                return;
            }
            Vec3d spot = target.equals(placeTarget) && !target.equals(farmSpot)
                    ? findTopSpotIfVisible(target, reach)
                    : findBlockVisibleSpot(target, mc.player.getEyePos(), reach, false);
            if (spot == null) {
                BlockPos walkTarget = (target.equals(breakTarget) && activeBreakStand != null) ? activeBreakStand : target;
                double dx = mc.player.getX() - (walkTarget.getX() + 0.5);
                double dz = mc.player.getZ() - (walkTarget.getZ() + 0.5);
                boolean needClimb = walkTarget.getY() > mc.player.getY() + 0.35;
                if (needClimb || (dx * dx + dz * dz) > STAND_ARRIVAL_RADIUS * STAND_ARRIVAL_RADIUS) {
                    Vec3d walkCenter = Vec3d.ofBottomCenter(walkTarget);
                    if (canWalkDirectlyTo(walkCenter)) {
                        event.setInput(walkDirectlyTo(walkCenter, event.getInput(), cfg, needClimb));
                    }
                }
            }
        }
    }

    private PlayerInput applyOrganicPathInput(PlayerInput original, ServerBypassConfig cfg) {
        PlayerInput raw = movement.applyInput(original);
        if (mc.player == null || cfg.moveNoiseDeg <= 0.1F || movement.getPath().isEmpty()) {
            return raw;
        }
        float forward = (raw.forward() ? 1.0F : 0.0F) - (raw.backward() ? 1.0F : 0.0F);
        float sideways = (raw.left() ? 1.0F : 0.0F) - (raw.right() ? 1.0F : 0.0F);
        if (forward == 0.0F && sideways == 0.0F) {
            return raw;
        }
        BlockPos dest = movement.getDestination();
        if (dest == null || mc.player.getBlockPos().getSquaredDistance(dest) < 5.0) {
            return raw;
        }
        double t = System.nanoTime() * 1.0E-9;
        double wander = (Math.sin(t * 1.7 + moveSeed) * 0.6 + Math.sin(t * 3.9 + noiseSeedA) * 0.4) * cfg.moveNoiseDeg;
        if (Math.abs(wander) < 1.5) {
            return raw;
        }
        float yaw = mc.player.getYaw();
        float sin = MathHelper.sin(yaw * 0.017453292F);
        float cos = MathHelper.cos(yaw * 0.017453292F);
        double worldX = sideways * cos - forward * sin;
        double worldZ = forward * cos + sideways * sin;
        double degrees = MathHelper.wrapDegrees(
                MoveUtil.getDegreesRelativeToView(new Vec3d(worldX, 0.0, worldZ), yaw) + wander);
        boolean sprint = raw.sprint() && Math.abs(degrees) < 42.0;
        PlayerInput base = new PlayerInput(false, false, false, false, raw.jump(), raw.sneak(), sprint);
        return MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F);
    }

    private PlayerInput walkDirectlyTo(Vec3d targetPos, PlayerInput original, ServerBypassConfig cfg, boolean allowLedgeJump) {
        Vec3d relative = targetPos.subtract(mc.player.getEntityPos());
        double horizSq = relative.x * relative.x + relative.z * relative.z;
        boolean stepUp = allowLedgeJump && targetPos.y > mc.player.getY() + 0.35;
        if (horizSq < 0.03 && !stepUp) {
            return original;
        }

        double degrees = MathHelper.wrapDegrees(
                MoveUtil.getDegreesRelativeToView(relative, mc.player.getYaw()));
        if (horizSq > 4.0 && cfg.moveNoiseDeg > 0.1F) {
            double t = System.nanoTime() * 1.0E-9;
            double wander = (Math.sin(t * 2.1 + moveSeed) * 0.65 + Math.cos(t * 4.3 + noiseSeedB) * 0.35) * cfg.moveNoiseDeg;
            degrees = MathHelper.wrapDegrees(degrees + wander);
        }

        boolean shouldJump = original.jump() || (mc.player.isOnGround() && (
                (stepUp && horizSq < 3.6) || (allowLedgeJump && mc.player.horizontalCollision)
        ));
        boolean sprint = mc.player.isOnGround()
                && !stepUp
                && Math.abs(degrees) < 42.0
                && horizSq > 2.4;
        PlayerInput base = new PlayerInput(false, false, false, false, shouldJump, false, sprint);
        return MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F);
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;

        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        ServerBypassConfig cfg = currentBypassConfig();
        double reach = effectiveReach(profile, cfg);

        if (chestTarget != null) {
            Vec3d spot = findBlockVisibleSpot(chestTarget, mc.player.getEyePos(), reach, true);
            updateBlockAim(chestTarget, spot, AimMode.CHEST, profile, cfg, reach);
        } else if (breakTarget != null) {
            Vec3d spot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, true);
            updateBlockAim(breakTarget, spot, AimMode.BREAK, profile, cfg, reach);
        } else if (dropTarget != null && dropTarget.isAlive()) {
            double ox = ((dropTarget.getId() & 7) - 3.5) * 0.025;
            double oz = (((dropTarget.getId() >> 3) & 7) - 3.5) * 0.025;
            Vec3d candidate = dropTarget.getEntityPos().add(ox, 0.32, oz);
            if (aimMode != AimMode.DROP || aimEntity != dropTarget || aimPoint == null
                    || aimPoint.squaredDistanceTo(candidate) > 0.25) {
                beginNewTurn(candidate);
                aimPoint = candidate;
            }
            aimMode = AimMode.DROP;
            aimBlock = null;
            aimEntity = dropTarget;
            applyRotation(profile, cfg, reach);
        } else if (placeTarget != null) {
            Vec3d spot = placeTarget.equals(farmSpot)
                    ? findBlockVisibleSpot(placeTarget, mc.player.getEyePos(), reach, true)
                    : findTopSpotIfVisible(placeTarget, reach);
            updateBlockAim(placeTarget, spot, AimMode.PLACE, profile, cfg, reach);
        } else {
            clearAimPoint();
            releaseRotation();
        }
    }

    private void beginNewTurn(Vec3d targetPoint) {
        if (targetPoint == null || mc.player == null) return;
        Angle from = activeAngle();
        Angle desired = MathAngle.calculateAngle(targetPoint);
        turnTotalDeg = (float) Math.max(1.0, AngleConnection.computeRotationDifference(from, desired));
        turnArcSign = random.nextBoolean() ? 1.0F : -1.0F;
    }

    private void updateBlockAim(BlockPos target, Vec3d visibleSpot, AimMode mode, PveBypass.Profile profile, ServerBypassConfig cfg, double reach) {
        if (visibleSpot == null) {
            if (silent.isValue()) {
                clearAimPoint();
                releaseRotation();
                return;
            }
            if (climbStandTarget != null) {
                aimBlock = null;
                aimMode = mode;
                aimEntity = null;
                aimPointFallback = true;
                aimPoint = Vec3d.ofCenter(climbStandTarget).add(0, 0.6, 0);
                releaseRotation();
                return;
            }
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                List<BlockPos> path = movement.getPath();
                Vec3d walkLook = Vec3d.ofCenter(path.get(Math.min(1, path.size() - 1))).add(0, 0.9, 0);
                aimBlock = null;
                aimMode = mode;
                aimEntity = null;
                aimPointFallback = true;
                aimPoint = walkLook;
                releaseRotation();
                return;
            }
        }

        boolean targetChanged = aimMode != mode || !target.equals(aimBlock);
        boolean pointInvalid = !targetChanged && !aimPointFallback
                && aimPoint != null
                && (mc.player.getEyePos().squaredDistanceTo(aimPoint) > reach * reach
                || !hasBlockLineOfSight(mc.player.getEyePos(), aimPoint, target));
        if (targetChanged || aimPoint == null || pointInvalid || (aimPointFallback && visibleSpot != null)) {
            aimBlock = target.toImmutable();
            aimMode = mode;
            aimEntity = null;
            aimPointFallback = visibleSpot == null;
            aimPoint = visibleSpot != null ? visibleSpot : Vec3d.ofCenter(target);
            if (targetChanged) {
                beginNewTurn(aimPoint);
            }
        }
        applyRotation(profile, cfg, reach);
    }

    private void applyRotation(PveBypass.Profile profile, ServerBypassConfig cfg, double reach) {
        if (silent.isValue()) {
            if (aimPoint != null) {
                Vec3d curvedPoint = computeNonLinearSilentPoint(aimPoint, cfg, reach);
                PveBypass.rotateTo(curvedPoint, profile, this);
            }
        } else {
            releaseRotation();
        }
    }

    private Vec3d computeNonLinearSilentPoint(Vec3d basePoint, ServerBypassConfig cfg, double reach) {
        Vec3d eyes = mc.player.getEyePos();
        Angle current = AngleConnection.INSTANCE.isControlledBy(this)
                ? AngleConnection.INSTANCE.getRotation()
                : activeAngle();
        Angle desired = MathAngle.calculateAngle(basePoint);
        Angle delta = MathAngle.calculateDelta(current, desired);
        double distDeg = Math.hypot(delta.getYaw(), delta.getPitch());

        double t = System.nanoTime() * 1.0E-9;
        double nearFactor = distDeg < 8.0 ? MathHelper.clamp(distDeg / 14.0, 0.15, 0.6) : 1.0;
        double driftYaw = (Math.sin(t * 2.4 + noiseSeedA) * 0.65 + Math.sin(t * 5.9 + noiseSeedB) * 0.35) * cfg.noiseAmp * nearFactor;
        double driftPitch = (Math.cos(t * 2.0 + noiseSeedB) * 0.65 + Math.cos(t * 5.1 + noiseSeedA) * 0.35) * cfg.noiseAmp * 0.7 * nearFactor;

        double jitterYaw = random.nextGaussian() * cfg.jitterAmp * nearFactor;
        double jitterPitch = random.nextGaussian() * cfg.jitterAmp * 0.75 * nearFactor;

        double arcYaw = 0.0;
        double arcPitch = 0.0;
        if (distDeg > 10.0 && turnTotalDeg > 12.0F) {
            double progress = MathHelper.clamp(1.0 - (distDeg / Math.max(turnTotalDeg, 1.0)), 0.0, 1.0);
            double sinArc = Math.sin(progress * Math.PI);
            double arcMag = sinArc * Math.min(distDeg, 55.0) * cfg.arcStrength * turnArcSign;
            double len = Math.max(distDeg, 1.0E-4);
            arcYaw = (-delta.getPitch() / len) * arcMag;
            arcPitch = (delta.getYaw() / len) * arcMag * 0.65;
        }

        float targetYaw = desired.getYaw() + (float) (arcYaw + driftYaw + jitterYaw);
        float targetPitch = MathHelper.clamp(
                desired.getPitch() + (float) (arcPitch + driftPitch + jitterPitch),
                -89.2F, 89.2F
        );
        Angle curved = new Angle(targetYaw, targetPitch);

        if (distDeg < 10.0 && aimBlock != null && !aimPointFallback) {
            if (raycastTargetWithAngle(curved, aimBlock, reach) == null) {
                return basePoint;
            }
        }
        double distToBase = Math.max(1.2, eyes.distanceTo(basePoint));
        return eyes.add(curved.toVector().multiply(distToBase));
    }

    private void releaseRotation() {
        if (isState() && silent.isValue()) {
            PveBypass.holdSilent(this, PveBypass.Profile.byName(bypass.getSelected()));
            return;
        }
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    private Vec3d stableInteractionSpot(BlockPos target, Vec3d currentSpot, double reach) {
        if (target != null && aimMode != AimMode.DROP && target.equals(aimBlock)
                && aimPoint != null && !aimPointFallback
                && mc.player.getEyePos().squaredDistanceTo(aimPoint) <= reach * reach
                && hasBlockLineOfSight(mc.player.getEyePos(), aimPoint, target)) {
            return aimPoint;
        }
        return currentSpot;
    }

    private void clearAimPoint() {
        aimPoint = null;
        aimBlock = null;
        aimMode = null;
        aimEntity = null;
        aimPointFallback = false;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;

        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        ServerBypassConfig cfg = currentBypassConfig();
        double reach = effectiveReach(profile, cfg);
        int rad = Math.round(radius.getValue());
        long now = System.currentTimeMillis();

        ignoredUntil.entrySet().removeIf(e -> e.getValue() <= now);
        recentlyBroken.entrySet().removeIf(e -> e.getValue() <= now);
        ignoredDrops.entrySet().removeIf(e -> e.getValue() <= now);
        checkedChests.entrySet().removeIf(e -> e.getValue() <= now);

        // Если саженец только что вырос в дерево — сразу снимаем idle-задержку скана
        if (lastSaplingPos != null && !isSapling(mc.world.getBlockState(lastSaplingPos).getBlock())) {
            lastSaplingPos = null;
            noTreeFound = false;
            rollbackCounts.clear();
            treeScanPhase = TreeScanPhase.LEAVES;
            treeScanTimer.setMs(IDLE_TREE_SCAN_INTERVAL_MS);
        }

        // 0. Работа с открытым сундуком
        if (mc.currentScreen instanceof GenericContainerScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            stopBreaking();
            movement.halt();
            if (!actionTimer.finished(nextDelayMs)) return;

            if (hasInventorySpace()) {
                int containerSlots = handler.getRows() * 9;
                for (int i = 0; i < containerSlots; i++) {
                    ItemStack stack = handler.getSlot(i).getStack();
                    if (stack.isEmpty() || !isUsefulResource(stack.getItem())) continue;
                    mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                    actionTimer.reset();
                    nextDelayMs = cfg.nextInteractDelayMs(random, profile);
                    return;
                }
            }

            if (chestTarget != null) {
                checkedChests.put(chestTarget, now + 15_000L);
                chestTarget = null;
            }
            neededFromChest = null;
            neededToolFromChest = null;
            mc.player.closeHandledScreen();
            actionTimer.reset();
            nextDelayMs = cfg.nextInteractDelayMs(random, profile) + 60L;
            return;
        }

        if (mc.player.isUsingItem() || mc.currentScreen != null) {
            stopBreaking();
            return;
        }

        // 0.5 Идём к сундуку за ресурсами
        if (chestTarget != null) {
            stopBreaking();
            clearDropTarget();
            if (chestStuckTimer.finished(7000L) || !isChestBlock(mc.world.getBlockState(chestTarget).getBlock())) {
                checkedChests.put(chestTarget, now + 15_000L);
                chestTarget = null;
                neededFromChest = null;
                neededToolFromChest = null;
            } else {
                Vec3d spot = stableInteractionSpot(
                        chestTarget,
                        findBlockVisibleSpot(chestTarget, mc.player.getEyePos(), reach, false),
                        reach
                );
                if (spot != null) {
                    rotationWaitTicks = 0;
                    movement.halt();
                    BlockHitResult serverHit = raycastTargetWithAngle(AngleConnection.INSTANCE.getServerAngle(), chestTarget, reach);
                    if (isBlockAimReady(chestTarget, spot, reach, serverHit, cfg, false) && actionTimer.finished(nextDelayMs)) {
                        BlockHitResult hit = serverHit != null ? serverHit : visibleHit(chestTarget, spot);
                        if (hit != null) {
                            actionTimer.reset();
                            nextDelayMs = cfg.nextInteractDelayMs(random, profile) + 90L;
                            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                            mc.player.swingHand(Hand.MAIN_HAND);
                        }
                    }
                } else {
                    releaseRotation();
                    if (waitForRotationReturnTick()) {
                        chestStuckTimer.reset();
                        return;
                    }
                    if (!movement.isActive() && !navigateToBestStand(chestTarget, null)) {
                        checkedChests.put(chestTarget, now + 15_000L);
                        chestTarget = null;
                        neededFromChest = null;
                        neededToolFromChest = null;
                        movement.halt();
                        return;
                    }
                    MoveResult chestMove = movement.tick(STAND_ARRIVAL_RADIUS);
                    if (chestMove == MoveResult.STUCK || chestMove == MoveResult.UNREACHABLE) {
                        checkedChests.put(chestTarget, now + 15_000L);
                        chestTarget = null;
                        neededFromChest = null;
                        neededToolFromChest = null;
                        movement.halt();
                    }
                }
                return;
            }
        }

        // 1. ВЫРУБКА ДЕРЕВА (всегда приоритетнее дропа — срубаем крону и ствол, чтобы всё упало на землю)
        if (breakTarget != null && !isTreeBlock(mc.world.getBlockState(breakTarget).getBlock())) {
            BlockPos finishedPos = breakTarget.toImmutable();
            if (isBreaking || finishedPos.equals(lastBreakingPos)) {
                recentlyBroken.put(finishedPos, now + ROLLBACK_WINDOW_MS);
                breakCooldownTimer.reset();
                nextBreakDelayMs = cfg.nextBreakDelayMs(random);
            }
            stopBreaking();
            breakTarget = null;
            resetBreakNavigation();
            movement.halt();
            noTreeFound = false;
            treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        }

        if (breakTarget == null) {
            breakTarget = acquireNextBreakTarget(rad, reach, now);
            if (breakTarget != null) {
                clearDropTarget();
                if (!breakTarget.equals(breakStandOwner)) {
                    resetBreakNavigation();
                }
                breakStuckTimer.reset();
                movement.halt();
            }
        }

        if (breakTarget != null) {
            clearDropTarget();
            placeTarget = null;
            if (breakStuckTimer.finished(2600L)) {
                ignoredUntil.put(breakTarget, now + 15_000L);
                stopBreaking();
                breakTarget = null;
                resetBreakNavigation();
                movement.halt();
                return;
            }

            Vec3d visibleSpot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false);
            if (visibleSpot == null) {
                BlockPos blocker = findBlockingTreeBlock(mc.player.getEyePos(), breakTarget, reach, now);
                if (blocker != null) {
                    breakTarget = blocker;
                    resetBreakNavigation();
                    breakStuckTimer.reset();
                    visibleSpot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false);
                }
            }
            visibleSpot = stableInteractionSpot(breakTarget, visibleSpot, reach);

            if (visibleSpot != null) {
                rotationWaitTicks = 0;
                walkScanTick = 0;
                if (activeBreakStand != null || climbStandTarget != null) {
                    resetBreakNavigation();
                }
                movement.halt();
                if (autoTool.isValue() && switchToolSafe(breakTarget, profile, cfg, rad)) {
                    stopBreaking();
                    return;
                }

                boolean startingNewBlock = !isBreaking || !breakTarget.equals(lastBreakingPos);
                if (startingNewBlock && !breakCooldownTimer.finished(nextBreakDelayMs)) {
                    return;
                }

                BlockHitResult serverHit = raycastTargetWithAngle(AngleConnection.INSTANCE.getServerAngle(), breakTarget, reach);
                if (!isBlockAimReady(breakTarget, visibleSpot, reach, serverHit, cfg, true)) {
                    aimLossTicks++;
                    if (aimLossTicks > MAX_AIM_LOSS_TICKS) {
                        stopBreaking();
                    }
                    return;
                }
                aimLossTicks = 0;

                BlockHitResult lookHit = serverHit != null ? serverHit : visibleHit(breakTarget, visibleSpot);
                if (lookHit == null) {
                    stopBreaking();
                    return;
                }

                if (!breakTarget.equals(lastBreakingPos)) {
                    stopBreaking();
                    lastBreakingPos = breakTarget.toImmutable();
                }

                if (mc.interactionManager.updateBlockBreakingProgress(breakTarget, lookHit.getSide())) {
                    isBreaking = true;
                    breakStuckTimer.reset();
                    mc.player.swingHand(Hand.MAIN_HAND);
                }
            } else {
                stopBreaking();
                releaseRotation();
                if (waitForRotationReturnTick()) {
                    breakStuckTimer.reset();
                    return;
                }
                if (++walkScanTick >= 2) {
                    walkScanTick = 0;
                    BlockPos closer = findImmediateReachableTreeBlock(reach, now);
                    if (closer != null && !closer.equals(breakTarget)) {
                        breakTarget = closer;
                        resetBreakNavigation();
                        breakStuckTimer.reset();
                        movement.halt();
                        return;
                    }
                }
                handleBreakNavigation(reach, now);
            }
            return;
        }

        stopBreaking();

        // 2. ПОДБОР ДРОПА (после вырубки дерева, только реально достижимый дроп)
        if (!pickupDrops.isValue() && dropTarget != null) {
            clearDropTarget();
        }
        if (pickupDrops.isValue()) {
            if (dropTarget != null && (!dropTarget.isAlive() || !canPickupItem(dropTarget.getStack()) || isDropTooHigh(dropTarget))) {
                clearDropTarget();
            }
            if (dropTarget != null) {
                double distanceSq = mc.player.squaredDistanceTo(dropTarget);
                if (distanceSq < lastDropDistanceSq - 0.15) {
                    dropStuckTimer.reset();
                    lastDropDistanceSq = distanceSq;
                }
            }
            if (dropTarget != null && dropStuckTimer.finished(DROP_STUCK_MS)) {
                ignoredDrops.put(dropTarget.getId(), now + DROP_IGNORE_MS);
                clearDropTarget();
            }
            if (dropTarget == null) {
                dropTarget = findNearestDrop(rad);
                directDropWalk = false;
                dropStuckTimer.reset();
                if (dropTarget != null) {
                    lastDropDistanceSq = mc.player.squaredDistanceTo(dropTarget);
                    movement.halt();
                }
            }
            if (dropTarget != null) {
                placeTarget = null;
                releaseRotation();
                if (waitForRotationReturnTick()) {
                    return;
                }

                BlockPos dropPos = dropTarget.getBlockPos();
                if (canWalkDirectlyTo(dropTarget.getEntityPos())) {
                    directDropWalk = true;
                    movement.halt();
                } else {
                    directDropWalk = false;
                    boolean dropMoved = !dropPos.equals(movement.getDestination());
                    if (!movement.isActive() || (dropMoved && repathTimer.finished(650L))) {
                        repathTimer.reset();
                        if (!movement.navigateTo(dropPos) || movement.getPath().isEmpty()) {
                            double dx = dropTarget.getX() - mc.player.getX();
                            double dz = dropTarget.getZ() - mc.player.getZ();
                            if ((dx * dx + dz * dz) <= 6.25 && dropTarget.getY() <= mc.player.getY() + 1.15) {
                                directDropWalk = true;
                                movement.halt();
                            } else {
                                ignoredDrops.put(dropTarget.getId(), now + DROP_IGNORE_MS);
                                clearDropTarget();
                            }
                            return;
                        }
                    }
                    MoveResult moveResult = movement.tick(DROP_ARRIVAL_RADIUS);
                    if (moveResult == MoveResult.ARRIVED) {
                        movement.halt();
                        if (canWalkDirectlyTo(dropTarget.getEntityPos())) {
                            directDropWalk = true;
                        } else {
                            ignoredDrops.put(dropTarget.getId(), now + DROP_IGNORE_MS);
                            clearDropTarget();
                        }
                    } else if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
                        ignoredDrops.put(dropTarget.getId(), now + DROP_IGNORE_MS);
                        clearDropTarget();
                    }
                }
                return;
            }
        }

        // 3. Рост саженца костной мукой
        BlockPos existingSapling = findExistingSapling(rad);
        if (existingSapling != null) {
            farmSpot = existingSapling;
            lastSaplingPos = existingSapling.toImmutable();
            placeTarget = existingSapling;
            if (!useBoneMeal.isValue()) return;

            if (!hasItemAnywhere(Items.BONE_MEAL)) {
                if (tryStartChestRestock(Items.BONE_MEAL, rad)) return;
                warnMissing("костной муки");
                return;
            }

            Vec3d spot = stableInteractionSpot(
                    existingSapling,
                    findBlockVisibleSpot(existingSapling, mc.player.getEyePos(), reach, false),
                    reach
            );
            if (spot == null) {
                releaseRotation();
                if (waitForRotationReturnTick()) return;
                if (!movement.isActive() || !existingSapling.equals(movement.getDestination())) {
                    movement.navigateTo(existingSapling);
                }
                MoveResult saplingMove = movement.tick(Math.max(1.2, reach - 0.8));
                if (saplingMove == MoveResult.STUCK || saplingMove == MoveResult.UNREACHABLE) {
                    movement.halt();
                }
                return;
            }
            rotationWaitTicks = 0;
            movement.halt();
            BlockHitResult serverHit = raycastTargetWithAngle(AngleConnection.INSTANCE.getServerAngle(), existingSapling, reach);
            if (!isBlockAimReady(existingSapling, spot, reach, serverHit, cfg, false)) return;
            BlockHitResult hit = serverHit != null ? serverHit : visibleHit(existingSapling, spot);
            if (hit == null) return;
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.BONE_MEAL, profile, cfg)) {
                actionTimer.reset();
                nextDelayMs = cfg.nextInteractDelayMs(random, profile);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        // 4. Посадка нового саженца
        if (!hasSaplingAnywhere()) {
            Item wanted = switch (saplingType.getSelected()) {
                case "Тёмный дуб" -> Items.DARK_OAK_SAPLING;
                default -> Items.OAK_SAPLING;
            };
            if (tryStartChestRestock(wanted, rad)) return;
            warnMissing("саженцев (" + saplingType.getSelected() + ")");
            movement.halt();
            return;
        }

        BlockPos soil = resolvePlantSoil(rad);
        if (soil == null) {
            if (dirtPlacementTarget != null
                    && (!mc.world.getBlockState(dirtPlacementTarget).isAir()
                    || !AStarPathfinder.isStandable(dirtPlacementTarget)
                    || !mc.world.getBlockState(dirtPlacementTarget.up()).isAir()
                    || !isTreeClearanceValid(dirtPlacementTarget.up()))) {
                dirtPlacementTarget = null;
            }
            if (dirtPlacementTarget == null && dirtPlacementTimer.finished(400L)) {
                dirtPlacementTimer.reset();
                dirtPlacementTarget = resolveDirtPlacement(rad);
            }

            BlockPos dirtPos = dirtPlacementTarget;
            if (dirtPos == null) {
                placeTarget = null;
                movement.halt();
                warnMissing("свободного места для земли");
                return;
            }
            if (!hasItemAnywhere(Items.DIRT)) {
                ItemEntity dirtDrop = pickupDrops.isValue() ? findNearestDrop(rad, Items.DIRT) : null;
                if (dirtDrop != null) {
                    dropTarget = dirtDrop;
                    directDropWalk = false;
                    lastDropDistanceSq = mc.player.squaredDistanceTo(dirtDrop);
                    dropStuckTimer.reset();
                    movement.halt();
                    return;
                }
                if (tryStartChestRestock(Items.DIRT, rad)) return;
                placeTarget = null;
                movement.halt();
                warnMissing("земли для посадки");
                return;
            }

            farmSpot = dirtPos.up();
            BlockPos support = dirtPos.down();
            placeTarget = support;
            Vec3d topSpot = stableInteractionSpot(support, findTopSpotIfVisible(support, reach), reach);
            if (topSpot == null) {
                releaseRotation();
                if (waitForRotationReturnTick()) return;
                if (!movement.isActive() && !navigateToBestStand(support, dirtPos)) {
                    dirtPlacementTarget = null;
                    placeTarget = null;
                    movement.halt();
                    return;
                }
                MoveResult dirtMove = movement.tick(STAND_ARRIVAL_RADIUS);
                if (dirtMove == MoveResult.STUCK || dirtMove == MoveResult.UNREACHABLE) {
                    dirtPlacementTarget = null;
                    placeTarget = null;
                    movement.halt();
                }
                return;
            }
            rotationWaitTicks = 0;
            movement.halt();
            if (!isAimAligned(topSpot, cfg)) return;
            BlockHitResult dirtHit = new BlockHitResult(topSpot, Direction.UP, support, false);
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.DIRT, profile, cfg)) {
                actionTimer.reset();
                nextDelayMs = cfg.nextInteractDelayMs(random, profile);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, dirtHit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        dirtPlacementTarget = null;
        farmSpot = soil.up();
        placeTarget = soil;

        BlockPos saplingPos = soil.up();
        Vec3d topSpot = stableInteractionSpot(soil, findTopSpotIfVisible(soil, reach), reach);
        if (topSpot == null) {
            releaseRotation();
            if (waitForRotationReturnTick()) return;
            if (!movement.isActive() && !navigateToBestStand(soil, saplingPos)) {
                movement.halt();
                return;
            }
            MoveResult plantMove = movement.tick(STAND_ARRIVAL_RADIUS);
            if (plantMove == MoveResult.STUCK || plantMove == MoveResult.UNREACHABLE) {
                movement.halt();
            }
            return;
        }
        rotationWaitTicks = 0;
        movement.halt();
        if (!isAimAligned(topSpot, cfg)) return;
        BlockHitResult hit = new BlockHitResult(topSpot, Direction.UP, soil, false);
        if (actionTimer.finished(nextDelayMs) && selectSaplingSafe(profile, cfg)) {
            actionTimer.reset();
            nextDelayMs = cfg.nextInteractDelayMs(random, profile);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void clearDropTarget() {
        if (dropTarget != null || directDropWalk) {
            dropTarget = null;
            directDropWalk = false;
            lastDropDistanceSq = Double.MAX_VALUE;
            movement.halt();
        }
    }

    private boolean isDropTooHigh(ItemEntity entity) {
        if (mc.player == null || entity == null) return true;
        return entity.getY() > mc.player.getY() + 1.85;
    }

    private boolean isRolledBackBlock(BlockPos pos, long now) {
        Long brokenUntil = recentlyBroken.get(pos);
        if (brokenUntil != null && brokenUntil > now) {
            recentlyBroken.remove(pos);
            BlockPos immutable = pos.toImmutable();
            int count = rollbackCounts.merge(immutable, 1, Integer::sum);
            long ignoreTime = count >= 2 ? 90_000L : 25_000L;
            ignoredUntil.put(immutable, now + ignoreTime);
            return true;
        }
        return false;
    }

    private BlockPos acquireNextBreakTarget(int rad, double reach, long now) {
        BlockPos immediate = findImmediateReachableTreeBlock(reach, now);
        if (immediate != null) {
            noTreeFound = false;
            return immediate;
        }

        long interval = noTreeFound ? IDLE_TREE_SCAN_INTERVAL_MS : TREE_SCAN_INTERVAL_MS;
        if (!treeScanTimer.finished(interval)) {
            return null;
        }
        treeScanTimer.reset();

        BlockPos target = scanAndSelectReachableTarget(rad, reach, now);
        if (target != null) {
            noTreeFound = false;
            return target;
        }

        if (treeScanPhase == TreeScanPhase.LEAVES && chopLogs.isValue()) {
            treeScanPhase = TreeScanPhase.LOGS;
            BlockPos immediateLog = findImmediateReachableTreeBlock(reach, now);
            if (immediateLog != null) {
                noTreeFound = false;
                return immediateLog;
            }
            BlockPos logTarget = scanAndSelectReachableTarget(rad, reach, now);
            if (logTarget != null) {
                noTreeFound = false;
                return logTarget;
            }
        }

        treeScanPhase = TreeScanPhase.LEAVES;
        noTreeFound = true;
        farmSpot = null;
        return null;
    }

    private BlockPos scanAndSelectReachableTarget(int rad, double reach, long now) {
        BlockPos origin = mc.player.getBlockPos();
        Vec3d eyes = mc.player.getEyePos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();

        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dz = -rad; dz <= rad; dz++) {
                if (dx * dx + dz * dz > rad * rad) continue;
                for (int dy = TREE_SCAN_MIN_DY; dy <= TREE_SCAN_MAX_DY; dy++) {
                    mutable.set(ox + dx, oy + dy, oz + dz);
                    if (ignoredUntil.containsKey(mutable)) continue;
                    Block block = mc.world.getBlockState(mutable).getBlock();
                    if (!isCurrentScanTarget(block)) continue;
                    if (isRolledBackBlock(mutable, now)) continue;
                    candidates.add(mutable.toImmutable());
                }
            }
        }
        if (candidates.isEmpty()) return null;

        candidates.sort(Comparator.comparingDouble(pos -> {
            double distSq = eyes.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            double heightDelta = pos.getY() - oy;
            double heightPenalty = heightDelta > reach + 1.4 ? 1500.0 + heightDelta * 25.0
                    : (heightDelta > 3.0 ? (heightDelta - 3.0) * 12.0 : 0.0);
            return distSq + heightPenalty;
        }));

        int skipped = 0;
        for (BlockPos candidate : candidates) {
            if (findBlockVisibleSpot(candidate, eyes, reach, false) != null) {
                return candidate;
            }
            BlockPos blocker = populateBreakStandCandidates(candidate, reach, now);
            if (blocker != null) {
                resetBreakNavigation();
                return blocker;
            }
            if (hasNavigableBreakStand()) {
                return candidate;
            }
            ignoredUntil.put(candidate, now + UNREACHABLE_IGNORE_MS);
            resetBreakNavigation();
            if (++skipped >= MAX_UNREACHABLE_SKIP_PER_TICK) {
                break;
            }
        }
        return null;
    }

    private boolean hasNavigableBreakStand() {
        BlockPos playerPos = mc.player.getBlockPos();
        for (BlockPos candidate : breakStandCandidates) {
            if (!candidate.equals(playerPos) && !isAlreadyAtStand(candidate)) {
                return true;
            }
        }
        return false;
    }

    private Box safeInteractionBox(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        VoxelShape shape = state.getOutlineShape(mc.world, pos);
        Box raw = shape.isEmpty() ? new Box(pos) : shape.getBoundingBox().offset(pos);
        double dx = Math.min(0.06, (raw.maxX - raw.minX) * 0.16);
        double dy = Math.min(0.06, (raw.maxY - raw.minY) * 0.16);
        double dz = Math.min(0.06, (raw.maxZ - raw.minZ) * 0.16);
        return raw.contract(dx, dy, dz);
    }

    private boolean hasBlockLineOfSight(Vec3d eyes, Vec3d point, BlockPos target) {
        BlockHitResult result = mc.world.raycast(new RaycastContext(
                eyes, point,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                mc.player));
        return result == null || result.getType() != HitResult.Type.BLOCK || result.getBlockPos().equals(target);
    }

    private Vec3d findBlockVisibleSpot(BlockPos pos, Vec3d eyes, double reach, boolean humanized) {
        if (mc.world == null || mc.player == null || pos == null || eyes == null) {
            return null;
        }
        double reachSq = reach * reach;
        Box box = safeInteractionBox(pos);
        Vec3d closest = new Vec3d(
                MathHelper.clamp(eyes.x, box.minX, box.maxX),
                MathHelper.clamp(eyes.y, box.minY, box.maxY),
                MathHelper.clamp(eyes.z, box.minZ, box.maxZ)
        );
        if (eyes.squaredDistanceTo(closest) > reachSq) {
            return null;
        }

        Vec3d center = box.getCenter();
        Vec3d[] preferred = {
                new Vec3d(center.x, box.minY, center.z),
                new Vec3d(center.x, box.maxY, center.z),
                new Vec3d(box.minX, center.y, center.z),
                new Vec3d(box.maxX, center.y, center.z),
                new Vec3d(center.x, center.y, box.minZ),
                new Vec3d(center.x, center.y, box.maxZ),
                center
        };

        Vec3d chosen = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Vec3d candidate : preferred) {
            double distSq = eyes.squaredDistanceTo(candidate);
            if (distSq <= reachSq && distSq < bestDistSq && hasBlockLineOfSight(eyes, candidate, pos)) {
                bestDistSq = distSq;
                chosen = candidate;
            }
        }

        if (chosen == null) {
            Vec3d insetClosest = closest.lerp(center, 0.32);
            if (eyes.squaredDistanceTo(insetClosest) <= reachSq && hasBlockLineOfSight(eyes, insetClosest, pos)) {
                chosen = insetClosest;
            } else if (hasBlockLineOfSight(eyes, closest, pos)) {
                chosen = closest;
            }
        }

        if (chosen == null || !humanized) {
            return chosen;
        }

        Box inner = box.contract(
                Math.min(0.08, (box.maxX - box.minX) * 0.2),
                Math.min(0.08, (box.maxY - box.minY) * 0.2),
                Math.min(0.08, (box.maxZ - box.minZ) * 0.2)
        );
        double jitterRadius = 0.08;
        Vec3d offsetPoint = new Vec3d(
                MathHelper.clamp(chosen.x + (random.nextDouble() * 2.0 - 1.0) * jitterRadius, inner.minX, inner.maxX),
                MathHelper.clamp(chosen.y + (random.nextDouble() * 2.0 - 1.0) * jitterRadius, inner.minY, inner.maxY),
                MathHelper.clamp(chosen.z + (random.nextDouble() * 2.0 - 1.0) * jitterRadius, inner.minZ, inner.maxZ)
        );
        if (eyes.squaredDistanceTo(offsetPoint) <= reachSq && hasBlockLineOfSight(eyes, offsetPoint, pos)) {
            return offsetPoint;
        }
        return chosen;
    }

    private BlockPos findImmediateReachableTreeBlock(double reach, long now) {
        Vec3d eyes = mc.player.getEyePos();
        double candidateMaxSq = (reach + 1.0) * (reach + 1.0);

        BlockHitResult currentHit = raycastActive(reach);
        if (currentHit != null && currentHit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = currentHit.getBlockPos();
            if (!ignoredUntil.containsKey(hitPos)
                    && isCurrentScanTarget(mc.world.getBlockState(hitPos).getBlock())
                    && !isRolledBackBlock(hitPos, now)) {
                if (findBlockVisibleSpot(hitPos, eyes, reach, false) != null) {
                    return hitPos.toImmutable();
                }
            }
        }

        int range = MathHelper.ceil(reach) + 1;
        int minX = MathHelper.floor(eyes.x - range);
        int maxX = MathHelper.floor(eyes.x + range);
        int minY = MathHelper.floor(eyes.y - range);
        int maxY = MathHelper.floor(eyes.y + range);
        int minZ = MathHelper.floor(eyes.z - range);
        int maxZ = MathHelper.floor(eyes.z + range);

        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mutable.set(x, y, z);
                    if (ignoredUntil.containsKey(mutable)) continue;
                    Block block = mc.world.getBlockState(mutable).getBlock();
                    if (!isCurrentScanTarget(block)) continue;
                    if (isRolledBackBlock(mutable, now)) continue;
                    if (eyes.squaredDistanceTo(x + 0.5, y + 0.5, z + 0.5) <= candidateMaxSq) {
                        candidates.add(mutable.toImmutable());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return null;

        Angle reference = activeAngle();
        candidates.sort(Comparator.comparingDouble(pos -> {
            Vec3d center = Vec3d.ofCenter(pos);
            double angleDiff = AngleConnection.computeRotationDifference(reference, MathAngle.calculateAngle(center));
            return angleDiff + Math.sqrt(eyes.squaredDistanceTo(center)) * 2.2;
        }));

        int checked = 0;
        for (BlockPos pos : candidates) {
            if (++checked > TREE_SCAN_RAYCAST_BUDGET) break;
            if (findBlockVisibleSpot(pos, eyes, reach, false) != null) {
                return pos;
            }
        }
        return null;
    }

    private void handleBreakNavigation(double reach, long now) {
        if (!breakTarget.equals(breakStandOwner)) {
            BlockPos blocker = populateBreakStandCandidates(breakTarget, reach, now);
            if (blocker != null) {
                breakTarget = blocker;
                resetBreakNavigation();
                breakStuckTimer.reset();
                populateBreakStandCandidates(breakTarget, reach, now);
            }
        }

        if (climbStandTarget != null) {
            climbStandTicks++;
            if (isAlreadyAtStand(climbStandTarget)
                    || findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false) != null) {
                climbStandTarget = null;
                climbStandTicks = 0;
                activeBreakStand = null;
                breakStuckTimer.reset();
                return;
            }
            if (climbStandTicks >= MAX_CLIMB_SETTLE_TICKS) {
                climbStandTarget = null;
                climbStandTicks = 0;
                activeBreakStand = null;
                if (!advanceToNextBreakStand()) {
                    ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                    breakTarget = null;
                    resetBreakNavigation();
                    treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                }
            }
            return;
        }

        if (activeBreakStand == null) {
            if (!advanceToNextBreakStand()) {
                ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                breakTarget = null;
                resetBreakNavigation();
                movement.halt();
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                return;
            }
        } else if (!movement.isActive()) {
            if (!movement.navigateTo(activeBreakStand) || movement.getPath().isEmpty()) {
                if (activeBreakStand.getY() > mc.player.getY() + 0.35
                        && canWalkDirectlyTo(Vec3d.ofBottomCenter(activeBreakStand))) {
                    climbStandTarget = activeBreakStand;
                    climbStandTicks = 0;
                    movement.halt();
                    return;
                }
                movement.halt();
                activeBreakStand = null;
                if (!advanceToNextBreakStand()) {
                    ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                    breakTarget = null;
                    resetBreakNavigation();
                    treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                }
                return;
            }
        }

        MoveResult moveResult = movement.tick(STAND_ARRIVAL_RADIUS);
        if (moveResult == MoveResult.MOVING) {
            breakStuckTimer.reset();
        } else if (moveResult == MoveResult.ARRIVED) {
            movement.halt();
            if (findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false) != null) {
                activeBreakStand = null;
                breakStuckTimer.reset();
                return;
            }
            if (activeBreakStand != null && activeBreakStand.getY() > mc.player.getY() + 0.35) {
                climbStandTarget = activeBreakStand;
                climbStandTicks = 0;
                breakStuckTimer.reset();
                return;
            }
            activeBreakStand = null;
            breakStuckTimer.reset();
            if (!advanceToNextBreakStand()) {
                ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                breakTarget = null;
                resetBreakNavigation();
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
            }
        } else if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
            movement.halt();
            activeBreakStand = null;
            breakStuckTimer.reset();
            if (!advanceToNextBreakStand()) {
                ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                breakTarget = null;
                resetBreakNavigation();
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
            }
        }
    }

    private BlockPos populateBreakStandCandidates(BlockPos target, double reach, long now) {
        resetBreakNavigation();
        breakStandOwner = target.toImmutable();

        double safeReach = Math.max(1.5, reach - 0.06);
        double safeReachSq = safeReach * safeReach;
        List<BlockPos> raw = new ArrayList<>(AStarPathfinder.resolveStandPositions(target));

        int playerY = mc.player.getBlockPos().getY();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 1; dy <= 2; dy++) {
                    BlockPos elevated = new BlockPos(target.getX() + dx, playerY + dy, target.getZ() + dz);
                    if (AStarPathfinder.isStandable(elevated) && !raw.contains(elevated)) {
                        raw.add(elevated);
                    }
                }
            }
        }

        BlockPos closestBlockedBlocker = null;
        double closestBlockedDist = Double.MAX_VALUE;
        for (BlockPos stand : raw) {
            BlockPos immutable = stand.toImmutable();
            if (breakStandCandidates.contains(immutable)) continue;
            if (eyeDistanceSqToBlock(immutable, target) > safeReachSq) continue;

            Vec3d standEyes = new Vec3d(immutable.getX() + 0.5, immutable.getY() + 1.62, immutable.getZ() + 0.5);
            if (findBlockVisibleSpot(target, standEyes, safeReach, false) != null) {
                breakStandCandidates.add(immutable);
            } else if (breakStandCandidates.isEmpty()) {
                BlockPos blocker = findBlockingTreeBlock(standEyes, target, safeReach, now);
                if (blocker != null) {
                    double d = standEyes.squaredDistanceTo(Vec3d.ofCenter(blocker));
                    if (d < closestBlockedDist) {
                        closestBlockedDist = d;
                        closestBlockedBlocker = blocker;
                    }
                }
            }
        }

        return breakStandCandidates.isEmpty() ? closestBlockedBlocker : null;
    }

    private double eyeDistanceSqToBlock(BlockPos stand, BlockPos target) {
        double ex = stand.getX() + 0.5;
        double ey = stand.getY() + 1.62;
        double ez = stand.getZ() + 0.5;
        double nx = MathHelper.clamp(ex, target.getX(), target.getX() + 1.0);
        double ny = MathHelper.clamp(ey, target.getY(), target.getY() + 1.0);
        double nz = MathHelper.clamp(ez, target.getZ(), target.getZ() + 1.0);
        double dx = ex - nx;
        double dy = ey - ny;
        double dz = ez - nz;
        return dx * dx + dy * dy + dz * dz;
    }

    private boolean advanceToNextBreakStand() {
        BlockPos playerPos = mc.player.getBlockPos();
        while (breakStandIndex < breakStandCandidates.size()) {
            BlockPos candidate = breakStandCandidates.get(breakStandIndex++);
            if (candidate.equals(playerPos) || isAlreadyAtStand(candidate)) {
                continue;
            }
            if (movement.navigateTo(candidate) && !movement.getPath().isEmpty()) {
                activeBreakStand = candidate;
                breakStuckTimer.reset();
                return true;
            }
            if (candidate.getY() > mc.player.getY() + 0.35 && canWalkDirectlyTo(Vec3d.ofBottomCenter(candidate))) {
                activeBreakStand = candidate;
                climbStandTarget = candidate;
                climbStandTicks = 0;
                breakStuckTimer.reset();
                movement.halt();
                return true;
            }
            movement.halt();
        }
        activeBreakStand = null;
        return false;
    }

    private boolean isAlreadyAtStand(BlockPos stand) {
        if (Math.abs(mc.player.getY() - stand.getY()) > 0.35) {
            return false;
        }
        double dx = (stand.getX() + 0.5) - mc.player.getX();
        double dz = (stand.getZ() + 0.5) - mc.player.getZ();
        return (dx * dx + dz * dz) <= STAND_ARRIVAL_RADIUS * STAND_ARRIVAL_RADIUS;
    }

    private boolean navigateToBestStand(BlockPos target, BlockPos blockedCell) {
        for (BlockPos stand : AStarPathfinder.resolveStandPositions(target)) {
            if (stand.equals(blockedCell) || isAlreadyAtStand(stand)) continue;
            if (movement.navigateTo(stand) && !movement.getPath().isEmpty()) {
                return true;
            }
            movement.halt();
        }
        return false;
    }

    private boolean hasInventorySpace() {
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) return true;
        }
        return false;
    }

    private boolean canPickupItem(ItemStack drop) {
        if (drop.isEmpty()) return false;
        for (int i = 0; i < 36; i++) {
            ItemStack slot = mc.player.getInventory().getStack(i);
            if (slot.isEmpty()) return true;
            if (slot.getItem() == drop.getItem() && slot.getCount() < slot.getMaxCount()) {
                return true;
            }
        }
        return false;
    }

    private void warnMissing(String what) {
        if (notifyTimer.finished(8000L)) {
            notifyTimer.reset();
            Chat.warn("AppleFarmer: не хватает " + what + "!");
        }
    }

    private boolean tryStartChestRestock(Item needed, int rad) {
        if (!takeFromChests.isValue()) return false;
        return startChestRestock(needed, null, rad);
    }

    private boolean tryStartToolRestock(Class<? extends Item> toolType, int rad) {
        return takeTools.isValue()
                && takeFromChests.isValue()
                && startChestRestock(null, toolType, rad);
    }

    private boolean startChestRestock(Item needed, Class<? extends Item> toolType, int rad) {
        BlockPos chest = findNearestChest(rad);
        if (chest == null) return false;
        chestTarget = chest;
        neededFromChest = needed;
        neededToolFromChest = toolType;
        chestStuckTimer.reset();
        releaseRotation();
        navigateToBestStand(chest, null);
        Chat.info("AppleFarmer: иду к сундуку за ресурсами...");
        return true;
    }

    private BlockPos findNearestChest(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (checkedChests.containsKey(pos)) continue;
                    if (!isChestBlock(mc.world.getBlockState(pos).getBlock())) continue;
                    double d = origin.getSquaredDistance(pos);
                    if (d < bestDist) {
                        bestDist = d;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private boolean isChestBlock(Block b) {
        return b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL;
    }

    private boolean isUsefulResource(Item item) {
        if (neededToolFromChest != null) return neededToolFromChest.isInstance(item);
        return neededFromChest != null && item == neededFromChest;
    }

    private Angle activeAngle() {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server != null) {
            return server;
        }
        return silent.isValue() && AngleConnection.INSTANCE.isControlledBy(this)
                ? AngleConnection.INSTANCE.getRotation()
                : MathAngle.cameraAngle();
    }

    private BlockHitResult raycastWithAngle(Angle angle, double reach) {
        if (mc.player == null || mc.world == null || angle == null) return null;
        Vec3d eyes = mc.player.getEyePos();
        Vec3d end = eyes.add(angle.toVector().multiply(reach));
        return mc.world.raycast(new RaycastContext(
                eyes, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
    }

    private BlockHitResult raycastTargetWithAngle(Angle angle, BlockPos target, double reach) {
        BlockHitResult hit = raycastWithAngle(angle, reach);
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target)) {
            return hit;
        }
        return null;
    }

    private BlockHitResult raycastActive(double reach) {
        return raycastWithAngle(activeAngle(), reach);
    }

    private BlockHitResult visibleHit(BlockPos target, Vec3d spot) {
        if (target == null || spot == null) return null;
        return new BlockHitResult(spot, BlockInteractionHelper.resolveFace(target, spot), target, false);
    }

    private boolean isBlockAimReady(BlockPos target, Vec3d spot, double reach, BlockHitResult serverHit, ServerBypassConfig cfg, boolean requireStrictBreakHit) {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null || spot == null) return false;

        if (silent.isValue()) {
            if (!AngleConnection.INSTANCE.isControlledBy(this)) return false;
            Angle current = AngleConnection.INSTANCE.getRotation();
            if (serverHit != null) {
                if (raycastTargetWithAngle(current, target, reach) != null) {
                    return true;
                }
                return AngleConnection.computeRotationDifference(MathAngle.calculateAngle(spot), current) <= cfg.aimToleranceDeg;
            }
            if (requireStrictBreakHit && cfg.strictServerRaycast) {
                return false;
            }
            Angle desired = MathAngle.calculateAngle(spot);
            return AngleConnection.computeRotationDifference(desired, server) <= cfg.aimToleranceDeg
                    && AngleConnection.computeRotationDifference(desired, current) <= cfg.aimToleranceDeg;
        }

        Angle camera = MathAngle.cameraAngle();
        if (serverHit != null) {
            if (raycastTargetWithAngle(camera, target, reach) != null) {
                return true;
            }
            return AngleConnection.computeRotationDifference(MathAngle.calculateAngle(spot), camera) <= cfg.aimToleranceDeg;
        }
        if (requireStrictBreakHit && cfg.strictServerRaycast) {
            return false;
        }
        Angle desired = MathAngle.calculateAngle(spot);
        return AngleConnection.computeRotationDifference(desired, server) <= cfg.aimToleranceDeg
                && AngleConnection.computeRotationDifference(desired, camera) <= cfg.aimToleranceDeg;
    }

    private boolean isAimAligned(Vec3d spot, ServerBypassConfig cfg) {
        if (spot == null) return false;
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null) return false;
        Angle desired = MathAngle.calculateAngle(spot);
        if (AngleConnection.computeRotationDifference(desired, server) > cfg.aimToleranceDeg) {
            return false;
        }
        if (silent.isValue()) {
            return AngleConnection.INSTANCE.isControlledBy(this)
                    && AngleConnection.computeRotationDifference(desired, AngleConnection.INSTANCE.getRotation()) <= cfg.aimToleranceDeg;
        }
        return AngleConnection.computeRotationDifference(desired, MathAngle.cameraAngle()) <= cfg.aimToleranceDeg;
    }

    private boolean hasItemAnywhere(Item item) {
        return InventoryUtils.findItemInHotbar(item) != -1 || InventoryUtils.findItemInInventory(item) != -1;
    }

    private boolean hasSaplingAnywhere() {
        return switch (saplingType.getSelected()) {
            case "Дуб" -> hasItemAnywhere(Items.OAK_SAPLING);
            case "Тёмный дуб" -> hasItemAnywhere(Items.DARK_OAK_SAPLING);
            default -> hasItemAnywhere(Items.OAK_SAPLING)
                    || hasItemAnywhere(Items.DARK_OAK_SAPLING)
                    || hasItemAnywhere(Items.PALE_OAK_SAPLING);
        };
    }

    private boolean canWalkDirectlyTo(Vec3d targetPos) {
        if (mc.player == null || mc.world == null) return false;
        double dy = targetPos.y - mc.player.getY();
        if (dy > 1.15 || dy < -1.5) return false;

        double dx = targetPos.x - mc.player.getX();
        double dz = targetPos.z - mc.player.getZ();
        double horizSq = dx * dx + dz * dz;
        double maxDistSq = (dy > 0.35 || dy < -0.5) ? 12.25 : 36.0;
        if (horizSq > maxDistSq) return false;

        double rayY = Math.max(mc.player.getY(), targetPos.y) + 0.55;
        Vec3d start = new Vec3d(mc.player.getX(), rayY, mc.player.getZ());
        Vec3d end = new Vec3d(targetPos.x, rayY, targetPos.z);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player
        ));
        return hit.getType() == HitResult.Type.MISS;
    }

    private ItemEntity findNearestDrop(int rad) {
        return findNearestDrop(rad, null);
    }

    private ItemEntity findNearestDrop(int rad, Item requiredItem) {
        List<ItemEntity> items = mc.world.getEntitiesByClass(
                ItemEntity.class,
                mc.player.getBoundingBox().expand(rad),
                e -> e.isAlive()
                        && !ignoredDrops.containsKey(e.getId())
                        && !isDropTooHigh(e)
                        && canPickupItem(e.getStack())
                        && (requiredItem != null
                        ? e.getStack().getItem() == requiredItem
                        : isWantedDrop(e.getStack().getItem()))
        );
        Comparator<ItemEntity> nearest = Comparator.comparingDouble(e -> mc.player.squaredDistanceTo(e));
        ItemEntity visible = items.stream()
                .filter(e -> canWalkDirectlyTo(e.getEntityPos()))
                .min(nearest)
                .orElse(null);
        return visible != null ? visible : items.stream().min(nearest).orElse(null);
    }

    private Vec3d findTopSpotIfVisible(BlockPos soil, double reach) {
        Vec3d eyes = mc.player.getEyePos();
        if (eyes.y <= soil.getY() + 1.02) {
            return null;
        }
        Vec3d top = Vec3d.ofCenter(soil).add(0, 0.5, 0);
        if (eyes.squaredDistanceTo(top) > reach * reach) {
            return null;
        }
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, top, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
        if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(soil)) {
            return top;
        }
        return null;
    }

    private BlockPos findBlockingTreeBlock(Vec3d eyes, BlockPos target, double reach, long now) {
        Vec3d center = Vec3d.ofCenter(target);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, center, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            if (!hitPos.equals(target)
                    && !ignoredUntil.containsKey(hitPos)
                    && isCurrentScanTarget(mc.world.getBlockState(hitPos).getBlock())
                    && !isRolledBackBlock(hitPos, now)
                    && findBlockVisibleSpot(hitPos, eyes, reach, false) != null) {
                return hitPos.toImmutable();
            }
        }
        return null;
    }

    private boolean switchToolSafe(BlockPos pos, PveBypass.Profile profile, ServerBypassConfig cfg, int rad) {
        BlockState state = mc.world.getBlockState(pos);
        Class<? extends Item> requiredType = isLog(state.getBlock()) ? AxeItem.class : HoeItem.class;
        int bestSlot = -1;
        float bestSpeed = -1.0F;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !requiredType.isInstance(stack.getItem())) continue;
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = i;
            }
        }

        if (bestSlot == -1) {
            if (tryStartToolRestock(requiredType, rad)) {
                return true;
            }
            warnMissing(requiredType == AxeItem.class ? "топора" : "мотыги");
            return false;
        }

        int prev = mc.player.getInventory().getSelectedSlot();
        if (bestSlot >= 9) {
            if (cfg.stopBeforeInvSwap && !isPlayerStopped()) {
                movement.halt();
                return true;
            }
            int targetHotbar = findHotbarSwapSlot();
            mc.interactionManager.clickSlot(
                    mc.player.playerScreenHandler.syncId,
                    bestSlot,
                    targetHotbar,
                    SlotActionType.SWAP,
                    mc.player
            );
            mc.player.getInventory().setSelectedSlot(targetHotbar);
            actionTimer.reset();
            nextDelayMs = cfg.nextInteractDelayMs(random, profile);
            breakCooldownTimer.reset();
            nextBreakDelayMs = cfg.nextBreakDelayMs(random);
            return true;
        }
        if (bestSlot != prev) {
            mc.player.getInventory().setSelectedSlot(bestSlot);
            breakCooldownTimer.reset();
            nextBreakDelayMs = Math.max(profile.minDelayMs, cfg.minBreakDelayMs);
            return true;
        }
        return false;
    }

    private boolean selectItemSafe(Item item, PveBypass.Profile profile, ServerBypassConfig cfg) {
        int slot = InventoryUtils.findItemInHotbar(item);
        if (slot == -1) {
            int invSlot = InventoryUtils.findItemInInventory(item);
            if (invSlot == -1 || mc.interactionManager == null) return false;
            if (cfg.stopBeforeInvSwap && !isPlayerStopped()) {
                movement.halt();
                return false;
            }
            int targetHotbar = findHotbarSwapSlot();
            mc.interactionManager.clickSlot(
                    mc.player.playerScreenHandler.syncId,
                    invSlot,
                    targetHotbar,
                    SlotActionType.SWAP,
                    mc.player
            );
            mc.player.getInventory().setSelectedSlot(targetHotbar);
            actionTimer.reset();
            nextDelayMs = cfg.nextInteractDelayMs(random, profile);
            return false;
        }
        if (mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
            actionTimer.reset();
            nextDelayMs = Math.max(profile.minDelayMs, cfg.minBreakDelayMs);
            return false;
        }
        return true;
    }

    private int findHotbarSwapSlot() {
        for (int i = 8; i >= 0; i--) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isEmpty()) return i;
        }
        return 8;
    }

    private boolean selectSaplingSafe(PveBypass.Profile profile, ServerBypassConfig cfg) {
        return switch (saplingType.getSelected()) {
            case "Дуб" -> selectItemSafe(Items.OAK_SAPLING, profile, cfg);
            case "Тёмный дуб" -> selectItemSafe(Items.DARK_OAK_SAPLING, profile, cfg);
            default -> selectItemSafe(Items.OAK_SAPLING, profile, cfg)
                    || selectItemSafe(Items.DARK_OAK_SAPLING, profile, cfg)
                    || selectItemSafe(Items.PALE_OAK_SAPLING, profile, cfg);
        };
    }

    private boolean isWantedDrop(Item item) {
        return item == Items.APPLE
                || item == Items.GOLDEN_APPLE
                || item == Items.ENCHANTED_GOLDEN_APPLE
                || item == Items.OAK_SAPLING
                || item == Items.DARK_OAK_SAPLING
                || item == Items.PALE_OAK_SAPLING
                || item == Items.OAK_LOG
                || item == Items.DARK_OAK_LOG
                || item == Items.PALE_OAK_LOG
                || item == Items.STICK;
    }

    private boolean isCurrentScanTarget(Block block) {
        return treeScanPhase == TreeScanPhase.LEAVES
                ? isLeaves(block)
                : chopLogs.isValue() && isLog(block);
    }

    private BlockPos findExistingSapling(int rad) {
        if (farmSpot != null && isSapling(mc.world.getBlockState(farmSpot).getBlock())) {
            return farmSpot;
        }
        if (cachedSaplingRadius == rad && !saplingSearchTimer.finished(200L)) {
            return cachedExistingSapling != null
                    && isSapling(mc.world.getBlockState(cachedExistingSapling).getBlock())
                    ? cachedExistingSapling
                    : null;
        }
        cachedSaplingRadius = rad;
        saplingSearchTimer.reset();
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!isSapling(mc.world.getBlockState(pos).getBlock())) continue;
                    double distance = origin.getSquaredDistance(pos);
                    if (distance < bestDistance) {
                        best = pos.toImmutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        cachedExistingSapling = best;
        return cachedExistingSapling;
    }

    private BlockPos resolvePlantSoil(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int scan = Math.min(rad, 8);
        for (int dx = -scan; dx <= scan; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -scan; dz <= scan; dz++) {
                    BlockPos saplingPos = origin.add(dx, dy, dz);
                    if (!canPlantAt(saplingPos)) continue;
                    double d = origin.getSquaredDistance(saplingPos);
                    if (d < bestDist) {
                        bestDist = d;
                        best = saplingPos.down();
                    }
                }
            }
        }
        return best;
    }

    private boolean canPlantAt(BlockPos saplingPos) {
        if (!mc.world.getBlockState(saplingPos).isAir()) return false;
        Block soil = mc.world.getBlockState(saplingPos.down()).getBlock();
        if (!(soil.getDefaultState().isIn(BlockTags.DIRT)
                || soil == Blocks.FARMLAND
                || soil == Blocks.MOSS_BLOCK
                || soil == Blocks.MUD)) {
            return false;
        }
        return isTreeClearanceValid(saplingPos);
    }

    private boolean isTreeClearanceValid(BlockPos saplingPos) {
        for (int y = 1; y <= 6; y++) {
            BlockState state = mc.world.getBlockState(saplingPos.up(y));
            if (!state.isAir() && !isLeaves(state.getBlock())) {
                return false;
            }
        }
        return true;
    }

    private BlockPos resolveDirtPlacement(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int scan = Math.min(rad, 8);
        for (int dx = -scan; dx <= scan; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -scan; dz <= scan; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (mc.player.getBoundingBox().intersects(new Box(pos))
                            || !mc.world.getBlockState(pos).isAir()
                            || !AStarPathfinder.isStandable(pos)) {
                        continue;
                    }
                    BlockPos saplingPos = pos.up();
                    if (!mc.world.getBlockState(saplingPos).isAir() || !isTreeClearanceValid(saplingPos)) {
                        continue;
                    }

                    double distance = origin.getSquaredDistance(pos);
                    if (distance < bestDist) {
                        bestDist = distance;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private boolean isTreeBlock(Block b) {
        return isLeaves(b) || (chopLogs.isValue() && isLog(b));
    }

    private boolean isLeaves(Block b) {
        return b.getDefaultState().isIn(BlockTags.LEAVES);
    }

    private boolean isLog(Block b) {
        return b.getDefaultState().isIn(BlockTags.LOGS);
    }

    private boolean isSapling(Block b) {
        return b == Blocks.OAK_SAPLING || b == Blocks.DARK_OAK_SAPLING || b == Blocks.PALE_OAK_SAPLING;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!silent.isValue() && mc.player != null && mc.world != null && mc.currentScreen == null && aimPoint != null) {
            PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
            ServerBypassConfig cfg = currentBypassConfig();
            long now = System.nanoTime();
            float dt = lastFrameNs == 0L ? 0.016F
                    : MathHelper.clamp((now - lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.05F);
            lastFrameNs = now;

            Angle current = MathAngle.cameraAngle();
            if (!cameraAimInitialized
                    || Math.abs(MathHelper.wrapDegrees(current.getYaw() - lastAppliedCameraYaw)) > 2.5F
                    || Math.abs(current.getPitch() - lastAppliedCameraPitch) > 2.5F) {
                rawCameraYaw = current.getYaw();
                rawCameraPitch = current.getPitch();
                cameraAimInitialized = true;
            }

            Angle desired = MathAngle.calculateAngle(aimPoint);
            Angle rawDelta = MathAngle.calculateDelta(new Angle(rawCameraYaw, rawCameraPitch), desired);
            double distDeg = Math.hypot(rawDelta.getYaw(), rawDelta.getPitch());

            double t = now * 1.0E-9;
            double nearScale = distDeg < 6.0 ? MathHelper.clamp(distDeg / 14.0, 0.15, 0.5) : 1.0;
            double driftYaw = (Math.sin(t * 2.3 + noiseSeedA) * 0.65 + Math.sin(t * 5.7 + noiseSeedB) * 0.35) * cfg.noiseAmp * nearScale;
            double driftPitch = (Math.cos(t * 1.9 + noiseSeedB) * 0.65 + Math.cos(t * 4.9 + noiseSeedA) * 0.35) * cfg.noiseAmp * 0.7 * nearScale;

            double arcYaw = 0.0;
            double arcPitch = 0.0;
            double progress = MathHelper.clamp(1.0 - (distDeg / Math.max(turnTotalDeg, 1.0)), 0.0, 1.0);
            double sCurve = 0.55 + 1.05 * Math.sin(progress * Math.PI);
            if (distDeg > 10.0 && turnTotalDeg > 12.0F) {
                double arcMag = Math.sin(progress * Math.PI) * Math.min(distDeg, 55.0) * cfg.arcStrength * turnArcSign;
                double len = Math.max(distDeg, 1.0E-4);
                arcYaw = (-rawDelta.getPitch() / len) * arcMag;
                arcPitch = (rawDelta.getYaw() / len) * arcMag * 0.65;
            }

            float targetYaw = desired.getYaw() + (float) (arcYaw + driftYaw);
            float targetPitch = MathHelper.clamp(desired.getPitch() + (float) (arcPitch + driftPitch), -89.2F, 89.2F);
            Angle delta = MathAngle.calculateDelta(new Angle(rawCameraYaw, rawCameraPitch), new Angle(targetYaw, targetPitch));

            float rate = (float) (24.0 * Math.max(profile.smoothFactor, 0.28F) * cfg.yawSpeedMul * sCurve);
            float yawAlpha = 1.0F - (float) Math.exp(-rate * dt * (1.0F + Math.min(Math.abs(delta.getYaw()) / 24.0F, 1.5F)));
            float pitchAlpha = 1.0F - (float) Math.exp(-rate * dt * (1.0F + Math.min(Math.abs(delta.getPitch()) / 24.0F, 1.5F)));
            float maxYaw = profile.maxYawStep * cfg.yawSpeedMul * (dt * 20.0F);
            float maxPitch = profile.maxPitchStep * cfg.yawSpeedMul * (dt * 20.0F);

            float stepYaw = MathHelper.clamp(delta.getYaw() * yawAlpha, -maxYaw, maxYaw);
            float stepPitch = MathHelper.clamp(delta.getPitch() * pitchAlpha, -maxPitch, maxPitch);

            float minFloor = 14.0F * dt;
            if (Math.abs(delta.getYaw()) > 0.08F && Math.abs(stepYaw) < Math.min(Math.abs(delta.getYaw()), minFloor)) {
                stepYaw = Math.copySign(Math.min(Math.abs(delta.getYaw()), Math.min(maxYaw, minFloor)), delta.getYaw());
            }
            if (Math.abs(delta.getPitch()) > 0.08F && Math.abs(stepPitch) < Math.min(Math.abs(delta.getPitch()), minFloor)) {
                stepPitch = Math.copySign(Math.min(Math.abs(delta.getPitch()), Math.min(maxPitch, minFloor)), delta.getPitch());
            }

            float jitterScale = distDeg > 2.2 ? (float) Math.sqrt(dt * 20.0F) : 0.12F;
            stepYaw += (float) (random.nextGaussian() * cfg.jitterAmp * 0.45 * jitterScale);
            stepPitch += (float) (random.nextGaussian() * cfg.jitterAmp * 0.35 * jitterScale);

            rawCameraYaw += stepYaw;
            rawCameraPitch = MathHelper.clamp(rawCameraPitch + stepPitch, -89.2F, 89.2F);

            float nextYaw = rawCameraYaw;
            float nextPitch = rawCameraPitch;
            if (profile.smoothRotate || cfg.strictServerRaycast) {
                Angle gcd = new Angle(nextYaw, nextPitch).adjustSensitivity();
                nextYaw = gcd.getYaw();
                nextPitch = MathHelper.clamp(gcd.getPitch(), -89.2F, 89.2F);
            }
            mc.player.setYaw(nextYaw);
            mc.player.setPitch(nextPitch);
            lastAppliedCameraYaw = nextYaw;
            lastAppliedCameraPitch = nextPitch;
        } else {
            lastFrameNs = 0L;
            cameraAimInitialized = false;
        }

        if (!highlight.isValue()) return;
        if (chestTarget != null) {
            Render3D.drawBox(new Box(chestTarget), ColorUtil.getColor(255, 165, 70, 220), 2.0F, true, false, false);
        } else if (breakTarget != null) {
            Render3D.drawBox(new Box(breakTarget), ColorUtil.getColor(95, 230, 125, 220), 2.0F, true, false, false);
        } else if (dropTarget != null && dropTarget.isAlive()) {
            Render3D.drawEntityESP(dropTarget, ColorUtil.getColor(255, 215, 64, 230), 2.0F, true, false);
        } else if (placeTarget != null) {
            Render3D.drawBox(new Box(placeTarget), ColorUtil.getColor(120, 190, 255, 220), 2.0F, true, false, false);
        }
    }
}