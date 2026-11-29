package axelotol.modules.impl.combat;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.impl.combat.crystal.CrystalDamage;
import axelotol.modules.impl.movement.GuiMove;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.string.PlayerInteractionHelper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "AutoTotem", category = ModuleCategory.COMBAT, description = "Автоматически берёт тотем при опасности")
public class AutoTotem extends ModuleStructure {

    public static AutoTotem getInstance() {
        return Instance.get(AutoTotem.class);
    }

    final SelectSetting workMode = new SelectSetting("Режим", "Умный — неубиваемая защита от рейдж-кристаллов, булав, якорей и ваншотов без настройки; Ручной — свои пороги")
            .value("Умный", "Ручной")
            .selected("Умный");

    final SelectSetting swapMode = new SelectSetting("Режим свапа", "Способ переноса тотема в левую руку")
            .value("Обычный", "Легитный", "Funtime")
            .alias("Мгновенный", "Обычный")
            .selected("Легитный")
            .visible(() -> GuiMove.getInstance() == null || !GuiMove.getInstance().isState());

    final SliderSettings healthThreshold = new SliderSettings("Порог здоровья", "Минимальное здоровье для взятия тотема")
            .range(1, 20).setValue(6)
            .visible(() -> workMode.isSelected("Ручной"));

    final MultiSelectSetting triggers = new MultiSelectSetting("Триггеры", "Условия для взятия тотема")
            .value("Кристалл", "Якорь", "Падение", "Анти ваншот", "Динамит", "Вагонетка", "Элитра")
            .selected("Кристалл", "Якорь", "Падение", "Анти ваншот")
            .visible(() -> workMode.isSelected("Ручной"));

    final MultiSelectSetting options = new MultiSelectSetting("Опции", "Дополнительные настройки работы с тотемом")
            .value("Не брать если шар", "Возврат предмета", "Сохранять талисманы")
            .selected("Не брать если шар", "Возврат предмета", "Сохранять талисманы");

    final SliderSettings crystalDistance = new SliderSettings("Дистанция кристалла", "Максимальное расстояние до опасного кристалла")
            .range(1, 12).setValue(6)
            .visible(() -> workMode.isSelected("Ручной") && triggers.isSelected("Кристалл"));

    final SliderSettings fallHeight = new SliderSettings("Высота падения", "Минимальная высота опасного падения")
            .range(5, 50).setValue(15)
            .visible(() -> workMode.isSelected("Ручной") && triggers.isSelected("Падение"));

    final SliderSettings tntDistance = new SliderSettings("Дистанция динамита", "Максимальное расстояние до опасного динамита")
            .range(3, 25).setValue(6)
            .visible(() -> workMode.isSelected("Ручной") && triggers.isSelected("Динамит"));

    final SliderSettings tntMinecartDistance = new SliderSettings("Дистанция вагонетки", "Максимальное расстояние до опасной вагонетки")
            .range(3, 15).setValue(6)
            .visible(() -> workMode.isSelected("Ручной") && triggers.isSelected("Вагонетка"));

    final SliderSettings elytraHealth = new SliderSettings("Здоровье элитры", "Порог здоровья при полёте на элитрах")
            .range(1, 20).setValue(10)
            .visible(() -> workMode.isSelected("Ручной") && triggers.isSelected("Элитра"));

    final SmartTotemBrain smartBrain = new SmartTotemBrain();
    final Map<Integer, Double> playerLastY = new HashMap<>();
    final Map<Integer, Double> playerFallStartY = new HashMap<>();

    int savedSlotId = -1;
    Item savedItem = Items.AIR;
    float fallStartY = 0;
    boolean wasFalling = false;
    boolean dangerActive = false;
    long lastSwapMs = 0L;
    long nextNonUrgentSwapMs = 0L;
    long nextHotbarInsuranceMs = 0L;

    int emergencyMainhandPrevSlot = -1;
    int emergencyMainhandTotemSlot = -1;
    int emergencyHoldUntilAge = Integer.MIN_VALUE;

    PlayerEntity dangerousFallingPlayer = null;
    PlayerEntity dangerousElytraPlayer = null;

    public AutoTotem() {
        super();
        settings(workMode, swapMode, healthThreshold, triggers, options, crystalDistance, fallHeight, tntDistance, tntMinecartDistance, elytraHealth);
    }

    public boolean isSwapping() {
        GuiMove gui = GuiMove.getInstance();
        return gui != null && gui.hasSwap();
    }

    public String activeMode() {
        GuiMove gui = GuiMove.getInstance();
        return gui != null && gui.isState() ? gui.getMode().getSelected() : swapMode.getSelected();
    }

    private boolean isSmartMode() {
        return workMode.isSelected("Умный");
    }

    private boolean isSlowSwapMode() {
        return !"Обычный".equals(activeMode());
    }

    private void resetState() {
        releaseEmergencyMainhandTotem();
        savedSlotId = -1;
        savedItem = Items.AIR;
        fallStartY = 0;
        wasFalling = false;
        dangerActive = false;
        lastSwapMs = 0L;
        nextNonUrgentSwapMs = 0L;
        nextHotbarInsuranceMs = 0L;
        playerLastY.clear();
        playerFallStartY.clear();
        dangerousFallingPlayer = null;
        dangerousElytraPlayer = null;
        smartBrain.reset();
    }

    @Override
    public void activate() {
        resetState();
    }

    @Override
    public void deactivate() {
        resetState();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        resetState();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        resetState();
    }

    @EventHandler(Priority.HIGHEST)
    public void onPacket(PacketEvent event) {
        if (!isState() || event.isSend()) return;
        Packet<?> packet = event.getPacket();
        if (packet == null) return;

        if (packet instanceof EntityStatusS2CPacket statusPacket && statusPacket.getStatus() == 35) {
            mc.execute(() -> {
                if (!isState() || mc.player == null || mc.world == null) return;
                Entity entity = statusPacket.getEntity(mc.world);
                if (entity == mc.player) {
                    smartBrain.onSelfTotemPop();
                    onImmediatePacketThreat();
                }
            });
            return;
        }

        if (packet instanceof ScreenHandlerSlotUpdateS2CPacket slotPacket) {
            if (slotPacket.getSyncId() == 0 && slotPacket.getSlot() == 45
                    && slotPacket.getStack().getItem() != Items.TOTEM_OF_UNDYING) {
                mc.execute(() -> {
                    if (!isState() || mc.player == null || mc.world == null) return;
                    onImmediatePacketThreat();
                });
            }
            return;
        }

        if (packet instanceof InventoryS2CPacket invPacket && invPacket.syncId() == 0) {
            mc.execute(() -> {
                if (!isState() || mc.player == null || mc.world == null) return;
                if (mc.player.getOffHandStack().getItem() != Items.TOTEM_OF_UNDYING) {
                    onImmediatePacketThreat();
                }
            });
            return;
        }

        if (!isSmartMode()) return;

        if (packet instanceof EntitySpawnS2CPacket spawnPacket) {
            EntityType<?> type = spawnPacket.getEntityType();
            if (type == EntityType.END_CRYSTAL || type == EntityType.TNT || type == EntityType.TNT_MINECART
                    || type == EntityType.WITHER_SKULL || type == EntityType.FIREBALL
                    || type == EntityType.WIND_CHARGE || type == EntityType.BREEZE_WIND_CHARGE) {
                double x = spawnPacket.getX();
                double y = spawnPacket.getY();
                double z = spawnPacket.getZ();
                mc.execute(() -> {
                    if (!isState() || !isSmartMode() || mc.player == null || mc.world == null) return;
                    if (smartBrain.onEntitySpawnPacket(type, x, y, z)) {
                        evaluateSmart(true);
                    }
                });
            }
            return;
        }

        if (packet instanceof ExplosionS2CPacket explosionPacket) {
            Vec3d center = explosionPacket.center();
            mc.execute(() -> {
                if (!isState() || !isSmartMode() || mc.player == null || mc.world == null) return;
                if (smartBrain.onExplosionPacket(center)) {
                    evaluateSmart(true);
                }
            });
            return;
        }

        if (packet instanceof EntityVelocityUpdateS2CPacket velPacket) {
            mc.execute(() -> {
                if (!isState() || !isSmartMode() || mc.player == null || mc.world == null) return;
                if (velPacket.getEntityId() == mc.player.getId() && smartBrain.onSelfVelocityPacket(velPacket.getVelocity())) {
                    evaluateSmart(true);
                }
            });
            return;
        }

        if (packet instanceof BlockUpdateS2CPacket blockPacket) {
            BlockState state = blockPacket.getState();
            if (isTrackedDangerBlock(state)) {
                BlockPos pos = blockPacket.getPos();
                mc.execute(() -> {
                    if (!isState() || !isSmartMode() || mc.player == null || mc.world == null) return;
                    if (smartBrain.onBlockChanged(pos, state)) {
                        evaluateSmart(true);
                    }
                });
            }
            return;
        }

        if (packet instanceof ChunkDeltaUpdateS2CPacket deltaPacket) {
            mc.execute(() -> {
                if (!isState() || !isSmartMode() || mc.player == null || mc.world == null) return;
                boolean[] triggered = {false};
                deltaPacket.visitUpdates((pos, state) -> {
                    if (isTrackedDangerBlock(state) && smartBrain.onBlockChanged(pos, state)) {
                        triggered[0] = true;
                    }
                });
                if (triggered[0]) {
                    evaluateSmart(true);
                }
            });
            return;
        }

        if (packet instanceof HealthUpdateS2CPacket healthPacket) {
            float hp = healthPacket.getHealth();
            mc.execute(() -> {
                if (!isState() || !isSmartMode() || mc.player == null || mc.world == null) return;
                if (smartBrain.onHealthPacket(hp)) {
                    evaluateSmart(true);
                }
            });
            return;
        }

        if (packet instanceof EntityEquipmentUpdateS2CPacket equipPacket) {
            int entityId = equipPacket.getEntityId();
            var list = equipPacket.getEquipmentList();
            if (list != null && !list.isEmpty()) {
                mc.execute(() -> {
                    if (!isState() || !isSmartMode() || mc.player == null || mc.world == null) return;
                    for (var pair : list) {
                        if (smartBrain.onHostileEquipmentChanged(entityId, pair.getSecond())) {
                            evaluateSmart(false);
                            break;
                        }
                    }
                });
            }
        }
    }

    private static boolean isTrackedDangerBlock(BlockState state) {
        return state != null && (state.isOf(Blocks.OBSIDIAN)
                || state.isOf(Blocks.BEDROCK)
                || state.isOf(Blocks.RESPAWN_ANCHOR)
                || state.getBlock() instanceof BedBlock);
    }

    private void onImmediatePacketThreat() {
        if (isSmartMode()) {
            evaluateSmart(true);
        } else {
            runManualCycle(true);
        }
    }

    @EventHandler(Priority.HIGHEST)
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) return;

        if (isSmartMode()) {
            evaluateSmart(false);
            return;
        }

        runManualCycle(false);
    }

    private void runManualCycle(boolean fromPacket) {
        trackSelfFall();
        boolean needTotem = shouldEquipTotemManual();
        dangerActive = needTotem;
        boolean hasTotemInOffhand = mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING;

        if (hasTotemInOffhand && !isSwapping()) {
            releaseEmergencyMainhandTotem();
        }

        if (needTotem && !hasTotemInOffhand) {
            if (!isSwapping()) {
                equipTotem(true);
            }
            if (mc.player.getOffHandStack().getItem() != Items.TOTEM_OF_UNDYING || isSwapping()) {
                engageEmergencyMainhandTotem();
            }
            return;
        }

        if (isSwapping() || fromPacket) return;

        boolean hasEnchantedTotemInOffhand = hasTotemInOffhand && mc.player.getOffHandStack().hasEnchantments();
        if (needTotem) {
            if (options.isSelected("Сохранять талисманы") && hasEnchantedTotemInOffhand && canDoNonUrgentSwap()) {
                swapToRegularTotem();
            }
        } else {
            dangerousFallingPlayer = null;
            dangerousElytraPlayer = null;

            if (savedSlotId != -1 && hasTotemInOffhand && options.isSelected("Возврат предмета") && canDoNonUrgentSwap()) {
                returnSavedItem();
            } else if (!hasTotemInOffhand) {
                savedSlotId = -1;
                savedItem = Items.AIR;
            }
        }
    }

    private void evaluateSmart(boolean fromPacket) {
        if (mc.player == null || mc.world == null) return;

        boolean hasHotbarTotem = findHotbarTotemSlot() != -1;
        SmartTotemBrain.Decision decision = smartBrain.evaluate(
                options.isSelected("Не брать если шар"), hasHotbarTotem, isSlowSwapMode());
        dangerActive = decision.equipTotem();
        dangerousFallingPlayer = smartBrain.getDangerousFallingPlayer();
        dangerousElytraPlayer = smartBrain.getDangerousElytraPlayer();

        boolean hasTotemInOffhand = mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING;
        if (hasTotemInOffhand && !isSwapping() && mc.player.age >= emergencyHoldUntilAge) {
            releaseEmergencyMainhandTotem();
        }

        if (decision.equipTotem()) {
            if (!hasTotemInOffhand) {
                if (!isSwapping()) {
                    equipTotem(decision.urgent());
                }
                boolean offhandReadyNow = mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING && !isSwapping();
                if (!offhandReadyNow && decision.immediateEmergency()) {
                    engageEmergencyMainhandTotem();
                }
                return;
            }
            if (isSwapping()) {
                if (decision.immediateEmergency()) {
                    engageEmergencyMainhandTotem();
                }
                return;
            }
            boolean hasEnchantedTotemInOffhand = mc.player.getOffHandStack().hasEnchantments();
            if (!fromPacket && options.isSelected("Сохранять талисманы")
                    && hasEnchantedTotemInOffhand && !decision.urgent() && canDoNonUrgentSwap()) {
                swapToRegularTotem();
            }
        } else if (!fromPacket && !isSwapping()) {
            releaseEmergencyMainhandTotem();
            if (savedSlotId != -1 && hasTotemInOffhand && options.isSelected("Возврат предмета")
                    && decision.allowReturn() && canDoNonUrgentSwap() && !InventoryUtils.eating()) {
                returnSavedItem();
            } else {
                if (!hasTotemInOffhand) {
                    savedSlotId = -1;
                    savedItem = Items.AIR;
                }
                if (decision.allowReturn()) {
                    tryStageHotbarInsurance();
                }
            }
        }
    }

    private void engageEmergencyMainhandTotem() {
        if (mc.player == null || mc.getNetworkHandler() == null || CombatLock.isInPostMoveWindow()) return;
        if (mc.player.getMainHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
            emergencyHoldUntilAge = Math.max(emergencyHoldUntilAge, mc.player.age + 2);
            return;
        }
        int hbTotem = findHotbarTotemSlot();
        if (hbTotem == -1) return;

        AutoGApple apple = AutoGApple.getInstance();
        if (apple != null) apple.pauseForTotem();
        if (mc.player.isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }

        int current = mc.player.getInventory().getSelectedSlot();
        if (emergencyMainhandPrevSlot == -1) {
            emergencyMainhandPrevSlot = current;
        }
        emergencyMainhandTotemSlot = hbTotem;
        emergencyHoldUntilAge = mc.player.age + 2;
        InventoryUtils.selectSlot(hbTotem);
        PlayerInteractionHelper.silentSlot(hbTotem);
    }

    private void releaseEmergencyMainhandTotem() {
        if (emergencyMainhandPrevSlot == -1 || mc.player == null) {
            emergencyMainhandPrevSlot = -1;
            emergencyMainhandTotemSlot = -1;
            emergencyHoldUntilAge = Integer.MIN_VALUE;
            return;
        }
        int prev = emergencyMainhandPrevSlot;
        int used = emergencyMainhandTotemSlot;
        emergencyMainhandPrevSlot = -1;
        emergencyMainhandTotemSlot = -1;
        emergencyHoldUntilAge = Integer.MIN_VALUE;
        if (!CombatLock.isInPostMoveWindow() && prev >= 0 && prev < 9
                && mc.player.getInventory().getSelectedSlot() == used) {
            InventoryUtils.selectSlot(prev);
            PlayerInteractionHelper.silentSlot(prev);
        }
    }

    private void tryStageHotbarInsurance() {
        long now = System.currentTimeMillis();
        if (now < nextHotbarInsuranceMs || mc.player == null || mc.interactionManager == null) return;
        if (InventoryUtils.isScreenOpen() || mc.player.isUsingItem() || !CombatLock.isMovementCleanForInv()) return;
        if (CombatLock.isInPostMoveWindow() || isSwapping()) return;
        if (findHotbarTotemSlot() != -1) {
            nextHotbarInsuranceMs = now + 1500L;
            return;
        }
        int emptyHotbar = -1;
        for (int i = 8; i >= 0; i--) {
            if (mc.player.getInventory().getStack(i).isEmpty()) {
                emptyHotbar = i;
                break;
            }
        }
        if (emptyHotbar == -1) {
            nextHotbarInsuranceMs = now + 2000L;
            return;
        }
        int invTotem = findInventoryOnlyTotemIndex();
        if (invTotem < 9) {
            nextHotbarInsuranceMs = now + 2000L;
            return;
        }
        int targetHb = emptyHotbar;
        if (scheduleSwap(invTotem, false, targetHb, null)) {
            nextHotbarInsuranceMs = now + 2500L;
        }
    }

    private boolean canDoNonUrgentSwap() {
        return System.currentTimeMillis() >= nextNonUrgentSwapMs;
    }

    private void markSwapDone() {
        long now = System.currentTimeMillis();
        lastSwapMs = now;
        nextNonUrgentSwapMs = now + 260L + ThreadLocalRandom.current().nextLong(70L);
    }

    private void trackSelfFall() {
        boolean isFalling = mc.player.getVelocity().y < -0.1
                && !mc.player.isOnGround()
                && !mc.player.isClimbing()
                && !mc.player.isTouchingWater()
                && !mc.player.isGliding();

        if (isFalling && !wasFalling) {
            fallStartY = (float) mc.player.getY();
        }
        if (mc.player.isOnGround() || mc.player.isTouchingWater() || mc.player.isClimbing()) {
            fallStartY = (float) mc.player.getY();
        }
        wasFalling = isFalling;
    }

    private void trackPlayerFall(PlayerEntity player) {
        int id = player.getId();
        double currentY = player.getY();
        Double lastY = playerLastY.get(id);

        boolean isGoingDown = lastY != null && currentY < lastY - 0.01;
        boolean isOnGroundOrWater = player.isOnGround() || player.isTouchingWater() || player.isClimbing();

        if (isGoingDown && !isOnGroundOrWater && !player.isGliding()) {
            playerFallStartY.putIfAbsent(id, lastY);
        } else if (isOnGroundOrWater) {
            playerFallStartY.remove(id);
        }
        playerLastY.put(id, currentY);
    }

    private void cleanupStalePlayerTracking() {
        if (mc.world == null) return;
        Set<Integer> activeIds = new HashSet<>();
        for (PlayerEntity player : mc.world.getPlayers()) {
            activeIds.add(player.getId());
        }
        playerLastY.keySet().retainAll(activeIds);
        playerFallStartY.keySet().retainAll(activeIds);
    }
    private boolean shouldEquipTotemManual() {
        float health = mc.player.getHealth();
        float effectiveHp = health + mc.player.getAbsorptionAmount();
        float threshold = healthThreshold.getValue();

        if (health <= threshold) return true;
        if (triggers.isSelected("Элитра") && mc.player.isGliding() && health <= elytraHealth.getValue()) return true;

        if (triggers.isSelected("Падение")) {
            float fallDistance = fallStartY - (float) mc.player.getY();
            if (fallDistance >= fallHeight.getValue() && mc.player.getVelocity().y < -0.1) return true;
        }

        if (triggers.isSelected("Анти ваншот") && checkOneshotDanger()) return true;
        if (triggers.isSelected("Якорь") && checkAnchorDanger(effectiveHp, threshold)) return true;

        EntityDangerScan dangers = scanEntityDangers(effectiveHp, threshold);
        if (triggers.isSelected("Кристалл") && dangers.crystal() && !shouldSkipCrystalDueToHead(dangers.lethalCrystal())) {
            return true;
        }
        if (triggers.isSelected("Динамит") && dangers.tnt()) return true;
        return triggers.isSelected("Вагонетка") && dangers.tntMinecart();
    }

    private boolean hasHeadInOffhand() {
        return mc.player.getOffHandStack().getItem() == Items.PLAYER_HEAD;
    }

    private boolean shouldSkipCrystalDueToHead(boolean lethalCrystal) {
        if (lethalCrystal) return false;
        if (!options.isSelected("Не брать если шар") || !hasHeadInOffhand()) return false;
        return mc.player.getHealth() > healthThreshold.getValue();
    }

    private boolean checkAnchorDanger(float effectiveHp, float threshold) {
        if (mc.world == null || mc.world.getRegistryKey() == World.NETHER) return false;
        BlockPos center = mc.player.getBlockPos();
        Box box = mc.player.getBoundingBox();
        for (int x = -5; x <= 5; x++) {
            for (int y = -3; y <= 4; y++) {
                for (int z = -5; z <= 5; z++) {
                    BlockPos pos = center.add(x, y, z);
                    BlockState state = mc.world.getBlockState(pos);
                    if (!state.isOf(Blocks.RESPAWN_ANCHOR) || state.get(RespawnAnchorBlock.CHARGES) <= 0) continue;
                    float dmg = CrystalDamage.damage(pos.toCenterPos(), mc.player, box, pos, null, 5.0f);
                    if (dmg >= effectiveHp || effectiveHp - dmg <= threshold) return true;
                }
            }
        }
        return false;
    }

    private record EntityDangerScan(boolean crystal, boolean lethalCrystal, boolean tnt, boolean tntMinecart) {}
    private EntityDangerScan scanEntityDangers(float effectiveHp, float threshold) {
        boolean needCrystal = triggers.isSelected("Кристалл") || triggers.isSelected("Анти ваншот");
        boolean needTnt = triggers.isSelected("Динамит");
        boolean needMinecart = triggers.isSelected("Вагонетка");

        if (!needCrystal && !needTnt && !needMinecart || mc.world == null) {
            return new EntityDangerScan(false, false, false, false);
        }

        double crystalRange = crystalDistance.getValue();
        double tntRange = tntDistance.getValue();
        double minecartRange = tntMinecartDistance.getValue();

        boolean crystal = false;
        boolean lethalCrystal = false;
        boolean tnt = false;
        boolean minecart = false;
        float cumulativeCrystalDmg = 0f;
        Box playerBox = mc.player.getBoundingBox();

        for (Entity entity : mc.world.getEntities()) {
            if (needCrystal && entity instanceof EndCrystalEntity) {
                double dist = mc.player.distanceTo(entity);
                if (dist <= crystalRange) {
                    crystal = true;
                }
                if (dist <= 12.0) {
                    float dmg = CrystalDamage.damage(entity.getEntityPos(), mc.player, playerBox, null, null, 6.0f);
                    cumulativeCrystalDmg += dmg;
                    if (dmg >= effectiveHp || effectiveHp - dmg <= threshold
                            || cumulativeCrystalDmg >= effectiveHp || effectiveHp - cumulativeCrystalDmg <= threshold) {
                        crystal = true;
                        lethalCrystal = true;
                    }
                }
            } else if (needTnt && !tnt && entity instanceof TntEntity) {
                tnt = mc.player.distanceTo(entity) <= tntRange;
            } else if (needMinecart && !minecart && entity instanceof TntMinecartEntity) {
                minecart = mc.player.distanceTo(entity) <= minecartRange;
            }

            if ((lethalCrystal || !needCrystal) && (tnt || !needTnt) && (minecart || !needMinecart)) {
                break;
            }
        }

        return new EntityDangerScan(crystal, lethalCrystal, tnt, minecart);
    }
    private boolean checkOneshotDanger() {
        if (mc.world == null) return false;

        dangerousFallingPlayer = null;
        dangerousElytraPlayer = null;
        boolean danger = false;

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) continue;
            trackPlayerFall(player);

            if (dangerousFallingPlayer == null && isFallingPlayerDangerous(player)) {
                dangerousFallingPlayer = player;
                danger = true;
            }
            if (dangerousElytraPlayer == null && checkElytraPlayer(player)) {
                dangerousElytraPlayer = player;
                danger = true;
            }
        }

        cleanupStalePlayerTracking();
        return danger;
    }
    private boolean isFallingPlayerDangerous(PlayerEntity player) {
        if (player.isGliding()) return false;
        Vec3d playerPos = mc.player.getEntityPos();
        double radius = 7;
        double height = 50;
        Box checkZone = new Box(
                playerPos.x - radius, playerPos.y, playerPos.z - radius,
                playerPos.x + radius, playerPos.y + height, playerPos.z + radius
        );
        if (!checkZone.intersects(player.getBoundingBox())) return false;
        if (player.getY() < mc.player.getY()) return false;

        Double fallStart = playerFallStartY.get(player.getId());
        return fallStart != null && fallStart - player.getY() >= 3;
    }
    private boolean checkElytraPlayer(PlayerEntity player) {
        if (!player.isGliding()) return false;
        double distance = mc.player.distanceTo(player);
        if (distance > 20) return false;

        Vec3d velocity = player.getVelocity();
        double speed = velocity.length();
        if (speed < 0.8) return false;

        Vec3d toMe = new Vec3d(
                mc.player.getX() - player.getX(),
                mc.player.getY() - player.getY(),
                mc.player.getZ() - player.getZ()
        ).normalize();

        Vec3d velocityNorm = velocity.normalize();
        double dot = velocityNorm.x * toMe.x + velocityNorm.y * toMe.y + velocityNorm.z * toMe.z;
        if (dot <= 0.25) return false;

        double timeToReach = distance / speed;
        if (timeToReach < 2.5) return true;

        double predictedX = player.getX() + velocity.x * timeToReach;
        double predictedY = player.getY() + velocity.y * timeToReach;
        double predictedZ = player.getZ() + velocity.z * timeToReach;
        double predictedDist = Math.sqrt(
                Math.pow(predictedX - mc.player.getX(), 2)
                        + Math.pow(predictedY - mc.player.getY(), 2)
                        + Math.pow(predictedZ - mc.player.getZ(), 2)
        );
        return predictedDist < 6;
    }

    private boolean scheduleSwap(int inventoryIndex, boolean urgent, int targetButton, Runnable afterSwap) {
        GuiMove gui = GuiMove.getInstance();
        if (gui == null) return false;
        Runnable clickTask = () -> {
            InventoryUtils.click(inventoryIndex, targetButton, SlotActionType.SWAP);
            if (afterSwap != null) afterSwap.run();
        };
        boolean scheduled = urgent
                ? gui.swapUrgent(clickTask, activeMode())
                : gui.swap(clickTask, activeMode());
        if (scheduled) {
            markSwapDone();
        }
        return scheduled;
    }
    private void equipTotem(boolean urgent) {
        int totemIndex = findTotemIndex();
        if (totemIndex == -1) return;

        ItemStack offhand = mc.player.getOffHandStack();
        boolean shouldSave = !offhand.isEmpty() && offhand.getItem() != Items.TOTEM_OF_UNDYING && savedSlotId == -1;
        Item prevItem = offhand.getItem();

        if (scheduleSwap(totemIndex, urgent, 40, () -> NotificationCenter.notifySwap("AutoTotem", "Взял тотем"))) {
            if (shouldSave) {
                savedSlotId = totemIndex;
                savedItem = prevItem;
            }
        }
    }

    private void swapToRegularTotem() {
        int regularIndex = findRegularTotemIndex();
        if (regularIndex == -1) return;
        scheduleSwap(regularIndex, false, 40, null);
    }
    private void returnSavedItem() {
        if (savedSlotId == -1 || mc.player == null || dangerActive) return;
        int indexToRestore = resolveRestoreIndex();
        if (indexToRestore == -1) {
            savedSlotId = -1;
            savedItem = Items.AIR;
            return;
        }

        GuiMove gui = GuiMove.getInstance();
        if (gui == null) return;
        boolean scheduled = gui.swap(() -> {
            if (dangerActive) return;
            InventoryUtils.click(indexToRestore, 40, SlotActionType.SWAP);
            NotificationCenter.notifySwap("AutoTotem", "Вернул предмет");
            savedSlotId = -1;
            savedItem = Items.AIR;
        }, activeMode());
        if (scheduled) {
            markSwapDone();
        }
    }

    private int resolveRestoreIndex() {
        if (savedSlotId >= 0 && savedSlotId < 36) {
            ItemStack atSaved = mc.player.getInventory().getStack(savedSlotId);
            if (!atSaved.isEmpty() && (savedItem == Items.AIR || atSaved.getItem() == savedItem)) {
                return savedSlotId;
            }
        }
        if (savedItem != Items.AIR && savedItem != Items.TOTEM_OF_UNDYING) {
            return InventoryUtils.findItemAnywhere(savedItem);
        }
        return -1;
    }

    private int findHotbarTotemSlot() {
        if (mc.player == null) return -1;
        int enchantedFallback = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!isTotem(stack)) continue;
            if (isRegularTotem(stack)) return i;
            if (enchantedFallback == -1) enchantedFallback = i;
        }
        return enchantedFallback;
    }

    private int findInventoryOnlyTotemIndex() {
        if (mc.player == null) return -1;
        int enchantedFallback = -1;
        for (int i = 9; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!isTotem(stack)) continue;
            if (isRegularTotem(stack)) return i;
            if (enchantedFallback == -1) enchantedFallback = i;
        }
        return enchantedFallback;
    }

    private int findTotemIndex() {
        if (mc.player == null) return -1;

        int invRegular = -1;
        int hbRegular = -1;
        int invAny = -1;
        int hbAny = -1;
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.inventory != mc.player.getInventory()) continue;
            int idx = slot.getIndex();
            if (idx < 0 || idx >= 36) continue;
            ItemStack stack = slot.getStack();
            if (!isTotem(stack)) continue;
            if (isRegularTotem(stack)) {
                if (idx >= 9 && invRegular == -1) invRegular = idx;
                else if (idx < 9 && hbRegular == -1) hbRegular = idx;
            } else {
                if (idx >= 9 && invAny == -1) invAny = idx;
                else if (idx < 9 && hbAny == -1) hbAny = idx;
            }
        }
        if (invRegular != -1) return invRegular;
        if (hbRegular != -1) return hbRegular;
        if (invAny != -1) return invAny;
        return hbAny;
    }

    private int findRegularTotemIndex() {
        if (mc.player == null) return -1;
        int fallback = -1;
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.inventory != mc.player.getInventory()) continue;
            int idx = slot.getIndex();
            if (idx < 0 || idx >= 36) continue;
            if (isRegularTotem(slot.getStack())) {
                if (idx >= 9) return idx;
                if (fallback == -1) fallback = idx;
            }
        }
        return fallback;
    }

    private boolean isTotem(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == Items.TOTEM_OF_UNDYING;
    }

    private boolean isRegularTotem(ItemStack stack) {
        if (!isTotem(stack)) return false;
        if (options.isSelected("Сохранять талисманы")) {
            return !stack.hasEnchantments();
        }
        return true;
    }
}
