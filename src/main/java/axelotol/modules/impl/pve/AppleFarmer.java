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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    private static final long TREE_SCAN_INTERVAL_MS = 80L;
    private static final long IDLE_TREE_SCAN_INTERVAL_MS = 500L;
    private static final long UNREACHABLE_IGNORE_MS = 60_000L;
    private static final long DROP_SCAN_INTERVAL_MS = 250L;
    private static final long CHEST_SCAN_INTERVAL_MS = 1000L;
    private static final long SAPLING_SEARCH_INTERVAL_MS = 500L;
    private static final int TREE_SCAN_BLOCK_BUDGET = 1536;
    private static final int IMMEDIATE_SCAN_RADIUS = 4;
    private static final int IMMEDIATE_SCAN_RAYCAST_BUDGET = 6;
    private static final int MAX_UNREACHABLE_SKIP_PER_TICK = 8;
    private static final int TREE_SCAN_MIN_DY = -3;
    private static final int TREE_SCAN_MAX_DY = 15;
    private static final float AIM_TOLERANCE_DEG = 5.0F;
    private static final int MAX_AIM_LOSS_TICKS = 3;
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
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();
    private final StopWatch treeScanTimer = new StopWatch();
    private final StopWatch dirtPlacementTimer = new StopWatch();
    private final StopWatch saplingSearchTimer = new StopWatch();
    private final StopWatch dropSearchTimer = new StopWatch();
    private final StopWatch dirtDropSearchTimer = new StopWatch();
    private final StopWatch chestSearchTimer = new StopWatch();
    private final StopWatch dropStuckTimer = new StopWatch();
    private final StopWatch chestStuckTimer = new StopWatch();
    private final StopWatch breakStuckTimer = new StopWatch();
    private final StopWatch notifyTimer = new StopWatch();
    private final Map<BlockPos, Long> ignoredUntil = new HashMap<>();
    private final Map<Integer, Long> ignoredDrops = new HashMap<>();
    private final Map<BlockPos, Long> checkedChests = new HashMap<>();
    private final List<BlockPos> breakStandCandidates = new ArrayList<>();

    private BlockPos farmSpot;
    private BlockPos lastSaplingPos;
    private BlockPos breakTarget;
    private BlockPos lastBreakingPos;
    private BlockPos breakStandOwner;
    private BlockPos activeBreakStand;
    private int breakStandIndex;
    private int aimLossTicks;
    private int walkScanTick;
    private int immediateScanTick;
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
    private ItemEntity dropTarget;
    private boolean directDropWalk;
    private BlockPos treeScanCenter;
    private BlockPos bestAnyTreeBlock;
    private double bestAnyTreeScore;
    private int bestAnyTreeRing = Integer.MAX_VALUE;
    private double lastDropDistanceSq = Double.MAX_VALUE;
    private int treeScanRadius;
    private int treeScanRing;
    private int cachedSaplingRadius = -1;
    private boolean treeScanInProgress;
    private boolean noTreeFound;
    private TreeScanPhase treeScanPhase = TreeScanPhase.LEAVES;
    private long nextDelayMs = 140L;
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
        immediateScanTick = 0;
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
        ignoredDrops.clear();
        checkedChests.clear();
        lastDropDistanceSq = Double.MAX_VALUE;
        resetTreeScan();
        treeScanPhase = TreeScanPhase.LEAVES;
        treeScanTimer.setMs(IDLE_TREE_SCAN_INTERVAL_MS);
        dropSearchTimer.setMs(DROP_SCAN_INTERVAL_MS);
        dirtDropSearchTimer.setMs(DROP_SCAN_INTERVAL_MS);
        chestSearchTimer.setMs(CHEST_SCAN_INTERVAL_MS);
        dirtPlacementTarget = null;
        dirtPlacementTimer.setMs(500L);
        cachedExistingSapling = null;
        cachedSaplingRadius = -1;
        saplingSearchTimer.setMs(SAPLING_SEARCH_INTERVAL_MS);
        dropStuckTimer.reset();
        chestStuckTimer.reset();
        breakStuckTimer.reset();
    }

    @Override
    public void deactivate() {
        movement.halt();
        stopBreaking();
        lastSaplingPos = null;
        noTreeFound = false;
        breakTarget = null;
        lastBreakingPos = null;
        aimLossTicks = 0;
        walkScanTick = 0;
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
        ignoredUntil.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        resetTreeScan();
        dirtPlacementTarget = null;
        cachedExistingSapling = null;
        cachedSaplingRadius = -1;
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    private void resetTreeScan() {
        treeScanInProgress = false;
        treeScanRing = 0;
        treeScanCenter = null;
        bestAnyTreeBlock = null;
        bestAnyTreeScore = Double.MAX_VALUE;
        bestAnyTreeRing = Integer.MAX_VALUE;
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
    }

    private boolean isWaitingForRotationReturn() {
        if (!silent.isValue()) return false;
        AngleConnection connection = AngleConnection.INSTANCE;
        return connection.getCurrentAngle() != null
                && connection.isLastMoveCorrection()
                && (connection.isReturning() || connection.isControlledBy(this));
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        if (isWaitingForRotationReturn()) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (dropTarget != null && dropTarget.isAlive()) {
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                event.setInput(movement.applyInput(event.getInput()));
            } else if (directDropWalk || canWalkDirectlyTo(dropTarget.getEntityPos())) {
                event.setInput(walkDirectlyTo(dropTarget.getEntityPos(), event.getInput()));
            }
            return;
        }

        BlockPos target = chestTarget != null ? chestTarget : (breakTarget != null ? breakTarget : placeTarget);
        if (target != null) {
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                event.setInput(movement.applyInput(event.getInput()));
                return;
            }
            Vec3d spot = target.equals(placeTarget) && !target.equals(farmSpot)
                    ? findTopSpotIfVisible(target, profile.reach)
                    : findBlockVisibleSpot(target, mc.player.getEyePos(), profile.reach);
            if (spot == null) {
                BlockPos walkTarget = (target.equals(breakTarget) && activeBreakStand != null) ? activeBreakStand : target;
                double dx = mc.player.getX() - (walkTarget.getX() + 0.5);
                double dz = mc.player.getZ() - (walkTarget.getZ() + 0.5);
                if ((dx * dx + dz * dz) > STAND_ARRIVAL_RADIUS * STAND_ARRIVAL_RADIUS) {
                    Vec3d walkCenter = Vec3d.ofCenter(walkTarget);
                    if (canWalkDirectlyTo(walkCenter)) {
                        event.setInput(walkDirectlyTo(walkCenter, event.getInput()));
                    }
                }
            }
        }
    }

    private PlayerInput walkDirectlyTo(Vec3d targetPos, PlayerInput original) {
        Vec3d relative = targetPos.subtract(mc.player.getEntityPos());
        double horizSq = relative.x * relative.x + relative.z * relative.z;
        if (horizSq < 0.04) {
            return original;
        }
        double degrees = MathHelper.wrapDegrees(
                MoveUtil.getDegreesRelativeToView(relative, mc.player.getYaw()));
        boolean sprint = mc.player.isOnGround() && Math.abs(degrees) < 45.0 && horizSq > 2.25;
        PlayerInput base = new PlayerInput(false, false, false, false, original.jump(), false, sprint);
        return MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F);
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (dropTarget != null && dropTarget.isAlive()) {
            if (silent.isValue()) {
                clearAimPoint();
                releaseRotation();
            } else {
                Vec3d candidate = dropTarget.getEntityPos().add(0, 0.35, 0);
                if (aimMode != AimMode.DROP || aimEntity != dropTarget || aimPoint == null
                        || aimPoint.squaredDistanceTo(candidate) > 0.25) {
                    aimPoint = candidate;
                }
                aimMode = AimMode.DROP;
                aimBlock = null;
                aimEntity = dropTarget;
                releaseRotation();
            }
        } else if (chestTarget != null) {
            Vec3d spot = findBlockVisibleSpot(chestTarget, mc.player.getEyePos(), profile.reach);
            updateBlockAim(chestTarget, spot, AimMode.CHEST, profile);
        } else if (breakTarget != null) {
            Vec3d spot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), profile.reach);
            updateBlockAim(breakTarget, spot, AimMode.BREAK, profile);
        } else if (placeTarget != null) {
            Vec3d spot = placeTarget.equals(farmSpot)
                    ? findBlockVisibleSpot(placeTarget, mc.player.getEyePos(), profile.reach)
                    : findTopSpotIfVisible(placeTarget, profile.reach);
            updateBlockAim(placeTarget, spot, AimMode.PLACE, profile);
        } else if (treeScanInProgress && aimPoint != null) {
            applyRotation(profile);
        } else {
            clearAimPoint();
            releaseRotation();
        }
    }

    private void updateBlockAim(BlockPos target, Vec3d visibleSpot, AimMode mode, PveBypass.Profile profile) {
        boolean walkingOutOfReach = visibleSpot == null;
        if (walkingOutOfReach && silent.isValue()) {
            clearAimPoint();
            releaseRotation();
            return;
        }

        if (walkingOutOfReach && movement.isActive() && !movement.getPath().isEmpty()) {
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

        boolean targetChanged = aimMode != mode || !target.equals(aimBlock);
        boolean pointInvalid = !targetChanged && !aimPointFallback
                && aimPoint != null
                && (mc.player.getEyePos().squaredDistanceTo(aimPoint) > profile.reach * profile.reach
                || !hasBlockLineOfSight(mc.player.getEyePos(), aimPoint, target));
        if (targetChanged || aimPoint == null || pointInvalid || (aimPointFallback && visibleSpot != null)) {
            aimBlock = target.toImmutable();
            aimMode = mode;
            aimEntity = null;
            aimPointFallback = visibleSpot == null;
            aimPoint = visibleSpot != null ? visibleSpot : Vec3d.ofCenter(target);
        }
        applyRotation(profile);
    }

    private void applyRotation(PveBypass.Profile profile) {
        if (silent.isValue()) {
            if (aimPoint != null) {
                PveBypass.rotateTo(aimPoint, profile, this);
            }
        } else {
            releaseRotation();
        }
    }

    private void releaseRotation() {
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
        int rad = Math.round(radius.getValue());
        long now = System.currentTimeMillis();
        ignoredUntil.entrySet().removeIf(e -> e.getValue() <= now);
        ignoredDrops.entrySet().removeIf(e -> e.getValue() <= now);
        checkedChests.entrySet().removeIf(e -> e.getValue() <= now);

        if (lastSaplingPos != null && !isSapling(mc.world.getBlockState(lastSaplingPos).getBlock())) {
            lastSaplingPos = null;
            noTreeFound = false;
            treeScanPhase = TreeScanPhase.LEAVES;
            resetTreeScan();
            treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        }

        // 0. Работа с открытым сундуком
        if (mc.currentScreen instanceof GenericContainerScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            stopBreaking();
            if (!actionTimer.finished(nextDelayMs)) return;

            if (hasInventorySpace()) {
                int containerSlots = handler.getRows() * 9;
                for (int i = 0; i < containerSlots; i++) {
                    ItemStack stack = handler.getSlot(i).getStack();
                    if (stack.isEmpty() || !isUsefulResource(stack.getItem())) continue;
                    mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                    actionTimer.reset();
                    nextDelayMs = profile.nextDelayMs();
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
            nextDelayMs = profile.nextDelayMs() + 100L;
            return;
        }

        if (mc.player.isUsingItem() || mc.currentScreen != null) {
            stopBreaking();
            return;
        }

        // 0.5 Идём к сундуку за ресурсами
        if (chestTarget != null) {
            stopBreaking();
            if (chestStuckTimer.finished(7000L) || !isChestBlock(mc.world.getBlockState(chestTarget).getBlock())) {
                checkedChests.put(chestTarget, now + 15_000L);
                chestTarget = null;
                neededFromChest = null;
                neededToolFromChest = null;
            } else {
                Vec3d spot = stableInteractionSpot(
                        chestTarget,
                        findBlockVisibleSpot(chestTarget, mc.player.getEyePos(), profile.reach),
                        profile.reach
                );
                if (spot != null) {
                    movement.halt();
                    BlockHitResult serverHit = raycastTargetWithAngle(AngleConnection.INSTANCE.getServerAngle(), chestTarget, profile.reach);
                    if (isBlockAimReady(chestTarget, spot, profile.reach, serverHit) && actionTimer.finished(nextDelayMs)) {
                        BlockHitResult hit = serverHit != null ? serverHit : visibleHit(chestTarget, spot);
                        if (hit != null) {
                            actionTimer.reset();
                            nextDelayMs = profile.nextDelayMs() + 150L;
                            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                            mc.player.swingHand(Hand.MAIN_HAND);
                        }
                    }
                } else {
                    releaseRotation();
                    if (isWaitingForRotationReturn()) {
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

        // 1. Подбор дропа (только когда не рубим дерево)
        boolean harvestingTree = breakTarget != null || treeScanInProgress;
        if ((harvestingTree || !pickupDrops.isValue()) && dropTarget != null) {
            clearDropTarget();
        }
        if (pickupDrops.isValue() && !harvestingTree) {
            if (dropTarget != null && (!dropTarget.isAlive() || !canPickupItem(dropTarget.getStack()))) {
                clearDropTarget();
            }
            if (dropTarget != null) {
                double distanceSq = mc.player.squaredDistanceTo(dropTarget);
                if (distanceSq < lastDropDistanceSq - 0.1) {
                    dropStuckTimer.reset();
                }
                lastDropDistanceSq = distanceSq;
            }
            if (dropTarget != null && dropStuckTimer.finished(5000L)) {
                ignoredDrops.put(dropTarget.getId(), now + 6000L);
                clearDropTarget();
            }
            if (dropTarget == null && dropSearchTimer.finished(DROP_SCAN_INTERVAL_MS)) {
                dropSearchTimer.reset();
                dropTarget = findNearestDrop(rad);
                directDropWalk = false;
                dropStuckTimer.reset();
                if (dropTarget != null) {
                    lastDropDistanceSq = mc.player.squaredDistanceTo(dropTarget);
                    movement.halt();
                }
            }
            if (dropTarget != null) {
                stopBreaking();
                breakTarget = null;
                resetBreakNavigation();
                placeTarget = null;
                releaseRotation();
                if (isWaitingForRotationReturn()) {
                    dropStuckTimer.reset();
                    return;
                }

                BlockPos dropPos = dropTarget.getBlockPos();
                if (directDropWalk || canWalkDirectlyTo(dropTarget.getEntityPos())) {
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
                            if ((dx * dx + dz * dz) <= 4.0 && dropTarget.getY() <= mc.player.getY() + 0.5) {
                                directDropWalk = true;
                                movement.halt();
                            } else {
                                ignoredDrops.put(dropTarget.getId(), now + 6000L);
                                clearDropTarget();
                            }
                            return;
                        }
                    }
                    MoveResult moveResult = movement.tick(DROP_ARRIVAL_RADIUS);
                    if (moveResult == MoveResult.MOVING) {
                        dropStuckTimer.reset();
                    } else if (moveResult == MoveResult.ARRIVED) {
                        movement.halt();
                        directDropWalk = true;
                    } else if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
                        ignoredDrops.put(dropTarget.getId(), now + 6000L);
                        clearDropTarget();
                        return;
                    }
                }
                return;
            }
        }

        // 2. Вырубка листвы и ствола
        if (breakTarget != null && !isTreeBlock(mc.world.getBlockState(breakTarget).getBlock())) {
            stopBreaking();
            breakTarget = null;
            resetBreakNavigation();
            movement.halt();
            resetTreeScan();
            noTreeFound = false;
            treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        }
        if (breakTarget == null) {
            breakTarget = acquireNextBreakTarget(rad, profile.reach, now);
            if (breakTarget != null) {
                if (!breakTarget.equals(breakStandOwner)) {
                    resetBreakNavigation();
                }
                breakStuckTimer.reset();
                movement.halt();
            }
        }
        if (treeScanInProgress && breakTarget == null && placeTarget == null && findExistingSapling(rad) == null) {
            stopBreaking();
            return;
        }
        if (breakTarget != null) {
            placeTarget = null;
            if (breakStuckTimer.finished(3000L)) {
                ignoredUntil.put(breakTarget, now + 15_000L);
                stopBreaking();
                breakTarget = null;
                resetBreakNavigation();
                movement.halt();
                return;
            }

            Vec3d visibleSpot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), profile.reach);
            if (visibleSpot == null) {
                BlockPos blocker = findBlockingTreeBlock(mc.player.getEyePos(), breakTarget, profile.reach);
                if (blocker != null) {
                    breakTarget = blocker;
                    resetBreakNavigation();
                    breakStuckTimer.reset();
                    visibleSpot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), profile.reach);
                }
            }
            visibleSpot = stableInteractionSpot(breakTarget, visibleSpot, profile.reach);

            if (visibleSpot != null) {
                walkScanTick = 0;
                if (activeBreakStand != null) {
                    resetBreakNavigation();
                }
                movement.halt();
                if (autoTool.isValue() && switchToolSafe(breakTarget, profile, rad)) {
                    stopBreaking();
                    return;
                }

                BlockHitResult serverHit = raycastTargetWithAngle(AngleConnection.INSTANCE.getServerAngle(), breakTarget, profile.reach);
                if (!isBlockAimReady(breakTarget, visibleSpot, profile.reach, serverHit)) {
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
                if (isWaitingForRotationReturn()) {
                    breakStuckTimer.reset();
                    return;
                }
                if (++walkScanTick >= 3) {
                    walkScanTick = 0;
                    BlockPos closer = findImmediateReachableTreeBlock(profile.reach);
                    if (closer != null && !closer.equals(breakTarget)) {
                        breakTarget = closer;
                        resetBreakNavigation();
                        breakStuckTimer.reset();
                        movement.halt();
                        return;
                    }
                }
                handleBreakNavigation(profile, now);
            }
            return;
        }

        stopBreaking();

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
                    findBlockVisibleSpot(existingSapling, mc.player.getEyePos(), profile.reach),
                    profile.reach
            );
            if (spot == null) {
                releaseRotation();
                if (isWaitingForRotationReturn()) return;
                if (!movement.isActive() || !existingSapling.equals(movement.getDestination())) {
                    movement.navigateTo(existingSapling);
                }
                MoveResult saplingMove = movement.tick(profile.reach - 0.7);
                if (saplingMove == MoveResult.STUCK || saplingMove == MoveResult.UNREACHABLE) {
                    movement.halt();
                }
                return;
            }
            movement.halt();
            BlockHitResult serverHit = raycastTargetWithAngle(AngleConnection.INSTANCE.getServerAngle(), existingSapling, profile.reach);
            if (!isBlockAimReady(existingSapling, spot, profile.reach, serverHit)) return;
            BlockHitResult hit = serverHit != null ? serverHit : visibleHit(existingSapling, spot);
            if (hit == null) return;
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.BONE_MEAL, profile)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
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
            if (dirtPlacementTarget == null && dirtPlacementTimer.finished(500L)) {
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
                ItemEntity dirtDrop = null;
                if (pickupDrops.isValue() && dirtDropSearchTimer.finished(DROP_SCAN_INTERVAL_MS)) {
                    dirtDropSearchTimer.reset();
                    dirtDrop = findNearestDrop(rad, Items.DIRT);
                }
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
            Vec3d topSpot = stableInteractionSpot(support, findTopSpotIfVisible(support, profile.reach), profile.reach);
            if (topSpot == null) {
                releaseRotation();
                if (isWaitingForRotationReturn()) return;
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
            movement.halt();
            if (!isAimAligned(topSpot)) return;
            BlockHitResult dirtHit = visibleHit(support, topSpot);
            if (dirtHit == null) return;
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.DIRT, profile)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, dirtHit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        dirtPlacementTarget = null;
        farmSpot = soil.up();
        placeTarget = soil;

        BlockPos saplingPos = soil.up();
        Vec3d topSpot = stableInteractionSpot(soil, findTopSpotIfVisible(soil, profile.reach), profile.reach);
        if (topSpot == null) {
            releaseRotation();
            if (isWaitingForRotationReturn()) return;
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
        movement.halt();
        if (!isAimAligned(topSpot)) return;
        BlockHitResult hit = visibleHit(soil, topSpot);
        if (hit == null) return;
        if (actionTimer.finished(nextDelayMs) && selectSaplingSafe(profile)) {
            actionTimer.reset();
            nextDelayMs = profile.nextDelayMs();
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.swingHand(Hand.MAIN_HAND);
            lastSaplingPos = saplingPos.toImmutable();
        }
    }

    private Box safeInteractionBox(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        VoxelShape shape = state.getOutlineShape(mc.world, pos);
        Box raw = shape.isEmpty() ? new Box(pos) : shape.getBoundingBox().offset(pos);
        double dx = Math.min(0.05, (raw.maxX - raw.minX) * 0.15);
        double dy = Math.min(0.05, (raw.maxY - raw.minY) * 0.15);
        double dz = Math.min(0.05, (raw.maxZ - raw.minZ) * 0.15);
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

    private Vec3d findBlockVisibleSpot(BlockPos pos, Vec3d eyes, double reach) {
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
        Vec3d insetClosest = closest.lerp(center, 0.12);
        if (eyes.squaredDistanceTo(insetClosest) <= reachSq && hasBlockLineOfSight(eyes, insetClosest, pos)) {
            return insetClosest;
        }
        if (hasBlockLineOfSight(eyes, closest, pos)) {
            return closest;
        }
        if (eyes.squaredDistanceTo(center) <= reachSq && hasBlockLineOfSight(eyes, center, pos)) {
            return center;
        }

        Vec3d[] faces = {
                new Vec3d(center.x, box.minY, center.z),
                new Vec3d(center.x, box.maxY, center.z),
                new Vec3d(box.minX, center.y, center.z),
                new Vec3d(box.maxX, center.y, center.z),
                new Vec3d(center.x, center.y, box.minZ),
                new Vec3d(center.x, center.y, box.maxZ)
        };
        for (Vec3d face : faces) {
            double distSq = eyes.squaredDistanceTo(face);
            if (distSq <= reachSq && hasBlockLineOfSight(eyes, face, pos)) {
                return face;
            }
        }
        return null;
    }

    private BlockPos acquireNextBreakTarget(int rad, double reach, long now) {
        BlockPos immediate = findCrosshairTreeBlock(reach);
        if (immediate != null) {
            resetTreeScan();
            noTreeFound = false;
            return immediate;
        }

        if (!noTreeFound && ++immediateScanTick >= 3) {
            immediateScanTick = 0;
            immediate = findImmediateReachableTreeBlock(reach);
            if (immediate != null) {
                resetTreeScan();
                noTreeFound = false;
                return immediate;
            }
        } else if (noTreeFound) {
            immediateScanTick = 0;
        }

        long interval = noTreeFound ? IDLE_TREE_SCAN_INTERVAL_MS : TREE_SCAN_INTERVAL_MS;
        if (!treeScanInProgress && !treeScanTimer.finished(interval)) return null;

        for (int attempt = 0; attempt < MAX_UNREACHABLE_SKIP_PER_TICK; attempt++) {
            if (!treeScanInProgress) {
                treeScanTimer.reset();
            }
            BlockPos candidate = findNextTreeBlock(rad, reach);
            if (candidate == null) {
                if (treeScanInProgress) return null;

                if (treeScanPhase == TreeScanPhase.LEAVES && chopLogs.isValue()) {
                    treeScanPhase = TreeScanPhase.LOGS;
                    resetTreeScan();
                    BlockPos immediateLog = findCrosshairTreeBlock(reach);
                    if (immediateLog != null) {
                        noTreeFound = false;
                        return immediateLog;
                    }
                    continue;
                }

                treeScanPhase = TreeScanPhase.LEAVES;
                noTreeFound = true;
                farmSpot = null;
                return null;
            }

            if (findBlockVisibleSpot(candidate, mc.player.getEyePos(), reach) != null) {
                noTreeFound = false;
                return candidate;
            }

            BlockPos blocker = populateBreakStandCandidates(candidate, reach);
            if (blocker != null) {
                resetBreakNavigation();
                noTreeFound = false;
                return blocker;
            }
            if (hasNavigableBreakStand()) {
                noTreeFound = false;
                return candidate;
            }

            ignoredUntil.put(candidate, now + UNREACHABLE_IGNORE_MS);
            resetBreakNavigation();
        }
        treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        return null;
    }

    private BlockPos findCrosshairTreeBlock(double reach) {
        BlockHitResult currentHit = raycastActive(reach);
        if (currentHit == null || currentHit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos hitPos = currentHit.getBlockPos();
        return !ignoredUntil.containsKey(hitPos)
                && isCurrentScanTarget(mc.world.getBlockState(hitPos).getBlock())
                ? hitPos.toImmutable()
                : null;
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

    private BlockPos findImmediateReachableTreeBlock(double reach) {
        Vec3d eyes = mc.player.getEyePos();
        double candidateMaxSq = (reach + 1.0) * (reach + 1.0);

        BlockPos crosshairTarget = findCrosshairTreeBlock(reach);
        if (crosshairTarget != null && findBlockVisibleSpot(crosshairTarget, eyes, reach) != null) {
            return crosshairTarget;
        }

        BlockPos scanCenter = mc.player.getBlockPos();
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = scanCenter.getX() - IMMEDIATE_SCAN_RADIUS; x <= scanCenter.getX() + IMMEDIATE_SCAN_RADIUS; x++) {
            for (int y = scanCenter.getY() - IMMEDIATE_SCAN_RADIUS; y <= scanCenter.getY() + IMMEDIATE_SCAN_RADIUS; y++) {
                for (int z = scanCenter.getZ() - IMMEDIATE_SCAN_RADIUS; z <= scanCenter.getZ() + IMMEDIATE_SCAN_RADIUS; z++) {
                    mutable.set(x, y, z);
                    if (ignoredUntil.containsKey(mutable)
                            || !isCurrentScanTarget(mc.world.getBlockState(mutable).getBlock())) {
                        continue;
                    }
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
            return angleDiff + Math.sqrt(eyes.squaredDistanceTo(center)) * 3.0;
        }));

        int checked = 0;
        for (BlockPos pos : candidates) {
            if (++checked > IMMEDIATE_SCAN_RAYCAST_BUDGET) break;
            if (findBlockVisibleSpot(pos, eyes, reach) != null) {
                return pos;
            }
        }
        return null;
    }

    private void handleBreakNavigation(PveBypass.Profile profile, long now) {
        if (!breakTarget.equals(breakStandOwner)) {
            BlockPos blocker = populateBreakStandCandidates(breakTarget, profile.reach);
            if (blocker != null) {
                breakTarget = blocker;
                resetBreakNavigation();
                breakStuckTimer.reset();
                populateBreakStandCandidates(breakTarget, profile.reach);
            }
        }

        if (activeBreakStand == null) {
            if (!advanceToNextBreakStand()) {
                ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                breakTarget = null;
                resetBreakNavigation();
                movement.halt();
                resetTreeScan();
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                return;
            }
        } else if (!movement.isActive()) {
            if (!movement.navigateTo(activeBreakStand) || movement.getPath().isEmpty()) {
                movement.halt();
                activeBreakStand = null;
                if (!advanceToNextBreakStand()) {
                    ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                    breakTarget = null;
                    resetBreakNavigation();
                    resetTreeScan();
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
            if (findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), profile.reach) != null) {
                activeBreakStand = null;
                breakStuckTimer.reset();
                return;
            }
            activeBreakStand = null;
            breakStuckTimer.reset();
            if (!advanceToNextBreakStand()) {
                ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
                breakTarget = null;
                resetBreakNavigation();
                resetTreeScan();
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
                resetTreeScan();
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
            }
        }
    }

    private BlockPos populateBreakStandCandidates(BlockPos target, double reach) {
        resetBreakNavigation();
        breakStandOwner = target.toImmutable();

        double safeReach = Math.max(0.0, reach - 0.05);
        double safeReachSq = safeReach * safeReach;
        List<BlockPos> raw = new ArrayList<>(AStarPathfinder.resolveStandPositions(target));

        // Дополнительно проверяем возвышенности под деревом (например, блок земли) для высокой листвы
        int playerY = mc.player.getBlockPos().getY();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 1; dy <= 2; dy++) {
                    BlockPos elevated = new BlockPos(target.getX() + dx, playerY + dy, target.getZ() + dz);
                    if (eyeDistanceSqToBlock(elevated, target) <= safeReachSq
                            && AStarPathfinder.isStandable(elevated)
                            && !raw.contains(elevated)) {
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
            if (findBlockVisibleSpot(target, standEyes, safeReach) != null) {
                breakStandCandidates.add(immutable);
            } else if (breakStandCandidates.isEmpty()) {
                BlockPos blocker = findBlockingTreeBlock(standEyes, target, safeReach);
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
            movement.halt();
        }
        activeBreakStand = null;
        return false;
    }

    private boolean isAlreadyAtStand(BlockPos stand) {
        if (Math.abs(mc.player.getY() - stand.getY()) > 0.6) {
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
            if (ItemStack.areItemsAndComponentsEqual(slot, drop) && slot.getCount() < slot.getMaxCount()) {
                return true;
            }
        }
        return false;
    }

    private void clearDropTarget() {
        dropTarget = null;
        directDropWalk = false;
        lastDropDistanceSq = Double.MAX_VALUE;
        movement.halt();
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
        if (!chestSearchTimer.finished(CHEST_SCAN_INTERVAL_MS)) return false;
        chestSearchTimer.reset();
        BlockPos chest = findNearestChest(rad);
        if (chest == null) return false;
        chestTarget = chest;
        neededFromChest = needed;
        neededToolFromChest = toolType;
        chestStuckTimer.reset();
        navigateToBestStand(chest, null);
        Chat.info("AppleFarmer: иду к сундуку за ресурсами...");
        return true;
    }

    private BlockPos findNearestChest(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (checkedChests.containsKey(pos)) continue;
                    if (!isChestBlock(mc.world.getBlockState(pos).getBlock())) continue;
                    double d = origin.getSquaredDistance(pos);
                    if (d < bestDist) {
                        bestDist = d;
                        best = pos.toImmutable();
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

    private boolean isBlockAimReady(BlockPos target, Vec3d spot, double reach, BlockHitResult serverHit) {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null || spot == null || serverHit == null) return false;

        if (silent.isValue()) {
            if (!AngleConnection.INSTANCE.isControlledBy(this)) return false;
            Angle current = AngleConnection.INSTANCE.getRotation();
            return raycastTargetWithAngle(current, target, reach) != null;
        }

        return raycastTargetWithAngle(MathAngle.cameraAngle(), target, reach) != null;
    }

    private boolean isAimAligned(Vec3d spot) {
        if (spot == null) return false;
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null) return false;
        Angle desired = MathAngle.calculateAngle(spot);
        if (AngleConnection.computeRotationDifference(desired, server) > AIM_TOLERANCE_DEG) {
            return false;
        }
        if (silent.isValue()) {
            return AngleConnection.INSTANCE.isControlledBy(this)
                    && AngleConnection.computeRotationDifference(desired, AngleConnection.INSTANCE.getRotation()) <= AIM_TOLERANCE_DEG;
        }
        return AngleConnection.computeRotationDifference(desired, MathAngle.cameraAngle()) <= AIM_TOLERANCE_DEG;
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
        if (dy > 0.5 || dy < -1.5) return false;
        Vec3d start = mc.player.getEntityPos().add(0, 0.55, 0);
        Vec3d end = new Vec3d(targetPos.x, mc.player.getY() + 0.55, targetPos.z);
        double maxDistSq = dy < -0.5 ? 9.0 : 36.0;
        if (start.squaredDistanceTo(end) > maxDistSq) return false;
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
                e -> e.isAlive() && !ignoredDrops.containsKey(e.getId())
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
        Vec3d top = Vec3d.ofCenter(soil).add(0, 0.5, 0);
        Vec3d eyes = mc.player.getEyePos();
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

    private BlockPos findBlockingTreeBlock(Vec3d eyes, BlockPos target, double reach) {
        Vec3d center = Vec3d.ofCenter(target);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, center, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            if (!hitPos.equals(target)
                    && !ignoredUntil.containsKey(hitPos)
                    && isCurrentScanTarget(mc.world.getBlockState(hitPos).getBlock())
                    && findBlockVisibleSpot(hitPos, eyes, reach) != null) {
                return hitPos.toImmutable();
            }
        }
        return null;
    }

    private boolean switchToolSafe(BlockPos pos, PveBypass.Profile profile, int rad) {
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
            nextDelayMs = profile.minDelayMs;
            return true;
        }
        if (bestSlot != prev) {
            mc.player.getInventory().setSelectedSlot(bestSlot);
            actionTimer.reset();
            nextDelayMs = profile.minDelayMs;
            return true;
        }
        return false;
    }

    private boolean selectItemSafe(Item item, PveBypass.Profile profile) {
        int slot = InventoryUtils.findItemInHotbar(item);
        if (slot == -1) {
            int invSlot = InventoryUtils.findItemInInventory(item);
            if (invSlot == -1 || mc.interactionManager == null) return false;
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
            nextDelayMs = profile.nextDelayMs();
            return false;
        }
        if (mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
            actionTimer.reset();
            nextDelayMs = profile.minDelayMs;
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

    private boolean selectSaplingSafe(PveBypass.Profile profile) {
        return switch (saplingType.getSelected()) {
            case "Дуб" -> selectItemSafe(Items.OAK_SAPLING, profile);
            case "Тёмный дуб" -> selectItemSafe(Items.DARK_OAK_SAPLING, profile);
            default -> selectItemSafe(Items.OAK_SAPLING, profile)
                    || selectItemSafe(Items.DARK_OAK_SAPLING, profile)
                    || selectItemSafe(Items.PALE_OAK_SAPLING, profile);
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

    private BlockPos findNextTreeBlock(int rad, double reach) {
        BlockPos origin = mc.player.getBlockPos();
        if (bestAnyTreeBlock != null
                && (!isCurrentScanTarget(mc.world.getBlockState(bestAnyTreeBlock).getBlock())
                || ignoredUntil.containsKey(bestAnyTreeBlock))) {
            bestAnyTreeBlock = null;
            bestAnyTreeScore = Double.MAX_VALUE;
            bestAnyTreeRing = Integer.MAX_VALUE;
        }
        if (!treeScanInProgress || treeScanRadius != rad || treeScanCenter == null) {
            treeScanInProgress = true;
            treeScanCenter = origin.toImmutable();
            treeScanRadius = rad;
            treeScanRing = 0;
            bestAnyTreeBlock = null;
            bestAnyTreeScore = Double.MAX_VALUE;
            bestAnyTreeRing = Integer.MAX_VALUE;
        }

        Vec3d eyes = mc.player.getEyePos();
        int playerY = origin.getY();
        int cx = treeScanCenter.getX();
        int cy = treeScanCenter.getY();
        int cz = treeScanCenter.getZ();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        int checked = 0;

        while (treeScanRing <= treeScanRadius && checked < TREE_SCAN_BLOCK_BUDGET) {
            int r = treeScanRing;
            if (r == 0) {
                checked += scanTreeColumn(cx, cy, cz, playerY, eyes, reach, r, mutable);
            } else {
                for (int dx = -r; dx <= r; dx++) {
                    checked += scanTreeColumn(cx + dx, cy, cz - r, playerY, eyes, reach, r, mutable);
                    checked += scanTreeColumn(cx + dx, cy, cz + r, playerY, eyes, reach, r, mutable);
                }
                for (int dz = -r + 1; dz <= r - 1; dz++) {
                    checked += scanTreeColumn(cx - r, cy, cz + dz, playerY, eyes, reach, r, mutable);
                    checked += scanTreeColumn(cx + r, cy, cz + dz, playerY, eyes, reach, r, mutable);
                }
            }
            treeScanRing++;

            if (bestAnyTreeBlock != null && treeScanRing > bestAnyTreeRing + 1) {
                BlockPos found = bestAnyTreeBlock;
                resetTreeScan();
                return found;
            }
        }

        if (treeScanRing <= treeScanRadius) {
            return null;
        }

        BlockPos result = bestAnyTreeBlock;
        resetTreeScan();
        if (result != null && isCurrentScanTarget(mc.world.getBlockState(result).getBlock())) {
            return result;
        }
        return null;
    }

    private int scanTreeColumn(int x, int baseY, int z, int playerY, Vec3d eyes, double reach, int ring, BlockPos.Mutable mutable) {
        int count = 0;
        for (int dy = TREE_SCAN_MIN_DY; dy <= TREE_SCAN_MAX_DY; dy++) {
            count++;
            int y = baseY + dy;
            mutable.set(x, y, z);
            if (ignoredUntil.containsKey(mutable)) continue;
            Block block = mc.world.getBlockState(mutable).getBlock();
            if (!isCurrentScanTarget(block)) continue;

            double distSq = eyes.squaredDistanceTo(x + 0.5, y + 0.5, z + 0.5);
            double heightDelta = y - playerY;
            double heightPenalty = heightDelta > reach + 1.5 ? 2000.0 + heightDelta * 25.0
                    : (heightDelta > 3.0 ? (heightDelta - 3.0) * 14.0 : 0.0);
            double score = distSq + heightPenalty;
            if (score < bestAnyTreeScore) {
                bestAnyTreeScore = score;
                bestAnyTreeBlock = mutable.toImmutable();
                bestAnyTreeRing = ring;
            }
        }
        return count;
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
        if (cachedSaplingRadius == rad && !saplingSearchTimer.finished(SAPLING_SEARCH_INTERVAL_MS)) {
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
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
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
                    if (!mc.world.getBlockState(saplingPos).isAir()
                            || !isTreeClearanceValid(saplingPos)) continue;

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
            long now = System.nanoTime();
            float dt = lastFrameNs == 0L ? 0.016F
                    : MathHelper.clamp((now - lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.05F);
            lastFrameNs = now;

            Angle current = MathAngle.cameraAngle();
            if (!cameraAimInitialized
                    || Math.abs(MathHelper.wrapDegrees(current.getYaw() - lastAppliedCameraYaw)) > 2.0F
                    || Math.abs(current.getPitch() - lastAppliedCameraPitch) > 2.0F) {
                rawCameraYaw = current.getYaw();
                rawCameraPitch = current.getPitch();
                cameraAimInitialized = true;
            }

            Angle desired = MathAngle.calculateAngle(aimPoint);
            Angle delta = MathAngle.calculateDelta(new Angle(rawCameraYaw, rawCameraPitch), desired);

            float rate = 22.0F * Math.max(profile.smoothFactor, 0.25F);
            float yawAlpha = 1.0F - (float) Math.exp(
                    -rate * dt * (1.0F + Math.min(Math.abs(delta.getYaw()) / 25.0F, 1.5F)));
            float pitchAlpha = 1.0F - (float) Math.exp(
                    -rate * dt * (1.0F + Math.min(Math.abs(delta.getPitch()) / 25.0F, 1.5F)));
            float maxYaw = profile.maxYawStep * (dt * 20.0F);
            float maxPitch = profile.maxPitchStep * (dt * 20.0F);

            float stepYaw = MathHelper.clamp(delta.getYaw() * yawAlpha, -maxYaw, maxYaw);
            float stepPitch = MathHelper.clamp(delta.getPitch() * pitchAlpha, -maxPitch, maxPitch);

            float minFloor = 12.0F * dt;
            if (Math.abs(delta.getYaw()) > 0.05F && Math.abs(stepYaw) < Math.min(Math.abs(delta.getYaw()), minFloor)) {
                stepYaw = Math.copySign(Math.min(Math.abs(delta.getYaw()), Math.min(maxYaw, minFloor)), delta.getYaw());
            }
            if (Math.abs(delta.getPitch()) > 0.05F && Math.abs(stepPitch) < Math.min(Math.abs(delta.getPitch()), minFloor)) {
                stepPitch = Math.copySign(Math.min(Math.abs(delta.getPitch()), Math.min(maxPitch, minFloor)), delta.getPitch());
            }

            rawCameraYaw += stepYaw;
            rawCameraPitch = MathHelper.clamp(rawCameraPitch + stepPitch, -89.5F, 89.5F);

            float nextYaw = rawCameraYaw;
            float nextPitch = rawCameraPitch;
            if (profile.smoothRotate) {
                Angle gcd = new Angle(nextYaw, nextPitch).adjustSensitivity();
                nextYaw = gcd.getYaw();
                nextPitch = MathHelper.clamp(gcd.getPitch(), -89.5F, 89.5F);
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
        if (dropTarget != null && dropTarget.isAlive()) {
            Render3D.drawEntityESP(dropTarget, ColorUtil.getColor(255, 215, 64, 230), 2.0F, true, false);
        } else if (chestTarget != null) {
            Render3D.drawBox(new Box(chestTarget), ColorUtil.getColor(255, 165, 70, 220), 2.0F, true, false, false);
        } else if (breakTarget != null) {
            Render3D.drawBox(new Box(breakTarget), ColorUtil.getColor(95, 230, 125, 220), 2.0F, true, false, false);
        } else if (mc.world != null && treeScanInProgress && bestAnyTreeBlock != null
                && isCurrentScanTarget(mc.world.getBlockState(bestAnyTreeBlock).getBlock())) {
            Render3D.drawBox(new Box(bestAnyTreeBlock), ColorUtil.getColor(95, 230, 125, 220), 2.0F, true, false, false);
        } else if (placeTarget != null) {
            Render3D.drawBox(new Box(placeTarget), ColorUtil.getColor(120, 190, 255, 220), 2.0F, true, false, false);
        }
    }
}