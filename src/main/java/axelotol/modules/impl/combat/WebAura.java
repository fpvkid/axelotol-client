package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.block.*;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.crystal.CrystalAntiCheat;
import axelotol.modules.impl.combat.crystal.CrystalDamage;
import axelotol.modules.impl.combat.crystal.CrystalMotion;
import axelotol.modules.impl.combat.crystal.CrystalTactics;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.target.TargetFinder;
import axelotol.modules.impl.combat.web.WebLavaTracker;
import axelotol.modules.impl.combat.web.WebTrapPlanner;
import axelotol.modules.impl.combat.web.WebTrapPlanner.ActionKind;
import axelotol.modules.impl.combat.web.WebTrapPlanner.BlockPriority;
import axelotol.modules.impl.combat.web.WebTrapPlanner.BlockTier;
import axelotol.modules.impl.combat.web.WebTrapPlanner.SurroundCandidate;
import axelotol.modules.impl.combat.web.WebTrapPlanner.SurroundZone;
import axelotol.modules.impl.combat.web.WebTrapPlanner.WebMode;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.math.TaskPriority;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.render.Render3D;
import axelotol.util.render.shader.WaterCaustic3D;
import axelotol.util.string.PlayerInteractionHelper;
import axelotol.util.theme.Palette;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@FunctionRegister(name = "WebAura", category = ModuleCategory.COMBAT, description = "Автоматически ловит цель в паутину, лаву и блоки")
@Getter
public class WebAura extends ModuleStructure {
    private static final Direction[] PLACE_DIRS = {
            Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP
    };
    private static final double[][] FACE_GRID = {
            {0.50, 0.50},
            {0.25, 0.50}, {0.75, 0.50}, {0.50, 0.25}, {0.50, 0.75},
            {0.22, 0.22}, {0.78, 0.22}, {0.22, 0.78}, {0.78, 0.78},
            {0.10, 0.50}, {0.90, 0.50}, {0.50, 0.10}, {0.50, 0.90}
    };
    private static final double[][] LAVA_PROBES = {
            {0.50, 0.42, 0.50},
            {0.50, 0.25, 0.50},
            {0.50, 0.62, 0.50},
            {0.50, 0.14, 0.50},
            {0.50, 0.76, 0.50},
            {0.28, 0.40, 0.50},
            {0.72, 0.40, 0.50},
            {0.50, 0.40, 0.28},
            {0.50, 0.40, 0.72}
    };

    private static final long LAVA_COOLDOWN_MS = 400L;
    private static final float PREDICTION_TICKS = 1.5f;

    private final MultiSelectSetting actions = new MultiSelectSetting("Что использовать", "Чем ловить противника")
            .value("Паутина", "Лава", "Блоки")
            .selected("Паутина", "Лава", "Блоки");
    private final SelectSetting mode = new SelectSetting("Куда паутину", "В какую часть врага ставить паутину")
            .value("Ноги", "Ноги и голова", "Голова")
            .selected("Ноги")
            .visible(() -> actions.isSelected("Паутина"));
    private final SelectSetting boxMode = new SelectSetting("Застройка блоками", "Как закрывать врага блоками")
            .value("С окном для ударов", "Полная коробка", "Только ноги")
            .selected("С окном для ударов")
            .visible(() -> actions.isSelected("Блоки"));
    private final BooleanSetting onlyAura = new BooleanSetting("Только цель Киллауры", "Ловить только того, кого сейчас бьёт Киллаура")
            .setValue(true);
    private final MultiSelectSetting targetType = new MultiSelectSetting("Кого ловить", "На кого работать без Киллауры")
            .value("Игроки", "Мобы", "Животные", "Голые инвизки", "Инвизки")
            .selected("Игроки")
            .visible(() -> !onlyAura.isValue());
    private final SliderSettings range = new SliderSettings("Дальность", "На каком расстоянии ставить паутину и блоки")
            .range(2.5f, 6.0f)
            .setValue(4.5f);
    private final SelectSetting rotations = new SelectSetting("Наведение", "Режим поворота камеры при установке")
            .value("Packet", "Legit", "Aura", "None")
            .selected("Packet");
    private final SelectSetting swapMode = new SelectSetting("Свап", "Способ переключения слотов")
            .value("Packet", "Legit")
            .selected("Packet");
    private final BooleanSetting invSwap = new BooleanSetting("Брать из инвентаря", "Автоматически доставать паутину, лаву и блоки из инвентаря")
            .setValue(true);
    private final BooleanSetting render = new BooleanSetting("Подсветка", "Подсвечивать блок, куда ставится ловушка")
            .setValue(true);

    private final TargetFinder targetSelector = new TargetFinder();
    private final CrystalMotion targetMotion = new CrystalMotion();
    private final WebLavaTracker lavaTracker = new WebLavaTracker();
    private final Map<BlockPos, Long> pendingPlaces = new HashMap<>();
    private final Map<BlockPos, Long> pendingBlocks = new HashMap<>();
    private final Map<BlockPos, PlaceData> webPlacementCache = new HashMap<>();
    private int placementCacheTick = -1;

    private PlannedAction pendingAction;
    private LivingEntity plannedTarget;
    private BlockPos commitPos;
    private LivingEntity commitTarget;
    private int commitTick = Integer.MIN_VALUE;
    private float lastPlaceYaw = Float.NaN;
    private int lastPlaceTick = Integer.MIN_VALUE;
    private int placeYawFlip;
    private BlockPos lastLavaAnchor;
    private BlockPos renderPos;
    private int tick = -1;
    private int sentPlaces;

    public WebAura() {
        super();
        CombatLock.registerTickRestore();
        settings(actions, mode, boxMode, onlyAura, targetType, range, rotations, swapMode, invSwap, render);
    }

    private boolean isLegitSwap() {
        return swapMode.isSelected("Legit");
    }

    public static WebAura getInstance() {
        return Instance.get(WebAura.class);
    }

    public static boolean isEntityWebbed(LivingEntity entity) {
        if (entity == null || mc.world == null) return false;
        Box box = entity.getBoundingBox().contract(0.05);
        for (BlockPos pos : BlockPos.iterate(
                MathHelper.floor(box.minX), MathHelper.floor(box.minY), MathHelper.floor(box.minZ),
                MathHelper.floor(box.maxX), MathHelper.floor(box.maxY), MathHelper.floor(box.maxZ))) {
            if (mc.world.getBlockState(pos).isOf(Blocks.COBWEB)) return true;
        }
        return false;
    }

    @Override
    public void activate() {
        super.activate();
        reset();
        sentPlaces = 0;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        targetSelector.releaseTarget();
        reset();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        reset();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        reset();
    }

    @EventHandler
    public void onLeave(GameLeftEvent event) {
        reset();
    }

    private void reset() {
        clearPendingAndReleaseAngle();
        tick = -1;
        renderPos = null;
        lastLavaAnchor = null;
        commitPos = null;
        commitTarget = null;
        commitTick = Integer.MIN_VALUE;
        lastPlaceYaw = Float.NaN;
        lastPlaceTick = Integer.MIN_VALUE;
        placeYawFlip = 0;
        lavaTracker.resetAll();
        pendingPlaces.clear();
        pendingBlocks.clear();
        webPlacementCache.clear();
        placementCacheTick = -1;
        targetMotion.clear();
    }

    public boolean hasActiveLava() {
        return isState() && lavaTracker.isActive();
    }

    public boolean isCommittedToPlace() {
        if (!isState() || commitPos == null || mc.player == null || mc.world == null) return false;
        if (mc.player.age - commitTick > 2 || isAlreadyWebbed(commitPos)) {
            commitPos = null;
            commitTarget = null;
            return false;
        }
        return true;
    }

    public boolean wantsPriorityOverCrystal(LivingEntity crystalTarget, boolean hasLiveBlast,
                                            boolean hasLethalBlast, float bestShotDamage) {
        if (!isState() || mc.player == null || mc.world == null) return false;
        long now = System.currentTimeMillis();
        targetMotion.update();
        prunePending(now);
        syncLavaTracker(now);
        if (lavaTracker.isActive()) return !hasLethalBlast;
        if (hasLiveBlast || hasLethalBlast || crystalTarget == null) return false;
        if (CombatLock.isUtilityBusy() || CombatLock.isTotemBusy() || CombatLock.isInteractionBlocked()
                || CombatLock.isEating() || CombatLock.hasPendingSlotRestore() || CombatLock.didMeleeAttackThisTick()) {
            return false;
        }
        if (resolveTarget() != crystalTarget) return false;
        if (isCommittedToPlace() && commitTarget == crystalTarget && hasCobweb()) {
            return findPlaceForBlock(commitPos, false) != null;
        }
        WebMode webMode = resolveWebMode();
        if (webMode == WebMode.OFF || !hasCobweb()) return false;
        boolean webbed = isEntityWebbed(crystalTarget);
        if (webbed && !webMode.includesHead()) return false;
        boolean escaping = !webbed && (targetMotion.velocity(crystalTarget).horizontalLengthSquared() > 0.008 || bestShotDamage <= 0.0f);
        if (!CrystalTactics.preferWebOverOffense(true, false, false, bestShotDamage, 4.0f, escaping)) {
            return false;
        }
        return findWebPlacement(crystalTarget, webMode) != null;
    }

    private void clearPendingAndReleaseAngle() {
        pendingAction = null;
        plannedTarget = null;
        CombatLock.release(this);
        AngleConnection.INSTANCE.release(this);
    }

    @EventHandler(Priority.LOW)
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null || !isState()) return;
        if (event.getType() == EventType.ON) {
            PlannedAction action = pendingAction;
            pendingAction = null;
            if (action != null && tick == mc.player.age) {
                executePlannedAction(action);
            }
            return;
        }
        if (event.getType() != EventType.PRE || tick == mc.player.age) return;
        tick = mc.player.age;

        long now = System.currentTimeMillis();
        targetMotion.update();
        prunePending(now);
        syncLavaTracker(now);

        pendingAction = null;
        plannedTarget = null;
        CombatLock.release(this);

        if (CombatLock.shouldPauseBlockModule(this, true)) {
            renderPos = null;
            AngleConnection.INSTANCE.release(this);
            return;
        }

        PlannedAction action = planStandaloneAction(now);
        if (action == null) {
            renderPos = null;
            AngleConnection.INSTANCE.release(this);
            return;
        }

        boolean meleeAttacked = CombatLock.didMeleeAttackThisTick();
        boolean pendingRestore = CombatLock.hasPendingSlotRestore();
        boolean macePending = CombatLock.isMaceEquipPending();
        boolean meleeUrgent = CombatLock.isMeleeUrgent();
        boolean highValueMelee = CombatLock.isHighValueMeleeImminent();
        boolean alreadyControlling = CombatLock.ownedRotationRecently(this, 1)
                || AngleConnection.INSTANCE.isControlledBy(this);
        boolean serverAimReady = rotations.isSelected("None") || isServerAimingValidFor(action, safeServerAngle());

        if (WebTrapPlanner.shouldYieldToMelee(
                action.kind,
                meleeAttacked,
                pendingRestore,
                macePending,
                meleeUrgent,
                highValueMelee,
                true,
                alreadyControlling,
                serverAimReady)) {
            renderPos = null;
            AngleConnection.INSTANCE.release(this);
            return;
        }

        if (!CombatLock.tryAcquireRotation(this)) {
            renderPos = null;
            AngleConnection.INSTANCE.release(this);
            return;
        }
        if (action.kind != ActionKind.LAVA_HOLD && !CombatLock.tryLockAction(this)) {
            CombatLock.release(this);
            renderPos = null;
            AngleConnection.INSTANCE.release(this);
            return;
        }

        if (action.kind == ActionKind.WEB || action.kind == ActionKind.LAVA_POUR) {
            if (commitPos == null || !commitPos.equals(action.data.placePos) || commitTarget != plannedTarget) {
                commitPos = action.data.placePos.toImmutable();
                commitTarget = plannedTarget;
                commitTick = tick;
            }
        } else {
            commitPos = null;
            commitTarget = null;
        }

        renderPos = action.data.placePos;
        pendingAction = action;
        rotatePlanned(action, this);
    }

    private WebMode resolveWebMode() {
        return actions.isSelected("Паутина") ? WebMode.fromSetting(mode.getSelected()) : WebMode.OFF;
    }

    PlaceData plan(LivingEntity target) {
        long now = System.currentTimeMillis();
        targetMotion.update();
        prunePending(now);
        renderPos = null;
        if (!isState() || !hasCobweb() || target == null || resolveTarget() != target) return null;
        WebMode webMode = resolveWebMode();
        if (webMode == WebMode.OFF) return null;
        PlaceData data = findWebPlacement(target, webMode);
        if (data != null) renderPos = data.placePos;
        return data;
    }

    void rotate(PlaceData place, ModuleStructure owner) {
        if (place == null) return;
        rotateToAim(place.aimSpot, null, owner);
    }

    boolean executePlace(PlaceData data, ModuleStructure owner) {
        if (!isState() || data == null || mc.player == null || mc.world == null || mc.interactionManager == null) return false;
        if (CombatLock.isInteractionBlocked() || CombatLock.isUtilityBusy() || CombatLock.isTotemBusy()
                || CombatLock.hasPendingSlotRestore() || CombatLock.isActionLockedByOther(owner)) return false;
        if (isAlreadyWebbed(data.placePos) || !mc.world.getBlockState(data.placePos).isReplaceable()
                || intersectsSelf(data.placePos) || intersectsFriend(data.placePos)) return false;
        AutoCrystal crystal = AutoCrystal.getInstance();
        if (crystal != null && crystal.isState() && crystal.reserves(data.placePos)) return false;
        BlockHitResult hit = resolveExecutionBlockHit(data, false);
        if (hit == null) return false;
        if (!rotations.isSelected("None") && !AngleConnection.INSTANCE.isControlledBy(owner)) return false;
        int slot = findItemSlot(Items.COBWEB, false);
        if (slot == Integer.MIN_VALUE || !CombatLock.tryLockAction(owner)) return false;
        Hand hand = slot == -1 ? Hand.OFF_HAND : Hand.MAIN_HAND;
        if (!CombatLock.withSlotSwap(slot, isLegitSwap(), () -> {
            PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerInteractBlockC2SPacket(hand, hit, seq));
            mc.player.swingHand(hand);
        })) return false;
        markPlaceYaw();
        commitPos = null;
        commitTarget = null;
        pendingPlaces.put(data.placePos.toImmutable(), System.currentTimeMillis());
        sentPlaces++;
        return true;
    }

    public int getSentPlaces() {
        return sentPlaces;
    }

    @EventHandler
    public void onRender3D(WorldRenderEvent event) {
        if (!isState() || !render.isValue() || renderPos == null || mc.world == null) return;
        Box box = new Box(renderPos).expand(0.0025);
        int col = Palette.accent();
        int rgb = col & 0x00FFFFFF;
        float alpha = 0.55f;
        float time = (System.currentTimeMillis() % 1_000_000L) / 1000.0f;

        WaterCaustic3D.begin();
        WaterCaustic3D.box(box);
        if (!WaterCaustic3D.end(event.getStack(), rgb, 0xFFFFFF, alpha, time, 1.0f, "Aurora")) {
            Render3D.drawBox(box, ColorUtil.applyAlpha(rgb, alpha), 1.4f, false, true, false);
        }
    }

    private PlannedAction planStandaloneAction(long now) {
        if (lavaTracker.isActive()) {
            PlannedAction lavaAction = planActiveLava(now);
            if (lavaAction != null) return lavaAction;
        }

        LivingEntity target = resolveTarget();
        if (target == null) return null;
        plannedTarget = target;

        Box currentBox = target.getBoundingBox();
        Box predBox = predictTargetBox(target);
        Vec3d predCenter = new Vec3d(predBox.getCenter().x, predBox.minY, predBox.getCenter().z);
        boolean falling = !target.isOnGround() && target.getVelocity().y < -0.05;
        List<BlockPos> feetCells = WebTrapPlanner.collectFootCells(currentBox, target.getEntityPos(), predCenter, falling);
        if (feetCells.isEmpty()) return null;

        List<BlockPos> currFeetCells = WebTrapPlanner.collectHorizontalCells(currentBox, WebTrapPlanner.resolveFeetY(currentBox.minY));
        BlockPos existingFeetWeb = findExistingWeb(currFeetCells);
        BlockPos anchorFeet = existingFeetWeb != null ? existingFeetWeb : feetCells.get(0);

        WebMode webMode = resolveWebMode();
        boolean hasWeb = hasCobweb();

        boolean currentlyWebbedAtFeet = existingFeetWeb != null || isAnyWorldOrPendingWeb(currFeetCells);
        boolean predWebbed = isBoxCoveredByWeb(predBox) && isPrimaryCenterWebbed(predBox);
        boolean needFeetWeb = webMode.includesFeet() && (!currentlyWebbedAtFeet || !predWebbed);

        if (needFeetWeb && hasWeb) {
            PlaceData webPlace = bestFeetPlacement(feetCells, currentBox, predBox);
            if (webPlace != null) return new PlannedAction(ActionKind.WEB, webPlace);
            PlannedAction support = tryPlanSupport(feetCells.get(0), anchorFeet);
            if (support != null) return support;
        }

        PlannedAction lavaPour = tryPlanLavaPour(now, anchorFeet, currFeetCells, feetCells);
        if (lavaPour != null) return lavaPour;

        boolean lavaPendingForAnchor = actions.isSelected("Лава")
                && (lavaTracker.isActive()
                || (findItemSlot(Items.LAVA_BUCKET) != Integer.MIN_VALUE
                    && !anchorFeet.equals(lastLavaAnchor)
                    && lavaTracker.canStartNewPour(now, LAVA_COOLDOWN_MS)
                    && canPourLavaInto(anchorFeet.up())));
        if (webMode.includesHead() && hasWeb && !(webMode == WebMode.FEET_AND_HEAD && lavaPendingForAnchor)) {
            BlockPos headPos = anchorFeet.up();
            if (!isAlreadyWebbed(headPos) && !isReservedByCrystal(headPos) && !intersectsSelf(headPos)) {
                PlaceData headPlace = findPlaceForBlock(headPos, false);
                if (headPlace != null) {
                    return new PlannedAction(ActionKind.WEB, headPlace);
                }
            }
        }

        if (actions.isSelected("Блоки")) {
            if (shouldDeferBlocksForCombo(now, anchorFeet, feetCells, currFeetCells, needFeetWeb)) {
                return null;
            }
            int blockSlot = findBestBlockSlot();
            if (blockSlot != Integer.MIN_VALUE) {
                Block sampleBlock = getBlockForSlot(blockSlot);
                if (sampleBlock != null) {
                    Set<SurroundZone> zones = getActiveSurroundZones();
                    Vec3d vel = targetMotion.velocity(target);
                    Vec3d offset = target.getEntityPos().subtract(anchorFeet.getX() + 0.5, target.getY(), anchorFeet.getZ() + 0.5);
                    Vec3d escapeDir = new Vec3d(offset.x + vel.x * 2.0, 0.0, offset.z + vel.z * 2.0);
                    List<SurroundCandidate> candidates = WebTrapPlanner.collectSurroundCandidates(
                            anchorFeet, mc.player.getEntityPos(), escapeDir, zones, boxMode.isSelected("С окном для ударов"));
                    for (SurroundCandidate candidate : candidates) {
                        BlockPos pos = candidate.pos();
                        if (!canPlaceSurroundBlock(pos, sampleBlock)) continue;
                        PlaceData place = findPlaceForBlock(pos, true);
                        if (place != null) {
                            return new PlannedAction(ActionKind.SURROUND_BLOCK, place);
                        }
                        if (zones.contains(SurroundZone.SUPPORT)) {
                            PlannedAction support = tryPlanSupport(pos, anchorFeet);
                            if (support != null) return support;
                        }
                    }
                }
            }
        }

        return null;
    }

    private PlannedAction tryPlanLavaPour(long now, BlockPos anchorFeet, List<BlockPos> currFeetCells, List<BlockPos> feetCells) {
        if (!actions.isSelected("Лава") || lavaTracker.isActive()
                || !lavaTracker.canStartNewPour(now, LAVA_COOLDOWN_MS)
                || findItemSlot(Items.LAVA_BUCKET) == Integer.MIN_VALUE) {
            return null;
        }
        boolean worldWebbed = isAnyWorldWeb(currFeetCells) || isAnyWorldWeb(feetCells);
        if (!worldWebbed) return null;

        List<BlockPos> candidates = new ArrayList<>(4);
        candidates.add(anchorFeet.up());
        for (BlockPos cell : currFeetCells) {
            if (mc.world.getBlockState(cell).isOf(Blocks.COBWEB)) {
                BlockPos above = cell.up();
                if (!candidates.contains(above)) candidates.add(above);
            }
        }
        if (mc.world.getBlockState(anchorFeet.up()).isOf(Blocks.COBWEB) && !candidates.contains(anchorFeet)) {
            candidates.add(anchorFeet);
        }
        for (BlockPos lavaPos : candidates) {
            if (!canPourLavaInto(lavaPos)) continue;
            PlaceData lavaHit = findLavaPourHit(lavaPos, lavaPos.down());
            if (lavaHit != null) {
                return new PlannedAction(ActionKind.LAVA_POUR, lavaHit);
            }
        }
        return null;
    }

    private PlannedAction planActiveLava(long now) {
        BlockPos lavaPos = lavaTracker.activePos();
        if (lavaPos == null) return null;
        double reach = getEffectiveReach();
        if (mc.player.getEyePos().distanceTo(lavaPos.toCenterPos()) > reach + 1.0) return null;

        int emptySlot = findItemSlot(Items.BUCKET);
        if (emptySlot != Integer.MIN_VALUE && lavaTracker.canAttemptPickup(now, 0L) && isLavaSource(lavaPos)) {
            PlaceData pickup = findLavaPickupHit(lavaPos);
            if (pickup != null) {
                return new PlannedAction(ActionKind.LAVA_PICKUP, pickup);
            }
        }
        if (lavaTracker.shouldHoldAim(now, 0L)) {
            Vec3d holdPoint = new Vec3d(lavaPos.getX() + 0.5, lavaPos.getY() + 0.35, lavaPos.getZ() + 0.5);
            return new PlannedAction(ActionKind.LAVA_HOLD, new PlaceData(lavaPos, lavaPos, Direction.UP, holdPoint, holdPoint));
        }
        return null;
    }

    private boolean shouldDeferBlocksForCombo(
            long now,
            BlockPos anchorFeet,
            List<BlockPos> feetCells,
            List<BlockPos> currFeetCells,
            boolean needFeetWeb) {
        if (lavaTracker.isActive()) return true;
        boolean hasWorldWeb = isAnyWorldWeb(currFeetCells) || isAnyWorldWeb(feetCells);
        if (needFeetWeb && hasCobweb() && !hasWorldWeb) {
            for (BlockPos cell : feetCells) {
                if (pendingPlaces.containsKey(cell) || findPlaceForBlock(cell, false) != null) {
                    return true;
                }
            }
        }
        if (actions.isSelected("Лава") && findItemSlot(Items.LAVA_BUCKET) != Integer.MIN_VALUE) {
            boolean alreadyDidAnchor = anchorFeet.equals(lastLavaAnchor);
            if (!alreadyDidAnchor && lavaTracker.canStartNewPour(now, LAVA_COOLDOWN_MS)) {
                BlockPos headPos = anchorFeet.up();
                boolean hasPendingWeb = !hasWorldWeb && (isAnyWorldOrPendingWeb(currFeetCells) || isAnyWorldOrPendingWeb(feetCells));
                if (canPourLavaInto(headPos)
                        && (hasWorldWeb || hasPendingWeb)
                        && findLavaPourHit(headPos, anchorFeet) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    private PlannedAction tryPlanSupport(BlockPos targetPos, BlockPos anchorFeet) {
        Set<SurroundZone> zones = getActiveSurroundZones();
        if (!actions.isSelected("Блоки") || !zones.contains(SurroundZone.SUPPORT)) return null;
        int blockSlot = findBestBlockSlot();
        if (blockSlot == Integer.MIN_VALUE) return null;
        Block sampleBlock = getBlockForSlot(blockSlot);
        if (sampleBlock == null) return null;

        BlockPos head = anchorFeet != null ? anchorFeet.up() : null;
        for (BlockPos candidate : WebTrapPlanner.collectSupportBridgeCandidates(targetPos, mc.player.getEntityPos())) {
            if (candidate.equals(anchorFeet) || candidate.equals(head)) continue;
            if (!canPlaceSurroundBlock(candidate, sampleBlock)) continue;
            PlaceData support = findPlaceForBlock(candidate, true);
            if (support != null) {
                return new PlannedAction(ActionKind.SURROUND_BLOCK, support);
            }
        }
        return null;
    }

    private void executePlannedAction(PlannedAction action) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || !isState()) return;
        if (CombatLock.isInteractionBlocked() || CombatLock.isUtilityBusy() || CombatLock.isTotemBusy()
                || CombatLock.hasPendingSlotRestore() || CombatLock.isActionLockedByOther(this)) return;
        if (!rotations.isSelected("None") && !AngleConnection.INSTANCE.isControlledBy(this)) return;

        switch (action.kind) {
            case LAVA_HOLD -> {}
            case WEB -> {
                if (CombatLock.isValidEnemy(plannedTarget, range.getValue() + 2.0f)) {
                    executePlace(action.data, this);
                }
            }
            case LAVA_POUR -> executeLavaPour(action.data);
            case LAVA_PICKUP -> executeLavaPickup(action.data);
            case SURROUND_BLOCK -> executeSurroundBlock(action.data);
        }
    }

    private boolean executeLavaPour(PlaceData data) {
        if (!CombatLock.isValidEnemy(plannedTarget, range.getValue() + 2.0f)) return false;
        BlockPos headPos = data.placePos;
        if (!canPourLavaInto(headPos)) return false;

        Angle sendAngle = resolveItemUseAngleForPour(data);
        if (sendAngle == null) return false;

        int slot = findItemSlot(Items.LAVA_BUCKET, false);
        if (slot == Integer.MIN_VALUE || !CombatLock.tryLockAction(this)) return false;
        Hand hand = slot == -1 ? Hand.OFF_HAND : Hand.MAIN_HAND;

        if (!CombatLock.withSlotSwap(slot, isLegitSwap(), () -> {
            PlayerInteractionHelper.interactItem(hand, sendAngle);
            mc.player.swingHand(hand);
        })) return false;

        lavaTracker.onPourSent(headPos, System.currentTimeMillis());
        lastLavaAnchor = headPos.down().toImmutable();
        commitPos = null;
        commitTarget = null;
        return true;
    }

    private boolean executeLavaPickup(PlaceData data) {
        BlockPos lavaPos = data.placePos;
        if (!isLavaSource(lavaPos)) return false;

        Angle sendAngle = resolveItemUseAngleForPickup(data);
        if (sendAngle == null) return false;

        int slot = findItemSlot(Items.BUCKET, false);
        if (slot == Integer.MIN_VALUE || !CombatLock.tryLockAction(this)) return false;
        Hand hand = slot == -1 ? Hand.OFF_HAND : Hand.MAIN_HAND;

        if (!CombatLock.withSlotSwap(slot, isLegitSwap(), () -> {
            PlayerInteractionHelper.interactItem(hand, sendAngle);
            mc.player.swingHand(hand);
        })) return false;

        lavaTracker.onDrainSent(System.currentTimeMillis());
        return true;
    }

    private boolean executeSurroundBlock(PlaceData data) {
        int slot = findBestBlockSlot(false);
        Block block = getBlockForSlot(slot);
        if (block == null || !canPlaceSurroundBlock(data.placePos, block)) return false;
        BlockHitResult hit = resolveExecutionBlockHit(data, true);
        if (hit == null || !CombatLock.tryLockAction(this)) return false;

        Hand hand = slot == -1 ? Hand.OFF_HAND : Hand.MAIN_HAND;
        if (!CombatLock.withSlotSwap(slot, isLegitSwap(), () -> {
            PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerInteractBlockC2SPacket(hand, hit, seq));
            mc.player.swingHand(hand);
        })) return false;

        markPlaceYaw();
        pendingBlocks.put(data.placePos.toImmutable(), System.currentTimeMillis());
        sentPlaces++;
        return true;
    }

    private Angle resolveItemUseAngleForPour(PlaceData data) {
        if (rotations.isSelected("None")) {
            return MathAngle.calculateAngle(data.aimSpot);
        }
        Angle server = safeServerAngle();
        BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.NONE);
        if (bhr == null || !bhr.getBlockPos().offset(bhr.getSide()).equals(data.placePos)) return null;
        BlockState hitState = mc.world.getBlockState(bhr.getBlockPos());
        if (hitState.isAir() || hitState.isReplaceable() || isInteractable(bhr.getBlockPos(), hitState.getBlock())) {
            return null;
        }
        return mc.player.getEyePos().distanceTo(bhr.getPos()) <= getEffectiveReach() ? server : null;
    }

    private Angle resolveItemUseAngleForPickup(PlaceData data) {
        if (rotations.isSelected("None")) {
            return MathAngle.calculateAngle(data.aimSpot);
        }
        Angle server = safeServerAngle();
        BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.SOURCE_ONLY);
        if (bhr == null || !bhr.getBlockPos().equals(data.placePos) || !isLavaSource(data.placePos)) {
            return null;
        }
        return mc.player.getEyePos().distanceTo(bhr.getPos()) <= getEffectiveReach() ? server : null;
    }

    private BlockHitResult resolveExecutionBlockHit(PlaceData data, boolean allowCobwebNeighbor) {
        if (rotations.isSelected("None")) {
            BlockState nState = mc.world.getBlockState(data.neighbor);
            if (nState.isAir() || nState.isReplaceable() || (!allowCobwebNeighbor && nState.isOf(Blocks.COBWEB))) return null;
            if (isInteractable(data.neighbor, nState.getBlock())) return null;
            if (mc.player.getEyePos().distanceTo(data.hitSpot) > getEffectiveReach()) return null;
            return new BlockHitResult(data.hitSpot, data.face, data.neighbor, false);
        }
        Angle server = safeServerAngle();
        BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.NONE);
        if (bhr == null || mc.player.getEyePos().distanceTo(bhr.getPos()) > getEffectiveReach()) return null;
        BlockPos hitNeighbor = bhr.getBlockPos();
        if (!hitNeighbor.offset(bhr.getSide()).equals(data.placePos)) return null;
        BlockState hitState = mc.world.getBlockState(hitNeighbor);
        if (hitState.isAir() || hitState.isReplaceable() || isInteractable(hitNeighbor, hitState.getBlock())) return null;
        if (!allowCobwebNeighbor && hitState.isOf(Blocks.COBWEB)) return null;
        return bhr;
    }

    private BlockHitResult raycastServer(Angle angle, RaycastContext.FluidHandling fluidHandling) {
        Vec3d eye = mc.player.getEyePos();
        double reach = getEffectiveReach();
        Vec3d end = eye.add(angle.toVector().multiply(reach));
        HitResult hit = mc.world.raycast(new RaycastContext(
                eye, end, RaycastContext.ShapeType.OUTLINE, fluidHandling, mc.player));
        if (hit instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            return bhr;
        }
        return null;
    }

    private void rotatePlanned(PlannedAction action, ModuleStructure owner) {
        if (rotations.isSelected("None")) {
            AngleConnection.INSTANCE.release(owner);
            return;
        }
        Angle server = safeServerAngle();
        Angle desired = isServerAimingValidFor(action, server) ? server : MathAngle.calculateAngle(action.data.aimSpot);
        if (action.kind == ActionKind.WEB || action.kind == ActionKind.SURROUND_BLOCK) {
            desired = avoidDuplicateYaw(desired, server, action);
        }
        rotateToAim(action.data.aimSpot, desired, owner);
    }

    private Angle avoidDuplicateYaw(Angle desired, Angle server, PlannedAction action) {
        if (desired == null || server == null || action == null) return desired;
        float gcd = MathAngle.liveGcd();
        if (!CrystalAntiCheat.needsYawBreak(desired.getYaw(), desired.getPitch(),
                server.getYaw(), server.getPitch(), lastPlaceYaw, tick - lastPlaceTick, gcd, true)) {
            return desired;
        }
        for (float candYaw : CrystalAntiCheat.yawNudgeCandidates(desired.getYaw(), gcd, ++placeYawFlip)) {
            Angle cand = new Angle(candYaw, desired.getPitch());
            if (isServerAimingValidFor(action, cand)) return cand;
        }
        return desired;
    }

    private void markPlaceYaw() {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        lastPlaceYaw = server != null ? server.getYaw() : (mc.player != null ? mc.player.getYaw() : Float.NaN);
        lastPlaceTick = tick;
    }

    private void rotateToAim(Vec3d aimSpot, Angle keepAngle, ModuleStructure owner) {
        if (rotations.isSelected("None")) {
            AngleConnection.INSTANCE.release(owner);
            return;
        }
        AngleConfig cfg = switch (rotations.getSelected()) {
            case "Packet" -> CombatLock.PACKET_CONFIG;
            case "Aura" -> resolveAuraAngleConfig();
            default -> CombatLock.LEGIT_CONFIG;
        };
        Angle targetAngle = keepAngle != null ? keepAngle : MathAngle.calculateAngle(aimSpot);
        AngleConnection.INSTANCE.setRampUpFactor(1);
        AngleConnection.INSTANCE.rotateTo(targetAngle, 1, cfg, TaskPriority.CRUCIAL_FOR_PLAYER_LIFE, owner);
    }

    private boolean isServerAimingValidFor(PlannedAction action, Angle server) {
        return switch (action.kind) {
            case LAVA_PICKUP -> {
                BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.SOURCE_ONLY);
                yield bhr != null && bhr.getBlockPos().equals(action.data.placePos);
            }
            case LAVA_POUR -> {
                BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.NONE);
                yield bhr != null && bhr.getBlockPos().offset(bhr.getSide()).equals(action.data.placePos)
                        && !isInteractable(bhr.getBlockPos(), mc.world.getBlockState(bhr.getBlockPos()).getBlock());
            }
            case WEB -> {
                BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.NONE);
                yield bhr != null && bhr.getBlockPos().offset(bhr.getSide()).equals(action.data.placePos)
                        && !mc.world.getBlockState(bhr.getBlockPos()).isOf(Blocks.COBWEB)
                        && !isInteractable(bhr.getBlockPos(), mc.world.getBlockState(bhr.getBlockPos()).getBlock());
            }
            case SURROUND_BLOCK -> {
                BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.NONE);
                yield bhr != null && bhr.getBlockPos().offset(bhr.getSide()).equals(action.data.placePos)
                        && !isInteractable(bhr.getBlockPos(), mc.world.getBlockState(bhr.getBlockPos()).getBlock());
            }
            case LAVA_HOLD -> {
                BlockHitResult bhr = raycastServer(server, RaycastContext.FluidHandling.SOURCE_ONLY);
                if (bhr != null && bhr.getBlockPos().equals(action.data.placePos)) yield true;
                Box fluidBox = new Box(action.data.placePos).contract(0.08, 0.12, 0.08);
                Vec3d eye = mc.player.getEyePos();
                if (fluidBox.contains(eye)
                        || fluidBox.raycast(eye, eye.add(server.toVector().multiply(getEffectiveReach()))).isPresent()) {
                    yield true;
                }
                double diff = AngleConnection.computeRotationDifference(server, MathAngle.calculateAngle(action.data.aimSpot));
                yield diff < 4.0;
            }
        };
    }

    private Angle safeServerAngle() {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        return server != null ? server : MathAngle.cameraAngle();
    }

    private AngleConfig resolveAuraAngleConfig() {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            return aura.getRotationConfig();
        }
        return CombatLock.LEGIT_CONFIG;
    }

    private PlaceData findWebPlacement(LivingEntity target, WebMode webMode) {
        Box currentBox = target.getBoundingBox();
        Box predBox = predictTargetBox(target);
        Vec3d predCenter = new Vec3d(predBox.getCenter().x, predBox.minY, predBox.getCenter().z);
        boolean falling = !target.isOnGround() && target.getVelocity().y < -0.05;
        List<BlockPos> feetCells = WebTrapPlanner.collectFootCells(currentBox, target.getEntityPos(), predCenter, falling);
        if (feetCells.isEmpty()) return null;

        List<BlockPos> currFeetCells = WebTrapPlanner.collectHorizontalCells(currentBox, WebTrapPlanner.resolveFeetY(currentBox.minY));
        BlockPos existingFeetWeb = findExistingWeb(currFeetCells);
        BlockPos anchorFeet = existingFeetWeb != null ? existingFeetWeb : feetCells.get(0);

        if (webMode.includesFeet()) {
            boolean currentlyWebbedAtFeet = existingFeetWeb != null || isAnyWorldOrPendingWeb(currFeetCells);
            if (!currentlyWebbedAtFeet || !isBoxCoveredByWeb(predBox) || !isPrimaryCenterWebbed(predBox)) {
                PlaceData place = bestFeetPlacement(feetCells, currentBox, predBox);
                if (place != null) return place;
            }
        }
        if (webMode.includesHead()) {
            BlockPos head = anchorFeet.up();
            if (!isAlreadyWebbed(head) && !isReservedByCrystal(head) && !intersectsSelf(head)) {
                return findPlaceForBlock(head, false);
            }
        }
        return null;
    }

    private PlaceData findLavaPourHit(BlockPos headPos, BlockPos feetPos) {
        Vec3d eye = mc.player.getEyePos();
        double reach = getEffectiveReach();
        double maxReachSq = MathHelper.square(reach);
        Box fluidBox = new Box(
                headPos.getX() + 0.08, headPos.getY() + 0.05, headPos.getZ() + 0.08,
                headPos.getX() + 0.92, headPos.getY() + 0.85, headPos.getZ() + 0.92);

        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server != null) {
            Vec3d dir = server.toVector();
            BlockHitResult srvHit = raycastServer(server, RaycastContext.FluidHandling.NONE);
            if (srvHit != null && eye.squaredDistanceTo(srvHit.getPos()) <= maxReachSq
                    && srvHit.getBlockPos().offset(srvHit.getSide()).equals(headPos)) {
                BlockState hitState = mc.world.getBlockState(srvHit.getBlockPos());
                if (!hitState.isAir() && !hitState.isReplaceable() && !isInteractable(srvHit.getBlockPos(), hitState.getBlock())
                        && (fluidBox.contains(eye) || fluidBox.raycast(eye, eye.add(dir.multiply(reach))).isPresent())) {
                    return new PlaceData(headPos, srvHit.getBlockPos(), srvHit.getSide(), srvHit.getPos(), srvHit.getPos());
                }
            }
        }

        BlockState feetState = mc.world.getBlockState(feetPos);
        if (!feetState.isAir() && !feetState.isReplaceable() && !isInteractable(feetPos, feetState.getBlock())) {
            PlaceData upOnFeet = probeFace(eye, headPos, feetPos, feetState, Direction.UP, maxReachSq, fluidBox);
            if (upOnFeet != null) return upOnFeet;
        }

        PlaceData best = null;
        double bestScore = Double.MAX_VALUE;
        Angle refAngle = server != null ? server : MathAngle.cameraAngle();
        for (Direction dir : PLACE_DIRS) {
            BlockPos neighbor = headPos.offset(dir);
            BlockState neighborState = mc.world.getBlockState(neighbor);
            if (neighborState.isAir() || neighborState.isReplaceable()
                    || isInteractable(neighbor, neighborState.getBlock())) continue;
            PlaceData candidate = probeFace(eye, headPos, neighbor, neighborState, dir.getOpposite(), maxReachSq, fluidBox);
            if (candidate != null) {
                Vec3d rayDir = candidate.aimSpot.subtract(eye).normalize();
                boolean dualAim = fluidBox.contains(eye) || fluidBox.raycast(eye, eye.add(rayDir.multiply(reach))).isPresent();
                double rotDiff = AngleConnection.computeRotationDifference(refAngle, MathAngle.calculateAngle(candidate.aimSpot));
                double score = (dualAim ? 0.0 : 25.0) + eye.squaredDistanceTo(candidate.aimSpot) + rotDiff * 0.035;
                if (score < bestScore) {
                    bestScore = score;
                    best = candidate;
                }
            }
        }
        return best;
    }

    private PlaceData findLavaPickupHit(BlockPos lavaPos) {
        Vec3d eye = mc.player.getEyePos();
        double reach = getEffectiveReach();
        double maxReachSq = MathHelper.square(reach);

        Angle server = safeServerAngle();
        BlockHitResult existing = raycastServer(server, RaycastContext.FluidHandling.SOURCE_ONLY);
        if (existing != null && existing.getBlockPos().equals(lavaPos) && isLavaSource(lavaPos)
                && eye.squaredDistanceTo(existing.getPos()) <= maxReachSq) {
            return new PlaceData(lavaPos, lavaPos, existing.getSide(), existing.getPos(), existing.getPos());
        }

        for (double[] probe : LAVA_PROBES) {
            Vec3d spot = new Vec3d(lavaPos.getX() + probe[0], lavaPos.getY() + probe[1], lavaPos.getZ() + probe[2]);
            if (eye.squaredDistanceTo(spot) > maxReachSq) continue;
            HitResult hit = mc.world.raycast(new RaycastContext(
                    eye, spot, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.SOURCE_ONLY, mc.player));
            if (hit instanceof BlockHitResult bhr
                    && bhr.getType() == HitResult.Type.BLOCK
                    && bhr.getBlockPos().equals(lavaPos)) {
                return new PlaceData(lavaPos, lavaPos, bhr.getSide(), spot, bhr.getPos());
            }
        }
        return null;
    }

    private PlaceData findPlaceForBlock(BlockPos placePos, boolean allowCobwebNeighbor) {
        if (allowCobwebNeighbor) return computePlaceForBlock(placePos, true);
        if (placementCacheTick != mc.player.age) {
            placementCacheTick = mc.player.age;
            webPlacementCache.clear();
        }
        if (!webPlacementCache.containsKey(placePos)) {
            webPlacementCache.put(placePos.toImmutable(), computePlaceForBlock(placePos, false));
        }
        return webPlacementCache.get(placePos);
    }

    private PlaceData bestFeetPlacement(List<BlockPos> cells, Box current, Box predicted) {
        PlaceData best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        Angle reference = safeServerAngle();
        BlockHitResult srvHit = raycastServer(reference, RaycastContext.FluidHandling.NONE);
        BlockPos srvPlacePos = null;
        if (srvHit != null && mc.player.getEyePos().distanceTo(srvHit.getPos()) <= getEffectiveReach()) {
            BlockState nState = mc.world.getBlockState(srvHit.getBlockPos());
            if (!nState.isAir() && !nState.isReplaceable() && !nState.isOf(Blocks.COBWEB)
                    && !isInteractable(srvHit.getBlockPos(), nState.getBlock())) {
                srvPlacePos = srvHit.getBlockPos().offset(srvHit.getSide());
            }
        }
        boolean activeCommit = isCommittedToPlace();
        for (BlockPos cell : cells) {
            if (isAlreadyWebbed(cell) || isReservedByCrystal(cell) || intersectsSelf(cell) || intersectsFriend(cell)) continue;
            PlaceData place = findPlaceForBlock(cell, false);
            if (place == null) continue;
            double turn = AngleConnection.computeRotationDifference(reference, MathAngle.calculateAngle(place.aimSpot));
            double score = WebTrapPlanner.scoreWebCell(current, predicted, cell, turn,
                    !mc.world.getFluidState(cell).isEmpty())
                    + WebTrapPlanner.commitBonus(activeCommit && cell.equals(commitPos), cell.equals(srvPlacePos));
            if (score > bestScore) { bestScore = score; best = place; }
        }
        return best;
    }

    private PlaceData computePlaceForBlock(BlockPos placePos, boolean allowCobwebNeighbor) {
        if (!mc.world.getWorldBorder().contains(placePos) || mc.world.isOutOfHeightLimit(placePos)) return null;
        BlockState state = mc.world.getBlockState(placePos);
        if (!state.isReplaceable() || state.isOf(Blocks.COBWEB)) return null;

        Vec3d eye = mc.player.getEyePos();
        double maxReachSq = MathHelper.square(getEffectiveReach());

        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server != null) {
            BlockHitResult srvHit = raycastServer(server, RaycastContext.FluidHandling.NONE);
            if (srvHit != null && eye.squaredDistanceTo(srvHit.getPos()) <= maxReachSq) {
                BlockPos hitNeighbor = srvHit.getBlockPos();
                if (hitNeighbor.offset(srvHit.getSide()).equals(placePos)) {
                    BlockState hitState = mc.world.getBlockState(hitNeighbor);
                    boolean isCobweb = hitState.isOf(Blocks.COBWEB);
                    if (!hitState.isAir() && !hitState.isReplaceable()
                            && (allowCobwebNeighbor || !isCobweb)
                            && !isInteractable(hitNeighbor, hitState.getBlock())) {
                        return new PlaceData(placePos, hitNeighbor, srvHit.getSide(), srvHit.getPos(), srvHit.getPos());
                    }
                }
            }
        }

        Angle refAngle = server != null ? server : MathAngle.cameraAngle();
        PlaceData best = null;
        double bestScore = Double.MAX_VALUE;

        for (Direction dir : PLACE_DIRS) {
            BlockPos neighbor = placePos.offset(dir);
            BlockState neighborState = mc.world.getBlockState(neighbor);
            if (neighborState.isAir() || neighborState.isReplaceable()) continue;
            boolean isCobweb = neighborState.isOf(Blocks.COBWEB);
            if (!allowCobwebNeighbor && isCobweb) continue;
            if (isInteractable(neighbor, neighborState.getBlock())) continue;

            Direction face = dir.getOpposite();
            PlaceData candidate = probeFace(eye, placePos, neighbor, neighborState, face, maxReachSq, null);
            if (candidate != null) {
                double rotDiff = AngleConnection.computeRotationDifference(refAngle, MathAngle.calculateAngle(candidate.aimSpot));
                double score = eye.squaredDistanceTo(candidate.aimSpot)
                        + rotDiff * 0.035
                        + (dir == Direction.DOWN ? -1.5 : 0.0)
                        + (isCobweb ? 1.5 : 0.0);
                if (score < bestScore) {
                    bestScore = score;
                    best = candidate;
                }
            }
        }
        return best;
    }

    private PlaceData probeFace(
            Vec3d eye,
            BlockPos targetPos,
            BlockPos neighbor,
            BlockState neighborState,
            Direction face,
            double maxReachSq,
            Box dualAimBox) {
        VoxelShape shape = neighborState.getOutlineShape(mc.world, neighbor);
        if (shape.isEmpty()) return null;
        Box b = shape.getBoundingBox();

        double faceX = neighbor.getX() + (face == Direction.EAST ? b.maxX - 0.002 : face == Direction.WEST ? b.minX + 0.002 : (b.minX + b.maxX) * 0.5);
        double faceY = neighbor.getY() + (face == Direction.UP ? b.maxY - 0.002 : face == Direction.DOWN ? b.minY + 0.002 : (b.minY + b.maxY) * 0.5);
        double faceZ = neighbor.getZ() + (face == Direction.SOUTH ? b.maxZ - 0.002 : face == Direction.NORTH ? b.minZ + 0.002 : (b.minZ + b.maxZ) * 0.5);

        Vec3d toEye = eye.subtract(faceX, faceY, faceZ);
        if (toEye.x * face.getOffsetX() + toEye.y * face.getOffsetY() + toEye.z * face.getOffsetZ() < -0.05) {
            return null;
        }

        double uMin, uMax, vMin, vMax;
        switch (face.getAxis()) {
            case Y -> {
                uMin = neighbor.getX() + b.minX + 0.04;
                uMax = neighbor.getX() + b.maxX - 0.04;
                vMin = neighbor.getZ() + b.minZ + 0.04;
                vMax = neighbor.getZ() + b.maxZ - 0.04;
            }
            case X -> {
                uMin = neighbor.getY() + b.minY + 0.04;
                uMax = neighbor.getY() + b.maxY - 0.04;
                vMin = neighbor.getZ() + b.minZ + 0.04;
                vMax = neighbor.getZ() + b.maxZ - 0.04;
            }
            default -> {
                uMin = neighbor.getX() + b.minX + 0.04;
                uMax = neighbor.getX() + b.maxX - 0.04;
                vMin = neighbor.getY() + b.minY + 0.04;
                vMax = neighbor.getY() + b.maxY - 0.04;
            }
        }
        if (uMin > uMax) {
            double mid = (uMin + uMax) * 0.5;
            uMin = uMax = mid;
        }
        if (vMin > vMax) {
            double mid = (vMin + vMax) * 0.5;
            vMin = vMax = mid;
        }

        double maxReach = Math.sqrt(maxReachSq);
        PlaceData fallback = null;
        for (double[] uv : FACE_GRID) {
            double u = MathHelper.lerp(uv[0], uMin, uMax);
            double v = MathHelper.lerp(uv[1], vMin, vMax);
            Vec3d spot = switch (face.getAxis()) {
                case Y -> new Vec3d(u, faceY, v);
                case X -> new Vec3d(faceX, u, v);
                case Z -> new Vec3d(u, v, faceZ);
            };
            if (eye.squaredDistanceTo(spot) > maxReachSq) continue;

            HitResult hit = mc.world.raycast(new RaycastContext(
                    eye, spot, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit instanceof BlockHitResult bhr
                    && bhr.getType() == HitResult.Type.BLOCK
                    && bhr.getBlockPos().equals(neighbor)
                    && bhr.getSide() == face) {
                PlaceData data = new PlaceData(targetPos, neighbor, face, spot, bhr.getPos());
                if (dualAimBox == null) return data;
                if (fallback == null) fallback = data;
                Vec3d dir = spot.subtract(eye).normalize();
                if (dualAimBox.contains(eye) || dualAimBox.raycast(eye, eye.add(dir.multiply(maxReach))).isPresent()) {
                    return data;
                }
            }
        }
        return fallback;
    }

    private Box predictTargetBox(LivingEntity target) {
        Box base = target.getBoundingBox();
        if (isEntityWebbed(target)) return base;
        float stability = targetMotion.stability(target);
        float pingTicks = MathHelper.clamp(getPingMs() / 50.0f, 0.0f, 2.0f);
        float predTicks = MathHelper.clamp(PREDICTION_TICKS + pingTicks * 0.65f, 1.2f, 3.0f) * (0.65f + 0.35f * stability);
        int whole = MathHelper.floor(predTicks);
        float frac = predTicks - whole;
        Box b0 = whole == 0 ? base : targetMotion.predict(target, whole);
        if (frac <= 0.01f) return b0;
        Box b1 = targetMotion.predict(target, whole + 1);
        double dx = (b1.minX - b0.minX) * frac;
        double dy = (b1.minY - b0.minY) * frac;
        double dz = (b1.minZ - b0.minZ) * frac;
        return b0.offset(dx, dy, dz);
    }

    private boolean canPlaceSurroundBlock(BlockPos pos, Block sampleBlock) {
        if (!mc.world.getWorldBorder().contains(pos) || mc.world.isOutOfHeightLimit(pos)) return false;
        if (pendingBlocks.containsKey(pos) || isReservedByCrystal(pos)) return false;
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isReplaceable() || state.isOf(Blocks.COBWEB)) return false;
        if (intersectsSelf(pos)) return false;
        return mc.world.canPlace(sampleBlock.getDefaultState(), pos, ShapeContext.of(mc.player));
    }

    private boolean canPourLavaInto(BlockPos pos) {
        if (!mc.world.getWorldBorder().contains(pos) || mc.world.isOutOfHeightLimit(pos)) return false;
        if (isReservedByCrystal(pos)) return false;
        if (intersectsSelf(pos) || mc.player.getBoundingBox().expand(0.35).intersects(new Box(pos))) return false;
        BlockState state = mc.world.getBlockState(pos);
        if (!state.getFluidState().isEmpty() || CrystalDamage.wouldFloodSpace(pos)) return false;
        return state.isAir() || (state.canBucketPlace(Fluids.LAVA) && state.isReplaceable());
    }

    private boolean isLavaSource(BlockPos pos) {
        FluidState fs = mc.world.getFluidState(pos);
        return fs.isIn(FluidTags.LAVA) && fs.isStill();
    }

    private boolean isReservedByCrystal(BlockPos pos) {
        AutoCrystal ac = AutoCrystal.getInstance();
        return ac != null && ac.isState() && ac.reserves(pos);
    }

    private boolean hasCobweb() {
        return findItemSlot(Items.COBWEB, true) != Integer.MIN_VALUE;
    }

    private int findItemSlot(Item item) {
        return findItemSlot(item, true);
    }

    private int findItemSlot(Item item, boolean allowSprintDrop) {
        if (mc.player.getOffHandStack().isOf(item)) return -1;
        int slot = CombatLock.resolveItemSlot(item, invSwap.isValue(), false, allowSprintDrop);
        return slot >= 0 ? slot : Integer.MIN_VALUE;
    }

    private int findBestBlockSlot() {
        return findBestBlockSlot(true);
    }

    private int findBestBlockSlot(boolean allowSprintDrop) {
        BlockPriority priority = BlockPriority.DURABLE_FIRST;
        int bestSlot = Integer.MIN_VALUE;
        int bestScore = Integer.MIN_VALUE;
        int offScore = scoreStackAsBlock(mc.player.getOffHandStack(), priority, true, false);
        if (offScore > bestScore) {
            bestScore = offScore;
            bestSlot = -1;
        }
        int selected = mc.player.getInventory().getSelectedSlot();
        int serverSlot = PlayerInteractionHelper.serverSlot();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            int score = scoreStackAsBlock(stack, priority, false, true);
            if (score == Integer.MIN_VALUE) continue;
            if (i == serverSlot) score += 40;
            if (i == selected) score += 20;
            score += Math.min(32, stack.getCount() / 2);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        if (bestSlot >= 0) CombatLock.touchInvLease(bestSlot);
        if (!invSwap.isValue()) return bestSlot;
        int bestInvSlot = Integer.MIN_VALUE;
        int bestInvScore = bestScore;
        boolean needSprintDrop = false;
        int bridge = CombatLock.pickBridgeHotbarSlot(selected);
        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            int score = scoreStackAsBlock(stack, priority, false, false);
            if (score == Integer.MIN_VALUE) continue;
            score += Math.min(32, stack.getCount() / 2);
            if (score <= bestInvScore) continue;
            if (CombatLock.canSafeInvSwap(i, bridge)) {
                bestInvScore = score;
                bestInvSlot = i;
            } else if (bestSlot == Integer.MIN_VALUE && CombatLock.isInvStructurallySwappable(i, bridge)) {
                needSprintDrop = true;
            }
        }
        if (bestInvSlot != Integer.MIN_VALUE) return bestInvSlot;
        if (allowSprintDrop && needSprintDrop && bestSlot == Integer.MIN_VALUE) {
            CombatLock.requestSprintDrop(false);
        }
        return bestSlot;
    }

    private int scoreStackAsBlock(ItemStack stack, BlockPriority priority, boolean offhand, boolean hotbar) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem blockItem)) return Integer.MIN_VALUE;
        Block block = blockItem.getBlock();
        BlockState state = block.getDefaultState();
        boolean fullCube = state.isFullCube(mc.world, mc.player.getBlockPos());
        boolean excluded = block == Blocks.COBWEB
                || block == Blocks.TNT
                || block == Blocks.RESPAWN_ANCHOR
                || block == Blocks.SLIME_BLOCK
                || block == Blocks.HONEY_BLOCK
                || block == Blocks.MAGMA_BLOCK
                || block instanceof IceBlock
                || block instanceof DoorBlock
                || block instanceof TrapdoorBlock
                || block instanceof BedBlock
                || block instanceof ScaffoldingBlock;
        BlockTier tier = WebTrapPlanner.classifyBlock(
                fullCube,
                state.hasBlockEntity(),
                block instanceof FallingBlock,
                block.getBlastResistance(),
                excluded);
        boolean explicitObsidian = block == Blocks.OBSIDIAN || block == Blocks.CRYING_OBSIDIAN;
        return WebTrapPlanner.scoreBlockSlot(tier, priority, explicitObsidian, offhand, hotbar);
    }

    private Block getBlockForSlot(int slot) {
        if (slot == Integer.MIN_VALUE) return null;
        ItemStack stack = slot == -1 ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(slot);
        return stack.getItem() instanceof BlockItem bi ? bi.getBlock() : null;
    }

    private Set<SurroundZone> getActiveSurroundZones() {
        AutoCrystal ac = AutoCrystal.getInstance();
        boolean crystalActive = ac != null && ac.isState() && AutoCrystal.target != null
                && AutoCrystal.target == plannedTarget && ac.hasExplosiveSupply();
        if (boxMode.isSelected("Только ноги")) {
            return WebTrapPlanner.parseSurroundZones(!crystalActive, false, false, true);
        }
        return WebTrapPlanner.parseSurroundZones(!crystalActive, true, true, true);
    }

    private BlockPos findExistingWeb(List<BlockPos> cells) {
        for (BlockPos pos : cells) {
            if (isAlreadyWebbed(pos)) return pos;
        }
        return null;
    }

    private boolean isAnyWorldWeb(List<BlockPos> cells) {
        for (BlockPos pos : cells) {
            if (mc.world.getBlockState(pos).isOf(Blocks.COBWEB)) return true;
        }
        return false;
    }

    private boolean isAnyWorldOrPendingWeb(List<BlockPos> cells) {
        for (BlockPos pos : cells) {
            if (isAlreadyWebbed(pos)) return true;
        }
        return false;
    }

    private boolean isPrimaryCenterWebbed(Box box) {
        BlockPos primary = WebTrapPlanner.primaryFootCell(box);
        if (primary != null && isAlreadyWebbed(primary)) return true;
        BlockPos resolved = new BlockPos(
                MathHelper.floor(box.getCenter().x),
                WebTrapPlanner.resolveFeetY(box.minY),
                MathHelper.floor(box.getCenter().z));
        return isAlreadyWebbed(resolved);
    }

    private boolean isBoxCoveredByWeb(Box box) {
        Box contracted = box.contract(0.05);
        for (BlockPos pos : BlockPos.iterate(
                MathHelper.floor(contracted.minX), MathHelper.floor(contracted.minY), MathHelper.floor(contracted.minZ),
                MathHelper.floor(contracted.maxX), MathHelper.floor(contracted.maxY), MathHelper.floor(contracted.maxZ))) {
            if (isAlreadyWebbed(pos)) return true;
        }
        return false;
    }

    private void syncLavaTracker(long now) {
        if (!lavaTracker.isActive()) return;
        int bucketSlot = CombatLock.findBestHotbarSlot(Items.BUCKET);
        if (bucketSlot >= 0) CombatLock.touchInvLease(bucketSlot);
        int lavaSlot = CombatLock.findBestHotbarSlot(Items.LAVA_BUCKET);
        if (lavaSlot >= 0) CombatLock.touchInvLease(lavaSlot);
        BlockPos activePos = lavaTracker.activePos();
        boolean hasSource = activePos != null && isLavaSource(activePos);
        long ping = getPingMs();
        long confirmTimeout = Math.clamp(ping * 2L + 280L, 450L, 1200L);
        long drainRetry = Math.clamp(ping * 2L + 220L, 350L, 950L);
        lavaTracker.syncWorld(now, hasSource, confirmTimeout, drainRetry);
    }

    private void prunePending(long now) {
        long ttl = Math.clamp(getPingMs() * 2L + 120L, 200L, 1500L);
        if (!pendingPlaces.isEmpty()) {
            pendingPlaces.entrySet().removeIf(e -> now - e.getValue() > ttl
                    || (mc.world != null && mc.world.getBlockState(e.getKey()).isOf(Blocks.COBWEB)));
        }
        if (!pendingBlocks.isEmpty()) {
            pendingBlocks.entrySet().removeIf(e -> now - e.getValue() > ttl
                    || (mc.world != null && !mc.world.getBlockState(e.getKey()).isReplaceable()));
        }
    }

    private long getPingMs() {
        if (mc.getNetworkHandler() == null || mc.player == null) return 0L;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0L : Math.max(0L, entry.getLatency());
    }

    private double getEffectiveReach() {
        return Math.min(range.getValue(), mc.player.getBlockInteractionRange());
    }

    private boolean isAlreadyWebbed(BlockPos pos) {
        return mc.world.getBlockState(pos).isOf(Blocks.COBWEB) || pendingPlaces.containsKey(pos);
    }

    private boolean intersectsSelf(BlockPos pos) {
        Box webBox = new Box(pos).contract(0.02);
        Vec3d velocity = mc.player.getVelocity();
        return mc.player.getBoundingBox().stretch(velocity).intersects(webBox);
    }

    private boolean intersectsFriend(BlockPos pos) {
        Box box = new Box(pos).contract(0.02);
        return !mc.world.getOtherEntities(mc.player, box, FriendUtils::isFriend).isEmpty();
    }

    private boolean isInteractable(BlockPos pos, Block block) {
        if (mc.player.isSneaking()) return false;
        if (mc.world.getBlockEntity(pos) != null) return true;
        return block == Blocks.CRAFTING_TABLE
                || block == Blocks.ANVIL
                || block == Blocks.CHIPPED_ANVIL
                || block == Blocks.DAMAGED_ANVIL
                || block == Blocks.RESPAWN_ANCHOR
                || block == Blocks.NOTE_BLOCK
                || block == Blocks.REPEATER
                || block == Blocks.COMPARATOR
                || block instanceof DoorBlock
                || block instanceof TrapdoorBlock
                || block instanceof FenceGateBlock
                || block instanceof ButtonBlock
                || block instanceof LeverBlock
                || block instanceof BedBlock;
    }

    private LivingEntity resolveTarget() {
        kkkkk aura = kkkkk.getInstance();
        AutoCrystal crystal = AutoCrystal.getInstance();
        if (onlyAura.isValue()) {
            if (aura != null && aura.isState() && CombatLock.isValidEnemy(kkkkk.target, range.getValue() + 1.5f)) {
                return kkkkk.target;
            }
            if (crystal != null && crystal.isState()
                    && CombatLock.isValidEnemy(AutoCrystal.target, range.getValue() + 1.5f)) {
                return AutoCrystal.target;
            }
            if (aura != null && aura.isState()
                    && System.currentTimeMillis() - aura.getLastTargetTimeMs() <= 1500L
                    && CombatLock.isValidEnemy(aura.lastTarget, range.getValue() + 1.5f)) {
                return aura.lastTarget;
            }
            return null;
        }
        LivingEntity shared = CombatLock.resolveSharedTarget(range.getValue() + 1.0f, false);
        if (shared != null) return shared;
        TargetFinder.EntityFilter filter = new TargetFinder.EntityFilter(targetType.getSelected());
        Iterable<? extends Entity> pool = filter.playersOnly() ? mc.world.getPlayers() : mc.world.getEntities();
        return targetSelector.findTarget(pool, range.getValue() + 0.5f, true, filter::isValid);
    }

    private record PlannedAction(ActionKind kind, PlaceData data) {}

    record PlaceData(BlockPos placePos, BlockPos neighbor, Direction face, Vec3d aimSpot, Vec3d hitSpot) {}
}
