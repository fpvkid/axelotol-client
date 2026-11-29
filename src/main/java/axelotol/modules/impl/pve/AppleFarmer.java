package axelotol.modules.impl.pve;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.CombatLock;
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
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.render.Render3D;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@FunctionRegister(name = "AppleFarmer", category = ModuleCategory.PVE, description = "Фулл авто-ферма яблок: сажает дерево, растит мукой, плавно сбривает листву и ствол")
public class AppleFarmer extends ModuleStructure {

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

    public final BooleanSetting pickupDrops = new BooleanSetting("Подбирать дроп", "Подбирать выпавшие яблоки и саженцы")
            .setValue(true);

    public final SliderSettings radius = new SliderSettings("Радиус", "Радиус поиска дерева и дропа")
            .range(4, 24)
            .setValue(10);

    public final BooleanSetting autoTool = new BooleanSetting("Авто-инструмент", "Выбирать топор/мотыгу/ножницы")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать текущую цель")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();
    private final StopWatch targetStuckTimer = new StopWatch();
    private final StopWatch dropStuckTimer = new StopWatch();
    private final Map<BlockPos, Long> ignoredUntil = new HashMap<>();
    private final Map<Integer, Long> ignoredDrops = new HashMap<>();

    private BlockPos farmSpot;
    private BlockPos breakTarget;
    private BlockPos placeTarget;
    private Vec3d aimPoint;
    private ItemEntity dropTarget;
    private long nextDelayMs = 140L;
    private int aimWarmupTicks = 0;
    private long lastFrameNs = 0L;
    private boolean holdingAttack = false;

    public AppleFarmer() {
        super();
        settings(bypass, saplingType, silent, useBoneMeal, chopLogs, pickupDrops, radius, autoTool, highlight);
    }

    public static AppleFarmer getInstance() {
        return Instance.get(AppleFarmer.class);
    }

    @Override
    public void activate() {
        farmSpot = null;
        breakTarget = null;
        placeTarget = null;
        aimPoint = null;
        dropTarget = null;
        aimWarmupTicks = 0;
        lastFrameNs = 0L;
        holdingAttack = false;
        ignoredUntil.clear();
        ignoredDrops.clear();
        targetStuckTimer.reset();
        dropStuckTimer.reset();
    }

    @Override
    public void deactivate() {
        movement.halt();
        releaseAttack();
        breakTarget = null;
        placeTarget = null;
        aimPoint = null;
        dropTarget = null;
        lastFrameNs = 0L;
        ignoredUntil.clear();
        ignoredDrops.clear();
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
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
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        if (dropTarget != null && dropTarget.isAlive()) {
            if (movement.isActive() && !movement.getPath().isEmpty()) {
                event.setInput(movement.applyInput(event.getInput()));
            } else if (hasDirectWalkSight(dropTarget.getEntityPos())) {
                PveBypass.applyMovementOrWalk(null, dropTarget.getBlockPos(), profile, event);
            }
            return;
        }
        BlockPos target = breakTarget != null ? breakTarget : placeTarget;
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
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (dropTarget != null && dropTarget.isAlive()) {
            aimPoint = dropTarget.getEntityPos().add(0, 0.2, 0);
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
        if (mc.player.isUsingItem() || mc.currentScreen != null) {
            releaseAttack();
            return;
        }

        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        int rad = Math.round(radius.getValue());
        long now = System.currentTimeMillis();
        ignoredUntil.entrySet().removeIf(e -> e.getValue() <= now);
        ignoredDrops.entrySet().removeIf(e -> e.getValue() <= now);

        // 1. Подбор только достижимых яблок и саженцев (не ломимся сквозь блоки!)
        if (pickupDrops.isValue()) {
            if (dropTarget != null && (!dropTarget.isAlive() || dropStuckTimer.finished(2800L))) {
                if (dropTarget.isAlive()) {
                    ignoredDrops.put(dropTarget.getId(), now + 6000L);
                }
                dropTarget = null;
            }
            if (dropTarget == null) {
                dropTarget = findNearestReachableDrop(rad);
                dropStuckTimer.reset();
            }
            if (dropTarget != null) {
                releaseAttack();
                breakTarget = null;
                placeTarget = null;
                BlockPos dropPos = dropTarget.getBlockPos();
                if (!movement.isActive() || repathTimer.finished(650L)) {
                    repathTimer.reset();
                    boolean foundPath = movement.navigateTo(dropPos);
                    if (!foundPath && !hasDirectWalkSight(dropTarget.getEntityPos())) {
                        ignoredDrops.put(dropTarget.getId(), now + 6000L);
                        dropTarget = null;
                        movement.halt();
                        return;
                    }
                }
                movement.tick(0.9);
                return;
            }
        } else {
            dropTarget = null;
        }

        // 2. Срубаем листву и ствол дерева — зажимаем ЛКМ и плавно водим!
        if (breakTarget != null && !isTreeBlock(mc.world.getBlockState(breakTarget).getBlock())) {
            breakTarget = null;
            aimWarmupTicks = 0;
        }
        if (breakTarget != null && targetStuckTimer.finished(2600L)) {
            ignoredUntil.put(breakTarget, now + 12_000L);
            breakTarget = null;
            aimWarmupTicks = 0;
        }
        if (breakTarget == null) {
            breakTarget = findNextTreeBlockByAngle(rad, profile);
            aimWarmupTicks = 0;
            targetStuckTimer.reset();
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
                if (!isAimReady(visibleSpot, profile)) {
                    return;
                }
                targetStuckTimer.reset();
                // Зажимаем атаку и непрерывно ведём по блокам листвы!
                mc.options.attackKey.setPressed(true);
                holdingAttack = true;
                Direction face = faceTowardPlayer(visibleSpot);
                mc.interactionManager.updateBlockBreakingProgress(breakTarget, face);
                mc.player.swingHand(Hand.MAIN_HAND);
            } else {
                releaseAttack();
                mc.interactionManager.cancelBlockBreaking();
                if (!movement.isActive() || repathTimer.finished(850L)) {
                    repathTimer.reset();
                    List<BlockPos> stands = AStarPathfinder.resolveStandPositions(breakTarget);
                    movement.navigateTo(stands.isEmpty() ? breakTarget : stands.get(0));
                }
                movement.tick(profile.reach - 0.6);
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
            if (!isAimReady(spot, profile)) return;
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.BONE_MEAL, profile)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
                BlockHitResult hit = new BlockHitResult(spot, faceTowardPlayer(spot), existingSapling, false);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            return;
        }

        // 4. Сажаем новый саженец на землю
        BlockPos soil = resolvePlantSoil(rad);
        if (soil == null) {
            placeTarget = null;
            movement.halt();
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
        if (!isAimReady(topSpot, profile)) return;
        if (actionTimer.finished(nextDelayMs) && selectSaplingSafe(profile)) {
            actionTimer.reset();
            nextDelayMs = profile.nextDelayMs();
            BlockHitResult hit = new BlockHitResult(topSpot, Direction.UP, soil, false);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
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

    private ItemEntity findNearestReachableDrop(int rad) {
        List<ItemEntity> items = mc.world.getEntitiesByClass(
                ItemEntity.class,
                mc.player.getBoundingBox().expand(rad),
                e -> e.isAlive() && !ignoredDrops.containsKey(e.getId()) && isWantedDrop(e.getStack().getItem())
        );
        return items.stream()
                .filter(e -> hasDirectWalkSight(e.getEntityPos())
                        || !AStarPathfinder.findPath(mc.player.getBlockPos(), e.getBlockPos()).isEmpty())
                .min(Comparator.comparingDouble(e -> mc.player.squaredDistanceTo(e)))
                .orElse(null);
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

    private boolean isAimReady(Vec3d targetVec, PveBypass.Profile profile) {
        if (!profile.smoothRotate) return true;
        Angle needed = MathAngle.calculateAngle(targetVec);
        if (CombatLock.isServerRotationSettled(needed, profile.settleDeg)) {
            return true;
        }
        return ++aimWarmupTicks >= 6;
    }

    private Direction faceTowardPlayer(Vec3d spot) {
        Vec3d diff = mc.player.getEyePos().subtract(spot);
        return Direction.getFacing(diff.x, diff.y, diff.z);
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
                || item == Items.PALE_OAK_SAPLING;
    }

    private BlockPos findNextTreeBlockByAngle(int rad, PveBypass.Profile profile) {
        BlockPos center = farmSpot != null ? farmSpot : mc.player.getBlockPos();
        int maxReachY = mc.player.getBlockY() + (int) Math.floor(1.6 + profile.reach);
        Angle cam = MathAngle.cameraAngle();

        BlockPos bestVisibleLeaves = null;
        double bestLeavesScore = Double.MAX_VALUE;
        BlockPos bestVisibleLog = null;
        double bestLogScore = Double.MAX_VALUE;
        BlockPos bestAny = null;
        double bestAnyDist = Double.MAX_VALUE;

        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -3; dy <= 10; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = center.add(dx, dy, dz);
                    if (pos.getY() > maxReachY) continue;
                    if (ignoredUntil.containsKey(pos)) continue;
                    Block block = mc.world.getBlockState(pos).getBlock();
                    if (!isTreeBlock(block)) continue;
                    double d = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos));
                    Vec3d spot = BlockInteractionHelper.findVisibleSpot(pos);
                    if (spot != null) {
                        Angle a = MathAngle.calculateAngle(spot);
                        Angle delta = MathAngle.calculateDelta(cam, a);
                        double angleCost = Math.hypot(delta.getYaw(), delta.getPitch());
                        double score = angleCost + Math.sqrt(d) * 4.0;
                        if (isLeaves(block) && score < bestLeavesScore) {
                            bestLeavesScore = score;
                            bestVisibleLeaves = pos;
                        } else if (chopLogs.isValue() && isLog(block) && score < bestLogScore) {
                            bestLogScore = score;
                            bestVisibleLog = pos;
                        }
                    } else if (d < bestAnyDist) {
                        bestAnyDist = d;
                        bestAny = pos;
                    }
                }
            }
        }
        if (bestVisibleLeaves != null) return bestVisibleLeaves;
        if (bestVisibleLog != null) return bestVisibleLog;
        return bestAny;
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
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!canPlantAt(pos)) continue;
                    double d = origin.getSquaredDistance(pos);
                    if (d > 1.5 && d < bestDist) {
                        bestDist = d;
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
        } else if (breakTarget != null) {
            Render3D.drawBox(new Box(breakTarget), ColorUtil.getColor(95, 230, 125, 220), 2.0F, true, false, false);
        } else if (placeTarget != null) {
            Render3D.drawBox(new Box(placeTarget), ColorUtil.getColor(120, 190, 255, 220), 2.0F, true, false, false);
        }
    }
}
