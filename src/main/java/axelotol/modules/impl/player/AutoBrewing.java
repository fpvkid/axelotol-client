package axelotol.modules.impl.player;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.BlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.lwjgl.glfw.GLFW;
import axelotol.cmd.Chat;
import axelotol.cmd.CommandManager;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.SetScreenEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.autobrew.AStarPathfinder;
import axelotol.util.autobrew.AutoBrewRepository;
import axelotol.util.autobrew.BlockInteractionHelper;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.autobrew.BotMovementController.MoveResult;
import axelotol.util.autobrew.BrewContainer;
import axelotol.util.autobrew.BrewItems;
import axelotol.util.autobrew.BrewRecipe;
import axelotol.util.autobrew.ChestScanner;
import axelotol.util.autobrew.StandTracker;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.math.TaskPriority;
import axelotol.util.render.Render3D;
import axelotol.util.string.PlayerInteractionHelper;
import axelotol.util.timer.StopWatch;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "AutoBrewing", category = ModuleCategory.PVE, description = "Автоматическая варка зелий по привязанным точкам")
public class AutoBrewing extends ModuleStructure {

    private static final int MAX_ACCESS_ATTEMPTS = 8;
    private static final int SHIFT_TAPS_TO_STOP = 5;
    private static final long BREW_STAGE_MS = 20250L;
    private static final long RETRY_BASE_MS = 6500L;

    private static AutoBrewing instance;

    public static AutoBrewing getInstance() {
        return instance;
    }

    final SelectSetting potionType = new SelectSetting("Тип зелья", "Какой эффект варить")
            .value(axelotol.util.autobrew.BrewRecipe.Effect.names())
            .selected("Сила");

    final SelectSetting potionLevel = new SelectSetting("Уровень", "Уровень II требует светопыль и поддержку эффекта")
            .value("Уровень I", "Уровень II")
            .selected("Уровень I");

    final SelectSetting modifier = new SelectSetting("Модификатор", "Редстоун удлиняет, порох делает взрывным")
            .value("Обычное", "Усиленное (Редстоун)", "Взрывное (Порох)", "Усиленное + Взрывное")
            .selected("Обычное");

    final SelectSetting aimMode = new SelectSetting("Наведение", "Режим наведения на блоки")
            .value("Авто", "Линейно")
            .selected("Авто");

    final BooleanSetting lockMovement = new BooleanSetting("Блокировать ходьбу", "Отключать ваши WASD пока бот работает")
            .setValue(true);

    final BooleanSetting lockCamera = new BooleanSetting("Блокировать обзор", "Отключать мышь пока бот работает")
            .setValue(false);

    final BooleanSetting autoOff = new BooleanSetting("Авто-отключение", "Выключаться при нехватке ресурсов вместо ожидания")
            .setValue(false);

    final BooleanSetting renderHighlights = new BooleanSetting("Подсветка точек", "Обводить привязанные блоки в мире")
            .setValue(true);

    public enum Phase {
        IDLE,
        SCAN_CHESTS,
        COLLECT,
        FILL_WATER,
        SERVICE_STANDS,
        WAIT_BREW,
        HARVEST,
        UNLOAD,
        PAUSED
    }

    private enum Access {
        TRAVELLING,
        OPENING,
        READY,
        FAILED
    }

    private enum StandNeed {
        BREWING,
        NEEDS_FUEL,
        NEEDS_BOTTLES,
        NO_BOTTLES,
        NEEDS_INGREDIENT,
        DONE
    }

    Phase phase = Phase.IDLE;
    BrewRecipe recipe;

    final BotMovementController movement = new BotMovementController();
    final AngleConfig aimConfig = new AngleConfig(false, false);

    final StopWatch interactTimer = new StopWatch();
    final StopWatch phaseTimer = new StopWatch();
    final StopWatch notifyTimer = new StopWatch();
    final StopWatch clickTimer = new StopWatch();

    final StopWatch slotSyncTimer = new StopWatch();
    final StopWatch containerDwell = new StopWatch();
    final StopWatch shiftTapTimer = new StopWatch();
    int shiftTaps;

    final List<BlockPos> scanQueue = new ArrayList<>();
    boolean scanInitialized;
    boolean containerWasOpen;

    Vec3d aimSpot;
    Angle desiredAngle;
    int accessAttempts;
    BlockPos openedAt;

    final Random random = new Random();
    Vec3d aimJitter = Vec3d.ZERO;
    BlockPos aimJitterFor;

    final Map<BlockPos, Long> standReadyAt = new HashMap<>();
    final Map<BlockPos, Long> retryAfter = new HashMap<>();
    final Map<BlockPos, Integer> scanRetries = new HashMap<>();
    final Set<BlockPos> completedStands = new HashSet<>();
    final Set<BlockPos> skippedStands = new HashSet<>();
    final Set<BlockPos> warnedStands = new HashSet<>();
    BlockPos currentStand;
    List<BlockPos> harvestQueue;
    int harvestFailures;
    int batchStart;
    int batchSize;
    float delayScale = 1.0f;
    float pauseChance = 0.04f;
    float wanderChance = 0.5f;
    float orderNoise = 0.25f;
    long cycleSeed;
    long wakeAt;
    long clickDelay = 85L;
    int wanderSeed;
    int wanderHoldSeed;
    final StopWatch wanderTimer = new StopWatch();
    final StopWatch wanderHold = new StopWatch();

    String pauseReason = "";

    public AutoBrewing() {
        super();
        instance = this;
        settings(potionType, potionLevel, modifier, aimMode, lockMovement, lockCamera, autoOff, renderHighlights);
    }

    @Override
    public boolean isTransientState() {
        return true;
    }

    @Override
    public void activate() {
        if (mc.player == null || mc.world == null) {
            setState(false);
            return;
        }

        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        List<String> missing = repo.describeMissing();
        if (!missing.isEmpty()) {
            Chat.err("Не привязано: " + Chat.V + String.join(Chat.E + ", " + Chat.V, missing));
            Chat.info("Наведитесь на блок и введите " + Chat.A + commandPrefix() + "autobrew add");
            setState(false);
            return;
        }

        recipe = new BrewRecipe(potionType.getSelected(), potionLevel.getSelected(), modifier.getSelected());
        if (recipe.isLevelDowngraded()) {
            Chat.warn(Chat.V + recipe.getEffectName() + Chat.W + " не бывает уровня II, варю уровень I");
        }

        ChestScanner.getInstance().clear();
        movement.reset();
        resetInteraction();
        resetCycleState();
        retryAfter.clear();

        scanQueue.clear();
        scanInitialized = false;
        phase = Phase.SCAN_CHESTS;
        phaseTimer.reset();

        shiftTaps = 0;
        shiftTapTimer.reset();

        rollPersonality();

        Chat.ok("Варка запущена " + Chat.M + "(" + Chat.V + recipe.describe() + Chat.M + ")");
        Chat.info("Сундуков " + Chat.M + "(" + Chat.V + repo.canonicalChests(mc.world).size() + Chat.M + ")"
                + Chat.T + ", стоек " + Chat.M + "(" + Chat.V + repo.getBrewingStandList().size() + Chat.M + ")");
        Chat.info("Наведение: " + Chat.V + "линейное");
        Chat.info("Аварийный стоп: нажмите " + Chat.A + "Shift " + Chat.V + SHIFT_TAPS_TO_STOP + Chat.T + " раз подряд");
    }

    private void rollPersonality() {
        delayScale = 0.94f + random.nextFloat() * 0.14f;
        pauseChance = 0.04f;
        wanderChance = 0.45f;
        orderNoise = 0.2f;
        cycleSeed = random.nextLong();
    }

    @Override
    public void deactivate() {
        phase = Phase.IDLE;
        movement.reset();
        resetInteraction();
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
        Chat.info("Варка остановлена");
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (!isState() || mc.player == null || mc.currentScreen != null) {
            return;
        }
        if (isWorking() && lockMovement.isValue()) {
            event.inputNone();
        }
        event.setInput(movement.applyInput(event.getInput()));
    }

    @EventHandler
    public void onMouseRotation(axelotol.events.impl.MouseRotationEvent event) {
        if (!isState() || mc.player == null || mc.currentScreen != null) {
            return;
        }
        if (isWorking() && lockCamera.isValue()) {
            event.cancel();
        }
    }

    public boolean isWorking() {
        return phase != Phase.IDLE && phase != Phase.PAUSED;
    }

    private AngleConfig activeAimConfig() {
        return aimConfig;
    }

    @EventHandler
    public void onSetScreen(SetScreenEvent event) {
        if (!isState() || event.getScreen() == null) {
            return;
        }
        if (phase == Phase.IDLE || phase == Phase.PAUSED) {
            return;
        }
        if (event.getScreen() instanceof HandledScreen<?>) {
            event.setScreen(null);
        }
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (!isState()) {
            return;
        }
        if (event.key() != GLFW.GLFW_KEY_LEFT_SHIFT && event.key() != GLFW.GLFW_KEY_RIGHT_SHIFT) {
            return;
        }
        if (event.action() != 1) {
            return;
        }

        if (shiftTapTimer.finished(1400)) {
            shiftTaps = 0;
        }
        shiftTapTimer.reset();
        shiftTaps++;

        int left = SHIFT_TAPS_TO_STOP - shiftTaps;
        if (left <= 0) {
            shiftTaps = 0;
            Chat.err("Аварийный стоп " + Chat.M + "(" + Chat.V + "5x Shift" + Chat.M + ")");
            setState(false);
            return;
        }
        if (shiftTaps >= 2) {
            Chat.warn("Ещё " + Chat.V + left + Chat.W + " раз Shift для выключения");
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (event.getType() != axelotol.events.api.types.EventType.PRE) {
            return;
        }
        if (!isState() || mc.player == null || desiredAngle == null) {
            return;
        }
        if ("Линейно".equals(aimMode.getSelected())) {
            AngleConnection.INSTANCE.rotateTo(desiredAngle, activeAimConfig(), TaskPriority.HIGH_IMPORTANCE_1, this);
        } else {
            axelotol.modules.impl.pve.PveBypass.AimHint hint = aimSpot != null
                    ? axelotol.modules.impl.pve.PveBypass.AimHint.PRECISION
                    : axelotol.modules.impl.pve.PveBypass.AimHint.TRACK;
            axelotol.modules.impl.pve.PveBypass.rotateTo(desiredAngle, aimSpot, hint,
                    axelotol.modules.impl.pve.PveBypass.Profile.FUNTIME, this);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState() || mc.player == null || mc.world == null) {
            return;
        }

        trackContainerOpening();

        if (phase != Phase.IDLE && phase != Phase.PAUSED && phaseTimer.finished(22000)) {
            phaseTimer.reset();
            recover("фаза зависла");
            return;
        }

        switch (phase) {
            case SCAN_CHESTS -> tickScanChests();
            case COLLECT -> tickCollect();
            case FILL_WATER -> tickFillWater();
            case SERVICE_STANDS -> tickServiceStands();
            case WAIT_BREW -> tickWaitBrew();
            case HARVEST -> tickHarvest();
            case UNLOAD -> tickUnload();
            case PAUSED -> tickPaused();
            default -> {
            }
        }
    }

    private void tickScanChests() {
        List<BlockPos> bound = ingredientChests();

        if (!scanInitialized) {
            scanQueue.clear();
            for (BlockPos pos : ChestScanner.getInstance().byDistance(bound)) {
                if (!ChestScanner.getInstance().isScanned(pos)) {
                    scanQueue.add(pos);
                }
            }
            scanInitialized = true;
        }
        scanQueue.removeIf(pos -> !bound.contains(pos));

        if (scanQueue.isEmpty()) {
            stopWalking();
            int known = 0;
            for (BlockPos pos : bound) {
                if (ChestScanner.getInstance().isScanned(pos)) {
                    known++;
                }
            }
            Chat.ok("Изучено сундуков " + Chat.M + "(" + Chat.V + known + Chat.M + "/" + Chat.V + bound.size() + Chat.M + ")");
            switchPhase(Phase.COLLECT);
            return;
        }

        int pending = scanQueue.size();
        int rotations = 0;
        while (rotations < pending) {
            Long until = retryAfter.get(scanQueue.get(0));
            if (until == null || until <= System.currentTimeMillis()) {
                break;
            }
            scanQueue.add(scanQueue.remove(0));
            rotations++;
        }
        if (rotations == pending) {
            return;
        }

        BlockPos chest = scanQueue.get(0);
        Access access = ensureContainerOpen(chest);
        if (access == Access.FAILED) {
            Chat.warn("Сундук недоступен " + coords(chest));
            scanQueue.remove(0);
            if (scanRetries.merge(chest, 1, Integer::sum) < 3) {
                requeue(chest, 2600L);
                scanQueue.add(chest);
            }
            resetInteraction();
            return;
        }
        if (access != Access.READY) {
            return;
        }

        if (!isContainerSynced()) {
            return;
        }

        ScreenHandler container = BrewContainer.chestLike();
        if (container != null) {
            ChestScanner.getInstance().scan(container, chest);
            Chat.info("Изучен сундук " + coords(chest) + Chat.M + " предметов: " + Chat.V
                    + ChestScanner.getInstance().distinctItems(chest));
            closeScreen();
            scanQueue.remove(0);
            scanRetries.remove(chest);
            resetInteraction();
        }
    }

    private void tickCollect() {
        int stands = plannedStands();

        Map<Item, Integer> missing = missingItems(stands);
        if (missing.isEmpty()) {
            stopWalking();
            switchPhase(Phase.FILL_WATER);
            return;
        }

        ChestScanner scanner = ChestScanner.getInstance();
        long now = System.currentTimeMillis();
        List<BlockPos> chests = new ArrayList<>(ingredientChests());
        chests.removeIf(pos -> {
            Long until = retryAfter.get(pos);
            return until != null && until > now;
        });

        if (chests.isEmpty()) {
            haltForMissing(firstMissingItem(stands));
            return;
        }

        BlockPos source = scanner.bestChestForAny(missing.keySet(), chests);
        if (source == null) {
            source = scanner.firstUnscanned(chests);
        }
        if (source == null) {
            haltForMissing(firstMissingItem(stands));
            return;
        }

        Access access = ensureContainerOpen(source);
        if (access == Access.FAILED) {
            requeue(source, RETRY_BASE_MS + random.nextInt(4000));
            Chat.warn("Сундук недоступен " + coords(source) + Chat.T + ", пробую другой");
            resetInteraction();
            return;
        }
        if (access != Access.READY) {
            return;
        }

        if (!isContainerSynced()) {
            return;
        }

        ScreenHandler container = BrewContainer.chestLike();
        if (container != null) {
            scanner.scan(container, source);

            if (freeInventorySlots() == 0 && !canMergeAny(missing)) {
                closeScreen();
                if (hasBrewedPotions()) {
                    switchPhase(Phase.UNLOAD);
                } else {
                    haltForReason("инвентарь заполнен");
                }
                return;
            }

            if (!pullAnyMissing(container, missing)) {
                requeue(source, 1800L);
                closeScreen();
                resetInteraction();
                return;
            }
            phaseTimer.reset();
        }
    }

    private boolean pullAnyMissing(ScreenHandler container, Map<Item, Integer> missing) {
        if (!clickTimer.finished(clickDelay)) {
            return true;
        }

        int containerSlots = BrewContainer.slotCount(container);
        for (int slot = 0; slot < containerSlots && slot < container.slots.size(); slot++) {
            ItemStack stack = container.getSlot(slot).getStack();
            Integer want = stack.isEmpty() ? null : missing.get(stack.getItem());
            if (want == null || want <= 0) {
                continue;
            }

            if (stack.getCount() <= want) {
                InventoryUtils.click(slot, 0, SlotActionType.QUICK_MOVE);
            } else {
                takeExact(container, slot, containerSlots, want);
            }
            bumpClickDelay();
            return true;
        }
        return false;
    }

    private void takeExact(ScreenHandler container, int chestSlot, int containerSlots, int want) {
        int target = findDropSlot(container, containerSlots, container.getSlot(chestSlot).getStack());
        if (target == -1) {
            InventoryUtils.click(chestSlot, 0, SlotActionType.QUICK_MOVE);
            return;
        }

        InventoryUtils.click(chestSlot, 0, SlotActionType.PICKUP);
        for (int i = 0; i < want; i++) {
            InventoryUtils.click(target, 1, SlotActionType.PICKUP);
        }
        InventoryUtils.click(chestSlot, 0, SlotActionType.PICKUP);
    }

    private int findDropSlot(ScreenHandler container, int containerSlots, ItemStack moving) {
        for (int slot = containerSlots; slot < container.slots.size(); slot++) {
            ItemStack existing = container.getSlot(slot).getStack();
            if (existing.isOf(moving.getItem()) && existing.getCount() < existing.getMaxCount()) {
                return slot;
            }
        }
        for (int slot = containerSlots; slot < container.slots.size(); slot++) {
            if (container.getSlot(slot).getStack().isEmpty()) {
                return slot;
            }
        }
        return -1;
    }

    private void tickFillWater() {
        int needed = recipe.requirementsFor(plannedStands())
                .getOrDefault(recipe.bottleItem(), 0);

        if (countWaterBottles() >= needed) {
            stopWalking();
            switchPhase(Phase.SERVICE_STANDS);
            return;
        }

        if (!ensureBottleInHand()) {
            stopWalking();
            switchPhase(Phase.SERVICE_STANDS);
            return;
        }

        BlockPos source = nearest(AutoBrewRepository.getInstance().getWaterSourceList());
        if (source == null) {
            haltForReason("не привязан источник воды");
            return;
        }

        if (isContainerOpen()) {
            closeScreen();
            return;
        }

        if (!approach(source)) {
            return;
        }

        Vec3d spot = BlockInteractionHelper.findWaterSpot(source);
        if (spot == null) {
            accessAttempts++;
            if (accessAttempts > MAX_ACCESS_ATTEMPTS) {
                haltForReason("не вижу воду в " + plain(source));
            }
            movement.navigateTo(source);
            return;
        }

        aimSpot = spot;
        desiredAngle = BlockInteractionHelper.aimAt(spot);

        if (!BlockInteractionHelper.isAimedAt(desiredAngle) || !interactTimer.finished(150L + random.nextInt(130))) {
            return;
        }

        int bottleSlot = InventoryUtils.findItemInHotbar(Items.GLASS_BOTTLE);
        if (bottleSlot == -1) {
            return;
        }

        InventoryUtils.selectSlot(bottleSlot);
        InventoryUtils.selectSlotSilent(bottleSlot);
        PlayerInteractionHelper.interactItem(Hand.MAIN_HAND, desiredAngle);
        mc.player.swingHand(Hand.MAIN_HAND);
        interactTimer.reset();
        phaseTimer.reset();
    }

    private boolean ensureBottleInHand() {
        int hotbar = InventoryUtils.findItemInHotbar(Items.GLASS_BOTTLE);
        if (hotbar != -1) {
            InventoryUtils.selectSlot(hotbar);
            if (slotSyncTimer.finished(400)) {
                InventoryUtils.selectSlotSilent(hotbar);
                slotSyncTimer.reset();
            }
            return true;
        }

        int stored = InventoryUtils.findItemInInventory(Items.GLASS_BOTTLE);
        if (stored == -1) {
            return false;
        }
        if (isContainerOpen()) {
            closeScreen();
            return true;
        }
        if (clickTimer.finished(clickDelay)) {
            InventoryUtils.click(stored, mc.player.getInventory().getSelectedSlot(), SlotActionType.SWAP);
            bumpClickDelay();
        }
        return true;
    }

    private void tickServiceStands() {
        List<BlockPos> batch = currentBatch();

        if (batch.isEmpty()) {
            haltForReason("не привязаны зельеварки");
            return;
        }

        long now = System.currentTimeMillis();

        if (completedStands.size() + skippedStands.size() >= batch.size()) {
            stopWalking();
            switchPhase(Phase.HARVEST);
            return;
        }

        List<BlockPos> ready = new ArrayList<>();
        long earliest = Long.MAX_VALUE;
        for (BlockPos pos : batch) {
            if (completedStands.contains(pos) || skippedStands.contains(pos)) {
                continue;
            }
            long blockedUntil = Math.max(standReadyAt.getOrDefault(pos, 0L), retryAfter.getOrDefault(pos, 0L));
            if (blockedUntil <= now) {
                ready.add(pos);
            } else if (blockedUntil < earliest) {
                earliest = blockedUntil;
            }
        }

        if (ready.isEmpty()) {
            stopWalking();
            if (earliest == Long.MAX_VALUE) {
                switchPhase(Phase.HARVEST);
                return;
            }
            wakeAt = Math.min(earliest, now + 30000L);
            switchPhase(Phase.WAIT_BREW);
            return;
        }

        ready.sort(Comparator
                .comparingLong((BlockPos pos) -> standReadyAt.getOrDefault(pos, 0L))
                .thenComparingDouble(pos -> pathCostFromPlayer(pos) + orderJitter(pos)));

        BlockPos stand = ready.get(0);
        currentStand = stand;
        Access access = ensureStandOpen(stand);
        if (access == Access.FAILED) {
            requeue(stand, RETRY_BASE_MS + random.nextInt(3500));
            Chat.warn("Зельеварка недоступна " + coords(stand) + Chat.T + ", вернусь позже");
            resetInteraction();
            return;
        }
        if (access != Access.READY) {
            return;
        }

        if (mc.player.currentScreenHandler instanceof BrewingStandScreenHandler handler) {
            if (serviceStand(handler)) {
                closeScreen();
                resetInteraction();
            }
        }
    }

    private boolean serviceStand(BrewingStandScreenHandler handler) {
        if (!clickTimer.finished(clickDelay)) {
            return false;
        }

        StandNeed need = classify(handler);
        switch (need) {
            case BREWING -> {
                int brewTime = handler.getBrewTime();
                if (brewTime > 0 && currentStand != null) {
                    standReadyAt.put(currentStand, System.currentTimeMillis() + brewTime * 50L + 150L);
                }
                return true;
            }
            case DONE -> {
                if (currentStand != null) {
                    completedStands.add(currentStand);
                    standReadyAt.remove(currentStand);
                }
                return true;
            }
            case NO_BOTTLES -> {
                if (currentStand != null) {
                    if (warnedStands.add(currentStand)) {
                        Chat.warn("Нет бутылок для стойки " + coords(currentStand) + Chat.T + ", пропускаю");
                    }
                    skippedStands.add(currentStand);
                }
                return true;
            }
            case NEEDS_FUEL -> {
                int fuelSlot = StandTracker.findInPlayerPortion(handler, recipe.fuelItem());
                if (fuelSlot == -1) {
                    haltForMissing(recipe.fuelItem());
                    return false;
                }
                InventoryUtils.click(fuelSlot, 0, SlotActionType.PICKUP);
                for (int i = 0; i < recipe.fuelPerStand(); i++) {
                    InventoryUtils.click(StandTracker.SLOT_FUEL, 1, SlotActionType.PICKUP);
                }
                InventoryUtils.click(fuelSlot, 0, SlotActionType.PICKUP);
                bumpClickDelay();
                return false;
            }
            case NEEDS_BOTTLES -> {
                int waterSlot = StandTracker.findWaterBottleInPlayerPortion(handler);
                if (waterSlot == -1) {
                    return true;
                }
                InventoryUtils.click(waterSlot, 0, SlotActionType.QUICK_MOVE);
                if (currentStand != null
                        && !handler.getSlot(StandTracker.SLOT_INGREDIENT).getStack().isEmpty()) {
                    standReadyAt.put(currentStand, System.currentTimeMillis() + BREW_STAGE_MS);
                }
                bumpClickDelay();
                return false;
            }
            case NEEDS_INGREDIENT -> {
                Item stage = StandTracker.nextIngredientFor(handler, recipe);
                if (stage == null) {
                    return true;
                }
                int slot = StandTracker.findInPlayerPortion(handler, stage);
                if (slot == -1) {
                    haltForMissing(stage);
                    return false;
                }
                InventoryUtils.click(slot, 0, SlotActionType.PICKUP);
                InventoryUtils.click(StandTracker.SLOT_INGREDIENT, 1, SlotActionType.PICKUP);
                InventoryUtils.click(slot, 0, SlotActionType.PICKUP);
                if (currentStand != null) {
                    standReadyAt.put(currentStand, System.currentTimeMillis() + BREW_STAGE_MS);
                }
                bumpClickDelay();
                return true;
            }
        }
        return true;
    }

    private StandNeed classify(BrewingStandScreenHandler handler) {
        if (handler.getBrewTime() > 0) {
            return StandNeed.BREWING;
        }

        int occupied = StandTracker.countOccupiedBottleSlots(handler);
        if (occupied == 0) {
            return StandTracker.findWaterBottleInPlayerPortion(handler) != -1
                    ? StandNeed.NEEDS_BOTTLES
                    : StandNeed.NO_BOTTLES;
        }

        if (StandTracker.isFinished(handler, recipe)) {
            return StandNeed.DONE;
        }

        if (!handler.getSlot(StandTracker.SLOT_INGREDIENT).getStack().isEmpty()) {
            return StandNeed.BREWING;
        }

        if (StandTracker.needsFuel(handler)) {
            return StandNeed.NEEDS_FUEL;
        }

        if (occupied < BrewRecipe.BOTTLES_PER_STAND
                && StandTracker.findWaterBottleInPlayerPortion(handler) != -1
                && StandTracker.countWaterBottles(handler) == occupied) {
            return StandNeed.NEEDS_BOTTLES;
        }

        return StandNeed.NEEDS_INGREDIENT;
    }

    private void tickWaitBrew() {
        closeContainer();
        phaseTimer.reset();

        long now = System.currentTimeMillis();
        if (now < wakeAt) {
            BlockPos next = nextReadyStand();
            if (next != null && !BlockInteractionHelper.withinReach(next)) {
                approach(next);
            } else {
                stopWalking();
                idleWander();
            }
            return;
        }

        stopWalking();
        resetAim();
        switchPhase(Phase.SERVICE_STANDS);
    }

    private BlockPos nextReadyStand() {
        BlockPos best = null;
        long bestAt = Long.MAX_VALUE;
        for (BlockPos pos : currentBatch()) {
            if (completedStands.contains(pos) || skippedStands.contains(pos)) {
                continue;
            }
            long at = Math.max(standReadyAt.getOrDefault(pos, 0L), retryAfter.getOrDefault(pos, 0L));
            if (at < bestAt) {
                bestAt = at;
                best = pos;
            }
        }
        return best;
    }

    private void idleWander() {
        if (mc.player == null || isContainerOpen() || movement.isActive()) {
            return;
        }
        if (desiredAngle != null && wanderHold.finished(450 + wanderHoldSeed)) {
            resetAim();
        }
        if (wanderTimer.finished((long) ((1700 + wanderSeed) / Math.max(0.2f, wanderChance)))) {
            wanderSeed = random.nextInt(2300);
            wanderHoldSeed = random.nextInt(700);
            Vec3d eyes = mc.player.getEyePos();
            double yaw = Math.toRadians(mc.player.getYaw());
            double dist = 2.5 + random.nextDouble() * 3.5;
            Vec3d point = eyes.add(
                    -Math.sin(yaw) * dist + (random.nextDouble() - 0.5) * 4.5,
                    (random.nextDouble() - 0.5) * 1.8,
                    Math.cos(yaw) * dist + (random.nextDouble() - 0.5) * 4.5);
            desiredAngle = BlockInteractionHelper.aimAt(point);
            wanderTimer.reset();
            wanderHold.reset();
        }
    }

    private void tickHarvest() {
        if (harvestQueue == null) {
            harvestQueue = new ArrayList<>(currentBatch());
            harvestQueue.sort(Comparator.comparingDouble(pos -> pathCostFromPlayer(pos) + orderJitter(pos)));
            harvestFailures = 0;
        }

        if (harvestQueue.isEmpty()) {
            stopWalking();
            harvestQueue = null;
            if (hasBrewedPotions()) {
                switchPhase(Phase.UNLOAD);
            } else {
                advanceBatchOrRestart();
            }
            return;
        }

        long now = System.currentTimeMillis();
        BlockPos stand = harvestQueue.get(0);
        Long blocked = retryAfter.get(stand);
        if (blocked != null && blocked > now) {
            harvestQueue.add(harvestQueue.remove(0));
            boolean allCooling = true;
            for (BlockPos pos : harvestQueue) {
                Long until = retryAfter.get(pos);
                if (until == null || until <= now) {
                    allCooling = false;
                    break;
                }
            }
            if (allCooling) {
                stopWalking();
            }
            return;
        }

        currentStand = stand;
        Access access = ensureStandOpen(stand);
        if (access == Access.FAILED) {
            harvestFailures++;
            if (harvestFailures > 3) {
                Chat.warn("Пропускаю сбор с " + coords(stand));
                harvestQueue.remove(0);
                harvestFailures = 0;
            } else {
                requeue(stand, RETRY_BASE_MS);
                harvestQueue.add(harvestQueue.remove(0));
            }
            resetInteraction();
            return;
        }
        if (access != Access.READY) {
            return;
        }

        if (mc.player.currentScreenHandler instanceof BrewingStandScreenHandler handler) {
            if (!clickTimer.finished(clickDelay)) {
                return;
            }
            for (int slot = StandTracker.SLOT_BOTTLE_FIRST; slot <= StandTracker.SLOT_BOTTLE_LAST; slot++) {
                if (!handler.getSlot(slot).getStack().isEmpty()) {
                    InventoryUtils.click(slot, 0, SlotActionType.QUICK_MOVE);
                    bumpClickDelay();
                    phaseTimer.reset();
                    return;
                }
            }
            closeScreen();
            harvestQueue.remove(0);
            harvestFailures = 0;
            resetInteraction();
        }
    }

    private void tickUnload() {
        if (!hasBrewedPotions()) {
            stopWalking();
            advanceBatchOrRestart();
            return;
        }

        ChestScanner scanner = ChestScanner.getInstance();
        List<BlockPos> outputs = unloadCandidates();
        long now = System.currentTimeMillis();
        List<BlockPos> available = new ArrayList<>(outputs);
        available.removeIf(pos -> {
            Long until = retryAfter.get(pos);
            return until != null && until > now;
        });

        if (available.isEmpty()) {
            if (!outputs.isEmpty()) {
                stopWalking();
                return;
            }
            haltForReason("нет сундука для выгрузки");
            return;
        }

        BlockPos chest = scanner.chestWithFreeSpace(available);
        if (chest == null) {
            haltForReason("все сундуки заполнены");
            return;
        }

        Access access = ensureContainerOpen(chest);
        if (access == Access.FAILED) {
            requeue(chest, RETRY_BASE_MS + random.nextInt(4000));
            Chat.warn("Сундук выгрузки недоступен " + coords(chest));
            resetInteraction();
            return;
        }
        if (access != Access.READY) {
            return;
        }

        if (!isContainerSynced()) {
            return;
        }

        ScreenHandler container = BrewContainer.chestLike();
        if (container != null) {
            scanner.scan(container, chest);

            if (!pushPotions(container)) {
                scanner.markFull(chest);
                closeScreen();
                resetInteraction();
            }
        }
    }

    private boolean pushPotions(ScreenHandler container) {
        if (!clickTimer.finished(clickDelay)) {
            return true;
        }

        int containerSlots = BrewContainer.slotCount(container);
        boolean hasRoom = false;
        for (int slot = 0; slot < containerSlots && slot < container.slots.size(); slot++) {
            if (container.getSlot(slot).getStack().isEmpty()) {
                hasRoom = true;
                break;
            }
        }
        if (!hasRoom) {
            return false;
        }

        for (int slot = containerSlots; slot < container.slots.size(); slot++) {
            if (BrewItems.isBrewedPotion(container.getSlot(slot).getStack())) {
                InventoryUtils.click(slot, 0, SlotActionType.QUICK_MOVE);
                bumpClickDelay();
                phaseTimer.reset();
                return true;
            }
        }

        closeScreen();
        resetInteraction();
        return true;
    }

    private Access ensureContainerOpen(BlockPos pos) {
        return ensureOpen(pos, false);
    }

    private Access ensureStandOpen(BlockPos pos) {
        return ensureOpen(pos, true);
    }

    private Access ensureOpen(BlockPos pos, boolean stand) {
        if (isContainerOpen()) {
            if (samePlace(pos) && isExpectedScreen(stand)) {
                return Access.READY;
            }
            closeScreen();
            return Access.OPENING;
        }

        if (!approach(pos)) {
            return Access.TRAVELLING;
        }

        BlockPos target = pos;
        Vec3d spot;
        if (stand) {
            spot = BlockInteractionHelper.findVisibleSpot(pos);
        } else {
            BlockPos pair = AutoBrewRepository.pairOf(pos, mc.world);
            spot = BlockInteractionHelper.findVisibleSpot(pos, pair);
            if (spot == null && pair != null) {
                spot = BlockInteractionHelper.findVisibleSpot(pair, pos);
                if (spot != null) {
                    target = pair;
                }
            }
        }

        if (spot == null) {
            accessAttempts++;
            if (accessAttempts > MAX_ACCESS_ATTEMPTS) {
                return Access.FAILED;
            }
            movement.navigateTo(pos);
            return Access.TRAVELLING;
        }

        aimSpot = spot;
        desiredAngle = humanizedAim(target, spot);

        if (!BlockInteractionHelper.isAimedAt(desiredAngle) || !interactTimer.finished(nextInteractDelay())) {
            return Access.OPENING;
        }

        openedAt = pos;
        BlockInteractionHelper.sendInteract(target, spot);
        interactTimer.reset();
        accessAttempts++;

        return accessAttempts > MAX_ACCESS_ATTEMPTS ? Access.FAILED : Access.OPENING;
    }

    private boolean samePlace(BlockPos pos) {
        if (openedAt == null) {
            return false;
        }
        if (openedAt.equals(pos)) {
            return true;
        }
        BlockPos pair = AutoBrewRepository.pairOf(pos, mc.world);
        return pair != null && pair.equals(openedAt);
    }

    private Angle humanizedAim(BlockPos pos, Vec3d spot) {
        if (aimJitterFor != null && aimJitterFor.equals(pos)) {
            return BlockInteractionHelper.aimAt(spot.add(aimJitter));
        }
        double reach = BlockInteractionHelper.MAX_REACH;
        double scale = Math.min(0.09, 0.02 + mc.player.getEyePos().distanceTo(spot) / reach * 0.07);
        aimJitter = new Vec3d(
                (random.nextDouble() - 0.5) * scale,
                (random.nextDouble() - 0.5) * scale * 0.6,
                (random.nextDouble() - 0.5) * scale);
        aimJitterFor = pos;
        return BlockInteractionHelper.aimAt(spot.add(aimJitter));
    }

    private long nextInteractDelay() {
        long base = (long) ((210L + random.nextInt(150)) * delayScale);
        if (random.nextFloat() < pauseChance) {
            base += 320L + random.nextInt(900);
        }
        return Math.max(90L, base);
    }

    private boolean isExpectedScreen(boolean stand) {
        return stand ? BrewContainer.isStand() : BrewContainer.chestLike() != null;
    }

    private void trackContainerOpening() {
        boolean open = isContainerOpen();
        if (open && !containerWasOpen) {
            containerDwell.reset();
        }
        containerWasOpen = open;
    }

    private boolean isContainerSynced() {
        if (mc.player == null) {
            return false;
        }
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler == mc.player.playerScreenHandler) {
            return false;
        }
        if (!containerDwell.finished(260)) {
            return false;
        }
        return handler.getRevision() > 0 || containerDwell.finished(800);
    }

    private boolean approach(BlockPos pos) {
        Vec3d spot = interactionSpot(pos);

        if (spot != null) {
            stopWalking();
            return true;
        }

        if (!movement.isActive() || !pos.equals(movement.getDestination())) {
            if (!movement.navigateTo(pos)) {
                accessAttempts++;
                return false;
            }
        }

        MoveResult result = movement.tick(1.9);
        if (result == MoveResult.MOVING) {
            resetAim();
            if (lockCamera.isValue()) {
                movement.steerCamera();
            }
        }
        switch (result) {
            case ARRIVED -> {
                return true;
            }
            case STUCK, UNREACHABLE -> {
                accessAttempts++;
                if (accessAttempts == MAX_ACCESS_ATTEMPTS && notifyTimer.finished(5000)) {
                    Chat.warn("Обхожу препятствие к " + coords(pos));
                    notifyTimer.reset();
                }
                movement.repath();
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    private Vec3d interactionSpot(BlockPos pos) {
        if (BlockInteractionHelper.isWaterSource(pos)) {
            return BlockInteractionHelper.findWaterSpot(pos);
        }
        BlockPos pair = AutoBrewRepository.pairOf(pos, mc.world);
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(pos, pair);
        if (spot == null && pair != null) {
            spot = BlockInteractionHelper.findVisibleSpot(pair, pos);
        }
        return spot;
    }

    private void recover(String reason) {
        closeScreen();
        resetInteraction();
        movement.repath();
        if (notifyTimer.finished(6000)) {
            Chat.warn("Перестраиваю маршрут " + Chat.M + "(" + Chat.V + reason + Chat.M + ")");
            notifyTimer.reset();
        }
    }

    private void tickPaused() {
        stopWalking();
        resetAim();

        if (notifyTimer.finished(7000)) {
            Chat.warn("Ожидаю пополнения " + Chat.M + "(" + Chat.V + pauseReason + Chat.M + ")");
            notifyTimer.reset();
        }

        if (phaseTimer.finished(5000)) {
            phaseTimer.reset();
            ChestScanner.getInstance().clear();
            scanQueue.clear();
            scanInitialized = false;
            switchPhase(Phase.SCAN_CHESTS);
        }
    }

    private void haltForMissing(Item item) {
        haltForReason("нет " + item.getName().getString());
    }

    private void haltForReason(String reason) {
        closeScreen();

        if (autoOff.isValue()) {
            Chat.err("Останов: " + Chat.V + reason);
            setState(false);
            return;
        }

        pauseReason = reason;
        phase = Phase.PAUSED;
        phaseTimer.reset();
        notifyTimer.setMs(7000);
        resetInteraction();
    }

    private Item firstMissingItem(int stands) {
        for (var entry : recipe.requirementsFor(stands).entrySet()) {
            Item item = entry.getKey();
            if (item == recipe.bottleItem()) {
                if (inventoryStock(Items.GLASS_BOTTLE) + countWaterBottles() < entry.getValue()) {
                    return item;
                }
                continue;
            }
            if (inventoryStock(item) < entry.getValue()) {
                return item;
            }
        }
        return null;
    }

    private Map<Item, Integer> missingItems(int stands) {
        Map<Item, Integer> missing = new LinkedHashMap<>();
        for (var entry : recipe.requirementsFor(stands).entrySet()) {
            Item item = entry.getKey();
            int have;
            if (item == recipe.bottleItem()) {
                have = inventoryStock(Items.GLASS_BOTTLE) + countWaterBottles();
            } else {
                have = inventoryStock(item);
            }
            int want = entry.getValue() - have;
            if (want > 0) {
                missing.put(item, want);
            }
        }
        return missing;
    }

    private boolean canMergeAny(Map<Item, Integer> missing) {
        for (Item item : missing.keySet()) {
            if (inventoryStock(item) > 0) {
                return true;
            }
        }
        return false;
    }

    private int inventoryStock(Item item) {
        if (mc.player == null) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isOf(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private int countWaterBottles() {
        if (mc.player == null) {
            return 0;
        }
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            if (BrewItems.isWaterBottle(mc.player.getInventory().getStack(i))) {
                count++;
            }
        }
        return count;
    }

    private boolean hasBrewedPotions() {
        if (mc.player == null) {
            return false;
        }
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            if (BrewItems.isBrewedPotion(mc.player.getInventory().getStack(i))) {
                return true;
            }
        }
        return false;
    }

    private void beginCycle() {
        resetCycleState();
        computeBatchSize();
        ChestScanner.getInstance().clear();
        scanQueue.clear();
        scanInitialized = false;
        switchPhase(Phase.SCAN_CHESTS);
    }

    private void resetCycleState() {
        standReadyAt.clear();
        scanRetries.clear();
        completedStands.clear();
        skippedStands.clear();
        warnedStands.clear();
        currentStand = null;
        harvestQueue = null;
        harvestFailures = 0;
        batchStart = 0;
        batchSize = 0;
        wakeAt = 0L;
        clickDelay = 70L + random.nextInt(90);
        wanderSeed = 0;
        wanderHoldSeed = 0;
    }

    private void requeue(BlockPos pos, long ms) {
        retryAfter.put(pos, System.currentTimeMillis() + ms);
    }

    private void bumpClickDelay() {
        clickDelay = Math.max(45L, (long) ((65L + random.nextInt(110)) * delayScale));
        if (random.nextFloat() < pauseChance * 0.5f) {
            clickDelay += 180L + random.nextInt(420);
        }
        clickTimer.reset();
    }

    private double pathCostFromPlayer(BlockPos pos) {
        if (mc.player == null || mc.world == null) {
            return 0.0;
        }
        return AStarPathfinder.pathCost(mc.player.getBlockPos(), pos);
    }

    private double orderJitter(BlockPos pos) {
        if (orderNoise <= 0.0f) {
            return 0.0;
        }
        long mixed = pos.asLong() * 0x9E3779B97F4A7C15L ^ cycleSeed;
        mixed ^= mixed >>> 33;
        double unit = ((mixed >>> 11) & 0x1FFFFFFFFFFFFFL) / (double) 0x1FFFFFFFFFFFFFL;
        return (unit - 0.5) * orderNoise * 6.0;
    }

    private int standCount() {
        return AutoBrewRepository.getInstance().getBrewingStandList().size();
    }

    private List<BlockPos> currentBatch() {
        List<BlockPos> all = AutoBrewRepository.getInstance().getBrewingStandList();
        if (all.isEmpty()) {
            return List.of();
        }
        if (batchSize <= 0) {
            computeBatchSize();
        }
        int start = Math.min(Math.max(0, batchStart), Math.max(0, all.size() - 1));
        int end = Math.min(all.size(), start + Math.max(1, batchSize));
        return new ArrayList<>(all.subList(start, end));
    }

    private void computeBatchSize() {
        batchSize = Math.max(1, plannedStands());
    }

    private boolean hasMoreBatches() {
        int total = standCount();
        return batchStart + Math.max(1, batchSize) < total;
    }

    private void advanceBatchOrRestart() {
        if (!hasMoreBatches()) {
            Chat.ok("Все зельеварки обслужены, начинаю новый круг");
            batchStart = 0;
            beginCycle();
            return;
        }
        batchStart += Math.max(1, batchSize);
        int left = Math.max(0, standCount() - batchStart);
        Chat.ok("Партия готова, беру следующие зельеварки " + Chat.M + "(" + Chat.V + left + Chat.M + " осталось)");
        resetBatchState();
        computeBatchSize();
        switchPhase(Phase.COLLECT);
    }

    private void resetBatchState() {
        standReadyAt.clear();
        completedStands.clear();
        skippedStands.clear();
        warnedStands.clear();
        currentStand = null;
        harvestQueue = null;
        harvestFailures = 0;
        wakeAt = 0L;
    }

    private int plannedStands() {
        int stands = standCount();
        while (stands > 1 && slotsNeededFor(stands) > usableInventorySlots()) {
            stands--;
        }
        return Math.max(1, stands);
    }

    private int activeStands() {
        return Math.max(1, batchSize > 0 ? batchSize : plannedStands());
    }

    private int slotsNeededFor(int stands) {
        int slots = BrewRecipe.BOTTLES_PER_STAND * stands;
        for (var entry : recipe.requirementsFor(stands).entrySet()) {
            if (entry.getKey() == recipe.bottleItem()) {
                continue;
            }
            int perSlot = Math.max(1, entry.getKey().getDefaultStack().getMaxCount());
            slots += (entry.getValue() + perSlot - 1) / perSlot;
        }
        return slots;
    }

    private int usableInventorySlots() {
        return 34;
    }

    private int freeInventorySlots() {
        if (mc.player == null) {
            return 0;
        }
        int free = 0;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                free++;
            }
        }
        return free;
    }

    private List<BlockPos> ingredientChests() {
        return AutoBrewRepository.getInstance().canonicalChests(mc.world);
    }

    private List<BlockPos> outputChests() {
        return AutoBrewRepository.getInstance()
                .canonicalList(AutoBrewRepository.LocationType.CHEST_OUTPUT, mc.world);
    }

    private List<BlockPos> unloadCandidates() {
        List<BlockPos> marked = outputChests();
        if (!marked.isEmpty()) {
            return marked;
        }

        List<BlockPos> all = ingredientChests();
        if (all.isEmpty()) {
            return all;
        }

        ChestScanner scanner = ChestScanner.getInstance();
        java.util.Set<Item> ingredients = recipe == null
                ? java.util.Set.of()
                : recipe.requirementsFor(plannedStands()).keySet();

        List<BlockPos> clean = new ArrayList<>();
        for (BlockPos pos : all) {
            if (scanner.stockFor(pos, ingredients) == 0 && scanner.freeSlots(pos) > 0) {
                clean.add(pos);
            }
        }
        if (!clean.isEmpty()) {
            return clean;
        }

        List<BlockPos> spacious = new ArrayList<>();
        for (BlockPos pos : all) {
            if (scanner.freeSlots(pos) > 0) {
                spacious.add(pos);
            }
        }
        return spacious.isEmpty() ? all : spacious;
    }

    private BlockPos nearest(List<BlockPos> positions) {
        if (mc.player == null || positions.isEmpty()) {
            return null;
        }
        BlockPos best = null;
        double bestCost = Double.MAX_VALUE;
        for (BlockPos pos : positions) {
            double cost = AStarPathfinder.pathCost(mc.player.getBlockPos(), pos);
            if (cost < bestCost) {
                bestCost = cost;
                best = pos;
            }
        }
        return best;
    }

    private void switchPhase(Phase next) {
        phase = next;
        phaseTimer.reset();
        resetInteraction();
    }

    private void stopWalking() {
        movement.halt();
    }

    private void resetAim() {
        aimSpot = null;
        desiredAngle = null;
    }

    private void resetInteraction() {
        accessAttempts = 0;
        interactTimer.reset();
        clickTimer.reset();
        aimJitterFor = null;
        resetAim();
    }

    private boolean isContainerOpen() {
        return BrewContainer.isOpen();
    }

    private void closeContainer() {
        if (isContainerOpen()) {
            closeScreen();
        }
    }

    private void closeScreen() {
        if (mc.player == null) {
            return;
        }
        openedAt = null;
        if (isContainerOpen()) {
            mc.player.closeHandledScreen();
            return;
        }
        if (mc.currentScreen != null) {
            mc.setScreen(null);
        }
    }

    private String plain(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private String coords(BlockPos pos) {
        return Chat.M + "(" + Chat.V + plain(pos) + Chat.M + ")";
    }

    private String commandPrefix() {
        CommandManager manager = CommandManager.getInstance();
        return manager != null ? manager.getPrefix() : ".";
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null || !renderHighlights.isValue()) {
            return;
        }

        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        outline(repo.getChestIngredientList(), 0x805FD38A);
        outline(repo.getChestOutputList(), 0x80E8B84A);
        outline(repo.getBrewingStandList(), 0x805FA8D3);
        outline(repo.getWaterSourceList(), 0x803B82F6);
    }

    private void outline(List<BlockPos> positions, int color) {
        for (BlockPos pos : positions) {
            if (BlockInteractionHelper.isWaterSource(pos)) {
                double top = BlockInteractionHelper.waterSurfaceY(pos);
                Render3D.drawBox(new Box(
                        pos.getX(), pos.getY(), pos.getZ(),
                        pos.getX() + 1.0, top, pos.getZ() + 1.0),
                        color, 1.5F, true, true, false);
                continue;
            }

            BlockState state = mc.world.getBlockState(pos);
            VoxelShape shape = state.getOutlineShape(mc.world, pos);
            if (shape.isEmpty()) {
                Render3D.drawBox(new Box(pos), color, 1.5F, true, true, false);
            } else {
                Render3D.drawShapeAlternative(pos, shape, color, 1.5F, true, false);
            }
        }
    }

    public String statusLine() {
        if (!isState()) {
            return "выключено";
        }
        String base = switch (phase) {
            case SCAN_CHESTS -> "изучение сундуков";
            case COLLECT -> "сбор ресурсов";
            case FILL_WATER -> "набор воды";
            case SERVICE_STANDS -> "загрузка стоек";
            case WAIT_BREW -> "варится";
            case HARVEST -> "сбор зелий";
            case UNLOAD -> "выгрузка";
            case PAUSED -> "пауза: " + pauseReason;
            default -> "простой";
        };
        int total = standCount();
        if (total <= 0 || phase == Phase.IDLE || phase == Phase.PAUSED) {
            return base;
        }
        int size = Math.max(1, batchSize > 0 ? batchSize : plannedStands());
        int from = Math.min(total, batchStart + 1);
        int to = Math.min(total, batchStart + size);
        return base + " | зельеварки " + from + "-" + to + " из " + total;
    }
}
