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
import net.minecraft.block.ChorusFlowerBlock;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

@FunctionRegister(name = "ChorusFarmer", category = ModuleCategory.PVE, description = "Авто-ферма хоруса: рубка доступных цветов топором, сбивание верхних луком, вырубка корня и посадка на эндерняк")
public class ChorusFarmer extends ModuleStructure {

    private enum AimMode {
        SHOOT,
        BREAK,
        PLACE,
        CHEST,
        DROP
    }

    private static final class ChorusTree {
        final BlockPos rootBase;
        final List<BlockPos> flowers;
        final List<BlockPos> plants;
        final boolean allMature;

        ChorusTree(BlockPos rootBase, List<BlockPos> flowers, List<BlockPos> plants, boolean allMature) {
            this.rootBase = rootBase;
            this.flowers = flowers;
            this.plants = plants;
            this.allMature = allMature;
        }

        int totalBlocks() {
            return flowers.size() + plants.size();
        }
    }

    private static final class ShotSolution {
        final Angle angle;
        final Vec3d aimPoint;
        final int flightTicks;

        ShotSolution(Angle angle, Vec3d aimPoint, int flightTicks) {
            this.angle = angle;
            this.aimPoint = aimPoint;
            this.flightTicks = flightTicks;
        }
    }

    private static final class ServerBypassConfig {
        final double maxReach;
        final float aimToleranceDeg;
        final float bowAimToleranceDeg;
        final boolean strictServerRaycast;
        final long minBreakDelayMs;
        final long maxBreakDelayMs;
        final long minInteractDelayMs;
        final long maxInteractDelayMs;
        final long minShotCooldownMs;
        final long maxShotCooldownMs;
        final int minBowDrawTicks;
        final int maxBowDrawTicks;
        final float arcStrength;
        final float noiseAmp;
        final float jitterAmp;
        final float yawSpeedMul;
        final boolean stopBeforeInvSwap;
        final float moveNoiseDeg;

        ServerBypassConfig(
                double maxReach,
                float aimToleranceDeg,
                float bowAimToleranceDeg,
                boolean strictServerRaycast,
                long minBreakDelayMs,
                long maxBreakDelayMs,
                long minInteractDelayMs,
                long maxInteractDelayMs,
                long minShotCooldownMs,
                long maxShotCooldownMs,
                int minBowDrawTicks,
                int maxBowDrawTicks,
                float arcStrength,
                float noiseAmp,
                float jitterAmp,
                float yawSpeedMul,
                boolean stopBeforeInvSwap,
                float moveNoiseDeg
        ) {
            this.maxReach = maxReach;
            this.aimToleranceDeg = aimToleranceDeg;
            this.bowAimToleranceDeg = bowAimToleranceDeg;
            this.strictServerRaycast = strictServerRaycast;
            this.minBreakDelayMs = minBreakDelayMs;
            this.maxBreakDelayMs = maxBreakDelayMs;
            this.minInteractDelayMs = minInteractDelayMs;
            this.maxInteractDelayMs = maxInteractDelayMs;
            this.minShotCooldownMs = minShotCooldownMs;
            this.maxShotCooldownMs = maxShotCooldownMs;
            this.minBowDrawTicks = minBowDrawTicks;
            this.maxBowDrawTicks = maxBowDrawTicks;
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
                        4.25, 2.8F, 1.35F, true,
                        55L, 95L,
                        85L, 135L,
                        220L, 340L,
                        17, 21,
                        0.14F, 0.30F, 0.14F, 1.15F,
                        true, 3.5F
                );
            }
            if (key.contains("holy") || key.contains("really") || key.contains("rw") || key.contains("hw")) {
                return new ServerBypassConfig(
                        4.20, 2.5F, 1.30F, true,
                        65L, 105L,
                        95L, 150L,
                        250L, 380L,
                        18, 22,
                        0.17F, 0.36F, 0.18F, 1.06F,
                        true, 4.5F
                );
            }
            if (key.contains("matrix") || key.contains("intave") || key.contains("polar")) {
                return new ServerBypassConfig(
                        4.18, 2.3F, 1.25F, true,
                        75L, 120L,
                        110L, 170L,
                        280L, 420L,
                        19, 23,
                        0.21F, 0.42F, 0.20F, 0.96F,
                        true, 5.5F
                );
            }
            if (key.contains("grim") || key.contains("vulcan") || key.contains("ncp") || key.contains("aac") || key.contains("spartan")) {
                return new ServerBypassConfig(
                        4.25, 2.6F, 1.35F, true,
                        60L, 95L,
                        90L, 140L,
                        230L, 360L,
                        17, 21,
                        0.15F, 0.32F, 0.16F, 1.10F,
                        true, 4.0F
                );
            }
            return new ServerBypassConfig(
                    4.35, 3.4F, 1.50F, false,
                    45L, 75L,
                    70L, 110L,
                    180L, 280L,
                    15, 19,
                    0.10F, 0.22F, 0.10F, 1.25F,
                    false, 2.5F
            );
        }

        long nextBreakDelayMs(Random rng) {
            return gaussianRange(rng, minBreakDelayMs, maxBreakDelayMs);
        }

        long nextInteractDelayMs(Random rng, PveBypass.Profile profile) {
            return Math.max(profile.minDelayMs, gaussianRange(rng, minInteractDelayMs, maxInteractDelayMs));
        }

        long nextShotCooldownMs(Random rng) {
            return gaussianRange(rng, minShotCooldownMs, maxShotCooldownMs);
        }

        int nextBowDrawTicks(Random rng, double dist) {
            int min = dist < 6.5 ? Math.max(11, minBowDrawTicks - 5) : minBowDrawTicks;
            int max = dist < 6.5 ? Math.max(min + 2, maxBowDrawTicks - 4) : maxBowDrawTicks;
            return (int) gaussianRange(rng, min, max);
        }

        private static long gaussianRange(Random rng, long min, long max) {
            if (max <= min) return min;
            double g = 0.5 + rng.nextGaussian() * 0.22;
            double clamped = MathHelper.clamp(g, 0.0, 1.0);
            return min + Math.round((max - min) * clamped);
        }
    }

    private static final long TREE_SCAN_INTERVAL_MS = 500L;
    private static final long UNREACHABLE_IGNORE_MS = 25_000L;
    private static final long MELEE_UNREACHABLE_MS = 18_000L;
    private static final long ROLLBACK_WINDOW_MS = 2500L;
    private static final long DROP_STUCK_MS = 2000L;
    private static final long DROP_IGNORE_MS = 18_000L;
    private static final int SCAN_MIN_DY = -6;
    private static final int SCAN_MAX_DY = 26;
    private static final int MAX_AIM_LOSS_TICKS = 3;
    private static final double STAND_ARRIVAL_RADIUS = 0.85;
    private static final double DROP_ARRIVAL_RADIUS = 0.55;
    private static final Direction[] HORIZONTAL_DIRS = {
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final BooleanSetting silent = new BooleanSetting("Сайлент", "Серверная наводка без поворота камеры")
            .setValue(true);

    public final SliderSettings minBlocks = new SliderSettings("Мин. блоков", "Сколько блоков хоруса должно вырасти перед сбором")
            .range(2, 40)
            .setValue(10);

    public final BooleanSetting harvestDead = new BooleanSetting("Сбирать созревший", "Собирать куст, если все его цветы полностью выросли и больше не растут")
            .setValue(true);

    public final SliderSettings radius = new SliderSettings("Радиус", "Радиус поиска хоруса, эндерняка, сундуков и дропа")
            .range(4, 200)
            .setValue(48);

    public final SliderSettings bowRange = new SliderSettings("Дистанция лука", "Максимальная дистанция стрельбы по цветам хоруса")
            .range(4, 24)
            .setValue(18);

    public final BooleanSetting pickupDrops = new BooleanSetting("Подбирать дроп", "Подбирать выпавшие цветы и плоды хоруса")
            .setValue(true);

    public final BooleanSetting takeFromChests = new BooleanSetting("Брать из сундуков", "Забирать цветы хоруса и стрелы из ближайших сундуков")
            .setValue(true);

    public final BooleanSetting takeTools = new BooleanSetting("Брать инструменты", "Забирать лук и топор из сундуков, если их нет в инвентаре")
            .setValue(false);

    public final BooleanSetting autoTool = new BooleanSetting("Авто-инструмент", "Выбирать топор при рубке цветов и корня хоруса")
            .setValue(true);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать текущую цель")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final Random random = new Random();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch breakCooldownTimer = new StopWatch();
    private final StopWatch bowCooldownTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();
    private final StopWatch treeScanTimer = new StopWatch();
    private final StopWatch dropStuckTimer = new StopWatch();
    private final StopWatch chestStuckTimer = new StopWatch();
    private final StopWatch breakStuckTimer = new StopWatch();
    private final StopWatch shootStuckTimer = new StopWatch();
    private final StopWatch notifyTimer = new StopWatch();

    private final Map<BlockPos, Long> ignoredUntil = new HashMap<>();
    private final Map<BlockPos, Long> meleeUnreachableUntil = new HashMap<>();
    private final Map<BlockPos, Long> shotPendingUntil = new HashMap<>();
    private final Map<BlockPos, Long> recentlyBroken = new HashMap<>();
    private final Map<BlockPos, Integer> rollbackCounts = new HashMap<>();
    private final Map<Integer, Long> ignoredDrops = new HashMap<>();
    private final Map<BlockPos, Long> checkedChests = new HashMap<>();
    private final Set<BlockPos> activeHarvestRoots = new HashSet<>();
    private final List<BlockPos> breakStandCandidates = new ArrayList<>();
    private final List<ChorusTree> cachedTrees = new ArrayList<>();

    private final float noiseSeedA = random.nextFloat() * 100.0F;
    private final float noiseSeedB = random.nextFloat() * 100.0F;
    private final float moveSeed = random.nextFloat() * 100.0F;

    private BlockPos shootTarget;
    private BlockPos shootStandTarget;
    private ShotSolution currentShotSolution;
    private int targetDrawTicks = 18;
    private int bowDrawTicks = 0;
    private boolean holdingUse = false;

    private BlockPos breakTarget;
    private BlockPos lastBreakingPos;
    private BlockPos breakStandOwner;
    private BlockPos activeBreakStand;
    private BlockPos confirmedBreakTarget;
    private int confirmedBreakTicks;
    private BlockPos confirmedShootTarget;
    private int confirmedShootTicks;
    private int breakStandIndex;
    private int aimLossTicks;
    private boolean pendingInvSwap;
    private boolean intermediateBreakStep;
    private boolean isBreaking = false;

    private BlockPos placeSoilTarget;
    private BlockPos chestTarget;
    private Item neededFromChest;
    private Class<? extends Item> neededToolFromChest;
    private ItemEntity dropTarget;
    private boolean directDropWalk;
    private double lastDropDistanceSq = Double.MAX_VALUE;

    private Vec3d aimPoint;
    private BlockPos aimBlock;
    private AimMode aimMode;
    private ItemEntity aimEntity;
    private boolean aimPointFallback;
    private PveBypass.AimHint aimHint = PveBypass.AimHint.TRACK;

    private BlockPos cachedShotTarget;
    private Vec3d cachedShotEye;
    private int cachedShotDrawTicks;
    private long cachedShotAtMs;
    private ShotSolution cachedShotSolution;

    private long nextDelayMs = 100L;
    private long nextBreakDelayMs = 65L;
    private long nextShotCooldownMs = 240L;
    private final PveBypass.CameraState cameraState = new PveBypass.CameraState();

    public ChorusFarmer() {
        super();
        settings(bypass, silent, minBlocks, harvestDead, radius, bowRange, pickupDrops, takeFromChests, takeTools, autoTool, highlight);
    }

    public static ChorusFarmer getInstance() {
        return Instance.get(ChorusFarmer.class);
    }

    @Override
    public void activate() {
        clearAllTargets();
        ignoredUntil.clear();
        meleeUnreachableUntil.clear();
        shotPendingUntil.clear();
        recentlyBroken.clear();
        rollbackCounts.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        activeHarvestRoots.clear();
        cachedTrees.clear();
        treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        actionTimer.setMs(250L);
        breakCooldownTimer.setMs(250L);
        bowCooldownTimer.setMs(500L);
        dropStuckTimer.reset();
        chestStuckTimer.reset();
        breakStuckTimer.reset();
        shootStuckTimer.reset();
    }

    @Override
    public void deactivate() {
        movement.halt();
        stopBreaking();
        cancelBowUse();
        clearAllTargets();
        ignoredUntil.clear();
        meleeUnreachableUntil.clear();
        shotPendingUntil.clear();
        recentlyBroken.clear();
        rollbackCounts.clear();
        ignoredDrops.clear();
        checkedChests.clear();
        activeHarvestRoots.clear();
        cachedTrees.clear();
        releaseRotation();
    }

    private void clearAllTargets() {
        shootTarget = null;
        shootStandTarget = null;
        currentShotSolution = null;
        bowDrawTicks = 0;
        holdingUse = false;
        breakTarget = null;
        lastBreakingPos = null;
        confirmedBreakTarget = null;
        confirmedBreakTicks = 0;
        confirmedShootTarget = null;
        confirmedShootTicks = 0;
        resetBreakNavigation();
        placeSoilTarget = null;
        chestTarget = null;
        neededFromChest = null;
        neededToolFromChest = null;
        dropTarget = null;
        directDropWalk = false;
        lastDropDistanceSq = Double.MAX_VALUE;
        aimLossTicks = 0;
        pendingInvSwap = false;
        isBreaking = false;
        invalidateShotCache();
        clearAimPoint();
        cameraState.reset();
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

    private void invalidateShotCache() {
        cachedShotTarget = null;
        cachedShotEye = null;
        cachedShotAtMs = 0L;
        cachedShotSolution = null;
    }

    private void cancelBowUse() {
        if (mc.options != null) {
            mc.options.useKey.setPressed(false);
        }
        if (holdingUse && mc.player != null && mc.player.isUsingItem()) {
            // Switch off the bow slot before clearing active use so Minecraft never fires an arrow on cancel
            if (mc.player.getActiveItem().getItem() instanceof BowItem) {
                int cur = mc.player.getInventory().getSelectedSlot();
                int cancelSlot = findNonBowHotbarSlot(cur);
                if (cancelSlot != cur) {
                    mc.player.getInventory().setSelectedSlot(cancelSlot);
                    if (mc.getNetworkHandler() != null) {
                        mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(cancelSlot));
                    }
                    mc.player.clearActiveItem();
                } else if (mc.interactionManager != null) {
                    mc.interactionManager.stopUsingItem(mc.player);
                }
            } else if (mc.interactionManager != null) {
                mc.interactionManager.stopUsingItem(mc.player);
            }
        }
        holdingUse = false;
        bowDrawTicks = 0;
    }

    private int findNonBowHotbarSlot(int currentSlot) {
        if (mc.player == null) return currentSlot;
        for (int i = 0; i < 9; i++) {
            if (i == currentSlot) continue;
            if (!(mc.player.getInventory().getStack(i).getItem() instanceof BowItem)) {
                return i;
            }
        }
        return (currentSlot + 1) % 9;
    }

    private void resetBreakNavigation() {
        breakStandOwner = null;
        breakStandCandidates.clear();
        breakStandIndex = 0;
        activeBreakStand = null;
        intermediateBreakStep = false;
    }

    private boolean isPlayerStopped() {
        if (mc.player == null) return true;
        Vec3d vel = mc.player.getVelocity();
        return (vel.x * vel.x + vel.z * vel.z) < 0.0004;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        if (pendingInvSwap) {
            event.inputNone();
            mc.player.setSprinting(false);
            return;
        }
        if (holdingUse || (shootTarget != null && currentShotSolution != null)) {
            return;
        }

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

        if (movement.isActive() && !movement.getPath().isEmpty()) {
            event.setInput(applyOrganicPathInput(event.getInput(), cfg));
            return;
        }

        BlockPos walkTarget = null;
        if (chestTarget != null && findBlockVisibleSpot(chestTarget, mc.player.getEyePos(), reach, false) == null) {
            walkTarget = chestTarget;
        } else if (breakTarget != null && findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false) == null) {
            walkTarget = activeBreakStand != null ? activeBreakStand : breakTarget;
        } else if (shootTarget != null && currentShotSolution == null && shootStandTarget != null) {
            walkTarget = shootStandTarget;
        } else if (placeSoilTarget != null && findTopSpotIfVisible(placeSoilTarget, reach) == null) {
            walkTarget = placeSoilTarget;
        }

        if (walkTarget != null) {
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

    private PlayerInput applyOrganicPathInput(PlayerInput original, ServerBypassConfig cfg) {
        PlayerInput raw = movement.applyInput(original);
        if (mc.player == null || movement.getPath().isEmpty()) {
            return raw;
        }
        float forward = (raw.forward() ? 1.0F : 0.0F) - (raw.backward() ? 1.0F : 0.0F);
        float sideways = (raw.left() ? 1.0F : 0.0F) - (raw.right() ? 1.0F : 0.0F);
        if (forward == 0.0F && sideways == 0.0F) {
            return raw;
        }
        float yaw = mc.player.getYaw();
        float sin = MathHelper.sin(yaw * 0.017453292F);
        float cos = MathHelper.cos(yaw * 0.017453292F);
        double worldX = sideways * cos - forward * sin;
        double worldZ = forward * cos + sideways * sin;
        Vec3d moveVec = new Vec3d(worldX, 0.0, worldZ);

        BlockPos dest = movement.getDestination();
        if (cfg.moveNoiseDeg <= 0.1F || dest == null || mc.player.getBlockPos().getSquaredDistance(dest) < 5.0) {
            boolean safeSprint = raw.sprint() && PveBypass.canSprintToward(moveVec);
            return safeSprint == raw.sprint() ? raw
                    : new PlayerInput(raw.forward(), raw.backward(), raw.left(), raw.right(), raw.jump(), raw.sneak(), safeSprint);
        }
        double t = System.nanoTime() * 1.0E-9;
        double wander = (Math.sin(t * 1.7 + moveSeed) * 0.6 + Math.sin(t * 3.9 + noiseSeedA) * 0.4) * cfg.moveNoiseDeg;
        if (Math.abs(wander) < 1.5) {
            boolean safeSprint = raw.sprint() && PveBypass.canSprintToward(moveVec);
            return safeSprint == raw.sprint() ? raw
                    : new PlayerInput(raw.forward(), raw.backward(), raw.left(), raw.right(), raw.jump(), raw.sneak(), safeSprint);
        }
        double degrees = MathHelper.wrapDegrees(
                MoveUtil.getDegreesRelativeToView(moveVec, yaw) + wander);
        boolean sprint = raw.sprint() && Math.abs(degrees) < 42.0 && PveBypass.canSprintToward(moveVec);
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
                && horizSq > 2.4
                && PveBypass.canSprintToward(relative);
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
            Vec3d spot = findBlockVisibleSpot(chestTarget, mc.player.getEyePos(), reach, false);
            updateBlockAim(chestTarget, spot, AimMode.CHEST, profile, reach);
        } else if (breakTarget != null) {
            Vec3d spot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false);
            updateBlockAim(breakTarget, spot, AimMode.BREAK, profile, reach);
        } else if (shootTarget != null) {
            if (mc.world.getBlockState(shootTarget).getBlock() != Blocks.CHORUS_FLOWER) {
                currentShotSolution = null;
                clearAimPoint();
                releaseRotation();
            } else if (currentShotSolution != null) {
                aimBlock = shootTarget.toImmutable();
                aimMode = AimMode.SHOOT;
                aimEntity = null;
                aimPointFallback = false;
                double rayDist = Math.max(4.0, mc.player.getEyePos().distanceTo(Vec3d.ofCenter(shootTarget)));
                aimPoint = mc.player.getEyePos().add(currentShotSolution.angle.toVector().multiply(rayDist));
                aimHint = PveBypass.AimHint.PRECISION;
                if (silent.isValue()) {
                    PveBypass.rotateTo(currentShotSolution.angle, aimBlock, aimHint, profile, this);
                } else {
                    releaseRotation();
                    if (mc.player != null) {
                        Angle cur = MathAngle.cameraAngle();
                        float dyaw = MathHelper.wrapDegrees(currentShotSolution.angle.getYaw() - cur.getYaw());
                        float dpitch = currentShotSolution.angle.getPitch() - cur.getPitch();
                        mc.player.setYaw(cur.getYaw() + MathHelper.clamp(dyaw, -12f, 12f));
                        mc.player.setPitch(MathHelper.clamp(cur.getPitch() + MathHelper.clamp(dpitch, -10f, 10f), -89.5f, 89.5f));
                    }
                }
            } else {
                updateWalkLook(AimMode.SHOOT, profile, shootStandTarget != null ? shootStandTarget : shootTarget);
            }
        } else if (dropTarget != null && dropTarget.isAlive()) {
            double ox = ((dropTarget.getId() & 7) - 3.5) * 0.025;
            double oz = (((dropTarget.getId() >> 3) & 7) - 3.5) * 0.025;
            aimPoint = dropTarget.getEntityPos().add(ox, 0.32, oz);
            aimMode = AimMode.DROP;
            aimBlock = null;
            aimEntity = dropTarget;
            aimPointFallback = false;
            aimHint = PveBypass.AimHint.TRACK;
            applyRotation(profile, dropTarget.getId());
        } else if (placeSoilTarget != null) {
            Vec3d spot = findTopSpotIfVisible(placeSoilTarget, reach);
            updateBlockAim(placeSoilTarget, spot, AimMode.PLACE, profile, reach);
        } else {
            clearAimPoint();
            releaseRotation();
        }
    }

    private void updateWalkLook(AimMode mode, PveBypass.Profile profile, BlockPos fallback) {
        Vec3d walkLook = PveBypass.getWalkLookPoint(movement, fallback);
        if (walkLook != null) {
            aimBlock = null;
            aimMode = mode;
            aimEntity = null;
            aimPointFallback = true;
            aimPoint = walkLook;
            aimHint = PveBypass.AimHint.TRACK;
            if (silent.isValue()) {
                PveBypass.rotateTo(walkLook, "walk", PveBypass.AimHint.TRACK, profile, this);
            } else {
                releaseRotation();
            }
            return;
        }
        clearAimPoint();
        releaseRotation();
    }

    private void updateBlockAim(BlockPos target, Vec3d visibleSpot, AimMode mode, PveBypass.Profile profile, double reach) {
        if (visibleSpot == null) {
            updateWalkLook(mode, profile, activeBreakStand != null ? activeBreakStand : target);
            return;
        }
        boolean targetChanged = aimMode != mode || !target.equals(aimBlock);
        boolean pointInvalid = !targetChanged && !aimPointFallback
                && aimPoint != null
                && (mc.player.getEyePos().squaredDistanceTo(aimPoint) > reach * reach
                || !hasBlockLineOfSight(mc.player.getEyePos(), aimPoint, target));
        if (targetChanged || aimPoint == null || pointInvalid || aimPointFallback) {
            aimBlock = target.toImmutable();
            aimMode = mode;
            aimEntity = null;
            aimPointFallback = false;
            aimPoint = visibleSpot;
        }
        aimHint = PveBypass.AimHint.PRECISION;
        applyRotation(profile, aimBlock);
    }

    private void applyRotation(PveBypass.Profile profile, Object targetKey) {
        if (silent.isValue()) {
            if (aimPoint != null) {
                PveBypass.rotateTo(aimPoint, targetKey, aimHint, profile, this);
            }
        } else {
            releaseRotation();
        }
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
        if (target != null && aimMode != AimMode.DROP && aimMode != AimMode.SHOOT && target.equals(aimBlock)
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
        double maxBowDist = Math.min(bowRange.getValue(), rad + 4.0);
        int minTreeBlocks = Math.round(minBlocks.getValue());
        long now = System.currentTimeMillis();

        ignoredUntil.entrySet().removeIf(e -> e.getValue() <= now);
        meleeUnreachableUntil.entrySet().removeIf(e -> e.getValue() <= now);
        shotPendingUntil.entrySet().removeIf(e -> e.getValue() <= now
                || mc.world.getBlockState(e.getKey()).getBlock() != Blocks.CHORUS_FLOWER);
        recentlyBroken.entrySet().removeIf(e -> e.getValue() <= now);
        ignoredDrops.entrySet().removeIf(e -> e.getValue() <= now);
        checkedChests.entrySet().removeIf(e -> e.getValue() <= now);
        activeHarvestRoots.removeIf(pos -> !isChorusBlock(mc.world.getBlockState(pos).getBlock()));

        // 0. Открытый сундук
        if (mc.currentScreen instanceof GenericContainerScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            stopBreaking();
            cancelBowUse();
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

        if (mc.currentScreen != null || (mc.player.isUsingItem() && !holdingUse)) {
            stopBreaking();
            cancelBowUse();
            return;
        }

        // 0.5 Поход к сундуку
        if (chestTarget != null) {
            stopBreaking();
            cancelBowUse();
            clearDropTarget();
            shootTarget = null;
            breakTarget = null;
            placeSoilTarget = null;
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

        // Обновляем список кустов хоруса
        if (treeScanTimer.finished(TREE_SCAN_INTERVAL_MS)
                || (shootTarget == null && breakTarget == null && cachedTrees.isEmpty())) {
            treeScanTimer.reset();
            refreshChorusTrees(rad, minTreeBlocks);
        }

        // Проверяем валидность текущих целей рубки и стрельбы
        if (breakTarget != null && !isChorusBlock(mc.world.getBlockState(breakTarget).getBlock())) {
            BlockPos finishedPos = breakTarget.toImmutable();
            if (isBreaking || finishedPos.equals(lastBreakingPos)) {
                recentlyBroken.put(finishedPos, now + ROLLBACK_WINDOW_MS);
                breakCooldownTimer.reset();
                nextBreakDelayMs = cfg.nextBreakDelayMs(random);
            }
            stopBreaking();
            activeHarvestRoots.remove(breakTarget);
            breakTarget = null;
            resetBreakNavigation();
            movement.halt();
            treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
        }

        if (shootTarget != null) {
            if (mc.world.getBlockState(shootTarget).getBlock() != Blocks.CHORUS_FLOWER
                    || ignoredUntil.containsKey(shootTarget)
                    || shotPendingUntil.containsKey(shootTarget)) {
                cancelBowUse();
                shootTarget = null;
                shootStandTarget = null;
                currentShotSolution = null;
                invalidateShotCache();
                movement.halt();
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
            } else if (!holdingUse
                    && !meleeUnreachableUntil.containsKey(shootTarget)
                    && findBlockVisibleSpot(shootTarget, mc.player.getEyePos(), reach, false) != null) {
                // Если до цветка уже достаём топором — переключаемся с лука на топор
                cancelBowUse();
                breakTarget = shootTarget;
                shootTarget = null;
                shootStandTarget = null;
                currentShotSolution = null;
                invalidateShotCache();
                resetBreakNavigation();
                breakStuckTimer.reset();
                movement.halt();
            }
        }

        // Выбор следующей цели на созревших кустах:
        // 1) Досягаемые топором цветы -> 2) Недосягаемые топором цветы (лук) -> 3) Корень куста (топор)
        if (breakTarget == null && shootTarget == null) {
            BlockPos meleeFlower = findNextMeleeFlower(reach, now);
            if (meleeFlower != null) {
                breakTarget = meleeFlower;
                if (!breakTarget.equals(breakStandOwner)) {
                    resetBreakNavigation();
                }
                breakStuckTimer.reset();
                movement.halt();
            } else {
                BlockPos bowFlower = findNextFlowerToShoot(now);
                if (bowFlower != null) {
                    shootTarget = bowFlower;
                    shootStandTarget = null;
                    currentShotSolution = null;
                    shootStuckTimer.reset();
                    double dist = mc.player.getEyePos().distanceTo(Vec3d.ofCenter(shootTarget));
                    boolean highFlower = shootTarget.getY() - mc.player.getBlockPos().getY() >= 4;
                    targetDrawTicks = highFlower ? 20 : cfg.nextBowDrawTicks(random, dist);
                } else {
                    BlockPos root = findNextRootToChop(reach, now);
                    if (root != null) {
                        breakTarget = root;
                        if (!breakTarget.equals(breakStandOwner)) {
                            resetBreakNavigation();
                        }
                        breakStuckTimer.reset();
                        movement.halt();
                    }
                }
            }
        }

        if (breakTarget == null) {
            confirmedBreakTarget = null;
            confirmedBreakTicks = 0;
        }
        if (shootTarget == null) {
            confirmedShootTarget = null;
            confirmedShootTicks = 0;
        }

        // 1. РУБКА ТОПОРОМ (доступный цветок хоруса ИЛИ корень куста без цветов)
        if (breakTarget != null && !holdingUse) {
            cancelBowUse();
            clearDropTarget();
            placeSoilTarget = null;

            boolean breakingFlower = mc.world.getBlockState(breakTarget).getBlock() == Blocks.CHORUS_FLOWER;
            Block breakBlock = mc.world.getBlockState(breakTarget).getBlock();
            if ((breakingFlower && breakBlock != Blocks.CHORUS_FLOWER)
                    || (!breakingFlower && !isChorusPlant(breakBlock))) {
                stopBreaking();
                breakTarget = null;
                confirmedBreakTarget = null;
                confirmedBreakTicks = 0;
                resetBreakNavigation();
                movement.halt();
                return;
            }

            if (!breakTarget.equals(confirmedBreakTarget)) {
                confirmedBreakTarget = breakTarget.toImmutable();
                confirmedBreakTicks = 1;
            } else {
                confirmedBreakTicks++;
            }
            if (confirmedBreakTicks < 2) {
                movement.halt();
                return;
            }
            if (breakStuckTimer.finished(2800L)) {
                if (breakingFlower) {
                    // Не получилось срубить цветок топором — отдаём его луку
                    meleeUnreachableUntil.put(breakTarget, now + MELEE_UNREACHABLE_MS);
                } else {
                    ignoredUntil.put(breakTarget, now + 12_000L);
                }
                stopBreaking();
                breakTarget = null;
                resetBreakNavigation();
                movement.halt();
                return;
            }

            Vec3d visibleSpot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false);
            if (visibleSpot == null) {
                BlockPos blocker = findBlockingSameTypeChorus(mc.player.getEyePos(), breakTarget, breakingFlower, reach, now);
                if (blocker != null) {
                    breakTarget = blocker;
                    resetBreakNavigation();
                    breakStuckTimer.reset();
                    visibleSpot = findBlockVisibleSpot(breakTarget, mc.player.getEyePos(), reach, false);
                }
            }
            visibleSpot = stableInteractionSpot(breakTarget, visibleSpot, reach);

            if (visibleSpot != null) {
                if (activeBreakStand != null) {
                    resetBreakNavigation();
                }
                movement.halt();
                if (autoTool.isValue() && switchAxeSafe(breakTarget, profile, cfg, rad)) {
                    stopBreaking();
                    return;
                }
                pendingInvSwap = false;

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

                BlockState liveBreakState = mc.world.getBlockState(breakTarget);
                if ((breakingFlower && liveBreakState.getBlock() != Blocks.CHORUS_FLOWER)
                        || (!breakingFlower && !isChorusPlant(liveBreakState.getBlock()))) {
                    stopBreaking();
                    breakTarget = null;
                    confirmedBreakTarget = null;
                    confirmedBreakTicks = 0;
                    resetBreakNavigation();
                    movement.halt();
                    return;
                }

                if (mc.interactionManager.updateBlockBreakingProgress(breakTarget, lookHit.getSide())) {
                    isBreaking = true;
                    breakStuckTimer.reset();
                    mc.player.swingHand(Hand.MAIN_HAND);
                }
            } else {
                pendingInvSwap = false;
                stopBreaking();
                handleBreakNavigation(breakingFlower, reach, now);
            }
            return;
        }

        stopBreaking();

        // 2. СБИВАНИЕ НЕДОСЯГАЕМЫХ ЦВЕТОВ ХОРУСА ЛУКОМ
        if (shootTarget != null) {
            clearDropTarget();
            placeSoilTarget = null;

            if (mc.world.getBlockState(shootTarget).getBlock() != Blocks.CHORUS_FLOWER) {
                cancelBowUse();
                shootTarget = null;
                shootStandTarget = null;
                currentShotSolution = null;
                invalidateShotCache();
                confirmedShootTarget = null;
                confirmedShootTicks = 0;
                movement.halt();
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                return;
            }

            if (!shootTarget.equals(confirmedShootTarget)) {
                confirmedShootTarget = shootTarget.toImmutable();
                confirmedShootTicks = 1;
            } else {
                confirmedShootTicks++;
            }

            if (!hasItemAnywhere(Items.BOW)) {
                cancelBowUse();
                shootTarget = null;
                currentShotSolution = null;
                invalidateShotCache();
                if (tryStartToolRestock(Items.BOW, rad)) return;
                warnMissing("лука");
                return;
            }
            if (!hasArrowAnywhere()) {
                cancelBowUse();
                shootTarget = null;
                currentShotSolution = null;
                invalidateShotCache();
                if (tryStartChestRestock(Items.ARROW, rad)) return;
                warnMissing("стрел");
                return;
            }

            if (shootStuckTimer.finished(6000L)) {
                cancelBowUse();
                ignoredUntil.put(shootTarget, now + UNREACHABLE_IGNORE_MS);
                shootTarget = null;
                shootStandTarget = null;
                currentShotSolution = null;
                invalidateShotCache();
                movement.halt();
                return;
            }

            int activeDrawTicks = holdingUse && mc.player.isUsingItem()
                    ? MathHelper.clamp(Math.max(targetDrawTicks, mc.player.getItemUseTime()), targetDrawTicks, 20)
                    : targetDrawTicks;
            ShotSolution solution = solveBowShotCached(mc.player.getEyePos(), shootTarget, activeDrawTicks, maxBowDist, now);
            if (solution == null && holdingUse && currentShotSolution != null) {
                solution = currentShotSolution;
            }
            if (solution != null) {
                currentShotSolution = solution;
                shootStandTarget = null;
                movement.halt();

                if (confirmedShootTicks < 2) {
                    return;
                }

                if (!isPlayerStopped()) {
                    cancelBowUse();
                    return;
                }

                if (!selectItemSafe(Items.BOW, profile, cfg)) {
                    cancelBowUse();
                    return;
                }
                pendingInvSwap = false;

                if (!holdingUse && !bowCooldownTimer.finished(nextShotCooldownMs)) {
                    return;
                }

                if (!holdingUse) {
                    double angleGap = AngleConnection.computeRotationDifference(activeAngle(), solution.angle);
                    if (angleGap <= 10.0) {
                        mc.options.useKey.setPressed(true);
                        holdingUse = true;
                        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                        bowDrawTicks = 0;
                        shootStuckTimer.reset();
                    }
                    return;
                }

                mc.options.useKey.setPressed(true);
                if (!mc.player.isUsingItem()) {
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    bowDrawTicks = 0;
                    return;
                }

                bowDrawTicks++;
                int usedTicks = Math.max(bowDrawTicks, mc.player.getItemUseTime());
                boolean relaxedAim = bowDrawTicks >= targetDrawTicks + 12;
                boolean aimReady = isShotAimReady(solution, cfg, relaxedAim);
                if (usedTicks >= targetDrawTicks && aimReady) {
                    if (shootTarget == null
                            || mc.world.getBlockState(shootTarget).getBlock() != Blocks.CHORUS_FLOWER) {
                        cancelBowUse();
                        shootTarget = null;
                        shootStandTarget = null;
                        currentShotSolution = null;
                        invalidateShotCache();
                        confirmedShootTarget = null;
                        confirmedShootTicks = 0;
                        movement.halt();
                        treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                        return;
                    }
                    mc.options.useKey.setPressed(false);
                    holdingUse = false;
                    mc.interactionManager.stopUsingItem(mc.player);
                    long flightMs = Math.min(1400L, solution.flightTicks * 52L + 320L);
                    shotPendingUntil.put(shootTarget.toImmutable(), now + flightMs);
                    bowCooldownTimer.reset();
                    nextShotCooldownMs = cfg.nextShotCooldownMs(random);
                    bowDrawTicks = 0;
                    shootTarget = null;
                    shootStandTarget = null;
                    currentShotSolution = null;
                    invalidateShotCache();
                    treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
                } else if (bowDrawTicks > targetDrawTicks + 35) {
                    cancelBowUse();
                    ignoredUntil.put(shootTarget, now + 10_000L);
                    shootTarget = null;
                    currentShotSolution = null;
                    invalidateShotCache();
                }
            } else {
                pendingInvSwap = false;
                cancelBowUse();
                currentShotSolution = null;

                if (shootStandTarget == null || isAlreadyAtStand(shootStandTarget)) {
                    shootStandTarget = findShootingStand(shootTarget, rad, maxBowDist);
                    if (shootStandTarget == null) {
                        ignoredUntil.put(shootTarget, now + 6_000L);
                        shootTarget = null;
                        movement.halt();
                        return;
                    }
                    if (!navigateToward(shootStandTarget)) {
                        ignoredUntil.put(shootTarget, now + UNREACHABLE_IGNORE_MS);
                        shootTarget = null;
                        shootStandTarget = null;
                        movement.halt();
                        return;
                    }
                } else if (!movement.isActive()) {
                    if (!navigateToward(shootStandTarget)) {
                        shootStandTarget = null;
                        movement.halt();
                        return;
                    }
                }

                MoveResult moveResult = movement.tick(STAND_ARRIVAL_RADIUS);
                if (moveResult == MoveResult.MOVING) {
                    shootStuckTimer.reset();
                } else if (moveResult == MoveResult.ARRIVED) {
                    movement.halt();
                    if (solveBowShotCached(mc.player.getEyePos(), shootTarget, targetDrawTicks, maxBowDist, now) != null) {
                        shootStandTarget = null;
                        shootStuckTimer.reset();
                        return;
                    }
                    if (!isAlreadyAtStand(shootStandTarget)) {
                        if (navigateToward(shootStandTarget)) {
                            shootStuckTimer.reset();
                            return;
                        }
                        shootStandTarget = null;
                    } else {
                        ignoredUntil.put(shootTarget, now + 3_000L);
                        shootTarget = null;
                        shootStandTarget = null;
                    }
                } else if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
                    movement.halt();
                    ignoredUntil.put(shootTarget, now + 4_000L);
                    shootTarget = null;
                    shootStandTarget = null;
                }
            }
            return;
        }

        cancelBowUse();

        // Ждём прилёта выпущенной стрелы перед подбором/посадкой
        if (!shotPendingUntil.isEmpty()) {
            movement.halt();
            return;
        }

        // 3. ПОДБОР ДРОПА (сначала цветы хоруса, потом плоды)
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
                placeSoilTarget = null;
                pendingInvSwap = false;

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

        // 4. ПОСАДКА ЦВЕТОВ ХОРУСА НА ГОТОВЫЙ ЭНДЕРНЯК
        BlockPos soil = findPlantableEndStone(rad);
        if (soil != null) {
            if (!hasItemAnywhere(Items.CHORUS_FLOWER)) {
                placeSoilTarget = null;
                if (tryStartChestRestock(Items.CHORUS_FLOWER, rad)) return;
                warnMissing("цветов хоруса");
                movement.halt();
                return;
            }

            placeSoilTarget = soil;
            BlockPos flowerPos = soil.up();
            boolean standingOnSpot = mc.player.getBoundingBox().intersects(new Box(flowerPos));
            Vec3d topSpot = standingOnSpot ? null : stableInteractionSpot(soil, findTopSpotIfVisible(soil, reach), reach);

            if (topSpot == null) {
                pendingInvSwap = false;
                if (!movement.isActive() && !navigateToBestStand(soil, flowerPos)) {
                    ignoredUntil.put(soil, now + 10_000L);
                    placeSoilTarget = null;
                    movement.halt();
                    return;
                }
                MoveResult plantMove = movement.tick(STAND_ARRIVAL_RADIUS);
                if (plantMove == MoveResult.ARRIVED) {
                    movement.halt();
                    if (findTopSpotIfVisible(soil, reach) == null && !navigateToBestStand(soil, flowerPos)) {
                        ignoredUntil.put(soil, now + 10_000L);
                        placeSoilTarget = null;
                    }
                } else if (plantMove == MoveResult.STUCK || plantMove == MoveResult.UNREACHABLE) {
                    ignoredUntil.put(soil, now + 10_000L);
                    placeSoilTarget = null;
                    movement.halt();
                }
                return;
            }

            movement.halt();
            if (!isAimAligned(soil, topSpot, reach, cfg)) return;
            BlockHitResult hit = new BlockHitResult(topSpot, Direction.UP, soil, false);
            if (actionTimer.finished(nextDelayMs) && selectItemSafe(Items.CHORUS_FLOWER, profile, cfg)) {
                pendingInvSwap = false;
                actionTimer.reset();
                nextDelayMs = cfg.nextInteractDelayMs(random, profile);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
                placeSoilTarget = null;
                treeScanTimer.setMs(TREE_SCAN_INTERVAL_MS);
            }
            return;
        }

        // 5. ОЖИДАНИЕ РОСТА ХОРУСА ДО ЗАДАННОГО КОЛИЧЕСТВА БЛОКОВ
        pendingInvSwap = false;
        placeSoilTarget = null;
        movement.halt();
    }

    private void refreshChorusTrees(int rad, int minTreeBlocks) {
        cachedTrees.clear();
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy + SCAN_MIN_DY);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + SCAN_MAX_DY);
        int radSq = rad * rad;
        int chunkRad = (rad + 15) >> 4;
        int centerCx = ox >> 4;
        int centerCz = oz >> 4;

        Set<BlockPos> allChorus = new HashSet<>();
        for (int cx = centerCx - chunkRad; cx <= centerCx + chunkRad; cx++) {
            for (int cz = centerCz - chunkRad; cz <= centerCz + chunkRad; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                ChunkSection[] sections = chunk.getSectionArray();
                int baseX = cx << 4;
                int baseZ = cz << 4;
                for (int sIdx = 0; sIdx < sections.length; sIdx++) {
                    ChunkSection section = sections[sIdx];
                    if (section.isEmpty()) continue;
                    int sectionY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(sIdx));
                    if (sectionY > maxY || sectionY + 15 < minY) continue;
                    if (!section.hasAny(state -> isChorusBlock(state.getBlock()))) continue;
                    int yStart = Math.max(sectionY, minY) - sectionY;
                    int yEnd = Math.min(sectionY + 15, maxY) - sectionY;
                    for (int ly = yStart; ly <= yEnd; ly++) {
                        int wy = sectionY + ly;
                        for (int lx = 0; lx < 16; lx++) {
                            int wx = baseX + lx;
                            int dx = wx - ox;
                            if (dx * dx > radSq) continue;
                            for (int lz = 0; lz < 16; lz++) {
                                int wz = baseZ + lz;
                                int dz = wz - oz;
                                if (dx * dx + dz * dz > radSq) continue;
                                if (isChorusBlock(section.getBlockState(lx, ly, lz).getBlock())) {
                                    allChorus.add(new BlockPos(wx, wy, wz));
                                }
                            }
                        }
                    }
                }
            }
        }
        if (allChorus.isEmpty()) return;

        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos start : allChorus) {
            if (visited.contains(start)) continue;

            List<BlockPos> flowers = new ArrayList<>();
            List<BlockPos> plants = new ArrayList<>();
            BlockPos rootBase = null;
            BlockPos lowestBlock = start;
            boolean allMature = true;

            Queue<BlockPos> queue = new ArrayDeque<>();
            queue.add(start);
            visited.add(start);

            while (!queue.isEmpty()) {
                BlockPos cur = queue.poll();
                BlockState state = mc.world.getBlockState(cur);
                Block block = state.getBlock();

                if (cur.getY() < lowestBlock.getY()) {
                    lowestBlock = cur;
                }
                if (mc.world.getBlockState(cur.down()).getBlock() == Blocks.END_STONE) {
                    if (rootBase == null || cur.getY() < rootBase.getY()) {
                        rootBase = cur;
                    }
                }

                if (block == Blocks.CHORUS_FLOWER) {
                    flowers.add(cur);
                    int age = state.contains(ChorusFlowerBlock.AGE) ? state.get(ChorusFlowerBlock.AGE) : 0;
                    if (age < 5) {
                        allMature = false;
                    }
                } else if (block == Blocks.CHORUS_PLANT) {
                    plants.add(cur);
                }

                for (Direction dir : Direction.values()) {
                    BlockPos next = cur.offset(dir);
                    if (allChorus.contains(next) && visited.add(next)) {
                        queue.add(next);
                    }
                }
            }

            if (rootBase == null) {
                rootBase = lowestBlock;
            }
            ChorusTree tree = new ChorusTree(rootBase, flowers, plants, allMature);
            cachedTrees.add(tree);

            boolean reachedTarget = tree.totalBlocks() >= minTreeBlocks;
            boolean fullyGrown = harvestDead.isValue() && tree.allMature && !tree.plants.isEmpty();
            boolean flowerlessStem = tree.flowers.isEmpty() && !tree.plants.isEmpty();
            if (reachedTarget || fullyGrown || flowerlessStem) {
                activeHarvestRoots.add(rootBase);
            }
        }
    }

    private BlockPos findNextMeleeFlower(double reach, long now) {
        Vec3d eyes = mc.player.getEyePos();
        int playerY = mc.player.getBlockPos().getY();
        List<BlockPos> flowers = new ArrayList<>();

        for (ChorusTree tree : cachedTrees) {
            if (!activeHarvestRoots.contains(tree.rootBase)) continue;
            for (BlockPos flower : tree.flowers) {
                if (ignoredUntil.containsKey(flower)
                        || meleeUnreachableUntil.containsKey(flower)
                        || shotPendingUntil.containsKey(flower)) {
                    continue;
                }
                if (mc.world.getBlockState(flower).getBlock() != Blocks.CHORUS_FLOWER) continue;
                if (isRolledBackBlock(flower, now)) continue;
                // Быстрый вертикальный отсев заведомо слишком высоких цветков (отдаём их луку)
                if (flower.getY() > playerY + MathHelper.ceil(reach) + 1) continue;
                flowers.add(flower);
            }
        }
        if (flowers.isEmpty()) return null;

        flowers.sort(Comparator.comparingDouble(pos -> eyes.squaredDistanceTo(Vec3d.ofCenter(pos))));

        // Сначала проверяем цветки, до которых уже достаём топором с места (ограничиваем бюджет raycast)
        int checkedVisible = 0;
        for (BlockPos flower : flowers) {
            if (checkedVisible++ >= 12) break;
            if (findBlockVisibleSpot(flower, eyes, reach, false) != null) {
                return flower;
            }
        }

        // Затем проверяем доступные цветки по всей ферме, к которым можно подойти и срубить топором
        int checkedApproach = 0;
        for (BlockPos flower : flowers) {
            if (checkedApproach++ >= 24) break;
            BlockPos blocker = populateBreakStandCandidates(flower, true, reach, now);
            if (blocker != null) {
                resetBreakNavigation();
                return blocker;
            }
            if (hasNavigableBreakStand()) {
                return flower;
            }
            meleeUnreachableUntil.put(flower, now + 8_000L);
            resetBreakNavigation();
        }
        return null;
    }

    private BlockPos findNextFlowerToShoot(long now) {
        Vec3d eyes = mc.player.getEyePos();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (ChorusTree tree : cachedTrees) {
            if (!activeHarvestRoots.contains(tree.rootBase)) continue;
            for (BlockPos flower : tree.flowers) {
                if (ignoredUntil.containsKey(flower) || shotPendingUntil.containsKey(flower)) continue;
                if (mc.world.getBlockState(flower).getBlock() != Blocks.CHORUS_FLOWER) continue;
                double distSq = eyes.squaredDistanceTo(Vec3d.ofCenter(flower));
                double score = distSq - (flower.getY() - mc.player.getY()) * 2.0;
                if (score < bestScore) {
                    bestScore = score;
                    best = flower;
                }
            }
        }
        return best;
    }

    private BlockPos findNextRootToChop(double reach, long now) {
        Vec3d eyes = mc.player.getEyePos();
        List<BlockPos> candidates = new ArrayList<>();
        for (ChorusTree tree : cachedTrees) {
            if (!activeHarvestRoots.contains(tree.rootBase)) continue;
            // Не рубим корень, пока на этом кусте ещё висит хоть один цветок
            if (!tree.flowers.isEmpty()) continue;
            if (tree.plants.isEmpty()) continue;

            BlockPos root = tree.rootBase;
            if (!isChorusPlant(mc.world.getBlockState(root).getBlock())) {
                root = tree.plants.stream()
                        .min(Comparator.comparingInt(BlockPos::getY))
                        .orElse(null);
            }
            if (root == null || ignoredUntil.containsKey(root) || isRolledBackBlock(root, now)) continue;
            candidates.add(root);
        }
        if (candidates.isEmpty()) return null;

        candidates.sort(Comparator.comparingDouble(pos -> eyes.squaredDistanceTo(Vec3d.ofCenter(pos))));
        int checkedRoots = 0;
        for (BlockPos root : candidates) {
            if (checkedRoots++ >= 24) break;
            if (findBlockVisibleSpot(root, eyes, reach, false) != null) {
                return root;
            }
            BlockPos blocker = populateBreakStandCandidates(root, false, reach, now);
            if (blocker != null) {
                resetBreakNavigation();
                return blocker;
            }
            if (hasNavigableBreakStand()) {
                return root;
            }
            ignoredUntil.put(root, now + UNREACHABLE_IGNORE_MS);
            resetBreakNavigation();
        }
        return null;
    }

    private ShotSolution solveBowShotCached(Vec3d eyes, BlockPos targetPos, int drawTicks, double maxRange, long now) {
        if (targetPos.equals(cachedShotTarget)
                && cachedShotDrawTicks == drawTicks
                && (now - cachedShotAtMs) <= 120L
                && cachedShotEye != null
                && cachedShotEye.squaredDistanceTo(eyes) < 0.0004
                && cachedShotSolution != null) {
            return cachedShotSolution;
        }
        ShotSolution solved = solveBowShot(eyes, targetPos, drawTicks, maxRange);
        cachedShotTarget = targetPos.toImmutable();
        cachedShotEye = eyes;
        cachedShotDrawTicks = drawTicks;
        cachedShotAtMs = now;
        cachedShotSolution = solved;
        return solved;
    }

    private ShotSolution solveBowShot(Vec3d eyes, BlockPos targetPos, int drawTicks, double maxRange) {
        if (mc.world == null || mc.player == null || eyes == null || targetPos == null) {
            return null;
        }
        Vec3d launch = new Vec3d(eyes.x, eyes.y - 0.1, eyes.z);
        Vec3d center = Vec3d.ofCenter(targetPos);
        double dx = center.x - launch.x;
        double dz = center.z - launch.z;
        double horiz = Math.hypot(dx, dz);
        double maxTotalRange = Math.max(maxRange + 12.0, 30.0);
        if (horiz > maxRange || launch.squaredDistanceTo(center) > maxTotalRange * maxTotalRange) {
            return null;
        }

        float f = drawTicks / 20.0F;
        float pull = Math.min(1.0F, (f * f + f * 2.0F) / 3.0F);
        double speed = pull * 3.0;
        if (speed < 1.0) return null;

        double ux = horiz > 1.0E-4 ? dx / horiz : 0.0;
        double uz = horiz > 1.0E-4 ? dz / horiz : 0.0;

        Vec3d[] targetPoints = {
                center,
                center.add(0, 0.20, 0),
                center.add(-ux * 0.24, 0.22, -uz * 0.24),
                center.add(-ux * 0.24, 0.08, -uz * 0.24),
                center.add(0, 0.34, 0),
                center.add(-ux * 0.28, -0.08, -uz * 0.28),
                center.add(0.18, 0.12, 0),
                center.add(-0.18, 0.12, 0),
                center.add(0, 0.12, 0.18),
                center.add(0, 0.12, -0.18)
        };

        for (Vec3d tp : targetPoints) {
            ShotSolution candidate = simulateBallisticAim(launch, tp, targetPos, speed);
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }

    private double simulateArrowYAtTarget(Vec3d launch, Vec3d targetPoint, double horiz, float yaw, float pitch, double speed) {
        Angle angle = new Angle(yaw, pitch);
        Vec3d vel = angle.toVector().multiply(speed);
        Vec3d pos = launch;
        double prevHoriz = 0.0;

        for (int tick = 1; tick <= 60; tick++) {
            Vec3d next = pos.add(vel);
            double nextHoriz = Math.hypot(next.x - launch.x, next.z - launch.z);
            if (horiz < 0.2) {
                if (next.y >= targetPoint.y) {
                    return next.y;
                }
            } else if (nextHoriz >= horiz) {
                double denom = Math.max(nextHoriz - prevHoriz, 1.0E-5);
                double alpha = MathHelper.clamp((horiz - prevHoriz) / denom, 0.0, 1.0);
                return pos.y + (next.y - pos.y) * alpha;
            }
            pos = next;
            prevHoriz = nextHoriz;
            vel = vel.multiply(0.99).add(0.0, -0.05, 0.0);
        }
        return Double.NaN;
    }

    private ShotSolution simulateBallisticAim(Vec3d launch, Vec3d targetPoint, BlockPos targetPos, double speed) {
        double dx = targetPoint.x - launch.x;
        double dz = targetPoint.z - launch.z;
        double dy = targetPoint.y - launch.y;
        double horiz = Math.hypot(dx, dz);

        float yaw = horiz > 1.0E-4
                ? (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0)
                : mc.player.getYaw();
        float directPitch = (float) MathHelper.clamp(-Math.toDegrees(Math.atan2(dy, Math.max(horiz, 1.0E-4))), -86.0, 86.0);

        float lowPitch = directPitch;
        float highPitch = Float.NaN;
        double lowY = simulateArrowYAtTarget(launch, targetPoint, horiz, yaw, lowPitch, speed);
        if (!Double.isNaN(lowY) && lowY >= targetPoint.y) {
            highPitch = lowPitch;
        } else {
            for (float probe = directPitch - 2.0F; probe >= -86.5F; probe -= 2.5F) {
                double simY = simulateArrowYAtTarget(launch, targetPoint, horiz, yaw, probe, speed);
                if (!Double.isNaN(simY) && simY >= targetPoint.y) {
                    highPitch = probe;
                    break;
                }
                lowPitch = probe;
            }
        }
        if (Float.isNaN(highPitch)) {
            return null;
        }

        float bestPitch = (highPitch + lowPitch) * 0.5F;
        for (int iter = 0; iter < 14; iter++) {
            float mid = (highPitch + lowPitch) * 0.5F;
            double simY = simulateArrowYAtTarget(launch, targetPoint, horiz, yaw, mid, speed);
            if (Double.isNaN(simY)) {
                highPitch = mid;
                continue;
            }
            bestPitch = mid;
            double err = simY - targetPoint.y;
            if (Math.abs(err) < 0.01) {
                break;
            }
            if (simY >= targetPoint.y) {
                highPitch = mid;
            } else {
                lowPitch = mid;
            }
        }

        Angle finalAngle = new Angle(yaw, bestPitch);
        Vec3d vel = finalAngle.toVector().multiply(speed);
        Vec3d pos = launch;
        for (int tick = 1; tick <= 60; tick++) {
            Vec3d next = pos.add(vel);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(
                    pos, next,
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    mc.player
            ));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                if (hit.getBlockPos().equals(targetPos)) {
                    double rayDist = Math.max(4.0, launch.distanceTo(targetPoint));
                    Vec3d aimPt = mc.player.getEyePos().add(finalAngle.toVector().multiply(rayDist));
                    return new ShotSolution(finalAngle, aimPt, tick);
                }
                return null;
            }
            pos = next;
            vel = vel.multiply(0.99).add(0.0, -0.05, 0.0);
        }
        return null;
    }

    private BlockPos findShootingStand(BlockPos flowerPos, int rad, double maxBowDist) {
        BlockPos playerPos = mc.player.getBlockPos();
        int searchRad = Math.min(rad, Math.min((int) maxBowDist, 14));
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();

        for (int dx = -searchRad; dx <= searchRad; dx++) {
            for (int dz = -searchRad; dz <= searchRad; dz++) {
                int horizSq = dx * dx + dz * dz;
                if (horizSq < 4 || horizSq > searchRad * searchRad) continue;
                for (int dy = -4; dy <= 4; dy++) {
                    mutable.set(flowerPos.getX() + dx, playerPos.getY() + dy, flowerPos.getZ() + dz);
                    if (AStarPathfinder.isStandable(mutable) && !isAlreadyAtStand(mutable)) {
                        candidates.add(mutable.toImmutable());
                    }
                }
            }
        }
        if (candidates.isEmpty()) return null;

        candidates.sort(Comparator.comparingDouble(pos -> pos.getSquaredDistance(playerPos)));
        // Prioritize checking diverse angles around the flower so stems on one side don't exhaust the budget
        List<BlockPos> ordered = new ArrayList<>(Math.min(candidates.size(), 64));
        boolean[] sectorSeen = new boolean[8];
        List<BlockPos> overflow = new ArrayList<>();
        for (BlockPos stand : candidates) {
            double ang = Math.atan2(stand.getZ() - flowerPos.getZ(), stand.getX() - flowerPos.getX());
            int sector = ((int) Math.floor((ang + Math.PI) / (Math.PI * 0.25))) & 7;
            if (!sectorSeen[sector]) {
                sectorSeen[sector] = true;
                ordered.add(stand);
            } else {
                overflow.add(stand);
            }
        }
        ordered.addAll(overflow);

        int checked = 0;
        for (BlockPos stand : ordered) {
            if (++checked > 64) break;
            Vec3d standEyes = new Vec3d(stand.getX() + 0.5, stand.getY() + 1.62, stand.getZ() + 0.5);
            if (solveBowShot(standEyes, flowerPos, targetDrawTicks, maxBowDist) != null) {
                return stand;
            }
        }
        return null;
    }

    private boolean isShotAimReady(ShotSolution solution, ServerBypassConfig cfg, boolean relaxed) {
        if (solution == null) return false;
        float tol = relaxed ? Math.max(cfg.bowAimToleranceDeg, 5.0f) : cfg.bowAimToleranceDeg;
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (silent.isValue()) {
            if (server == null) return false;
            return AngleConnection.computeRotationDifference(solution.angle, server) <= tol
                    && AngleConnection.INSTANCE.isControlledBy(this)
                    && AngleConnection.computeRotationDifference(solution.angle, AngleConnection.INSTANCE.getRotation()) <= tol;
        }
        return AngleConnection.computeRotationDifference(solution.angle, MathAngle.cameraAngle()) <= tol;
    }

    private void handleBreakNavigation(boolean breakingFlower, double reach, long now) {
        if (!breakTarget.equals(breakStandOwner)) {
            BlockPos blocker = populateBreakStandCandidates(breakTarget, breakingFlower, reach, now);
            if (blocker != null) {
                breakTarget = blocker;
                resetBreakNavigation();
                breakStuckTimer.reset();
                populateBreakStandCandidates(breakTarget, breakingFlower, reach, now);
            }
        }

        if (activeBreakStand == null) {
            if (!advanceToNextBreakStand()) {
                failBreakNavigation(breakingFlower, now);
                return;
            }
        } else if (!movement.isActive()) {
            if (!navigateTowardStand(activeBreakStand)) {
                movement.halt();
                activeBreakStand = null;
                if (!advanceToNextBreakStand()) {
                    failBreakNavigation(breakingFlower, now);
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
                intermediateBreakStep = false;
                breakStuckTimer.reset();
                return;
            }
            if (intermediateBreakStep && activeBreakStand != null) {
                intermediateBreakStep = false;
                if (navigateTowardStand(activeBreakStand)) {
                    breakStuckTimer.reset();
                    return;
                }
            }
            activeBreakStand = null;
            intermediateBreakStep = false;
            breakStuckTimer.reset();
            if (!advanceToNextBreakStand()) {
                failBreakNavigation(breakingFlower, now);
            }
        } else if (moveResult == MoveResult.STUCK || moveResult == MoveResult.UNREACHABLE) {
            movement.halt();
            activeBreakStand = null;
            intermediateBreakStep = false;
            breakStuckTimer.reset();
            if (!advanceToNextBreakStand()) {
                failBreakNavigation(breakingFlower, now);
            }
        }
    }

    private void failBreakNavigation(boolean breakingFlower, long now) {
        if (breakTarget != null) {
            if (breakingFlower) {
                meleeUnreachableUntil.put(breakTarget, now + MELEE_UNREACHABLE_MS);
            } else {
                ignoredUntil.put(breakTarget, now + UNREACHABLE_IGNORE_MS);
            }
        }
        breakTarget = null;
        resetBreakNavigation();
        movement.halt();
    }

    private BlockPos populateBreakStandCandidates(BlockPos target, boolean targetIsFlower, double reach, long now) {
        resetBreakNavigation();
        breakStandOwner = target.toImmutable();

        double safeReach = Math.max(1.5, reach - 0.06);
        double safeReachSq = safeReach * safeReach;
        List<BlockPos> raw = new ArrayList<>(AStarPathfinder.resolveStandPositions(target));

        // Дополнительно проверяем точки на уровне игрока (актуально для цветов хоруса на высоте 2–5 блоков)
        int playerY = mc.player.getBlockPos().getY();
        int horizRad = MathHelper.ceil(safeReach);
        List<BlockPos> extra = new ArrayList<>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int dx = -horizRad; dx <= horizRad; dx++) {
            for (int dz = -horizRad; dz <= horizRad; dz++) {
                if (dx * dx + dz * dz > horizRad * horizRad + 1) continue;
                for (int dy = -1; dy <= 2; dy++) {
                    mutable.set(target.getX() + dx, playerY + dy, target.getZ() + dz);
                    if (eyeDistanceSqToBlock(mutable, target) > safeReachSq) continue;
                    if (AStarPathfinder.isStandable(mutable)) {
                        BlockPos pos = mutable.toImmutable();
                        if (!raw.contains(pos)) {
                            extra.add(pos);
                        }
                    }
                }
            }
        }
        BlockPos playerPos = mc.player.getBlockPos();
        extra.sort(Comparator.comparingDouble(pos -> pos.getSquaredDistance(playerPos)));
        raw.addAll(extra);

        BlockPos closestBlockedBlocker = null;
        double closestBlockedDist = Double.MAX_VALUE;
        int checkedStands = 0;
        for (BlockPos stand : raw) {
            if (checkedStands++ >= 12) break;
            BlockPos immutable = stand.toImmutable();
            if (breakStandCandidates.contains(immutable)) continue;
            if (eyeDistanceSqToBlock(immutable, target) > safeReachSq) continue;

            Vec3d standEyes = new Vec3d(immutable.getX() + 0.5, immutable.getY() + 1.62, immutable.getZ() + 0.5);
            if (findBlockVisibleSpot(target, standEyes, safeReach, false) != null) {
                breakStandCandidates.add(immutable);
            } else if (breakStandCandidates.isEmpty()) {
                BlockPos blocker = findBlockingSameTypeChorus(standEyes, target, targetIsFlower, safeReach, now);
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

    private boolean hasNavigableBreakStand() {
        BlockPos playerPos = mc.player.getBlockPos();
        for (BlockPos candidate : breakStandCandidates) {
            if (!candidate.equals(playerPos) && !isAlreadyAtStand(candidate)) {
                return true;
            }
        }
        return false;
    }

    private boolean advanceToNextBreakStand() {
        BlockPos playerPos = mc.player.getBlockPos();
        while (breakStandIndex < breakStandCandidates.size()) {
            BlockPos candidate = breakStandCandidates.get(breakStandIndex++);
            if (candidate.equals(playerPos) || isAlreadyAtStand(candidate)) {
                continue;
            }
            if (navigateTowardStand(candidate)) {
                activeBreakStand = candidate;
                breakStuckTimer.reset();
                return true;
            }
            movement.halt();
        }
        activeBreakStand = null;
        intermediateBreakStep = false;
        return false;
    }

    private boolean navigateTowardStand(BlockPos candidate) {
        intermediateBreakStep = false;
        if (navigateToward(candidate)) {
            BlockPos dest = movement.getDestination();
            intermediateBreakStep = dest != null && !dest.equals(candidate);
            return true;
        }
        return false;
    }

    private boolean navigateToward(BlockPos dest) {
        if (dest == null || mc.player == null) return false;
        double distSq = mc.player.getBlockPos().getSquaredDistance(dest);
        if (distSq > 484.0) {
            BlockPos mid = findIntermediateStandToward(dest);
            if (mid != null && movement.navigateTo(mid) && !movement.getPath().isEmpty()) {
                return true;
            }
        }
        if (movement.navigateTo(dest) && !movement.getPath().isEmpty()) {
            if (movement.isCompletePath() || distSq <= 196.0) {
                return true;
            }
            BlockPos mid = findIntermediateStandToward(dest);
            if (mid != null && movement.navigateTo(mid) && !movement.getPath().isEmpty() && movement.isCompletePath()) {
                return true;
            }
            // Fall back to the original partial path if intermediate probe was also partial
            return movement.navigateTo(dest) && !movement.getPath().isEmpty();
        }
        if (distSq > 100.0) {
            BlockPos mid = findIntermediateStandToward(dest);
            if (mid != null && movement.navigateTo(mid) && !movement.getPath().isEmpty()) {
                return true;
            }
        }
        movement.halt();
        return false;
    }

    private BlockPos findIntermediateStandToward(BlockPos dest) {
        if (mc.player == null || mc.world == null) return null;
        Vec3d origin = mc.player.getEntityPos();
        Vec3d diff = Vec3d.ofCenter(dest).subtract(origin);
        double horiz = Math.hypot(diff.x, diff.z);
        if (horiz < 1.0) return null;
        double step = Math.min(18.0, Math.max(8.0, horiz * 0.45));
        double nx = diff.x / horiz;
        double nz = diff.z / horiz;
        int baseX = MathHelper.floor(origin.x + nx * step);
        int baseZ = MathHelper.floor(origin.z + nz * step);
        int playerY = mc.player.getBlockPos().getY();
        for (int dy = 0; dy <= 3; dy++) {
            for (int yOff : (dy == 0 ? new int[]{0} : new int[]{dy, -dy})) {
                for (int r = 0; r <= 4; r++) {
                    for (int ox = -r; ox <= r; ox++) {
                        for (int oz = -r; oz <= r; oz++) {
                            if (Math.abs(ox) != r && Math.abs(oz) != r && r > 0) continue;
                            BlockPos probe = new BlockPos(baseX + ox, playerY + yOff, baseZ + oz);
                            if (AStarPathfinder.isStandable(probe)) {
                                return probe;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    private BlockPos findPlantableEndStone(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy + SCAN_MIN_DY);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 6);
        int radSq = rad * rad;
        int chunkRad = (rad + 15) >> 4;
        int centerCx = ox >> 4;
        int centerCz = oz >> 4;

        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int cx = centerCx - chunkRad; cx <= centerCx + chunkRad; cx++) {
            for (int cz = centerCz - chunkRad; cz <= centerCz + chunkRad; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                ChunkSection[] sections = chunk.getSectionArray();
                int baseX = cx << 4;
                int baseZ = cz << 4;
                for (int sIdx = 0; sIdx < sections.length; sIdx++) {
                    ChunkSection section = sections[sIdx];
                    if (section.isEmpty()) continue;
                    int sectionY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(sIdx));
                    if (sectionY > maxY || sectionY + 15 < minY) continue;
                    if (!section.hasAny(state -> state.isOf(Blocks.END_STONE))) continue;
                    int yStart = Math.max(sectionY, minY) - sectionY;
                    int yEnd = Math.min(sectionY + 15, maxY) - sectionY;
                    for (int ly = yStart; ly <= yEnd; ly++) {
                        int wy = sectionY + ly;
                        for (int lx = 0; lx < 16; lx++) {
                            int wx = baseX + lx;
                            int dx = wx - ox;
                            if (dx * dx > radSq) continue;
                            for (int lz = 0; lz < 16; lz++) {
                                int wz = baseZ + lz;
                                int dz = wz - oz;
                                if (dx * dx + dz * dz > radSq) continue;
                                if (!section.getBlockState(lx, ly, lz).isOf(Blocks.END_STONE)) continue;
                                mutable.set(wx, wy, wz);
                                if (ignoredUntil.containsKey(mutable)) continue;
                                if (!canPlantChorusAt(mutable.up())) continue;
                                double d = origin.getSquaredDistance(mutable);
                                if (d < bestDist) {
                                    bestDist = d;
                                    best = mutable.toImmutable();
                                }
                            }
                        }
                    }
                }
            }
        }
        return best;
    }

    private boolean canPlantChorusAt(BlockPos flowerPos) {
        if (!mc.world.getBlockState(flowerPos).isAir()) return false;
        if (!mc.world.getBlockState(flowerPos.up()).isAir()) return false;
        if (mc.world.getBlockState(flowerPos.down()).getBlock() != Blocks.END_STONE) return false;
        for (Direction dir : HORIZONTAL_DIRS) {
            if (!mc.world.getBlockState(flowerPos.offset(dir)).isAir()) {
                return false;
            }
        }
        return true;
    }

    private boolean isRolledBackBlock(BlockPos pos, long now) {
        Long brokenUntil = recentlyBroken.get(pos);
        if (brokenUntil != null && brokenUntil > now) {
            recentlyBroken.remove(pos);
            BlockPos immutable = pos.toImmutable();
            int count = rollbackCounts.merge(immutable, 1, Integer::sum);
            long ignoreTime = count >= 2 ? 60_000L : 20_000L;
            if (mc.world.getBlockState(immutable).getBlock() == Blocks.CHORUS_FLOWER) {
                meleeUnreachableUntil.put(immutable, now + ignoreTime);
            } else {
                ignoredUntil.put(immutable, now + ignoreTime);
            }
            return true;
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
                new Vec3d(box.minX, center.y, center.z),
                new Vec3d(box.maxX, center.y, center.z),
                new Vec3d(center.x, center.y, box.minZ),
                new Vec3d(center.x, center.y, box.maxZ),
                new Vec3d(center.x, box.maxY, center.z),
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
            Vec3d insetClosest = closest.lerp(center, 0.30);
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
                Math.min(0.06, (box.maxX - box.minX) * 0.2),
                Math.min(0.06, (box.maxY - box.minY) * 0.2),
                Math.min(0.06, (box.maxZ - box.minZ) * 0.2)
        );
        double jitterRadius = 0.06;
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

    // Никогда не ломаем стебель CHORUS_PLANT ради цветка, иначе цветок сверху пропадёт без дропа
    private BlockPos findBlockingSameTypeChorus(Vec3d eyes, BlockPos target, boolean targetIsFlower, double reach, long now) {
        Vec3d center = Vec3d.ofCenter(target);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, center, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
        ));
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            Block hitBlock = mc.world.getBlockState(hitPos).getBlock();
            boolean sameType = targetIsFlower ? (hitBlock == Blocks.CHORUS_FLOWER) : isChorusPlant(hitBlock);
            if (!hitPos.equals(target)
                    && sameType
                    && !ignoredUntil.containsKey(hitPos)
                    && (!targetIsFlower || !meleeUnreachableUntil.containsKey(hitPos))
                    && !isRolledBackBlock(hitPos, now)
                    && findBlockVisibleSpot(hitPos, eyes, reach, false) != null) {
                return hitPos.toImmutable();
            }
        }
        return null;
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
            if (navigateToward(stand)) {
                return true;
            }
            movement.halt();
        }
        return false;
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
        List<ItemEntity> items = mc.world.getEntitiesByClass(
                ItemEntity.class,
                mc.player.getBoundingBox().expand(rad),
                e -> e.isAlive()
                        && !ignoredDrops.containsKey(e.getId())
                        && !isDropTooHigh(e)
                        && canPickupItem(e.getStack())
                        && isWantedDrop(e.getStack().getItem())
        );
        if (items.isEmpty()) return null;

        Comparator<ItemEntity> priority = Comparator
                .comparingInt((ItemEntity e) -> e.getStack().getItem() == Items.CHORUS_FLOWER ? 0 : 1)
                .thenComparingDouble(e -> mc.player.squaredDistanceTo(e));

        ItemEntity visible = items.stream()
                .filter(e -> canWalkDirectlyTo(e.getEntityPos()))
                .min(priority)
                .orElse(null);
        return visible != null ? visible : items.stream().min(priority).orElse(null);
    }

    private boolean isWantedDrop(Item item) {
        return item == Items.CHORUS_FLOWER || item == Items.CHORUS_FRUIT;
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

    private boolean hasItemAnywhere(Item item) {
        return InventoryUtils.findItemInHotbar(item) != -1 || InventoryUtils.findItemInInventory(item) != -1;
    }

    private boolean hasArrowAnywhere() {
        return hasItemAnywhere(Items.ARROW)
                || hasItemAnywhere(Items.SPECTRAL_ARROW)
                || hasItemAnywhere(Items.TIPPED_ARROW);
    }

    private boolean switchAxeSafe(BlockPos pos, PveBypass.Profile profile, ServerBypassConfig cfg, int rad) {
        BlockState state = mc.world.getBlockState(pos);
        int bestSlot = -1;
        float bestSpeed = -1.0F;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof AxeItem)) continue;
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = i;
            }
        }

        if (bestSlot == -1) {
            if (tryStartToolRestock(AxeItem.class, rad)) {
                return true;
            }
            warnMissing("топора");
            return false;
        }

        int prev = mc.player.getInventory().getSelectedSlot();
        if (bestSlot >= 9) {
            if (cfg.stopBeforeInvSwap && !PveBypass.isMovementCleanForInv()) {
                pendingInvSwap = true;
                movement.halt();
                return true;
            }
            pendingInvSwap = false;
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
            if (cfg.stopBeforeInvSwap && !PveBypass.isMovementCleanForInv()) {
                pendingInvSwap = true;
                movement.halt();
                return false;
            }
            pendingInvSwap = false;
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

    private boolean tryStartChestRestock(Item needed, int rad) {
        if (!takeFromChests.isValue()) return false;
        return startChestRestock(needed, null, rad);
    }

    private boolean tryStartToolRestock(Item toolItem, int rad) {
        return takeTools.isValue()
                && takeFromChests.isValue()
                && startChestRestock(toolItem, null, rad);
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
        Chat.info("ChorusFarmer: иду к сундуку за ресурсами...");
        return true;
    }

    private BlockPos findNearestChest(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 4);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 4);
        int radSq = rad * rad;
        int chunkRad = (rad + 15) >> 4;
        int centerCx = ox >> 4;
        int centerCz = oz >> 4;

        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int cx = centerCx - chunkRad; cx <= centerCx + chunkRad; cx++) {
            for (int cz = centerCz - chunkRad; cz <= centerCz + chunkRad; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                ChunkSection[] sections = chunk.getSectionArray();
                int baseX = cx << 4;
                int baseZ = cz << 4;
                for (int sIdx = 0; sIdx < sections.length; sIdx++) {
                    ChunkSection section = sections[sIdx];
                    if (section.isEmpty()) continue;
                    int sectionY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(sIdx));
                    if (sectionY > maxY || sectionY + 15 < minY) continue;
                    if (!section.hasAny(state -> isChestBlock(state.getBlock()))) continue;
                    int yStart = Math.max(sectionY, minY) - sectionY;
                    int yEnd = Math.min(sectionY + 15, maxY) - sectionY;
                    for (int ly = yStart; ly <= yEnd; ly++) {
                        int wy = sectionY + ly;
                        for (int lx = 0; lx < 16; lx++) {
                            int wx = baseX + lx;
                            int dx = wx - ox;
                            if (dx * dx > radSq) continue;
                            for (int lz = 0; lz < 16; lz++) {
                                int wz = baseZ + lz;
                                int dz = wz - oz;
                                if (dx * dx + dz * dz > radSq) continue;
                                if (!isChestBlock(section.getBlockState(lx, ly, lz).getBlock())) continue;
                                mutable.set(wx, wy, wz);
                                if (checkedChests.containsKey(mutable)) continue;
                                double d = origin.getSquaredDistance(mutable);
                                if (d < bestDist) {
                                    bestDist = d;
                                    best = mutable.toImmutable();
                                }
                            }
                        }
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
        if (neededFromChest == Items.ARROW) {
            return item == Items.ARROW || item == Items.SPECTRAL_ARROW || item == Items.TIPPED_ARROW;
        }
        return neededFromChest != null && item == neededFromChest;
    }

    private void warnMissing(String what) {
        if (notifyTimer.finished(8000L)) {
            notifyTimer.reset();
            Chat.warn("ChorusFarmer: не хватает " + what + "!");
        }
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
                if (requireStrictBreakHit && cfg.strictServerRaycast) {
                    return false;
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
            if (requireStrictBreakHit && cfg.strictServerRaycast) {
                return false;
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

    private boolean isAimAligned(BlockPos soil, Vec3d spot, double reach, ServerBypassConfig cfg) {
        if (spot == null) return false;
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null) return false;
        Angle desired = MathAngle.calculateAngle(spot);
        if (AngleConnection.computeRotationDifference(desired, server) > cfg.aimToleranceDeg) {
            return false;
        }
        if (cfg.strictServerRaycast && soil != null) {
            BlockHitResult serverHit = raycastWithAngle(server, reach);
            if (serverHit != null && serverHit.getType() == HitResult.Type.BLOCK && !serverHit.getBlockPos().equals(soil)) {
                return false;
            }
        }
        if (silent.isValue()) {
            return AngleConnection.INSTANCE.isControlledBy(this)
                    && AngleConnection.computeRotationDifference(desired, AngleConnection.INSTANCE.getRotation()) <= cfg.aimToleranceDeg;
        }
        return AngleConnection.computeRotationDifference(desired, MathAngle.cameraAngle()) <= cfg.aimToleranceDeg;
    }

    private boolean isChorusBlock(Block b) {
        return b == Blocks.CHORUS_PLANT || b == Blocks.CHORUS_FLOWER;
    }

    private boolean isChorusPlant(Block b) {
        return b == Blocks.CHORUS_PLANT;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!silent.isValue() && mc.player != null && mc.world != null && mc.currentScreen == null && aimPoint != null) {
            PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
            PveBypass.rotateCameraFrame(aimPoint, cameraState, aimHint, profile);
        } else {
            cameraState.reset();
        }

        if (!highlight.isValue()) return;
        if (chestTarget != null) {
            Render3D.drawBox(new Box(chestTarget), ColorUtil.getColor(255, 165, 70, 220), 2.0F, true, false, false);
        } else if (breakTarget != null) {
            Render3D.drawBox(new Box(breakTarget), ColorUtil.getColor(95, 230, 125, 220), 2.0F, true, false, false);
        } else if (shootTarget != null) {
            Render3D.drawBox(new Box(shootTarget), ColorUtil.getColor(225, 95, 255, 235), 2.2F, true, false, false);
        } else if (dropTarget != null && dropTarget.isAlive()) {
            Render3D.drawEntityESP(dropTarget, ColorUtil.getColor(255, 215, 64, 230), 2.0F, true, false);
        } else if (placeSoilTarget != null) {
            Render3D.drawBox(new Box(placeSoilTarget), ColorUtil.getColor(120, 190, 255, 220), 2.0F, true, false, false);
        }
    }
}