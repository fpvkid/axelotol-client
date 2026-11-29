package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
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
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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
    private static final long TREE_SCAN_INTERVAL_MS = 500L;
    private static final int TREE_SCAN_BLOCK_BUDGET = 1200;
    private static final int TREE_SCAN_RAYCAST_BUDGET = 12;
    private static final int TREE_SCAN_VERTICAL_RANGE = 14;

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

    public final BooleanSetting autoTool = new BooleanSetting("Авто-инструмент", "Выбирать топор/мотыгу/ножницы")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать текущую цель")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();
    private final StopWatch targetStuckTimer = new StopWatch();
    private final StopWatch treeScanTimer = new StopWatch();
    private final StopWatch dirtPlacementTimer = new StopWatch();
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
    private BlockPos chestTarget;
    private Item neededFromChest;
    private Vec3d aimPoint;
    private ItemEntity dropTarget;
    private BlockPos treeScanCenter;
    private Angle treeScanCamera;
    private BlockPos bestVisibleLeaves;
    private BlockPos bestVisibleLog;
    private BlockPos bestAnyTreeBlock;
    private BlockPos dirtPlacementTarget;
    private double bestLeavesScore;
    private double bestLogScore;
    private double bestAnyTreeDistance;
    private double lastDropDistanceSq = Double.MAX_VALUE;
    private int treeScanRadius;
    private int treeScanMaxY;
    private int treeScanCursor;
    private int treeScanCandidateCursor;
    private boolean treeScanInProgress;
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
        aimPoint = null;
        dropTarget = null;
        lastFrameNs = 0L;
        holdingAttack = false;
        ignoredUntil.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        lastDropDistanceSq = Double.MAX_VALUE;
        targetStuckTimer.reset();
        resetTreeScan();
        treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        dirtPlacementTarget = null;
        dirtPlacementTimer.setMs(500L);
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
        aimPoint = null;
        dropTarget = null;
        lastDropDistanceSq = Double.MAX_VALUE;
        lastFrameNs = 0L;
        ignoredUntil.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        resetTreeScan();
        dirtPlacementTarget = null;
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
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(target);
            if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                if (movement.isActive() && !movement.getPath().isEmpty()) {
                    event.setInput(movement.applyInput(event.getInput()));
                } else if (hasDirectWalkSight(Vec3d.ofCenter(target))) {
                    PveBypass.applyMovementOrWalk(null, target, profile, event);
                }
            }
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (dropTarget != null && dropTarget.isAlive()) {
            aimPoint = dropTarget.getEntityPos().add(0, 0.2, 0);
            PveBypass.rotateTo(aimPoint, profile, this);
        } else if (chestTarget != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(chestTarget);
            aimPoint = spot != null ? spot : Vec3d.ofCenter(chestTarget);
            PveBypass.rotateTo(aimPoint, profile, this);
        } else if (breakTarget != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(breakTarget);
            if (spot != null) {
                aimPoint = spot;
                PveBypass.rotateTo(aimPoint, profile, this);
            }
        } else if (placeTarget != null) {
            Vec3d spot = placeTarget.equals(farmSpot)
                    ? BlockInteractionHelper.findVisibleSpot(placeTarget)
                    : findTopSpotIfVisible(placeTarget);
            if (spot != null) {
                aimPoint = spot;
                PveBypass.rotateTo(aimPoint, profile, this);
            }
        } else {
            aimPoint = null;
            if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
        }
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

        // 1. Подбор выпавших ресурсов
        if (pickupDrops.isValue()) {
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
                dropTarget = findNearestDrop(rad, null);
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
        } else {
            dropTarget = null;
            lastDropDistanceSq = Double.MAX_VALUE;
            movement.halt();
        }

        // 2. Срубаем листву и ствол дерева — строго только тот блок, на который реально смотрим!
        if (breakTarget != null && !isTreeBlock(mc.world.getBlockState(breakTarget).getBlock())) {
            breakTarget = null;
            movement.halt();
            treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        }
        if (breakTarget != null && targetStuckTimer.finished(2500L)) {
            ignoredUntil.put(breakTarget, now + 8_000L);
            breakTarget = null;
            movement.halt();
            treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        }
        if (breakTarget == null && (treeScanInProgress || treeScanTimer.finished(TREE_SCAN_INTERVAL_MS))) {
            if (!treeScanInProgress) {
                treeScanTimer.reset();
            }
            breakTarget = findNextTreeBlockByAngle(rad);
            if (!treeScanInProgress && breakTarget == null) {
                treeScanTimer.reset();
            }
            if (breakTarget != null) {
                targetStuckTimer.reset();
                movement.halt();
            }
        }
        if (treeScanInProgress) {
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
                    targetStuckTimer.reset();
                    visibleSpot = BlockInteractionHelper.findVisibleSpot(breakTarget);
                }
            }

            if (visibleSpot != null && mc.player.getEyePos().squaredDistanceTo(visibleSpot) <= profile.reach * profile.reach) {
                movement.halt();
                if (autoTool.isValue() && switchToolSafe(breakTarget, profile)) {
                    releaseAttack();
                    return;
                }
                // Строгий raycast: ломаем ТОЛЬКО если взгляд реально упирается в breakTarget!
                BlockHitResult lookHit = raycastToTarget(breakTarget, profile.reach);
                if (lookHit == null) {
                    // Если на пути взгляда другой блок дерева — переключаемся на него
                    BlockHitResult anyHit = raycastActive(profile.reach);
                    if (anyHit != null && anyHit.getType() == HitResult.Type.BLOCK) {
                        BlockPos hitPos = anyHit.getBlockPos();
                        if (!ignoredUntil.containsKey(hitPos) && isTreeBlock(mc.world.getBlockState(hitPos).getBlock())) {
                            breakTarget = hitPos;
                            targetStuckTimer.reset();
                            lookHit = anyHit;
                        }
                    }
                }
                if (lookHit == null) {
                    releaseAttack();
                    if (targetStuckTimer.finished(1800L)) {
                        ignoredUntil.put(breakTarget, now + 6_000L);
                        breakTarget = null;
                        movement.halt();
                        treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                    }
                    return;
                }
                targetStuckTimer.reset();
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
                if (moveResult == MoveResult.MOVING) {
                    targetStuckTimer.reset();
                } else if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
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

            Vec3d spot = BlockInteractionHelper.findVisibleSpot(existingSapling);
            if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                if (!movement.isActive() || repathTimer.finished(800L)) {
                    repathTimer.reset();
                    movement.navigateTo(existingSapling);
                }
                movement.tick(profile.reach - 0.7);
                return;
            }
            movement.halt();
            BlockHitResult hit = raycastToTarget(existingSapling, profile.reach);
            if (hit == null) return;
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.BONE_MEAL, profile)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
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
                dropTarget = findNearestDrop(rad, Items.DIRT);
                if (dropTarget != null) {
                    lastDropDistanceSq = mc.player.squaredDistanceTo(dropTarget);
                    dropStuckTimer.reset();
                    movement.halt();
                    return;
                }
                if (tryStartChestRestock(Items.DIRT, rad)) return;
                placeTarget = null;
                warnMissing("земли для посадки");
                movement.halt();
                return;
            }

            farmSpot = dirtPos.up();
            BlockPos support = dirtPos.down();
            if (!support.equals(placeTarget)) {
                movement.halt();
            }
            placeTarget = support;
            Vec3d topSpot = findTopSpotIfVisible(support);
            if (topSpot == null || mc.player.getEyePos().squaredDistanceTo(topSpot) > profile.reach * profile.reach) {
                if (!movement.isActive() || repathTimer.finished(800L)) {
                    repathTimer.reset();
                    List<BlockPos> stands = AStarPathfinder.resolveStandPositions(dirtPos);
                    BlockPos stand = stands.stream().filter(pos -> !pos.equals(dirtPos)).findFirst().orElse(null);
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
            BlockHitResult hit = raycastToTarget(support, profile.reach);
            if (hit == null) return;
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.DIRT, profile)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }
        farmSpot = soil.up();
        placeTarget = soil;

        Vec3d topSpot = findTopSpotIfVisible(soil);
        if (topSpot == null || mc.player.getEyePos().squaredDistanceTo(topSpot) > profile.reach * profile.reach) {
            if (!movement.isActive() || repathTimer.finished(800L)) {
                repathTimer.reset();
                movement.navigateTo(soil.up());
            }
            movement.tick(profile.reach - 0.7);
            return;
        }
        movement.halt();
        BlockHitResult hit = raycastToTarget(soil, profile.reach);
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
        BlockPos chest = findNearestChest(rad);
        if (chest == null) return false;
        chestTarget = chest;
        neededFromChest = needed;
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
        if (item == Items.BONE_MEAL && useBoneMeal.isValue()) return true;
        if (item == Items.OAK_SAPLING || item == Items.DARK_OAK_SAPLING || item == Items.PALE_OAK_SAPLING) return true;
        if (takeTools.isValue() && item instanceof AxeItem && !hasToolInInventory(AxeItem.class)) return true;
        if (takeTools.isValue() && item instanceof HoeItem && !hasToolInInventory(HoeItem.class)) return true;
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

    private ItemEntity findNearestDrop(int rad, Item requiredItem) {
        List<ItemEntity> items = mc.world.getEntitiesByClass(
                ItemEntity.class,
                mc.player.getBoundingBox().expand(rad),
                e -> e.isAlive() && !ignoredDrops.containsKey(e.getId())
                        && (requiredItem == null
                        ? isWantedDrop(e.getStack().getItem())
                        : e.getStack().getItem() == requiredItem)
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
            if (!ignoredUntil.containsKey(hitPos) && isTreeBlock(mc.world.getBlockState(hitPos).getBlock())) {
                return hitPos;
            }
        }
        return null;
    }

    private boolean switchToolSafe(BlockPos pos, PveBypass.Profile profile) {
        int prev = mc.player.getInventory().getSelectedSlot();
        PveBypass.selectBestTool(mc.world.getBlockState(pos));
        if (mc.player.getInventory().getSelectedSlot() != prev) {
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

    private BlockPos findNextTreeBlockByAngle(int rad) {
        BlockPos center = farmSpot != null ? farmSpot : mc.player.getBlockPos();
        if (!treeScanInProgress || treeScanRadius != rad || !center.equals(treeScanCenter)) {
            treeScanInProgress = true;
            treeScanCenter = center.toImmutable();
            treeScanCamera = MathAngle.cameraAngle();
            treeScanRadius = rad;
            treeScanMaxY = mc.player.getBlockY() + 5;
            treeScanCursor = 0;
            treeScanCandidateCursor = 0;
            treeScanVisibleCandidates.clear();
            bestVisibleLeaves = null;
            bestVisibleLog = null;
            bestAnyTreeBlock = null;
            bestLeavesScore = Double.MAX_VALUE;
            bestLogScore = Double.MAX_VALUE;
            bestAnyTreeDistance = Double.MAX_VALUE;
        }

        int width = treeScanRadius * 2 + 1;
        int totalBlocks = width * width * TREE_SCAN_VERTICAL_RANGE;
        int checked = 0;
        while (treeScanCursor < totalBlocks && checked++ < TREE_SCAN_BLOCK_BUDGET) {
            int index = treeScanCursor++;
            int dx = index / (width * TREE_SCAN_VERTICAL_RANGE) - treeScanRadius;
            int dy = index / width % TREE_SCAN_VERTICAL_RANGE - 3;
            int dz = index % width - treeScanRadius;
            BlockPos pos = treeScanCenter.add(dx, dy, dz);
            if (pos.getY() > treeScanMaxY || ignoredUntil.containsKey(pos)) continue;

            Block block = mc.world.getBlockState(pos).getBlock();
            if (!isTreeBlock(block)) continue;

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
        while (treeScanCandidateCursor < treeScanVisibleCandidates.size()
                && raycasts++ < TREE_SCAN_RAYCAST_BUDGET) {
            BlockPos pos = treeScanVisibleCandidates.get(treeScanCandidateCursor++);
            Block block = mc.world.getBlockState(pos).getBlock();
            if (!isTreeBlock(block)) continue;
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(pos);
            if (spot == null) continue;

            double distance = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos));
            Angle angle = MathAngle.calculateAngle(spot);
            Angle delta = MathAngle.calculateDelta(treeScanCamera, angle);
            double score = Math.hypot(delta.getYaw(), delta.getPitch()) + Math.sqrt(distance) * 4.0;
            if (isLeaves(block) && score < bestLeavesScore) {
                bestLeavesScore = score;
                bestVisibleLeaves = pos;
            } else if (chopLogs.isValue() && isLog(block) && score < bestLogScore) {
                bestLogScore = score;
                bestVisibleLog = pos;
            }
        }

        if (treeScanCursor < totalBlocks || treeScanCandidateCursor < treeScanVisibleCandidates.size()) {
            return null;
        }

        treeScanInProgress = false;
        treeScanVisibleCandidates.clear();
        if (bestVisibleLeaves != null) return bestVisibleLeaves;
        if (bestVisibleLog != null) return bestVisibleLog;
        return bestAnyTreeBlock;
    }

    private BlockPos findExistingSapling(int rad) {
        if (farmSpot != null && isSapling(mc.world.getBlockState(farmSpot).getBlock())) {
            return farmSpot;
        }
        BlockPos origin = mc.player.getBlockPos();
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (isSapling(mc.world.getBlockState(pos).getBlock())) return pos;
                }
            }
        }
        return null;
    }

    private BlockPos resolvePlantSoil(int rad) {
        if (farmSpot != null && canPlantAt(farmSpot)) {
            return farmSpot.down();
        }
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

    private BlockPos resolveDirtPlacement(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int scan = Math.min(rad, 8);
        for (int dx = -scan; dx <= scan; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -scan; dz <= scan; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (origin.getSquaredDistance(pos) <= 1.5
                            || !mc.world.getBlockState(pos).isAir()
                            || !AStarPathfinder.isStandable(pos)) continue;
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

    private boolean canPlantAt(BlockPos saplingPos) {
        if (!mc.world.getBlockState(saplingPos).isAir()) return false;
        Block soil = mc.world.getBlockState(saplingPos.down()).getBlock();
        return soil == Blocks.GRASS_BLOCK || soil == Blocks.DIRT || soil == Blocks.COARSE_DIRT
                || soil == Blocks.PODZOL || soil == Blocks.MOSS_BLOCK;
    }

    private boolean isTreeBlock(Block b) {
        return isLeaves(b) || (chopLogs.isValue() && isLog(b));
    }

    private boolean isLeaves(Block b) {
        return b == Blocks.OAK_LEAVES || b == Blocks.DARK_OAK_LEAVES || b == Blocks.PALE_OAK_LEAVES;
    }

    private boolean isLog(Block b) {
        return b == Blocks.OAK_LOG || b == Blocks.DARK_OAK_LOG || b == Blocks.PALE_OAK_LOG;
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
            float alpha = 1.0F - (float) Math.exp(-rate * dt);
            float maxYaw = profile.maxYawStep * (dt * 20.0F);
            float maxPitch = profile.maxPitchStep * (dt * 20.0F);

            float nextYaw = current.getYaw() + MathHelper.clamp(delta.getYaw() * alpha, -maxYaw, maxYaw);
            float nextPitch = MathHelper.clamp(
                    current.getPitch() + MathHelper.clamp(delta.getPitch() * alpha, -maxPitch, maxPitch),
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
        } else if (placeTarget != null) {
            Render3D.drawBox(new Box(placeTarget), ColorUtil.getColor(120, 190, 255, 220), 2.0F, true, false, false);
        }
    }
}
