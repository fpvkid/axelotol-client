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
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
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

    private static final long TREE_SCAN_INTERVAL_MS = 150L;
    private static final int TREE_SCAN_BLOCK_BUDGET = 2400;
    private static final int TREE_SCAN_RAYCAST_BUDGET = 24;
    private static final int TREE_SCAN_VERTICAL_RANGE = 24;

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final SelectSetting saplingType = new SelectSetting("Саженец", "Какое дерево сажать")
            .value("Дуб", "Тёмный дуб", "Любой")
            .selected("Дуб");

    public final BooleanSetting silent = new BooleanSetting("Сайлент", "Серверная наводка без поворота камеры")
            .setValue(false);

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
    private final StopWatch dropStuckTimer = new StopWatch();
    private final StopWatch chestStuckTimer = new StopWatch();
    private final StopWatch notifyTimer = new StopWatch();
    private final Map<BlockPos, Long> ignoredUntil = new HashMap<>();
    private final Map<Integer, Long> ignoredDrops = new HashMap<>();
    private final Map<BlockPos, Long> checkedChests = new HashMap<>();
    private final List<BlockPos> treeScanVisibleCandidates = new ArrayList<>();

    private BlockPos farmSpot;
    private BlockPos breakTarget;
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
    private BlockPos treeScanCenter;
    private BlockPos bestAnyTreeBlock;
    private double bestAnyTreeDistance;
    private double lastDropDistanceSq = Double.MAX_VALUE;
    private int treeScanRadius;
    private int treeScanCursor;
    private int treeScanCandidateCursor;
    private int treeScanColumnIndex = -1;
    private int cachedSaplingRadius = -1;
    private BlockPos treeScanColumn;
    private boolean treeScanInProgress;
    private TreeScanPhase treeScanPhase = TreeScanPhase.LEAVES;
    private long nextDelayMs = 140L;
    private long lastFrameNs = 0L;
    private boolean holdingAttack = false;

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
        breakTarget = null;
        placeTarget = null;
        chestTarget = null;
        neededFromChest = null;
        neededToolFromChest = null;
        aimPoint = null;
        aimBlock = null;
        aimMode = null;
        aimEntity = null;
        aimPointFallback = false;
        dropTarget = null;
        lastFrameNs = 0L;
        holdingAttack = false;
        ignoredUntil.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        lastDropDistanceSq = Double.MAX_VALUE;
        resetTreeScan();
        treeScanPhase = TreeScanPhase.LEAVES;
        treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        dirtPlacementTarget = null;
        dirtPlacementTimer.setMs(500L);
        cachedExistingSapling = null;
        cachedSaplingRadius = -1;
        saplingSearchTimer.setMs(250L);
        dropStuckTimer.reset();
        chestStuckTimer.reset();
    }

    @Override
    public void deactivate() {
        movement.halt();
        releaseAttack();
        breakTarget = null;
        placeTarget = null;
        chestTarget = null;
        neededFromChest = null;
        neededToolFromChest = null;
        aimPoint = null;
        aimBlock = null;
        aimMode = null;
        aimEntity = null;
        aimPointFallback = false;
        dropTarget = null;
        lastDropDistanceSq = Double.MAX_VALUE;
        lastFrameNs = 0L;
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
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
    }

    private void resetTreeScan() {
        treeScanInProgress = false;
        treeScanCursor = 0;
        treeScanCandidateCursor = 0;
        treeScanColumnIndex = -1;
        treeScanColumn = null;
        treeScanVisibleCandidates.clear();
    }

    private void releaseAttack() {
        if (holdingAttack) {
            mc.options.attackKey.setPressed(false);
            holdingAttack = false;
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (dropTarget != null && dropTarget.isAlive()) {
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                event.setInput(movement.applyInput(event.getInput()));
            } else if (hasDirectWalkSight(dropTarget.getEntityPos())) {
                PveBypass.applyMovementOrWalk(null, dropTarget.getBlockPos(), profile, event);
            }
            return;
        }

        BlockPos target = chestTarget != null ? chestTarget : (breakTarget != null ? breakTarget : placeTarget);
        if (target != null) {
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                event.setInput(movement.applyInput(event.getInput()));
                return;
            }
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(target);
            if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                if (hasDirectWalkSight(Vec3d.ofCenter(target))) {
                    PveBypass.applyMovementOrWalk(null, target, profile, event);
                }
            }
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (dropTarget != null && dropTarget.isAlive()) {
            Vec3d candidate = dropTarget.getEntityPos().add(0, 0.2, 0);
            if (aimMode != AimMode.DROP || aimEntity != dropTarget || aimPoint == null
                    || aimPoint.squaredDistanceTo(candidate) > 0.25) {
                aimPoint = candidate;
            }
            aimMode = AimMode.DROP;
            aimBlock = null;
            aimEntity = dropTarget;
            PveBypass.rotateTo(aimPoint, profile, this);
        } else if (chestTarget != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(chestTarget);
            rotateToBlock(chestTarget, spot, AimMode.CHEST, profile);
        } else if (breakTarget != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(breakTarget);
            rotateToBlock(breakTarget, spot, AimMode.BREAK, profile);
        } else if (placeTarget != null) {
            Vec3d spot = placeTarget.equals(farmSpot)
                    ? BlockInteractionHelper.findVisibleSpot(placeTarget)
                    : findTopSpotIfVisible(placeTarget);
            rotateToBlock(placeTarget, spot, AimMode.PLACE, profile);
        } else if (treeScanInProgress) {
            // Hold the last aim between blocks instead of releasing and reacquiring rotation.
        } else {
            clearAimPoint();
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
        }
    }

    private void rotateToBlock(BlockPos target, Vec3d visibleSpot, AimMode mode, PveBypass.Profile profile) {
        boolean targetChanged = aimMode != mode || !target.equals(aimBlock);
        boolean pointInvalid = !targetChanged && !aimPointFallback
                && aimPoint != null && !isVisibleAimPoint(target, aimPoint);
        if (targetChanged || aimPoint == null || pointInvalid || (aimPointFallback && visibleSpot != null)) {
            aimBlock = target.toImmutable();
            aimMode = mode;
            aimEntity = null;
            aimPointFallback = visibleSpot == null;
            aimPoint = visibleSpot != null ? visibleSpot : Vec3d.ofCenter(target);
        }
        PveBypass.rotateTo(aimPoint, profile, this);
    }

    private boolean isVisibleAimPoint(BlockPos target, Vec3d point) {
        BlockHitResult result = mc.world.raycast(new RaycastContext(
                mc.player.getEyePos(), point,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                mc.player));
        return result == null || result.getType() != HitResult.Type.BLOCK || result.getBlockPos().equals(target);
    }

    private Vec3d stableInteractionSpot(BlockPos target, Vec3d currentSpot) {
        if (target != null && aimMode != AimMode.DROP && target.equals(aimBlock)
                && aimPoint != null && !aimPointFallback && isVisibleAimPoint(target, aimPoint)) {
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

        // 0. Работа с открытым сундуком для пополнения ресурсов
        if (mc.currentScreen instanceof GenericContainerScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            releaseAttack();
            if (!actionTimer.finished(nextDelayMs)) return;
            int containerSlots = handler.getRows() * 9;
            for (int i = 0; i < containerSlots; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                if (stack.isEmpty() || !isUsefulResource(stack.getItem())) continue;
                mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
                return;
            }
            if (chestTarget != null) {
                checkedChests.put(chestTarget, now + 15_000L);
                chestTarget = null;
            }
            neededFromChest = null;
            neededToolFromChest = null;
            mc.player.closeHandledScreen();
            actionTimer.reset();
            nextDelayMs = profile.nextDelayMs() + 80L;
            return;
        }

        if (mc.player.isUsingItem() || mc.currentScreen != null) {
            releaseAttack();
            return;
        }

        // 0.5 Если идём к сундуку за ресурсами
        if (chestTarget != null) {
            releaseAttack();
            if (chestStuckTimer.finished(7000L) || !isChestBlock(mc.world.getBlockState(chestTarget).getBlock())) {
                checkedChests.put(chestTarget, now + 15_000L);
                chestTarget = null;
                neededFromChest = null;
                neededToolFromChest = null;
            } else {
                BlockHitResult hit = raycastToTarget(chestTarget, profile.reach);
                if (hit != null) {
                    movement.halt();
                    if (actionTimer.finished(nextDelayMs)) {
                        actionTimer.reset();
                        nextDelayMs = profile.nextDelayMs() + 120L;
                        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                        mc.player.swingHand(Hand.MAIN_HAND);
                    }
                } else {
                    if (!movement.isActive() || repathTimer.finished(900L)) {
                        repathTimer.reset();
                        List<BlockPos> stands = AStarPathfinder.resolveStandPositions(chestTarget);
                        movement.navigateTo(stands.isEmpty() ? chestTarget : stands.get(0));
                    }
                    movement.tick(profile.reach - 0.6);
                }
                return;
            }
        }

        // Не прерываем цикл рубки ради подбора дропа.
        boolean harvestingTree = breakTarget != null || treeScanInProgress;
        if ((harvestingTree || !pickupDrops.isValue()) && dropTarget != null) {
            dropTarget = null;
            lastDropDistanceSq = Double.MAX_VALUE;
            movement.halt();
        }
        if (pickupDrops.isValue() && !harvestingTree) {
            if (dropTarget != null && !dropTarget.isAlive()) {
                dropTarget = null;
                lastDropDistanceSq = Double.MAX_VALUE;
                movement.halt();
            }
            if (dropTarget != null) {
                double distanceSq = mc.player.squaredDistanceTo(dropTarget);
                if (distanceSq < lastDropDistanceSq - 0.1) {
                    dropStuckTimer.reset();
                }
                lastDropDistanceSq = distanceSq;
            }
            if (dropTarget != null && dropStuckTimer.finished(6000L)) {
                ignoredDrops.put(dropTarget.getId(), now + 6000L);
                dropTarget = null;
                lastDropDistanceSq = Double.MAX_VALUE;
                movement.halt();
            }
            if (dropTarget == null) {
                dropTarget = findNearestDrop(rad);
                dropStuckTimer.reset();
                if (dropTarget != null) {
                    lastDropDistanceSq = mc.player.squaredDistanceTo(dropTarget);
                    movement.halt();
                }
            }
            if (dropTarget != null) {
                releaseAttack();
                breakTarget = null;
                placeTarget = null;
                BlockPos dropPos = dropTarget.getBlockPos();
                if (hasDirectWalkSight(dropTarget.getEntityPos())) {
                    movement.halt();
                } else {
                    if (!movement.isActive() || repathTimer.finished(650L)) {
                        repathTimer.reset();
                        boolean foundPath = movement.navigateTo(dropPos);
                        if (!foundPath) {
                            ignoredDrops.put(dropTarget.getId(), now + 6000L);
                            dropTarget = null;
                            lastDropDistanceSq = Double.MAX_VALUE;
                            movement.halt();
                            return;
                        }
                    }
                    MoveResult moveResult = movement.tick(0.9);
                    if (moveResult == MoveResult.MOVING) {
                        dropStuckTimer.reset();
                    } else if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
                        ignoredDrops.put(dropTarget.getId(), now + 6000L);
                        dropTarget = null;
                        lastDropDistanceSq = Double.MAX_VALUE;
                        movement.halt();
                        return;
                    }
                }
                return;
            }
        }

        // 2. Срубаем листву и ствол дерева — строго только тот блок, на который реально смотрим!
        if (breakTarget != null && !isTreeBlock(mc.world.getBlockState(breakTarget).getBlock())) {
            breakTarget = null;
            movement.halt();
            treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        }
        if (breakTarget == null && (treeScanInProgress || treeScanTimer.finished(TREE_SCAN_INTERVAL_MS))) {
            if (!treeScanInProgress) {
                treeScanTimer.reset();
            }
            breakTarget = findNextTreeBlock(rad);
            if (!treeScanInProgress && breakTarget == null) {
                if (treeScanPhase == TreeScanPhase.LEAVES && chopLogs.isValue()) {
                    treeScanPhase = TreeScanPhase.LOGS;
                    resetTreeScan();
                    treeScanCenter = null;
                    treeScanInProgress = true;
                    treeScanTimer.reset();
                } else {
                    treeScanPhase = TreeScanPhase.LEAVES;
                    treeScanTimer.reset();
                    farmSpot = null;
                }
            }
            if (breakTarget != null) {
                movement.halt();
            }
        }
        if (treeScanInProgress && breakTarget == null && findExistingSapling(rad) == null) {
            placeTarget = null;
            releaseAttack();
            return;
        }
        if (breakTarget != null) {
            placeTarget = null;
            Vec3d visibleSpot = BlockInteractionHelper.findVisibleSpot(breakTarget);
            if (visibleSpot == null) {
                BlockPos blocker = findBlockingTreeBlock(breakTarget);
                if (blocker != null) {
                    breakTarget = blocker;
                    visibleSpot = BlockInteractionHelper.findVisibleSpot(breakTarget);
                }
            }
            visibleSpot = stableInteractionSpot(breakTarget, visibleSpot);

            if (visibleSpot != null && mc.player.getEyePos().squaredDistanceTo(visibleSpot) <= profile.reach * profile.reach) {
                movement.halt();
                if (autoTool.isValue() && switchToolSafe(breakTarget, profile, rad)) {
                    releaseAttack();
                    return;
                }
                BlockHitResult lookHit = raycastToTarget(breakTarget, profile.reach);
                if (lookHit == null) {
                    BlockHitResult anyHit = raycastActive(profile.reach);
                    if (anyHit != null && anyHit.getType() == HitResult.Type.BLOCK) {
                        BlockPos hitPos = anyHit.getBlockPos();
                        if (!ignoredUntil.containsKey(hitPos)
                                && isCurrentScanTarget(mc.world.getBlockState(hitPos).getBlock())) {
                            Vec3d hitSpot = BlockInteractionHelper.findVisibleSpot(hitPos);
                            if (hitSpot != null) {
                                breakTarget = hitPos;
                                visibleSpot = hitSpot;
                                lookHit = anyHit;
                            }
                        }
                    }
                }
                if (lookHit == null) {
                    lookHit = visibleHit(breakTarget, visibleSpot);
                }
                if (lookHit == null) {
                    releaseAttack();
                    return;
                }
                if (!isAimAligned(visibleSpot)) {
                    releaseAttack();
                    return;
                }
                mc.options.attackKey.setPressed(true);
                holdingAttack = true;
                mc.interactionManager.updateBlockBreakingProgress(breakTarget, lookHit.getSide());
                mc.player.swingHand(Hand.MAIN_HAND);
            } else {
                releaseAttack();
                mc.interactionManager.cancelBlockBreaking();
                if (!movement.isActive() || repathTimer.finished(850L)) {
                    repathTimer.reset();
                    List<BlockPos> stands = AStarPathfinder.resolveStandPositions(breakTarget);
                    movement.navigateTo(stands.isEmpty() ? breakTarget : stands.get(0));
                }
                MoveResult moveResult = movement.tick(profile.reach - 0.6);
                if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
                    ignoredUntil.put(breakTarget, now + 2_000L);
                    breakTarget = null;
                    movement.halt();
                    treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                }
            }
            return;
        }

        releaseAttack();

        // 3. Если есть саженец -> растим костной мукой
        BlockPos existingSapling = findExistingSapling(rad);
        if (existingSapling != null) {
            farmSpot = existingSapling;
            placeTarget = existingSapling;
            if (!useBoneMeal.isValue()) return;

            if (!hasItemAnywhere(Items.BONE_MEAL)) {
                if (tryStartChestRestock(Items.BONE_MEAL, rad)) return;
                warnMissing("костной муки");
                return;
            }

            Vec3d spot = stableInteractionSpot(existingSapling, BlockInteractionHelper.findVisibleSpot(existingSapling));
            if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                if (!movement.isActive() || repathTimer.finished(800L)) {
                    repathTimer.reset();
                    movement.navigateTo(existingSapling);
                }
                movement.tick(profile.reach - 0.7);
                return;
            }
            movement.halt();
            if (!isAimAligned(spot)) return;
            BlockHitResult hit = visibleHit(existingSapling, spot);
            if (hit == null) return;
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.BONE_MEAL, profile)) {
                actionTimer.reset();
                nextDelayMs = profile.minDelayMs;
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        // 4. Сажаем новый саженец на землю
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
                    || !AStarPathfinder.isStandable(dirtPlacementTarget))) {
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
                ItemEntity dirtDrop = pickupDrops.isValue() ? findNearestDrop(rad, Items.DIRT) : null;
                if (dirtDrop != null) {
                    dropTarget = dirtDrop;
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
            Vec3d topSpot = stableInteractionSpot(support, findTopSpotIfVisible(support));
            if (topSpot == null || mc.player.getEyePos().squaredDistanceTo(topSpot) > profile.reach * profile.reach) {
                if (!movement.isActive() || repathTimer.finished(800L)) {
                    repathTimer.reset();
                    BlockPos stand = findInteractionStand(support, dirtPos);
                    if (stand == null) {
                        dirtPlacementTarget = null;
                        placeTarget = null;
                        movement.halt();
                        return;
                    }
                    movement.navigateTo(stand);
                }
                movement.tick(profile.reach - 0.7);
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
        Vec3d topSpot = stableInteractionSpot(soil, findTopSpotIfVisible(soil));
        if (topSpot == null || mc.player.getEyePos().squaredDistanceTo(topSpot) > profile.reach * profile.reach) {
            if (!movement.isActive() || repathTimer.finished(800L)) {
                repathTimer.reset();
                BlockPos stand = findInteractionStand(soil, saplingPos);
                if (stand == null) {
                    movement.halt();
                    return;
                }
                movement.navigateTo(stand);
            }
            movement.tick(profile.reach - 0.7);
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
        }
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
        List<BlockPos> stands = AStarPathfinder.resolveStandPositions(chest);
        movement.navigateTo(stands.isEmpty() ? chest : stands.get(0));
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

    private boolean hasToolInInventory(Class<? extends Item> toolType) {
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            if (toolType.isInstance(mc.player.getInventory().getStack(i).getItem())) return true;
        }
        return false;
    }

    private BlockHitResult raycastActive(double reach) {
        if (mc.player == null || mc.world == null) return null;
        Angle active = silent.isValue() ? AngleConnection.INSTANCE.getRotation() : MathAngle.cameraAngle();
        Vec3d eyes = mc.player.getEyePos();
        Vec3d end = eyes.add(active.toVector().multiply(reach));
        return mc.world.raycast(new RaycastContext(
                eyes, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
    }

    private BlockHitResult raycastToTarget(BlockPos target, double reach) {
        BlockHitResult hit = raycastActive(reach);
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target)) {
            return hit;
        }
        return null;
    }

    private BlockHitResult visibleHit(BlockPos target, Vec3d spot) {
        if (target == null || spot == null) return null;
        return new BlockHitResult(spot, BlockInteractionHelper.resolveFace(target, spot), target, false);
    }

    private boolean isAimAligned(Vec3d spot) {
        return spot != null && BlockInteractionHelper.isAimedAt(MathAngle.calculateAngle(spot));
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

    private boolean hasDirectWalkSight(Vec3d targetPos) {
        if (mc.player == null || mc.world == null) return false;
        Vec3d start = mc.player.getEntityPos().add(0, 0.9, 0);
        Vec3d end = targetPos.add(0, 0.5, 0);
        if (start.squaredDistanceTo(end) > 64.0) return false;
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
                        && (requiredItem != null
                        ? e.getStack().getItem() == requiredItem
                        : isWantedDrop(e.getStack().getItem()))
        );
        Comparator<ItemEntity> nearest = Comparator.comparingDouble(e -> mc.player.squaredDistanceTo(e));
        ItemEntity visible = items.stream()
                .filter(e -> hasDirectWalkSight(e.getEntityPos()))
                .min(nearest)
                .orElse(null);
        return visible != null ? visible : items.stream().min(nearest).orElse(null);
    }

    private Vec3d findTopSpotIfVisible(BlockPos soil) {
        Vec3d top = Vec3d.ofCenter(soil).add(0, 0.5, 0);
        Vec3d eyes = mc.player.getEyePos();
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, top, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
        if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(soil)) {
            return top;
        }
        return null;
    }

    private BlockPos findBlockingTreeBlock(BlockPos target) {
        Vec3d eyes = mc.player.getEyePos();
        Vec3d center = Vec3d.ofCenter(target);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, center, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            if (!ignoredUntil.containsKey(hitPos)
                    && isCurrentScanTarget(mc.world.getBlockState(hitPos).getBlock())) {
                return hitPos;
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
            if (!tryStartToolRestock(requiredType, rad)) {
                warnMissing(requiredType == AxeItem.class ? "топора" : "мотыги");
            }
            return true;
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

    private BlockPos findNextTreeBlock(int rad) {
        BlockPos center = farmSpot != null ? farmSpot : mc.player.getBlockPos();
        if (bestAnyTreeBlock != null
                && !isCurrentScanTarget(mc.world.getBlockState(bestAnyTreeBlock).getBlock())) {
            bestAnyTreeBlock = null;
            bestAnyTreeDistance = Double.MAX_VALUE;
        }
        if (!treeScanInProgress || treeScanRadius != rad || !center.equals(treeScanCenter)) {
            treeScanInProgress = true;
            treeScanCenter = center.toImmutable();
            treeScanRadius = rad;
            treeScanCursor = 0;
            treeScanCandidateCursor = 0;
            treeScanColumnIndex = -1;
            treeScanVisibleCandidates.clear();
            bestAnyTreeBlock = null;
            bestAnyTreeDistance = Double.MAX_VALUE;
        }

        int width = treeScanRadius * 2 + 1;
        int totalBlocks = width * width * TREE_SCAN_VERTICAL_RANGE;
        int checked = 0;
        while (treeScanCursor < totalBlocks && checked++ < TREE_SCAN_BLOCK_BUDGET) {
            int index = treeScanCursor++;
            int horizontalIndex = index / TREE_SCAN_VERTICAL_RANGE;
            int verticalOffset = index % TREE_SCAN_VERTICAL_RANGE - 3;
            if (horizontalIndex != treeScanColumnIndex) {
                treeScanColumn = treeScanPosition(horizontalIndex);
                treeScanColumnIndex = horizontalIndex;
            }
            BlockPos pos = treeScanColumn.add(0, verticalOffset, 0);
            if (ignoredUntil.containsKey(pos)) continue;

            Block block = mc.world.getBlockState(pos).getBlock();
            if (!isCurrentScanTarget(block)) continue;

            double distance = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos));
            if (distance < bestAnyTreeDistance) {
                bestAnyTreeDistance = distance;
                bestAnyTreeBlock = pos;
            }
            if (distance <= BlockInteractionHelper.MAX_REACH * BlockInteractionHelper.MAX_REACH) {
                treeScanVisibleCandidates.add(pos);
            }
        }

        int raycasts = 0;
        BlockPos bestVisible = null;
        double bestScore = Double.MAX_VALUE;
        Angle reference = silent.isValue()
                ? AngleConnection.INSTANCE.getRotation()
                : MathAngle.cameraAngle();
        BlockHitResult currentHit = raycastActive(BlockInteractionHelper.MAX_REACH);
        while (treeScanCandidateCursor < treeScanVisibleCandidates.size()
                && raycasts++ < TREE_SCAN_RAYCAST_BUDGET) {
            BlockPos pos = treeScanVisibleCandidates.get(treeScanCandidateCursor++);
            Block block = mc.world.getBlockState(pos).getBlock();
            if (!isCurrentScanTarget(block)) continue;
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(pos);
            if (spot == null) continue;
            if (currentHit != null
                    && currentHit.getType() == HitResult.Type.BLOCK
                    && currentHit.getBlockPos().equals(pos)) {
                return pos;
            }
            Angle desired = MathAngle.calculateAngle(spot);
            Angle delta = MathAngle.calculateDelta(reference, desired);
            double score = Math.hypot(delta.getYaw(), delta.getPitch())
                    + Math.sqrt(mc.player.getEyePos().squaredDistanceTo(spot)) * 4.0;
            if (score < bestScore) {
                bestScore = score;
                bestVisible = pos;
            }
        }
        if (bestVisible != null) return bestVisible;

        if (treeScanCursor < totalBlocks || treeScanCandidateCursor < treeScanVisibleCandidates.size()) {
            return null;
        }

        treeScanInProgress = false;
        treeScanVisibleCandidates.clear();
        if (bestAnyTreeBlock != null && isCurrentScanTarget(mc.world.getBlockState(bestAnyTreeBlock).getBlock())) {
            return bestAnyTreeBlock;
        }
        return null;
    }

    private BlockPos treeScanPosition(int horizontalIndex) {
        if (horizontalIndex == 0) {
            return treeScanCenter;
        }

        int ring = (int) Math.ceil((Math.sqrt(horizontalIndex + 1.0) - 1.0) / 2.0);
        int ringStart = (2 * ring - 1) * (2 * ring - 1);
        int offset = horizontalIndex - ringStart;
        int x;
        int z;
        if (offset < 2 * ring + 1) {
            x = -ring + offset;
            z = -ring;
        } else if (offset < 4 * ring + 1) {
            offset -= 2 * ring + 1;
            x = ring;
            z = -ring + 1 + offset;
        } else if (offset < 6 * ring + 1) {
            offset -= 4 * ring + 1;
            x = ring - 1 - offset;
            z = ring;
        } else {
            offset -= 6 * ring + 1;
            x = -ring;
            z = ring - 1 - offset;
        }
        return treeScanCenter.add(x, 0, z);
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
        if (cachedSaplingRadius == rad && !saplingSearchTimer.finished(250L)) {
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
        for (int y = 1; y <= 6; y++) {
            if (!mc.world.getBlockState(saplingPos.up(y)).isAir()) return false;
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
                    boolean clearForTree = true;
                    for (int y = 1; y <= 6; y++) {
                        if (!mc.world.getBlockState(pos.up(y)).isAir()) {
                            clearForTree = false;
                            break;
                        }
                    }
                    if (!clearForTree) continue;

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

    private BlockPos findInteractionStand(BlockPos target, BlockPos blockedCell) {
        for (BlockPos stand : AStarPathfinder.resolveStandPositions(target)) {
            if (!stand.equals(blockedCell)) return stand;
        }
        return null;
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

            Angle desired = MathAngle.calculateAngle(aimPoint);
            Angle current = MathAngle.cameraAngle();
            Angle delta = MathAngle.calculateDelta(current, desired);

            float rate = 18.0F * profile.smoothFactor;
            float yawAlpha = 1.0F - (float) Math.exp(
                    -rate * dt * (1.0F + Math.min(Math.abs(delta.getYaw()) / 30.0F, 1.0F)));
            float pitchAlpha = 1.0F - (float) Math.exp(
                    -rate * dt * (1.0F + Math.min(Math.abs(delta.getPitch()) / 30.0F, 1.0F)));
            float maxYaw = profile.maxYawStep * (dt * 20.0F);
            float maxPitch = profile.maxPitchStep * (dt * 20.0F);

            float nextYaw = current.getYaw()
                    + MathHelper.clamp(delta.getYaw() * yawAlpha, -maxYaw, maxYaw);
            float nextPitch = MathHelper.clamp(
                    current.getPitch() + MathHelper.clamp(delta.getPitch() * pitchAlpha, -maxPitch, maxPitch),
                    -89.5F, 89.5F
            );
            if (profile.smoothRotate) {
                Angle gcd = new Angle(nextYaw, nextPitch).adjustSensitivity();
                nextYaw = gcd.getYaw();
                nextPitch = MathHelper.clamp(gcd.getPitch(), -89.5F, 89.5F);
            }
            mc.player.setYaw(nextYaw);
            mc.player.setPitch(nextPitch);
        } else {
            lastFrameNs = 0L;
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
