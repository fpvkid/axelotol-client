package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.CraftingTableBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.Items;
import net.minecraft.item.Item;
import net.minecraft.item.BlockItem;
import net.minecraft.block.FallingBlock;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.attribute.EnvironmentAttributes;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.modules.impl.combat.crystal.CrystalAntiCheat;
import axelotol.modules.impl.combat.crystal.CrystalDamage;
import axelotol.modules.impl.combat.crystal.CrystalCycle;
import axelotol.modules.impl.combat.crystal.CrystalTactics;
import axelotol.modules.impl.combat.crystal.CrystalView;
import axelotol.modules.impl.combat.crystal.CrystalLedger;
import axelotol.modules.impl.combat.crystal.CrystalMotion;
import axelotol.modules.impl.combat.crystal.CrystalTerrain;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.impl.movement.GuiMove;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.math.TaskPriority;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.string.PlayerInteractionHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Getter
@FunctionRegister(name = "AutoExplosion", category = ModuleCategory.COMBAT, description = "Кристаллы и якоря с расчётом урона, защитой и синхронизацией боя")
public class AutoCrystal extends ModuleStructure {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final Direction[] FACES = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN};
    private static final Direction[] SUPPORT_FACES = {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final AngleConfig LEGIT = new AngleConfig(CombatLock.GRIM_ROTATION, true, true);
    private static AutoCrystal instance;
    public static LivingEntity target;

    private final SelectSetting mode = new SelectSetting("Режим", "Обычный — универсальный быстрый режим; Grim — оптимальный пресет под GrimAC; Hard-ac — строгий легит")
            .value("Обычный", "Grim", "Hard-ac").selected("Обычный").onChange(this::onModeChanged);
    private final BooleanSetting useCrystals = new BooleanSetting("Кристаллы", "Использовать кристаллы Края").setValue(true);
    private final BooleanSetting useAnchors = new BooleanSetting("Якоря", "Использовать якорь, когда он выгоднее установки кристалла").setValue(true);
    private final SelectSetting terrainMode = new SelectSetting("Разрушение блоков", "Авто учитывает реальные взрывы отдельно для кристаллов и якорей в текущей области")
            .value("Авто", "Нет", "Да").selected("Авто");
    private final SliderSettings chargeDelay = new SliderSettings("Задержка зарядки", "Интервал действий с якорем в тиках").range(0, 10).setValue(0);

    private final SliderSettings targetRange = new SliderSettings("Дистанция", "Дистанция поиска цели").range(1, 15).setValue(10);
    private final SliderSettings placeRange = new SliderSettings("Установка", "Дистанция установки").range(1, 6).setValue(4.5f);
    private final SliderSettings breakRange = new SliderSettings("Взрыв", "Дистанция взрыва").range(1, 6).setValue(4.5f);
    private final SliderSettings wallRange = new SliderSettings("Сквозь стены", "Дистанция действий без прямой видимости").range(0, 6).setValue(3);
    private final SliderSettings minDamage = new SliderSettings("Мин. урон", "Минимальный урон по врагу").range(0, 36).setValue(4);
    private final SliderSettings maxSelfDamage = new SliderSettings("Макс. урон", "Максимальный урон по себе").range(0, 36).setValue(8);
    private final SliderSettings prediction = new SliderSettings("Предикт", "Прогноз движения в тиках с учётом препятствий").range(0, 10).setValue(2);
    private final SliderSettings placeDelay = new SliderSettings("Задержка уст.", "Минимальный интервал установки в тиках").range(0, 10).setValue(0);
    private final SliderSettings breakDelay = new SliderSettings("Задержка взрыва", "Минимальный интервал ударов в тиках").range(0, 10).setValue(0);
    private final SelectSetting swapMode = new SelectSetting("Свап", "Тип смены предмета").value("Legit", "Packet").selected("Packet");
    private final SelectSetting rotations = new SelectSetting("Ротации", "Тип наведения").value("Packet", "Grim", "Legit", "None").selected("Packet");
    private final BooleanSetting instantBreak = new BooleanSetting("Инста-взрыв", "Мгновенный удар по кристаллу при спавне без флагов Grim Post").setValue(true);
    private final BooleanSetting multiActionCombo = new BooleanSetting("Дабл-цикл", "Взрыв и мгновенная перестановка кристалла в один тик").setValue(true);
    private final BooleanSetting autoObsidian = new BooleanSetting("Авто-обсидиан", "Подготовить базу, если нет подходящего кристалла").setValue(true);
    private final BooleanSetting autoMine = new BooleanSetting("Ломать блоки", "Расчистить место над готовой базой").setValue(true);
    private final BooleanSetting trapTarget = new BooleanSetting("Закрывать цель", "Ограничить отход обсидианом, сохраняя проход для атаки").setValue(true);
    private final BooleanSetting trapWeb = new BooleanSetting("Паутина", "Останавливать цель паутиной под ногами").setValue(true);
    private final BooleanSetting selfSave = new BooleanSetting("Сейв ног", "При угрозе кристалла закрыть ноги, сохраняя путь отхода").setValue(true);
    private final BooleanSetting invObsidian = new BooleanSetting("Обсидиан из инв.", "Брать кристаллы, обсидиан, блоки и инструменты из основного инвентаря").setValue(true);
    private final BooleanSetting antiWeakness = new BooleanSetting("Анти-слабость", "Выбрать оружие с положительным уроном при слабости").setValue(true);
    private final BooleanSetting pauseEating = new BooleanSetting("Пауза при еде", "Не прерывать использование предметов").setValue(true);
    private final BooleanSetting swing = new BooleanSetting("Анимация", "Взмах рукой при действии").setValue(true);
    private final BooleanSetting facePlace = new BooleanSetting("Добивание", "Снизить порог урона при низком здоровье или сломанной броне").setValue(true);
    private final BooleanSetting protectFriends = new BooleanSetting("Защита друзей", "Не взрывать кристаллы, опасные для друзей").setValue(true);
    private final BooleanSetting syncMelee = new BooleanSetting("Синхронизация с аурой", "После серии взрывов дать мечу зарядиться для удара по общей цели").setValue(true);
    private final BooleanSetting render = new BooleanSetting("Подсветка", "Плавная подсветка выбранной позиции").setValue(true);
    private final BooleanSetting renderInfo = new BooleanSetting("Информация", "Действие и оценка урона возле выбранного блока").setValue(true);
    private final BooleanSetting compactExplosions = new BooleanSetting("Чистые взрывы", "Убрать облака взрывов рядом с боем, сохранив звук и подсветку").setValue(true);
    private final SelectSetting material = new SelectSetting("Материал кристалла", "Шейдер модели кристалла в цвете интерфейса").value("Аврора", "Стекло", "Обычный").selected("Аврора");
    private final SliderSettings materialStrength = new SliderSettings("Блеск граней", "Выраженность бликов на поверхности кристалла").range(0, 100).setValue(65).visible(() -> !material.isSelected("Обычный"));
    private final SliderSettings materialSpeed = new SliderSettings("Скорость перелива", "Скорость движения материала кристалла").range(0, 3).setValue(1).visible(() -> material.isSelected("Аврора"));
    private final ColorSetting renderColor = new ColorSetting("Цвет ESP", "Подсветка выбранной позиции").value(ColorUtil.getColor(128, 0, 255, 190)).setColorMode(ColorSetting.CLIENT_MODE);

    private final CrystalLedger placements = new CrystalLedger(true);
    private final CrystalLedger supports = new CrystalLedger(true);
    private final CrystalLedger attacks = new CrystalLedger(true);
    private final CrystalLedger digs = new CrystalLedger();
    private final CrystalLedger webs = new CrystalLedger(true);
    private final CrystalLedger anchors = new CrystalLedger(true);
    private final CrystalLedger charges = new CrystalLedger(true);
    private final CrystalLedger detonations = new CrystalLedger(true);
    private final CrystalMotion motion = new CrystalMotion();
    private final CrystalTerrain terrain = new CrystalTerrain();
    private final CrystalCycle cycle = new CrystalCycle();
    private final CrystalView view = new CrystalView();
    private final List<BlockPos> placeableBlocks = new ArrayList<>();
    private final List<EndCrystalEntity> crystals = new ArrayList<>();
    private final List<PlayerEntity> friends = new ArrayList<>();
    private final Set<BlockPos> guarded = new HashSet<>();
    private final Map<Integer, Long> explodedCrystals = new HashMap<>();
    private final Set<Integer> seenCrystals = new HashSet<>();
    private final Map<BlockPos, ServerBlock> serverBlocks = new HashMap<>();
    private record ServerBlock(BlockState state, long received) {}
    private BlockPos renderPos;
    private BlockPos preparedSite;
    private int preparedTarget, preparedUntil;
    private Action pending;
    private Action pendingFollowUp;
    private Box enemyBox, enemyMidBox, selfBox;
    private float enemyStability = 1.0f;
    private int tick = Integer.MIN_VALUE;
    private int nextPlace, nextBreak, nextSupport;
    private int nextWeb, nextTrap, nextGuard;
    private int lastAction = -100;
    private int sentPlaces, sentBreaks;
    private int sentGuards, sentTraps;
    private int sentWebs, sentMines, dangerUntil, hostileBlastUntil;
    private int nextAnchor, sentAnchors, sentCharges, sentDetonations;
    private int lastSpawnBreakTick = Integer.MIN_VALUE;
    private int lastTargetPopId = -1;
    private int lastTargetPopTick = Integer.MIN_VALUE;
    private Item guardItem;
    private WebAura webOwner;
    private WebAura.PlaceData webPlan;
    private long now;
    private BlockPos miningPos, lastMinedPos;
    private Direction miningFace;
    private float miningProgress;
    private int miningSlot = -1, miningPrev = -1;
    private int miningInv = -1;
    private boolean miningSilent;
    private long miningStarted;
    private int miningTime, miningTicks, lastMinedUntil;
    private BlockPos pendingCrystalPos, lastPlacedBase, lastAimPos;
    private int pendingCrystalUntil, lastPlacedUntil;
    private EndCrystalEntity lastAimCrystal;
    private float lastPlaceYaw = Float.NaN;
    private int lastPlaceTick = Integer.MIN_VALUE;
    private int placeYawFlip;
    private int dupYawWaitTick = Integer.MIN_VALUE;
    private int miningStartTick = Integer.MIN_VALUE;
    private int lastDigPacketTick = Integer.MIN_VALUE;
    private int miningEquipTick = Integer.MIN_VALUE;
    private int miningStopTick = Integer.MIN_VALUE;
    private int miningMissTicks;
    private BlockState miningState;
    private int hardAcSwapSlot = -1;
    private int hardAcSwapTick = Integer.MIN_VALUE;
    private int hardAcReturnSlot = -1;
    private int hardAcReturnTick = Integer.MIN_VALUE;
    private int hardAcNextAction = Integer.MIN_VALUE;
    private long hardAcSeed = 1L;
    private NormalPreset normalPreset;

    public AutoCrystal() {
        instance = this;
        CombatLock.registerTickRestore();
        settings(mode, useCrystals, useAnchors, targetRange, placeRange, breakRange, wallRange, minDamage, maxSelfDamage, prediction,
                placeDelay, breakDelay, swapMode, rotations, instantBreak, multiActionCombo, autoObsidian, autoMine, trapTarget, trapWeb, selfSave,
                invObsidian, antiWeakness, pauseEating, facePlace, protectFriends, syncMelee, swing, render, renderInfo,
                compactExplosions, material, materialStrength, materialSpeed, renderColor, chargeDelay, terrainMode);
    }

    private boolean isHardAc() {
        return mode.isSelected("Hard-ac");
    }

    private boolean isGrimMode() {
        return mode.isSelected("Grim");
    }

    private boolean isStrictGrim() {
        return isGrimMode() || isHardAc();
    }

    private void saveNormalPresetIfNeeded() {
        if (normalPreset == null) {
            normalPreset = new NormalPreset(
                    rotations.getSelected(),
                    swapMode.getSelected(),
                    placeRange.getValue(),
                    breakRange.getValue(),
                    wallRange.getValue(),
                    placeDelay.getValue(),
                    breakDelay.getValue(),
                    chargeDelay.getValue(),
                    prediction.getValue(),
                    instantBreak.isValue(),
                    multiActionCombo.isValue(),
                    invObsidian.isValue(),
                    autoMine.isValue(),
                    trapTarget.isValue(),
                    pauseEating.isValue(),
                    swing.isValue(),
                    syncMelee.isValue()
            );
        }
    }

    private void onModeChanged() {
        if (isHardAc()) {
            saveNormalPresetIfNeeded();
            rotations.selected("Legit");
            swapMode.selected("Legit");
            placeRange.setValue(4.0f);
            breakRange.setValue(3.2f);
            wallRange.setValue(0.0f);
            placeDelay.setValue(2.0f);
            breakDelay.setValue(2.0f);
            chargeDelay.setValue(2.0f);
            prediction.setValue(1.0f);
            instantBreak.setValue(false);
            multiActionCombo.setValue(false);
            invObsidian.setValue(false);
            autoMine.setValue(false);
            trapTarget.setValue(false);
            pauseEating.setValue(true);
            swing.setValue(true);
            syncMelee.setValue(true);
        } else if (isGrimMode()) {
            saveNormalPresetIfNeeded();
            rotations.selected("Grim");
            swapMode.selected("Packet");
            placeRange.setValue(4.5f);
            breakRange.setValue(3.0f);
            wallRange.setValue(0.0f);
            placeDelay.setValue(0.0f);
            breakDelay.setValue(0.0f);
            chargeDelay.setValue(0.0f);
            prediction.setValue(2.0f);
            instantBreak.setValue(true);
            multiActionCombo.setValue(true);
            invObsidian.setValue(true);
            autoMine.setValue(true);
            trapTarget.setValue(true);
            pauseEating.setValue(true);
            swing.setValue(true);
            syncMelee.setValue(true);
        } else if (normalPreset != null) {
            NormalPreset preset = normalPreset;
            normalPreset = null;
            rotations.selected(preset.rotations());
            swapMode.selected(preset.swapMode());
            placeRange.setValue(preset.placeRange());
            breakRange.setValue(preset.breakRange());
            wallRange.setValue(preset.wallRange());
            placeDelay.setValue(preset.placeDelay());
            breakDelay.setValue(preset.breakDelay());
            chargeDelay.setValue(preset.chargeDelay());
            prediction.setValue(preset.prediction());
            instantBreak.setValue(preset.instantBreak());
            multiActionCombo.setValue(preset.multiActionCombo());
            invObsidian.setValue(preset.invObsidian());
            autoMine.setValue(preset.autoMine());
            trapTarget.setValue(preset.trapTarget());
            pauseEating.setValue(preset.pauseEating());
            swing.setValue(preset.swing());
            syncMelee.setValue(preset.syncMelee());
        }
    }

    public static AutoCrystal getInstance() {
        AutoCrystal module = Instance.get(AutoCrystal.class);
        return module != null ? module : instance;
    }

    @Override
    public void activate() { reset(); }

    @Override
    public void deactivate() {
        stopMining(true);
        reset();
        AngleConnection.INSTANCE.release(this);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        terrain.clear();
        reset();
        AngleConnection.INSTANCE.release(this);
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        terrain.clear();
        reset();
        AngleConnection.INSTANCE.release(this);
    }

    @EventHandler
    public void onLeave(GameLeftEvent event) {
        terrain.clear();
        reset();
        AngleConnection.INSTANCE.release(this);
    }

    private void reset() {
        terrain.pause();
        CombatLock.release(this);
        CombatLock.releaseMining(this);
        target = null;
        pending = null;
        pendingFollowUp = null;
        renderPos = null;
        preparedSite = null;
        miningPos = lastMinedPos = null;
        miningSlot = miningPrev = miningInv = -1;
        miningSilent = false;
        miningProgress = 0;
        miningState = null;
        miningEquipTick = miningStopTick = Integer.MIN_VALUE;
        miningMissTicks = 0;
        miningTicks = lastMinedUntil = 0;
        selfBox = enemyBox = enemyMidBox = null;
        enemyStability = 1.0f;
        tick = Integer.MIN_VALUE;
        nextPlace = nextBreak = nextSupport = sentPlaces = sentBreaks = 0;
        nextWeb = nextTrap = nextGuard = 0;
        sentGuards = sentTraps = 0;
        sentWebs = sentMines = dangerUntil = hostileBlastUntil = 0;
        nextAnchor = sentAnchors = sentCharges = sentDetonations = 0;
        lastSpawnBreakTick = Integer.MIN_VALUE;
        lastTargetPopId = -1;
        lastTargetPopTick = Integer.MIN_VALUE;
        webOwner = null;
        webPlan = null;
        guardItem = null;
        lastAction = -100;
        pendingCrystalPos = lastPlacedBase = lastAimPos = null;
        pendingCrystalUntil = lastPlacedUntil = 0;
        lastPlaceYaw = Float.NaN;
        lastPlaceTick = Integer.MIN_VALUE;
        placeYawFlip = 0;
        dupYawWaitTick = Integer.MIN_VALUE;
        miningStartTick = Integer.MIN_VALUE;
        lastDigPacketTick = Integer.MIN_VALUE;
        hardAcSwapSlot = -1;
        hardAcSwapTick = Integer.MIN_VALUE;
        hardAcReturnSlot = -1;
        hardAcReturnTick = Integer.MIN_VALUE;
        hardAcNextAction = Integer.MIN_VALUE;
        lastAimCrystal = null;
        placements.clear();
        supports.clear();
        attacks.clear();
        digs.clear();
        webs.clear();
        anchors.clear();
        charges.clear();
        detonations.clear();
        motion.clear();
        cycle.clear();
        view.clear();
        crystals.clear();
        friends.clear();
        guarded.clear();
        explodedCrystals.clear();
        seenCrystals.clear();
        serverBlocks.clear();
        placeableBlocks.clear();
    }

    private boolean isTargetPopOverdrive() {
        return target != null && target.getId() == lastTargetPopId
                && tick >= lastTargetPopTick && tick - lastTargetPopTick <= 14;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!isState() || mc.world == null) return;
        var world = mc.world;
        if (!event.isSend() && event.getPacket() instanceof BlockUpdateS2CPacket packet) {
            mc.execute(() -> { if (isState() && mc.world == world) observeServerBlock(packet.getPos(), packet.getState()); });
        } else if (!event.isSend() && event.getPacket() instanceof ChunkDeltaUpdateS2CPacket packet) {
            mc.execute(() -> { if (isState() && mc.world == world) packet.visitUpdates(this::observeServerBlock); });
        } else if (!event.isSend() && event.getPacket() instanceof ExplosionS2CPacket packet) {
            mc.execute(() -> {
                if (isState() && mc.world == world) {
                    terrain.exploded(packet.center(), packet.radius(), clock());
                    confirmExplosion(packet.center());
                }
            });
        } else if (!event.isSend() && event.getPacket() instanceof EntitiesDestroyS2CPacket destroy) {
            long stamp = clock();
            mc.execute(() -> {
                if (isState() && mc.world == world) {
                    for (int id : destroy.getEntityIds()) {
                        attacks.confirm(id, stamp);
                        explodedCrystals.remove(id);
                    }
                }
            });
        } else if (!event.isSend() && event.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 35) {
            mc.execute(() -> {
                if (!isState() || mc.world != world || mc.player == null) return;
                Entity entity = status.getEntity(world);
                if (entity instanceof PlayerEntity player && player != mc.player && validTarget(player)) {
                    lastTargetPopId = player.getId();
                    lastTargetPopTick = mc.player.age;
                }
            });
        } else if (event.isSend() && event.getPacket() instanceof PlayerActionC2SPacket packet
                && packet.getAction() == PlayerActionC2SPacket.Action.START_DESTROY_BLOCK) {
            mc.execute(() -> { if (mc.world == world) terrain.edited(packet.getPos()); });
        }
    }

    private void observeServerBlock(BlockPos pos, BlockState state) {
        long stamp = clock();
        if (serverBlocks.size() > 4096) serverBlocks.clear();
        serverBlocks.put(pos.toImmutable(), new ServerBlock(state, stamp));
        if (state.isAir() || state.isReplaceable()) {
            anchors.cancel(pos.asLong());
            charges.cancel(pos.asLong());
        } else if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
            anchors.confirm(pos.asLong(), stamp);
            if (state.get(RespawnAnchorBlock.CHARGES) > 0) {
                charges.confirm(pos.asLong(), stamp);
            }
        } else {
            supports.confirm(pos.asLong(), stamp);
        }
        if (pos.equals(miningPos) && (state.isAir() || state.isReplaceable())) {
            digs.confirm(pos.asLong(), stamp);
            lastMinedPos = miningPos;
            lastMinedUntil = tick + 8;
            nextSupport = Math.min(nextSupport, tick);
            restoreMining(true);
        }
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (!isState() || mc.player == null || mc.world == null) return;
        if (event.getEntity() instanceof EndCrystalEntity crystal && crystal.isAlive() && crystal.squaredDistanceTo(mc.player) < 256) {
            long stamp = clock();
            BlockPos base = crystal.getBlockPos().down();
            if (!attacks.hasSent(crystal.getId()) && !explodedCrystals.containsKey(crystal.getId()) && seenCrystals.add(crystal.getId())) {
                placements.confirm(base.asLong(), stamp);
                if (base.equals(pendingCrystalPos)) pendingCrystalPos = null;
            }
            if (!crystals.contains(crystal)) crystals.add(crystal);
            tryInstantSpawnBreak(crystal, stamp);
        }
    }

    private void tryInstantSpawnBreak(EndCrystalEntity crystal, long stamp) {
        if (!instantBreak.isValue() || !useCrystals.isValue()) return;
        int age = mc.player.age;
        if (!CrystalAntiCheat.canInstantSpawnBreak(isHardAc(), CombatLock.isInPostMoveWindow(),
                age, nextBreak, lastSpawnBreakTick)) {
            return;
        }
        if (paused() || mc.player.isUsingItem() || CombatLock.isActionLockedByOther(this)) return;
        if (isCrystalClearing(crystal) || attacks.blocked(crystal.getId(), stamp)) return;
        if (weaponSlot() != -1 || PlayerInteractionHelper.serverSlot() != mc.player.getInventory().getSelectedSlot()) {
            return;
        }
        if (!isServerAlreadyAimedAtCrystal(crystal)) return;
        LivingEntity liveTarget = validTarget(target) ? target : chooseTarget();
        if (liveTarget == null) return;
        target = liveTarget;
        now = stamp;
        if (enemyBox == null) enemyBox = motion.authoritativeBox(target);
        if (selfBox == null) selfBox = mc.player.getBoundingBox();
        Eval eval = evalBlast(crystal.getEntityPos(), null, null, true, 6, null);
        if (eval == null) return;
        if (!CombatLock.tryLockAction(this)) return;
        terrain.watch(crystal.getEntityPos(), false, ping(), stamp);
        mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(crystal, mc.player.isSneaking()));
        CombatLock.crystalAttack();
        if (swing.isValue()) mc.player.swingHand(Hand.MAIN_HAND);
        attacks.sent(crystal.getId(), stamp, ping());
        sentBreaks++;
        cycle.attacked();
        lastSpawnBreakTick = age;
        nextBreak = age + breakDelay.getInt();
        lastAction = age;
        view.sent();
    }

    private boolean isServerAlreadyAimedAtCrystal(EndCrystalEntity crystal) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d serverEye = CombatLock.lastSentEyePos();
        double reach = breakReach() - 0.005;
        double wall = effectiveWallRange();
        Box box = crystal.getBoundingBox().contract(0.015);
        if (rotations.isSelected("None")) {
            return inBreakRange(crystal) && distance(box, serverEye) <= reach;
        }
        Angle srv = AngleConnection.INSTANCE.getServerAngle();
        Angle out = AngleConnection.INSTANCE.getOutgoingAngle();
        if (srv == null) return false;
        return angleHitsCrystalBox(srv, box, eye, serverEye, reach, wall)
                && (out == null || angleHitsCrystalBox(out, box, eye, serverEye, reach, wall));
    }

    private boolean angleHitsCrystalBox(Angle angle, Box box, Vec3d eye, Vec3d serverEye, double reach, double wall) {
        Vec3d dir = angle.toVector();
        Optional<Vec3d> hitOpt = box.contains(eye) ? Optional.of(eye) : box.raycast(eye, eye.add(dir.multiply(reach)));
        if (hitOpt.isEmpty()) return false;
        Vec3d pt = hitOpt.get();
        if (eye.distanceTo(pt) > reach) return false;
        if (ray(eye, pt).getType() != HitResult.Type.MISS && eye.distanceTo(pt) > wall) return false;
        if (serverEye.squaredDistanceTo(eye) > 1e-6) {
            Optional<Vec3d> srvOpt = box.contains(serverEye) ? Optional.of(serverEye) : box.raycast(serverEye, serverEye.add(dir.multiply(reach)));
            if (srvOpt.isEmpty()) return false;
            Vec3d srvPt = srvOpt.get();
            if (serverEye.distanceTo(srvPt) > reach) return false;
            if (ray(serverEye, srvPt).getType() != HitResult.Type.MISS && serverEye.distanceTo(srvPt) > wall) return false;
        }
        return true;
    }

    private void confirmExplosion(Vec3d center) {
        long stamp = clock();
        boolean ours = false;
        for (EndCrystalEntity crystal : crystals) {
            if (crystal.getEntityPos().squaredDistanceTo(center) <= 4.0) {
                explodedCrystals.put(crystal.getId(), stamp);
                attacks.confirm(crystal.getId(), stamp);
                ours = true;
            }
        }
        if (pendingCrystalPos != null && crystalPos(pendingCrystalPos).squaredDistanceTo(center) < 2.5) {
            pendingCrystalPos = null;
            ours = true;
        }
        if (lastPlacedBase != null && tick <= lastPlacedUntil && crystalPos(lastPlacedBase).squaredDistanceTo(center) < 2.5) {
            ours = true;
        }
        for (long key : detonations.keys()) {
            if (BlockPos.fromLong(key).toCenterPos().squaredDistanceTo(center) <= 1.5) {
                detonations.confirm(key, stamp);
                ours = true;
            }
        }
        if (!ours && mc.player != null && mc.player.getEntityPos().squaredDistanceTo(center) <= 49.0
                && selfThreatDamage(center, null, null, 6) > 2.5f) {
            hostileBlastUntil = Math.max(hostileBlastUntil, tick + 80);
            dangerUntil = Math.max(dangerUntil, tick + 30);
        }
    }

    @EventHandler(Priority.HIGH)
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (!isState() || mc.player == null || mc.world == null) return;
        if (event.getType() == EventType.ON) {
            execute();
            return;
        }
        if (event.getType() != EventType.PRE) return;
        if (tick == mc.player.age) return;
        tick = mc.player.age;
        boolean spawnedBreakThisTick = lastSpawnBreakTick == tick;
        CombatLock.release(this);
        if (spawnedBreakThisTick) CombatLock.lockAction(this);
        now = System.nanoTime() / 1_000_000;
        pending = null;
        pendingFollowUp = null;
        webOwner = null;
        webPlan = null;
        renderPos = null;
        placeableBlocks.clear();
        observe();
        motion.update();
        if (paused() || CombatLock.isRotationLockedByOther(this) || CombatLock.isActionLockedByOther(this)) {
            idle();
            return;
        }
        if (spawnedBreakThisTick && !multiActionCombo.isValue()) {
            return;
        }
        target = chooseTarget();
        enemyStability = target == null ? 1.0f : motion.stability(target);
        int predTicks = target == null ? 0 : CrystalTactics.adaptivePredictionTicks(
                prediction.getInt(), ping(), Math.max(placements.latency(), attacks.latency()),
                enemyStability, motion.velocity(target).horizontalLengthSquared(), WebAura.isEntityWebbed(target));
        enemyBox = target == null ? null : motion.predict(target, (float) predTicks);
        enemyMidBox = target == null ? null : (predTicks <= 1 ? enemyBox : motion.predict(target, Math.max(1.0f, predTicks * 0.5f)));
        selfBox = motion.predict(mc.player, Math.min(3, prediction.getInt()));
        Action action = guard();
        if (action == null && target == null) {
            if (miningPos != null && miningStopTick != Integer.MIN_VALUE
                    && tick - miningStopTick <= CrystalTactics.stopConfirmWaitTicks(ping())
                    && canContinueActiveMine(miningPos)) {
                return;
            }
            idle();
            return;
        }
        boolean crystalSupply = hasCrystals();
        boolean prepare = crystalSupply || useAnchors.isValue() && has(Items.RESPAWN_ANCHOR) && has(Items.GLOWSTONE);
        if (pendingCrystalPos != null && (tick > pendingCrystalUntil || !placements.blocked(pendingCrystalPos.asLong(), now)
                || !isEffectiveBase(pendingCrystalPos) || !mc.world.getBlockState(pendingCrystalPos.up()).isAir())) {
            pendingCrystalPos = null;
        }
        float pendingSpawnScore = crystalSupply && pendingCrystalPos != null
                ? score(crystalPos(pendingCrystalPos), null, isBase(pendingCrystalPos) ? null : pendingCrystalPos, false) : -1;
        boolean waitingSpawn = pendingSpawnScore > 0;
        if (action == null) {
            Action brk = spawnedBreakThisTick ? null : chooseBreak();
            Action anchor = spawnedBreakThisTick ? null : chooseAnchor();
            Action detonate = anchor != null && anchor.kind == Kind.DETONATE ? anchor : null;
            Action place = crystalSupply ? choosePlace() : null;
            if (brk == null && !spawnedBreakThisTick && crystalSupply) {
                brk = chooseObstructingCrystalBreak(place);
            }
            Action liveBlast = brk;
            if (detonate != null && (liveBlast == null || detonate.score >= liveBlast.score)) liveBlast = detonate;

            boolean hasLiveBlast = liveBlast != null;
            boolean hasLethalBlast = (liveBlast != null && liveBlast.lethal)
                    || (place != null && place.lethal)
                    || (anchor != null && anchor.lethal);
            float bestShotDmg = 0f;
            if (place != null) bestShotDmg = Math.max(bestShotDmg, place.enemyDamage);
            if (anchor != null) bestShotDmg = Math.max(bestShotDmg, anchor.enemyDamage);
            if (liveBlast != null) bestShotDmg = Math.max(bestShotDmg, liveBlast.enemyDamage);
            WebAura webAura = WebAura.getInstance();
            boolean webManaged = webAura != null && webAura.isState();
            boolean activeMine = miningPos != null && canContinueActiveMine(miningPos);
            if (!activeMine && !spawnedBreakThisTick && webManaged
                    && webAura.wantsPriorityOverCrystal(target, hasLiveBlast || waitingSpawn, hasLethalBlast, bestShotDmg)) {
                idle();
                return;
            }
            boolean meleeReady = syncMelee.isValue() && meleeReachable();
            boolean preserveMine = activeMine;
            boolean urgentMelee = !preserveMine && !spawnedBreakThisTick && meleeReady && CombatLock.isMeleeUrgent();
            boolean highValueMelee = !preserveMine && !spawnedBreakThisTick && meleeReady && CombatLock.isHighValueMeleeImminent();
            boolean finisherPressure = target != null && (health(target) <= 10.0f || weakArmor(target) || WebAura.isEntityWebbed(target));
            boolean popOverdrive = isTargetPopOverdrive();
            boolean cycleYield = !preserveMine && !spawnedBreakThisTick && cycle.yield(
                    tick, meleeReady, CombatLock.meleeCooldownRemainingTicks(), CombatLock.lastMeleeTick(), finisherPressure, popOverdrive);
            boolean liveDangerToSelf = false;
            if (liveBlast != null) {
                Vec3d blastPos = liveBlast.crystal != null ? liveBlast.crystal.getEntityPos() : liveBlast.pos.toCenterPos();
                BlockPos ignored = liveBlast.crystal != null ? null : liveBlast.pos;
                float power = liveBlast.crystal != null ? 6 : 5;
                float selfDmg = selfThreatDamage(blastPos, ignored, null, power);
                liveDangerToSelf = selfDmg >= health(mc.player) * 0.55f || selfDmg > maxSelfDamage.getValue() * 0.85f;
            }
            if (CrystalTactics.shouldYieldToMelee(cycleYield, urgentMelee, hasLiveBlast, hasLethalBlast || popOverdrive, waitingSpawn)
                    || (hasLiveBlast && CrystalTactics.shouldYieldLiveBlastToMelee(
                            hasLethalBlast || popOverdrive, liveDangerToSelf, highValueMelee, liveBlast.enemyDamage))) {
                idle();
                return;
            }

            boolean preferNewPlace = place != null && liveBlast != null && !liveBlast.lethal
                    && (place.lethal || (place.enemyDamage >= liveBlast.enemyDamage + 4.0f && place.score >= liveBlast.score + 3.5f));
            if (liveBlast != null && !preferNewPlace) {
                action = liveBlast;
            } else {
                Action shot = place;
                if (anchor != null && (shot == null || CrystalTactics.preferAnchorOverPlace(
                        anchorStage(anchor), anchor.score, anchor.lethal, shot.score, shot.lethal))) {
                    shot = anchor;
                }
                Action webAction = (webManaged || spawnedBreakThisTick) ? null : web(prepare);
                BlockPos inFlightBreak = crystalSupply ? inFlightBreakBase() : null;
                boolean holdForSpawn = waitingSpawn && (shot == null || (!shot.lethal && shot.score < pendingSpawnScore + 2.5f));
                if (holdForSpawn) {
                    if (holdAimOnBase(pendingCrystalPos)) return;
                } else if (shot != null) {
                    if (waitingSpawn) {
                        pendingCrystalPos = null;
                        waitingSpawn = false;
                    }
                    boolean pickWeb = webAction != null && CrystalTactics.preferWebOverOffense(
                            false, false, hasLethalBlast, shot.enemyDamage, minDamage.getValue(),
                            !WebAura.isEntityWebbed(target) && motion.velocity(target).horizontalLengthSquared() > 0.012);
                    action = pickWeb ? webAction : shot;
                } else if (inFlightBreak != null) {
                    if (holdAimOnBase(inFlightBreak)) return;
                } else if (!spawnedBreakThisTick) {
                    if (crystalSupply && (tick >= nextSupport || (lastMinedPos != null && tick <= lastMinedUntil))) action = prepareBase();
                    if (action == null || action.kind == Kind.MINE) {
                        Action alternative = prepare ? breach() : null;
                        if (alternative != null && (action == null || CrystalTactics.preferMineAlternative(
                                action.score, mineTicks(action.pos), action.enemyDamage,
                                alternative.score, mineTicks(alternative.pos), alternative.enemyDamage))) action = alternative;
                    }
                    if (action == null) action = webAction;
                    if (action == null && prepare) action = breach();
                    if (action == null && prepare && tick >= nextSupport && preparedSite == null) action = trap(null);
                }
            }
            if (!spawnedBreakThisTick && !holdForSpawn(action, waitingSpawn)) {
                if (preparedSite != null && (action == null || action.kind != Kind.BREAK && action.kind != Kind.DETONATE && !action.lethal)) {
                    Action committed = continuePreparedSite();
                    if (committed != null) action = committed;
                    else if (preparedSite != null && supports.blocked(preparedSite.asLong(), now)) { idle(); return; }
                }
                if (action != null && action.kind == Kind.CRYSTAL && !action.lethal && autoObsidian.isValue()
                        && crystalPos(action.pos).y - target.getY() >= 0.8) {
                    Action lower = prepareBase(action, true);
                    if (lower != null) action = lower;
                }
                Action opening = reveal(action);
                if (opening != null) action = opening;
            }
            if (!spawnedBreakThisTick && miningPos != null && miningStopTick != Integer.MIN_VALUE
                    && tick - miningStopTick >= 1 && !isHardAc() && crystalSupply && tick >= nextPlace
                    && (action == null || (action.kind != Kind.BREAK && action.kind != Kind.DETONATE && !action.lethal))) {
                Action cityPlace = tryPostStopCityPlace(miningPos);
                if (cityPlace != null) {
                    restoreMining(false);
                    action = cityPlace;
                }
            }
            if (miningPos != null && (action == null || action.kind != Kind.MINE || !miningPos.equals(action.pos))) {
                float candDmg = 0f;
                if (action != null) {
                    if (action.kind == Kind.CRYSTAL || action.kind == Kind.ANCHOR
                            || action.kind == Kind.CHARGE || action.kind == Kind.DETONATE) {
                        candDmg = action.enemyDamage;
                    } else if (action.kind == Kind.BASE && action.enemyDamage > 0f) {
                        candDmg = action.enemyDamage * 0.7f;
                    }
                }
                boolean candLethal = action != null && action.lethal;
                boolean equippedPending = (miningStartTick == Integer.MIN_VALUE && tick - miningEquipTick <= 2)
                        || (miningStartTick != Integer.MIN_VALUE && miningStopTick == Integer.MIN_VALUE
                        && miningProgress < 0.08f && tick - miningStartTick <= 4);
                boolean waitingStop = miningStopTick != Integer.MIN_VALUE;
                int stopWait = CrystalTactics.stopConfirmWaitTicks(ping());
                float remTicks = waitingStop ? 0f : mineTicks(miningPos);
                boolean holdTool = CrystalTactics.shouldHoldActiveMineTool(
                        equippedPending, waitingStop, waitingStop ? tick - miningStopTick : 0, stopWait,
                        miningProgress, remTicks, hasLiveBlast, hasLethalBlast || candLethal,
                        candDmg, minDamage.getValue());
                if (holdTool && canContinueActiveMine(miningPos)) {
                    BlockHitResult mineHit = visibleHit(miningPos, true);
                    if (mineHit != null && mc.player.getEyePos().distanceTo(mineHit.getPos()) <= placeReach()) {
                        miningMissTicks = 0;
                        action = new Action(Kind.MINE, miningPos, mineHit, null, 5.0f);
                    } else if (miningMissTicks < 2) {
                        miningMissTicks++;
                        Direction face = miningFace != null ? miningFace : CrystalAntiCheat.bestVisibleFace(miningPos, mc.player.getEyePos());
                        Vec3d pt = clampedFacePoint(miningPos, face, mc.player.getEyePos());
                        action = new Action(Kind.MINE, miningPos, new BlockHitResult(pt, face, miningPos, false), null, 5.0f);
                    }
                }
            }
        }
        if (action == null) {
            if (waitingSpawn && holdAimOnBase(pendingCrystalPos)) return;
            if (!spawnedBreakThisTick) idle();
            return;
        }
        if (!CombatLock.tryAcquireRotation(this) || !CombatLock.tryLockAction(this)) {
            if (!spawnedBreakThisTick) idle();
            return;
        }
        if (action.kind != Kind.MINE) stopMining(false);
        pending = action;
        if (action.kind == Kind.BREAK && multiActionCombo.isValue() && !isHardAc() && crystalSupply && tick >= nextPlace) {
            pendingFollowUp = chooseFollowUpPlace(action);
        }
        lastAimPos = action.pos;
        lastAimCrystal = action.crystal;
        renderPos = action.pos;
        if (render.isValue()) show(action);
        if (action.kind == Kind.WEB && webPlan != null) {
            webOwner.rotate(webPlan, this);
        } else if (isHardAc() || !rotations.isSelected("None")) {
            Angle server = AngleConnection.INSTANCE.getServerAngle();
            boolean keepServerAim = server != null && aimedWithAngle(action, server)
                    && (pendingFollowUp == null || resolveBlockHitWithAngle(pendingFollowUp, server) != null);
            Vec3d aim;
            if (action.crystal != null) {
                if (pendingFollowUp != null && pendingFollowUp.hit != null
                        && rayFromPointHitsCrystal(pendingFollowUp.hit.getPos(), action.crystal)) {
                    aim = pendingFollowUp.hit.getPos();
                } else {
                    aim = crystalAim(action.crystal);
                }
            } else {
                aim = action.hit.getPos();
            }
            AngleConnection.INSTANCE.setRampUpFactor(1);
            Angle angle = keepServerAim ? server : MathAngle.calculateAngle(aim);
            angle = avoidDuplicatePlaceYaw(angle, server, pendingFollowUp != null ? pendingFollowUp : action);
            AngleConnection.INSTANCE.rotateTo(angle, 1, activeRotationConfig(),
                    TaskPriority.CRUCIAL_FOR_PLAYER_LIFE, this);
        } else {
            AngleConnection.INSTANCE.release(this);
        }
    }

    private boolean rayFromPointHitsCrystal(Vec3d targetPoint, EndCrystalEntity crystal) {
        if (targetPoint == null || crystal == null) return false;
        Angle cand = MathAngle.calculateAngle(targetPoint).adjustSensitivity();
        return angleHitsCrystalBox(cand, crystal.getBoundingBox().contract(0.02),
                mc.player.getEyePos(), CombatLock.lastSentEyePos(), breakReach() - 0.005, effectiveWallRange());
    }

    private Action tryPostStopCityPlace(BlockPos brokenBlock) {
        BlockPos base = brokenBlock.down();
        if (!isBase(base) || distanceToBlock(base, mc.player.getEyePos()) > placeReach()) return null;
        if (placements.blocked(base.asLong(), now) || CrystalDamage.wouldFloodSpace(brokenBlock)) return null;
        if (!crystalSpaceIgnoring(base, brokenBlock) || !canBreakAt(base)) return null;
        Eval eval = evalBlast(crystalPos(base), brokenBlock, null, false, 6, brokenBlock);
        if (eval == null || !CrystalTactics.allowPostStopCityPlace(
                isHardAc(), tick - miningStopTick, true, eval.enemyDamage, minDamage.getValue(), eval.lethal)) {
            return null;
        }
        BlockHitResult hit = placeHitVirtual(base, null, brokenBlock);
        if (hit == null) return null;
        return new Action(Kind.CRYSTAL, base, hit, null, eval.score + 4.0f, eval.enemyDamage, eval.lethal, null, brokenBlock, false);
    }

    private Angle effectiveActionAngle() {
        if (isHardAc()) return AngleConnection.INSTANCE.getServerAngle();
        Angle outgoing = AngleConnection.INSTANCE.getOutgoingAngle();
        return outgoing != null ? outgoing : AngleConnection.INSTANCE.getServerAngle();
    }

    private AngleConfig activeRotationConfig() {
        if (isHardAc()) return CombatLock.HARD_AC_CONFIG;
        return switch (rotations.getSelected()) {
            case "Packet" -> CombatLock.PACKET_CONFIG;
            case "Grim" -> CombatLock.GRIM_FREE_CONFIG;
            default -> LEGIT;
        };
    }

    private boolean isBlockPlaceKind(Kind kind) {
        return kind == Kind.CRYSTAL || kind == Kind.BASE || kind == Kind.GUARD || kind == Kind.DENY
                || kind == Kind.TRAP || kind == Kind.WEB || kind == Kind.ANCHOR
                || kind == Kind.CHARGE || kind == Kind.DETONATE;
    }

    private Angle avoidDuplicatePlaceYaw(Angle desired, Angle server, Action action) {
        if (desired == null || server == null || action == null) return desired;
        boolean blockPlace = isBlockPlaceKind(action.kind);
        if (!blockPlace && action.crystal == null) return desired;
        float gcd = MathAngle.liveGcd();
        if (!CrystalAntiCheat.needsYawBreak(desired.getYaw(), desired.getPitch(),
                server.getYaw(), server.getPitch(), lastPlaceYaw, tick - lastPlaceTick, gcd, blockPlace)) {
            return desired;
        }
        float[] candidates = CrystalAntiCheat.yawNudgeCandidates(desired.getYaw(), gcd, ++placeYawFlip);
        for (float candYaw : candidates) {
            Angle cand = new Angle(candYaw, desired.getPitch());
            if (action.crystal != null ? rayHitsBox(cand, action.crystal.getBoundingBox(), breakReach())
                    : rayHitsBlockAction(cand, action)) {
                return cand;
            }
        }
        return desired;
    }

    private boolean rayHitsBox(Angle angle, Box box, double reach) {
        if (angle == null || box == null) return false;
        Vec3d eye = mc.player.getEyePos();
        return box.contains(eye) || box.raycast(eye, eye.add(angle.toVector().multiply(reach))).isPresent();
    }

    private boolean shouldDelayDuplicatePlace(Action action) {
        if (action == null || !isBlockPlaceKind(action.kind)) return false;
        if (!isHardAc() && rotations.isSelected("None")) return false;
        Angle active = effectiveActionAngle();
        if (active == null) return false;
        if (dupYawWaitTick == tick - 1) return false;
        float gcd = MathAngle.liveGcd();
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        float dYaw = server != null ? MathHelper.wrapDegrees(active.getYaw() - server.getYaw()) : Float.NaN;
        float dPitch = server != null ? active.getPitch() - server.getPitch() : Float.NaN;
        boolean zeroYawNow = server != null && CrystalAntiCheat.isZeroYawPitchChange(dYaw, dPitch, gcd);
        boolean samePlaceYaw = !Float.isNaN(lastPlaceYaw) && tick > lastPlaceTick && tick - lastPlaceTick <= 24
                && Math.abs(MathHelper.wrapDegrees(active.getYaw() - lastPlaceYaw)) < Math.max(0.05f, gcd * 0.65f);
        if (!zeroYawNow && !samePlaceYaw) return false;
        for (float candYaw : CrystalAntiCheat.yawNudgeCandidates(active.getYaw(), gcd, placeYawFlip + 1)) {
            if (rayHitsBlockAction(new Angle(candYaw, active.getPitch()), action)) {
                dupYawWaitTick = tick;
                return true;
            }
        }
        return false;
    }

    private boolean rayHitsBlockAction(Angle angle, Action action) {
        if (angle == null || action == null || action.crystal != null || action.hit == null) return false;
        Vec3d eye = mc.player.getEyePos();
        double reach = placeReach();
        Vec3d end = eye.add(angle.toVector().multiply(reach));
        BlockPos vSolid = action.virtualBase ? action.pos : null;
        BlockHitResult hit = rayWithVirtual(eye, end, vSolid, action.assumedAir);
        boolean directTarget = action.kind == Kind.CRYSTAL || action.kind == Kind.DETONATE || action.kind == Kind.CHARGE;
        if (hit.getType() == HitResult.Type.BLOCK && eye.distanceTo(hit.getPos()) <= reach) {
            if (directTarget) {
                return hit.getBlockPos().equals(action.pos);
            }
            BlockPos base = hit.getBlockPos();
            if (base.equals(action.hit.getBlockPos()) && hit.getSide() == action.hit.getSide()) return true;
            BlockState baseState = mc.world.getBlockState(base);
            if (base.offset(hit.getSide()).equals(action.pos) && !baseState.isReplaceable()
                    && mc.world.getBlockEntity(base) == null && (mc.player.isSneaking() || !isInteractable(baseState))) {
                return true;
            }
        }
        if (!isHardAc() && effectiveWallRange() > 0.0 && eye.distanceTo(action.hit.getPos()) <= Math.min(reach, effectiveWallRange())) {
            BlockPos boxPos = directTarget ? action.pos : action.hit.getBlockPos();
            return new Box(boxPos).expand(0.004).raycast(eye, end).isPresent();
        }
        return false;
    }

    private void markBlockPlaced() {
        Angle active = effectiveActionAngle();
        lastPlaceYaw = active != null ? active.getYaw() : mc.player.getYaw();
        lastPlaceTick = tick;
        hardAcSeed += 17L;
    }

    private boolean prepareHardAcSlot(int slot) {
        if (!isHardAc()) return true;
        if (slot < 0) return true;
        if (slot >= 9) return false;
        int selected = mc.player.getInventory().getSelectedSlot();
        if (selected == slot) {
            if (PlayerInteractionHelper.serverSlot() != slot) {
                PlayerInteractionHelper.silentSlot(slot);
                hardAcSwapSlot = slot;
                hardAcSwapTick = tick;
                return false;
            }
            if (hardAcSwapSlot == slot && tick - hardAcSwapTick < 1) return false;
            return true;
        }
        if (hardAcReturnSlot < 0) hardAcReturnSlot = selected;
        InventoryUtils.selectSlot(slot);
        hardAcSwapSlot = slot;
        hardAcSwapTick = tick;
        hardAcReturnTick = tick + 4;
        return false;
    }

    private void flushHardAcIdleSlot() {
        if (!isHardAc() || hardAcReturnSlot < 0 || mc.player == null) return;
        if (tick < hardAcReturnTick) return;
        if (mc.player.getInventory().getSelectedSlot() == hardAcSwapSlot) {
            InventoryUtils.selectSlot(hardAcReturnSlot);
        }
        hardAcReturnSlot = -1;
        hardAcSwapSlot = -1;
    }

    private boolean holdForSpawn(Action action, boolean waitingSpawn) {
        return waitingSpawn && action == null;
    }

    private boolean holdAimOnBase(BlockPos basePos) {
        if (basePos == null || !CombatLock.tryAcquireRotation(this)) return false;
        stopMining(false);
        lastAimPos = basePos;
        lastAimCrystal = null;
        if (isHardAc() || !rotations.isSelected("None")) {
            Angle server = AngleConnection.INSTANCE.getServerAngle();
            Box expected = expectedCrystalBox(basePos);
            Vec3d aim = resolveCrystalAimPoint(expected);
            if (aim == null) aim = crystalPos(basePos).add(0, 1.0, 0);
            Vec3d eye = mc.player.getEyePos();
            boolean alreadyAimed = server != null && (expected.contains(eye)
                    || expected.raycast(eye, eye.add(server.toVector().multiply(breakReach()))).isPresent());
            Angle desired = alreadyAimed ? server : MathAngle.calculateAngle(aim);
            if (server != null && !alreadyAimed) {
                float gcd = MathAngle.liveGcd();
                if (CrystalAntiCheat.needsYawBreak(desired.getYaw(), desired.getPitch(),
                        server.getYaw(), server.getPitch(), lastPlaceYaw, tick - lastPlaceTick, gcd, false)) {
                    for (float candYaw : CrystalAntiCheat.yawNudgeCandidates(desired.getYaw(), gcd, ++placeYawFlip)) {
                        Angle cand = new Angle(candYaw, desired.getPitch());
                        if (rayHitsBox(cand, expected, breakReach())) {
                            desired = cand;
                            break;
                        }
                    }
                }
            }
            AngleConnection.INSTANCE.setRampUpFactor(1);
            AngleConnection.INSTANCE.rotateTo(desired, 1,
                    activeRotationConfig(),
                    TaskPriority.CRUCIAL_FOR_PLAYER_LIFE, this);
        }
        return true;
    }

    private boolean isCrystalClearing(EndCrystalEntity crystal) {
        return explodedCrystals.containsKey(crystal.getId()) || attacks.isInFlight(crystal.getId(), now);
    }

    private BlockPos inFlightBreakBase() {
        double reach = placeReach();
        Vec3d eye = mc.player.getEyePos();
        for (EndCrystalEntity crystal : crystals) {
            if (!isCrystalClearing(crystal)) continue;
            BlockPos base = crystal.getBlockPos().down();
            if (isBase(base) && distanceToBlock(base, eye) <= reach && canBreakAt(base)
                    && score(crystalPos(base), null, null, false) > 0) {
                return base;
            }
        }
        return null;
    }

    private int anchorStage(Action anchor) {
        return switch (anchor.kind) {
            case DETONATE -> 0;
            case CHARGE -> 1;
            default -> 2;
        };
    }

    private void idle() {
        stopMining(false);
        flushHardAcIdleSlot();
        CombatLock.release(this);
        AngleConnection.INSTANCE.release(this);
    }

    private boolean paused() {
        GuiMove gui = GuiMove.getInstance();
        kkkkk aura = kkkkk.getInstance();
        return !mc.player.isAlive() || mc.player.isSpectator() || InventoryUtils.isScreenOpen()
                || gui != null && (gui.hasSwap() || gui.isBusy())
                || CombatLock.isUtilityBusy() || CombatLock.isTotemBusy() || CombatLock.hasPendingSlotRestore()
                || aura != null && aura.isState() && aura.isMaceEquipPending()
                || CrystalAntiCheat.isStrictMultiActionBlocked(
                        isStrictGrim(), pauseEating.isValue(), mc.player.isUsingItem(), CombatLock.isEating())
                || mc.interactionManager.isBreakingBlock();
    }

    private void observe() {
        terrain.update(now);
        serverBlocks.entrySet().removeIf(e -> now - e.getValue().received > 3000
                || e.getValue().state == mc.world.getBlockState(e.getKey()));
        crystals.clear();
        friends.clear();
        explodedCrystals.entrySet().removeIf(e -> mc.world.getEntityById(e.getKey()) == null || now - e.getValue() > 500L);
        seenCrystals.removeIf(id -> mc.world.getEntityById(id) == null);
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof EndCrystalEntity crystal && crystal.isAlive() && crystal.squaredDistanceTo(mc.player) < 256) {
                if (explodedCrystals.containsKey(crystal.getId())) continue;
                crystals.add(crystal);
                BlockPos base = crystal.getBlockPos().down();
                if (!attacks.hasSent(crystal.getId()) && seenCrystals.add(crystal.getId())) {
                    placements.confirm(base.asLong(), now);
                    if (base.equals(pendingCrystalPos)) pendingCrystalPos = null;
                }
            }
        }
        for (long key : supports.keys()) {
            if (!mc.world.getBlockState(BlockPos.fromLong(key)).isReplaceable()) supports.confirm(key, now);
        }
        for (long id : attacks.keys()) {
            Entity entity = mc.world.getEntityById((int) id);
            if (entity == null || entity.isRemoved()) attacks.confirm(id, now);
        }
        for (long key : digs.keys()) {
            if (mc.world.getBlockState(BlockPos.fromLong(key)).isAir()) digs.confirm(key, now);
        }
        if (miningPos != null && (mc.world.getBlockState(miningPos).isAir() || mc.world.getBlockState(miningPos).isReplaceable())) {
            digs.confirm(miningPos.asLong(), now);
            lastMinedPos = miningPos;
            lastMinedUntil = tick + 8;
            nextSupport = Math.min(nextSupport, tick);
            restoreMining(true);
        }
        for (long key : webs.keys()) {
            if (mc.world.getBlockState(BlockPos.fromLong(key)).isOf(Blocks.COBWEB)) webs.confirm(key, now);
        }
        placements.prune(now);
        supports.prune(now);
        guarded.removeIf(pos -> mc.world.getBlockState(pos).isReplaceable() && !supports.blocked(pos.asLong(), now));
        attacks.prune(now);
        digs.prune(now);
        webs.prune(now);
        observeAnchors();
        if (protectFriends.isValue()) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player != mc.player && player.isAlive() && FriendUtils.isFriend(player)) friends.add(player);
            }
        }
    }

    private LivingEntity chooseTarget() {
        double engageRange = placeReach() + 4.8;
        boolean anyEngageable = false;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (validTarget(player) && mc.player.distanceTo(player) <= engageRange) {
                anyEngageable = true;
                break;
            }
        }
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            LivingEntity auraTarget = validTarget(kkkkk.target) ? kkkkk.target
                    : (validTarget(aura.lastTarget) && System.currentTimeMillis() - aura.getLastTargetTimeMs() <= 1500L
                    ? aura.lastTarget : null);
            if (auraTarget != null && (mc.player.distanceTo(auraTarget) <= engageRange || !anyEngageable)) {
                return auraTarget;
            }
        }
        PlayerEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!validTarget(player)) continue;
            double score = mc.player.distanceTo(player) + health(player) * 0.08;
            if (WebAura.isEntityWebbed(player)) score -= 2.2;
            if (weakArmor(player)) score -= 1.8;
            if (hasExposedCrystalAngle(player)) score -= 1.5;
            if (player == target) score -= 1.0;
            if (score < bestScore) { bestScore = score; best = player; }
        }
        return best;
    }

    private boolean hasExposedCrystalAngle(PlayerEntity player) {
        BlockPos feet = player.getBlockPos();
        for (Direction side : SIDES) {
            BlockState state = mc.world.getBlockState(feet.offset(side));
            if (state.isReplaceable() || state.getBlock().getBlastResistance() <= 6.0f) return true;
        }
        return false;
    }

    private boolean validTarget(LivingEntity entity) {
        return entity instanceof PlayerEntity player && !player.isCreative() && !player.isSpectator()
                && !player.isInvulnerable() && !player.isRemoved() && CombatLock.isValidEnemy(player, targetRange.getValue());
    }

    private Action chooseBreak() {
        if (!useCrystals.isValue() || tick < nextBreak || weaponSlot() == -2) return null;
        Action best = null;
        Vec3d eye = mc.player.getEyePos();
        double placeRangeVal = placeReach();
        double brkReach = breakReach();
        Angle activeAngle = effectiveActionAngle();
        boolean legitRot = isHardAc() || rotations.isSelected("Legit");
        for (EndCrystalEntity crystal : crystals) {
            if (isCrystalClearing(crystal) || attacks.blocked(crystal.getId(), now) || !inBreakRange(crystal)) continue;
            Eval eval = evalBlast(crystal.getEntityPos(), null, null, true, 6, null);
            if (eval == null) continue;
            boolean alreadyAimed = activeAngle != null && (crystal.getBoundingBox().contains(eye)
                    || crystal.getBoundingBox().raycast(eye, eye.add(activeAngle.toVector().multiply(brkReach))).isPresent());
            Vec3d aimPt = crystalAim(crystal);
            double rotDiff = activeAngle != null ? AngleConnection.computeRotationDifference(activeAngle, MathAngle.calculateAngle(aimPt)) : 0.0;
            BlockPos base = crystal.getBlockPos().down();
            boolean chainable = isBase(base) && distanceToBlock(base, eye) <= placeRangeVal;
            boolean activeCombo = base.equals(lastPlacedBase) && tick <= lastPlacedUntil;
            float score = CrystalTactics.scoreBreakReadiness(eval.score, alreadyAimed, rotDiff, legitRot, chainable, activeCombo, eval.lethal)
                    + (crystal == lastAimCrystal ? 0.15f : 0f);
            if (best == null || score > best.score) {
                best = new Action(Kind.BREAK, base, null, crystal, score, eval.enemyDamage, eval.lethal);
            }
        }
        return best;
    }

    private Action chooseFollowUpPlace(Action brk) {
        if (brk == null || brk.crystal == null || !useCrystals.isValue() || !hasCrystals() || tick < nextPlace) return null;
        double range = placeReach();
        Vec3d eye = mc.player.getEyePos();
        boolean noRot = !isHardAc() && rotations.isSelected("None");
        BlockPos primaryBase = brk.crystal.getBlockPos().down();
        Action best = evalFollowUpBase(primaryBase, brk.crystal, eye, range, noRot, 0.75f);
        if (best != null && best.lethal) return best;
        for (BlockPos cursor : BlockPos.iterate(primaryBase.add(-1, -1, -1), primaryBase.add(1, 1, 1))) {
            if (cursor.equals(primaryBase)) continue;
            Action cand = evalFollowUpBase(cursor.toImmutable(), brk.crystal, eye, range, noRot, 0.0f);
            if (cand != null && (best == null || cand.score > best.score)) {
                best = cand;
            }
        }
        return best;
    }

    private Action evalFollowUpBase(BlockPos base, EndCrystalEntity clearingCrystal, Vec3d eye,
                                    double range, boolean noRot, float continuityBonus) {
        if (!isBase(base) || distanceToBlock(base, eye) > range) return null;
        if (placements.blocked(base.asLong(), now) || !crystalSpaceIgnoringEntity(base, clearingCrystal) || !canBreakAt(base)) {
            return null;
        }
        if (!canPossiblyDamageTarget(crystalPos(base), 6)) return null;
        Eval eval = evalBlast(crystalPos(base), null, null, false, 6, null);
        if (eval == null) return null;
        BlockHitResult hit = placeHitForCombo(base, clearingCrystal);
        if (hit == null) return null;
        if (!noRot && !rayFromPointHitsCrystal(hit.getPos(), clearingCrystal)) return null;
        float score = eval.score + continuityBonus - (float) eye.distanceTo(hit.getPos()) * 0.03f;
        return new Action(Kind.CRYSTAL, base, hit, null, score, eval.enemyDamage, eval.lethal);
    }

    private boolean isSafeToClearCrystal(EndCrystalEntity crystal) {
        Vec3d pos = crystal.getEntityPos();
        float self = selfThreatDamage(pos, null, null, 6);
        if (self > maxSelfDamage.getValue() || self >= health(mc.player) - 1) return false;
        for (PlayerEntity friend : friends) {
            float friendDamage = CrystalDamage.damage(pos, friend, friend.getBoundingBox(), null, null, 6, null);
            if (friendDamage > maxSelfDamage.getValue() || friendDamage >= health(friend) - 1) return false;
        }
        return true;
    }

    private boolean crystalSpaceIgnoringEntity(BlockPos pos, Entity ignoredEntity) {
        if (!mc.world.getBlockState(pos.up()).isAir() || !mc.world.getWorldBorder().contains(pos)) return false;
        Box box = new Box(pos.up()).stretch(0, 1, 0);
        return mc.world.getOtherEntities(ignoredEntity, box, this::blocksCrystalPlacement).isEmpty();
    }

    private Eval bestPlacementUnlockedBy(EndCrystalEntity crystal) {
        if (!hasCrystals() || target == null || !isSafeToClearCrystal(crystal)) return null;
        double range = placeReach();
        BlockPos cPos = crystal.getBlockPos();
        Eval best = null;
        for (BlockPos cursor : BlockPos.iterate(cPos.add(-2, -2, -2), cPos.add(2, 1, 2))) {
            if (!isBase(cursor) || distanceToBlock(cursor, mc.player.getEyePos()) > range) continue;
            BlockPos pos = cursor.toImmutable();
            if (placements.blocked(pos.asLong(), now) || crystalSpace(pos)) continue;
            if (!crystalSpaceIgnoringEntity(pos, crystal) || !canBreakAt(pos) || placeHit(pos) == null) continue;
            Eval eval = evalBlast(crystalPos(pos), null, null, false, 6, null);
            if (eval != null && (best == null || eval.score > best.score)) {
                best = eval;
            }
        }
        return best;
    }

    private Action chooseObstructingCrystalBreak(Action currentBestPlace) {
        if (!useCrystals.isValue() || !hasCrystals() || tick < nextBreak || weaponSlot() == -2) return null;
        Action best = null;
        float minUnlockedScore = currentBestPlace != null ? currentBestPlace.score + 2.5f : 0.0f;
        for (EndCrystalEntity crystal : crystals) {
            if (isCrystalClearing(crystal) || attacks.blocked(crystal.getId(), now) || !inBreakRange(crystal)) continue;
            Eval unlocked = bestPlacementUnlockedBy(crystal);
            if (unlocked == null || unlocked.score <= minUnlockedScore) continue;
            float score = unlocked.score + (crystal == lastAimCrystal ? 0.15f : 0);
            if (best == null || score > best.score) {
                best = new Action(Kind.BREAK, crystal.getBlockPos().down(), null, crystal, score, unlocked.enemyDamage, unlocked.lethal);
            }
        }
        return best;
    }

    private boolean hasStuckClearingCrystalAt(BlockPos base) {
        Box space = new Box(base.up()).stretch(0, 1, 0);
        for (EndCrystalEntity crystal : crystals) {
            if (isCrystalClearing(crystal) && attacks.attempts(crystal.getId()) >= 2
                    && (crystal.getBlockPos().down().equals(base) || crystal.getBoundingBox().intersects(space))) {
                return true;
            }
        }
        return false;
    }

    private boolean canPossiblyDamageTarget(Vec3d source, float power) {
        if (target == null) return false;
        float targetHp = health(target);
        float required = CrystalTactics.effectiveRequiredDamage(
                minDamage.getValue(), targetHp, facePlace.isValue(),
                weakArmor(target), WebAura.isEntityWebbed(target), isTargetPopOverdrive());
        float threshold = Math.min(required, targetHp);
        Box authCurr = motion.authoritativeBox(target);
        if (CrystalDamage.maxDamage(source, target, authCurr != null ? authCurr : target.getBoundingBox(), power) >= threshold) return true;
        if (enemyMidBox != null && CrystalDamage.maxDamage(source, target, enemyMidBox, power) >= threshold) return true;
        return enemyBox != null && CrystalDamage.maxDamage(source, target, enemyBox, power) >= threshold;
    }

    private Action choosePlace() {
        if (tick < nextPlace) return null;
        Action best = null;
        double range = placeReach();
        Vec3d eye = mc.player.getEyePos();
        Vec3d vel = mc.player.getVelocity();
        boolean moving = vel.horizontalLengthSquared() > 0.0025;
        Vec3d nextEye = moving ? eye.add(vel) : eye;
        BlockPos center = BlockPos.ofFloored(eye);
        int radius = MathHelper.ceil(range);
        Angle activeAngle = effectiveActionAngle();
        for (BlockPos cursor : BlockPos.iterate(center.add(-radius, -radius, -radius), center.add(radius, radius, radius))) {
            if (!isBase(cursor) || distanceToBlock(cursor, eye) > range) continue;
            if (!canPossiblyDamageTarget(crystalPos(cursor), 6)) continue;
            BlockPos pos = cursor.toImmutable();
            if (placements.blocked(pos.asLong(), now) || !crystalSpace(pos) || !canBreakAt(pos)) continue;
            Eval eval = evalBlast(crystalPos(pos), null, null, false, 6, null);
            if (eval == null) continue;
            BlockHitResult hit = placeHit(pos);
            if (hit == null) continue;
            placeableBlocks.add(pos);
            float score = eval.score - (float) eye.distanceTo(hit.getPos()) * 0.03f;
            if (moving) {
                double nextDist = distanceToBlock(pos, nextEye);
                if (nextDist > range - 0.05) score -= 0.75f;
                else score += 0.25f;
            }
            if (pos.equals(lastAimPos)) score += 0.35f;
            if (pos.equals(lastPlacedBase) && tick <= lastPlacedUntil) score += 0.65f;
            if (activeAngle != null && rayHitsPos(activeAngle, pos, range)) score += 0.35f;
            if (hasStuckClearingCrystalAt(pos)) score -= 1.4f;
            if (best == null || score > best.score) best = new Action(Kind.CRYSTAL, pos, hit, null, score, eval.enemyDamage, eval.lethal);
        }
        return best;
    }

    private void observeAnchors() {
        for (long key : anchors.keys()) if (mc.world.getBlockState(BlockPos.fromLong(key)).isOf(Blocks.RESPAWN_ANCHOR)) anchors.confirm(key, now);
        for (long key : charges.keys()) {
            BlockState state = mc.world.getBlockState(BlockPos.fromLong(key));
            if (state.isOf(Blocks.RESPAWN_ANCHOR) && state.get(RespawnAnchorBlock.CHARGES) > 0) charges.confirm(key, now);
        }
        for (long key : detonations.keys()) if (!mc.world.getBlockState(BlockPos.fromLong(key)).isOf(Blocks.RESPAWN_ANCHOR)) detonations.confirm(key, now);
        anchors.prune(now);
        charges.prune(now);
        detonations.prune(now);
    }

    private boolean isNetherAnchorSafeDimension() {
        return mc.world.getRegistryKey() == net.minecraft.world.World.NETHER
                || mc.world.getDimensionEntry().matchesKey(net.minecraft.world.dimension.DimensionTypes.THE_NETHER);
    }

    private boolean anchorExplodes(BlockPos pos) {
        if (isNetherAnchorSafeDimension()) return false;
        return anchorExplodesAtPos(pos);
    }

    private boolean anchorExplodesAtPos(BlockPos pos) {
        return !mc.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS_GAMEPLAY, pos);
    }

    private int safeItemSlot(Item item, boolean allowInventory) {
        return CombatLock.resolveItemSlot(item, allowInventory, isHardAc(), true);
    }

    private boolean has(Item item) {
        return mc.player.getOffHandStack().isOf(item) || safeItemSlot(item, invObsidian.isValue()) >= 0;
    }

    public boolean hasExplosiveSupply() {
        return isState() && mc.player != null
                && (hasCrystals() || (useAnchors.isValue() && has(Items.RESPAWN_ANCHOR) && has(Items.GLOWSTONE)));
    }

    private Action chooseAnchor() {
        if (!useAnchors.isValue() || tick < nextAnchor || isNetherAnchorSafeDimension()) return null;
        boolean glow = has(Items.GLOWSTONE);
        boolean freshAnchorSupply = glow && has(Items.RESPAWN_ANCHOR);
        for (long key : anchors.keys()) if (anchors.blocked(key, now)) freshAnchorSupply = false;
        for (long key : detonations.keys()) if (detonations.blocked(key, now)) freshAnchorSupply = false;
        Action best = null;
        Vec3d eye = mc.player.getEyePos();
        double range = placeReach();
        BlockPos center = BlockPos.ofFloored(eye);
        int radius = MathHelper.ceil(range);
        for (BlockPos cursor : BlockPos.iterate(center.add(-radius, -radius, -radius), center.add(radius, radius, radius))) {
            double dist = distanceToBlock(cursor, eye);
            if (dist > range) continue;
            long key = cursor.asLong();
            BlockState state = mc.world.getBlockState(cursor);
            boolean worldPlaced = state.isOf(Blocks.RESPAWN_ANCHOR);
            boolean optimisticPlaced = !worldPlaced && CrystalTactics.allowOptimisticAnchorStep(
                    isHardAc(), anchors.isInFlight(key, now), anchors.attempts(key));
            boolean placed = worldPlaced || optimisticPlaced;
            if (!placed && (!freshAnchorSupply || !blockSpace(cursor) || reserves(cursor))) continue;
            if (!anchorExplodesAtPos(cursor)) continue;
            if (placed && detonations.blocked(key, now)) continue;
            int charge = worldPlaced ? state.get(RespawnAnchorBlock.CHARGES) : 0;
            if (charge == 0 && CrystalTactics.allowOptimisticAnchorStep(
                    isHardAc(), charges.isInFlight(key, now), charges.attempts(key))) {
                charge = 1;
            }
            if (placed && charge == 0 && (!glow || charges.blocked(key, now))) continue;
            BlockPos pos = cursor.toImmutable();
            BlockHitResult hit = !placed ? supportHit(pos)
                    : (worldPlaced ? visibleHit(pos, true) : visibleHitVirtual(pos));
            if (hit == null) continue;
            Eval eval = evalBlast(pos.toCenterPos(), pos, null, charge > 0, 5, null);
            if (eval == null) continue;
            float score = eval.score - (placed ? charge > 0 ? 0 : 0.4f : 1.0f);
            if (!mc.world.getFluidState(cursor).isEmpty() || CrystalDamage.hasWaterNearSource(pos.toCenterPos())) score -= 0.35f;
            if (pos.equals(lastAimPos)) score += 0.15f;
            if (score <= 0 || best != null && score <= best.score) continue;
            Kind kind = !placed ? Kind.ANCHOR : charge == 0 ? Kind.CHARGE : Kind.DETONATE;
            best = new Action(kind, pos, hit, null, score, eval.enemyDamage, eval.lethal, null, null, optimisticPlaced);
        }
        return best;
    }

    private void executeAnchor(Action action) {
        BlockHitResult hit = resolveBlockHit(action);
        if (!useAnchors.isValue() || hit == null || shouldDelayDuplicatePlace(action) || !anchorExplodes(action.pos)
                || blastScore(action.pos.toCenterPos(), action.pos, null, action.kind == Kind.DETONATE, 5) <= 0) return;
        long key = action.pos.asLong();
        BlockState state = mc.world.getBlockState(action.pos);
        boolean worldAnchor = state.isOf(Blocks.RESPAWN_ANCHOR);
        boolean optAnchor = !worldAnchor && action.virtualBase
                && CrystalTactics.allowOptimisticAnchorStep(isHardAc(), anchors.isInFlight(key, now), anchors.attempts(key));
        if (action.kind == Kind.ANCHOR) {
            if (!blockSpace(action.pos) || mc.world.getBlockState(hit.getBlockPos()).isReplaceable() || !has(Items.GLOWSTONE)) return;
        } else if (!worldAnchor && !optAnchor) {
            return;
        }
        int worldCharges = worldAnchor ? state.get(RespawnAnchorBlock.CHARGES) : 0;
        boolean optCharged = worldCharges == 0 && CrystalTactics.allowOptimisticAnchorStep(
                isHardAc(), charges.isInFlight(key, now), charges.attempts(key));
        if (action.kind == Kind.CHARGE && (worldCharges != 0 || optCharged)) return;
        if (action.kind == Kind.DETONATE && worldCharges == 0 && !optCharged) return;
        if (isHardAc() && tick < hardAcNextAction) return;
        if (!CombatLock.tryLockAction(this)) return;
        if (action.kind == Kind.DETONATE) {
            if (!ignite(hit)) return;
            markBlockPlaced();
            detonations.sent(key, clock(), ping());
            sentDetonations++;
            cycle.attacked();
        } else {
            Item item = action.kind == Kind.ANCHOR ? Items.RESPAWN_ANCHOR : Items.GLOWSTONE;
            boolean offhand = mc.player.getOffHandStack().isOf(item);
            int slot = offhand ? -1 : safeItemSlot(item, invObsidian.isValue());
            if (!offhand && slot < 0) return;
            if (!prepareHardAcSlot(slot)) return;
            if (!withSlot(isHardAc() ? -1 : slot, () -> clickAnchor(hit, offhand ? Hand.OFF_HAND : Hand.MAIN_HAND))) return;
            markBlockPlaced();
            if (action.kind == Kind.ANCHOR) { anchors.sent(key, clock(), ping()); sentAnchors++; }
            else { charges.sent(key, clock(), ping()); sentCharges++; }
        }
        int delay = action.kind == Kind.ANCHOR ? placeDelay.getInt()
                : action.kind == Kind.CHARGE ? chargeDelay.getInt() : breakDelay.getInt();
        int effectiveDelay = isHardAc() ? CrystalAntiCheat.hardAcDelayTicks(delay, hardAcSeed + tick) : Math.max(1, delay);
        nextAnchor = tick + effectiveDelay;
        if (isHardAc()) {
            hardAcNextAction = tick + effectiveDelay;
            hardAcReturnTick = tick + 4;
        }
        lastAction = tick;
        view.sent();
    }

    private boolean ignite(BlockHitResult hit) {
        int selected = mc.player.getInventory().getSelectedSlot();
        int slot = selected;
        if (mc.player.getInventory().getStack(slot).isOf(Items.GLOWSTONE)) {
            slot = -1;
            int bridge = CombatLock.pickBridgeHotbarSlot(selected);
            if (!mc.player.getInventory().getStack(bridge).isOf(Items.GLOWSTONE)) {
                slot = bridge;
            } else {
                for (int i = 0; i < 9; i++) {
                    if (!mc.player.getInventory().getStack(i).isOf(Items.GLOWSTONE)) { slot = i; break; }
                }
            }
            if (slot < 0 && !isHardAc() && invObsidian.isValue()) {
                for (int i = 9; i < 36; i++) {
                    if (!mc.player.getInventory().getStack(i).isOf(Items.GLOWSTONE) && canSwapSlot(i, bridge)) {
                        slot = i;
                        break;
                    }
                }
            }
        }
        if (slot < 0) return false;
        if (isHardAc() && mc.player.getOffHandStack().isOf(Items.GLOWSTONE)) return false;
        if (!prepareHardAcSlot(slot)) return false;
        int handSlot = slot >= 9 ? CombatLock.pickBridgeHotbarSlot(selected) : slot;
        boolean[] sent = {false};
        if (!withSlot(isHardAc() ? -1 : slot, () -> {
            if (mc.player.getOffHandStack().isOf(Items.GLOWSTONE)) {
                int spare = -1;
                for (int i = 0; i < 9; i++) {
                    if (i != handSlot && !mc.player.getInventory().getStack(i).isOf(Items.GLOWSTONE)) { spare = i; break; }
                }
                if (spare < 0) {
                    for (int i = 9; i < 36; i++) {
                        if (!mc.player.getInventory().getStack(i).isOf(Items.GLOWSTONE)) { spare = i; break; }
                    }
                }
                if (spare < 0) return;
                int shelf = spare >= 9 ? CombatLock.pickBridgeHotbarSlot(handSlot == 0 ? 1 : 0) : spare;
                if (shelf == handSlot) shelf = handSlot == 0 ? 1 : 0;
                if (spare >= 9 && !canSwapSlot(spare, shelf)) return;
                if (!CombatLock.canSafeOffhandSwap(shelf)) return;
                if (spare >= 9) mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, spare, shelf, SlotActionType.SWAP, mc.player);
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, 45, shelf, SlotActionType.SWAP, mc.player);
                CombatLock.armDeferredOffhandRestore(selected, spare, shelf);
                if (mc.player.getOffHandStack().isOf(Items.GLOWSTONE)) return;
            }
            clickAnchor(hit, Hand.MAIN_HAND);
            sent[0] = true;
        })) return false;
        return sent[0];
    }

    private void clickAnchor(BlockHitResult hit, Hand hand) {
        BlockState state = mc.world.getBlockState(hit.getBlockPos());
        if (((state.isOf(Blocks.RESPAWN_ANCHOR) && state.get(RespawnAnchorBlock.CHARGES) > 0)
                || charges.isInFlight(hit.getBlockPos().asLong(), now))
                && !mc.player.getOffHandStack().isOf(Items.GLOWSTONE)) {
            terrain.watch(hit.getBlockPos().toCenterPos(), true, ping(), clock());
        }
        PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerInteractBlockC2SPacket(hand, hit, seq));
        if (isHardAc() || swing.isValue()) mc.player.swingHand(hand);
    }

    private Action prepareBase() {
        return prepareBase(null, false);
    }

    private Action continuePreparedSite() {
        if (target == null || target.getId() != preparedTarget || tick > preparedUntil
                || preparedSite.toCenterPos().squaredDistanceTo(target.getEntityPos()) > 20) {
            preparedSite = null;
            return null;
        }
        BlockPos base = preparedSite;
        if (!crystalSpace(base)) return null;
        boolean worldReady = isBase(base);
        boolean optimisticReady = !worldReady && CrystalTactics.allowOptimisticBaseCrystal(
                isHardAc(), supports.isInFlight(base.asLong(), now), supports.attempts(base.asLong()), blockSpace(base));
        boolean ready = worldReady || optimisticReady;
        if (!ready && (!blockSpace(base) || !hasObsidian() || supports.blocked(base.asLong(), now))) return null;
        if (ready && (!hasCrystals() || tick < nextPlace || placements.blocked(base.asLong(), now))) return null;
        Eval eval = evalBlast(crystalPos(base), null, worldReady ? null : base, false, 6, null);
        if (eval == null) { preparedSite = null; return null; }
        BlockHitResult hit = !ready ? supportHit(base)
                : (worldReady ? placeHit(base) : placeHitVirtual(base, base, null));
        if (hit == null) return null;
        return new Action(ready ? Kind.CRYSTAL : Kind.BASE, base, hit, null,
                eval.score + 3.2f, eval.enemyDamage, eval.lethal, null, null, optimisticReady);
    }

    private boolean worthwhilePreparation(Action current, Eval after, float ticks) {
        return current == null || CrystalTactics.preferFeetPreparation(current.enemyDamage,
                crystalPos(current.pos).y - target.getY(), current.lethal, after.enemyDamage, ticks, health(target));
    }

    private boolean isTargetNearWater() {
        if (target == null || mc.world == null) return false;
        if (target.isTouchingWater() || target.isSubmergedInWater()) return true;
        return CrystalDamage.hasWaterNearSource(target.getEntityPos());
    }

    private boolean isFloorHole(BlockPos pos, int targetFeetY) {
        if (pos.getY() >= targetFeetY) return false;
        for (Direction side : SIDES) {
            if (!mc.world.getBlockState(pos.offset(side)).isReplaceable()) return true;
        }
        return false;
    }

    private Action prepareBase(Action current, boolean feetOnly) {
        boolean obby = autoObsidian.isValue() && hasObsidian();
        if (!obby && !autoMine.isValue()) return null;
        Action bestFeetBase = null;
        Action bestElevatedBase = null;
        Action bestMine = null;
        BlockPos bestFloatingFeet = null;
        float bestFloatingFeetScore = 0f;
        float bestFloatingFeetDmg = 0f;
        boolean bestFloatingFeetLethal = false;
        BlockPos bestFloatingOther = null;
        float bestFloatingOtherScore = 0f;
        float bestFloatingOtherDmg = 0f;
        boolean bestFloatingOtherLethal = false;
        boolean nearWater = isTargetNearWater();
        boolean facePlaceLow = facePlace.isValue() && (health(target) <= 8 || weakArmor(target));
        Vec3d eye = mc.player.getEyePos();
        double reach = placeReach();
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        BlockPos targetFeetPos = target.getBlockPos();
        double targetFeetY = Math.min(target.getY(), enemyBox.minY);
        int targetFeetBlockY = targetFeetPos.getY();
        BlockPos center = BlockPos.ofFloored(enemyBox.getCenter().x, enemyBox.minY, enemyBox.getCenter().z);
        for (BlockPos cursor : BlockPos.iterate(center.add(-3, -3, -3), center.add(3, 0, 3))) {
            BlockPos pos = cursor.toImmutable();
            double crystalY = pos.getY() + 1.0;
            boolean feetBase = CrystalTactics.isFeetLevelBase(crystalY, targetFeetY);
            if (feetOnly && !feetBase) continue;
            if (distanceToBlock(pos, eye) > reach || supports.blocked(pos.asLong(), now)) continue;
            if (!canBreakAt(pos)) continue;
            Box abovePred = new Box(pos.up()).stretch(0, 1, 0).contract(0.08, 0.0, 0.08);
            if ((enemyMidBox != null && enemyMidBox.intersects(abovePred)) || enemyBox.intersects(abovePred)) continue;
            if (obby && blockSpace(pos) && crystalSpace(pos)) {
                boolean floatingOverHole = !feetBase && mc.world.getBlockState(pos.down()).isReplaceable();
                boolean coversTargetFeet = !feetBase && pos.getY() == targetFeetBlockY
                        && Math.abs(pos.getX() - targetFeetPos.getX()) + Math.abs(pos.getZ() - targetFeetPos.getZ()) == 1;
                if (!floatingOverHole) {
                    Eval eval = evalBlast(crystalPos(pos), null, pos, false, 6, null);
                    if (eval != null && eval.score > 0 && worthwhilePreparation(current, eval, 1)) {
                        boolean allow = feetBase || CrystalTactics.allowElevatedBasePlacement(
                                false, eval.lethal, eval.enemyDamage, minDamage.getValue(),
                                coversTargetFeet, false, facePlaceLow);
                        if (allow) {
                            float score = CrystalTactics.scoreBasePlacement(
                                    eval.score, crystalY, targetFeetY, pos.toCenterPos().distanceTo(target.getEntityPos()),
                                    isFloorHole(pos, targetFeetBlockY),
                                    nearWater && !mc.world.getFluidState(pos).isEmpty(),
                                    server != null && rayHitsPos(server, pos, reach),
                                    pos.equals(lastMinedPos) && tick <= lastMinedUntil,
                                    coversTargetFeet);
                            if (score > 0) {
                                BlockHitResult hit = supportHit(pos);
                                if (hit != null) {
                                    Action cand = new Action(Kind.BASE, pos, hit, null, score, eval.enemyDamage, eval.lethal);
                                    if (feetBase) {
                                        if (bestFeetBase == null || cand.score > bestFeetBase.score) bestFeetBase = cand;
                                    } else {
                                        if (bestElevatedBase == null || cand.score > bestElevatedBase.score) bestElevatedBase = cand;
                                    }
                                } else if (!feetOnly) {
                                    if (feetBase) {
                                        if (score > bestFloatingFeetScore) {
                                            bestFloatingFeetScore = score;
                                            bestFloatingFeet = pos;
                                            bestFloatingFeetDmg = eval.enemyDamage;
                                            bestFloatingFeetLethal = eval.lethal;
                                        }
                                    } else if (score > bestFloatingOtherScore) {
                                        bestFloatingOtherScore = score;
                                        bestFloatingOther = pos;
                                        bestFloatingOtherDmg = eval.enemyDamage;
                                        bestFloatingOtherLethal = eval.lethal;
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (autoMine.isValue() && isBase(pos)) {
                BlockPos above = pos.up();
                if (digs.blocked(above.asLong(), now) || CrystalDamage.wouldFloodSpace(above)) continue;
                BlockState state = mc.world.getBlockState(above);
                if (state.isAir() || !canMine(above, true)) continue;
                if (!crystalSpaceIgnoring(pos, above)) continue;
                Eval eval = evalBlast(crystalPos(pos), above, null, false, 6, above);
                if (eval == null || eval.score <= 0 || !worthwhilePreparation(current, eval, mineTicks(above) + 1)) continue;
                float score = CrystalTactics.scoreMineCandidate(
                        eval.enemyDamage, 0f, mineTicks(above),
                        Math.abs(pos.getY() + 1 - target.getY()), above.equals(miningPos), true)
                        - eval.selfDamage * 0.2f;
                if (score <= 0 || bestMine != null && score <= bestMine.score) continue;
                BlockHitResult hit = visibleHit(above, true);
                if (hit != null) bestMine = new Action(Kind.MINE, above, hit, null, score, eval.enemyDamage, eval.lethal, pos);
            }
        }
        if (bestFeetBase != null) {
            if (bestElevatedBase != null && bestElevatedBase.lethal && !bestFeetBase.lethal) return bestElevatedBase;
            return bestFeetBase;
        }
        if (!feetOnly && obby && bestFloatingFeet != null) {
            Action bridge = findWaterBridge(bestFloatingFeet, bestFloatingFeetScore, bestFloatingFeetDmg, bestFloatingFeetLethal, eye, reach);
            if (bridge != null) return bridge;
        }
        if (bestElevatedBase != null) return bestElevatedBase;
        if (!feetOnly && obby && bestFloatingOther != null) {
            Action bridge = findWaterBridge(bestFloatingOther, bestFloatingOtherScore, bestFloatingOtherDmg, bestFloatingOtherLethal, eye, reach);
            if (bridge != null) return bridge;
        }
        if (bestMine != null || feetOnly || !obby || !autoMine.isValue()) return bestMine;
        double targetSpeedSq = motion.velocity(target).horizontalLengthSquared();
        boolean targetWebbed = WebAura.isEntityWebbed(target);
        for (BlockPos cursor : BlockPos.iterate(center.add(-2, -2, -2), center.add(2, 1, 2))) {
            BlockPos pos = cursor.toImmutable();
            if (isBase(pos) || distanceToBlock(pos, eye) > reach || supports.blocked(pos.asLong(), now)) continue;
            if (!canBreakAt(pos)) continue;
            Box aboveBox = new Box(pos.up()).stretch(0, 1, 0);
            if ((enemyMidBox != null && enemyMidBox.intersects(aboveBox)) || enemyBox.intersects(aboveBox)) continue;
            BlockState state = mc.world.getBlockState(pos);
            if (crystalSpace(pos)) {
                if (digs.blocked(pos.asLong(), now) || state.isReplaceable() || !canMine(pos, true)) continue;
                float ticks = mineTicks(pos);
                if (!CrystalTactics.shouldMineMovingTarget(targetSpeedSq, ticks, targetWebbed)) continue;
                Eval eval = evalBlast(crystalPos(pos), null, pos, false, 6, null);
                if (eval == null || eval.score <= 0 || !worthwhilePreparation(current, eval, ticks + 2)) continue;
                float score = CrystalTactics.scoreMineCandidate(
                        eval.enemyDamage, 0f, ticks + 1f,
                        Math.abs(pos.getY() + 1 - target.getY()), pos.equals(miningPos), true)
                        - eval.selfDamage * 0.22f;
                if (score > 0 && (bestMine == null || score > bestMine.score)) {
                    BlockHitResult hit = visibleHit(pos, true);
                    if (hit != null) bestMine = new Action(Kind.MINE, pos, hit, null, score, eval.enemyDamage, eval.lethal, pos);
                }
            } else {
                BlockPos above = pos.up();
                if (mc.world.getBlockState(above).isAir() || digs.blocked(above.asLong(), now)
                        || CrystalDamage.wouldFloodSpace(above) || !canMine(above, true)
                        || !crystalSpaceIgnoring(pos, above)
                        || !(blockSpace(pos) || (!state.isReplaceable() && canMine(pos, true)))) continue;
                float totalTicks = mineTicks(above) + (blockSpace(pos) ? 1f : mineTicks(pos) + 1f);
                if (totalTicks > (meleeReachable() ? 14f : 24f)) continue;
                if (!CrystalTactics.shouldMineMovingTarget(targetSpeedSq, totalTicks, targetWebbed)) continue;
                Eval eval = evalBlast(crystalPos(pos), above, pos, false, 6, above);
                if (eval == null || eval.score <= 0 || !worthwhilePreparation(current, eval, totalTicks + 1)) continue;
                float score = CrystalTactics.scoreMineCandidate(
                        eval.enemyDamage, 0f, totalTicks,
                        Math.abs(pos.getY() + 1 - target.getY()), above.equals(miningPos), false)
                        - eval.selfDamage * 0.22f;
                if (score > 0 && (bestMine == null || score > bestMine.score)) {
                    BlockHitResult hit = visibleHit(above, true);
                    if (hit != null) bestMine = new Action(Kind.MINE, above, hit, null, score, eval.enemyDamage, eval.lethal, pos);
                }
            }
        }
        return bestMine;
    }

    private Action findWaterBridge(BlockPos site, float siteScore, float siteDmg, boolean siteLethal, Vec3d eye, double reach) {
        List<BlockPos> candidates = new ArrayList<>(5);
        candidates.add(site.down());
        for (Direction side : SIDES) candidates.add(site.offset(side));
        Action best = null;
        for (BlockPos bridge : candidates) {
            if (distanceToBlock(bridge, eye) > reach || supports.blocked(bridge.asLong(), now) || !blockSpace(bridge)) continue;
            BlockHitResult hit = supportHit(bridge);
            if (hit == null) continue;
            float score = siteScore - 0.6f + (bridge.equals(site.down()) ? 0.4f : 0f) - (float) eye.distanceTo(hit.getPos()) * 0.05f;
            if (best == null || score > best.score) {
                best = new Action(Kind.BASE, bridge, hit, null, score, siteDmg, siteLethal, site);
            }
        }
        return best;
    }

    private Action guard() {
        if (!selfSave.isValue() || tick < nextGuard) return null;
        guardItem = defenseItem();
        if (guardItem == null) return null;

        List<BlastThreat> liveThreats = new ArrayList<>();
        List<BlastThreat> siteThreats = new ArrayList<>();
        List<PlayerEntity> enemies = new ArrayList<>();
        BlockPos playerBlock = mc.player.getBlockPos();
        float selfHp = health(mc.player);
        boolean hasHostileLive = false;

        for (EndCrystalEntity crystal : crystals) {
            if (crystal.squaredDistanceTo(mc.player) >= 81) continue;
            boolean offensive = isOffensiveCrystal(crystal);
            float dmg = selfThreatDamage(crystal.getEntityPos(), null, null, 6);
            if (CrystalTactics.shouldTrackHostileRetaliation(true, offensive, dmg)) {
                dangerUntil = Math.max(dangerUntil, tick + 30);
                hostileBlastUntil = Math.max(hostileBlastUntil, tick + 80);
                hasHostileLive = true;
            }
            if (dmg > 1.5f) {
                liveThreats.add(new BlastThreat(crystal.getEntityPos(), null, 6, true, offensive, dmg));
            }
        }
        for (BlockPos cursor : BlockPos.iterate(playerBlock.add(-5, -4, -5), playerBlock.add(5, 4, 5))) {
            BlockState state = mc.world.getBlockState(cursor);
            if (state.isOf(Blocks.RESPAWN_ANCHOR) && state.get(RespawnAnchorBlock.CHARGES) > 0 && anchorExplodes(cursor)) {
                BlockPos pos = cursor.toImmutable();
                boolean ours = anchors.blocked(pos.asLong(), now) || charges.blocked(pos.asLong(), now);
                float dmg = selfThreatDamage(pos.toCenterPos(), pos, null, 5);
                if (CrystalTactics.shouldTrackHostileRetaliation(true, ours, dmg)) {
                    dangerUntil = Math.max(dangerUntil, tick + 30);
                    hostileBlastUntil = Math.max(hostileBlastUntil, tick + 80);
                    hasHostileLive = true;
                }
                if (dmg > 1.5f) liveThreats.add(new BlastThreat(pos.toCenterPos(), pos, 5, true, ours, dmg));
            }
        }
        for (Entity entity : mc.world.getEntities()) {
            if ((entity instanceof TntEntity || entity instanceof TntMinecartEntity)
                    && entity.isAlive() && entity.squaredDistanceTo(mc.player) < 81) {
                float power = entity instanceof TntMinecartEntity ? 5.0f : 4.0f;
                float dmg = selfThreatDamage(entity.getEntityPos(), null, null, power);
                if (CrystalTactics.shouldTrackHostileRetaliation(true, false, dmg)) {
                    dangerUntil = Math.max(dangerUntil, tick + 30);
                    hostileBlastUntil = Math.max(hostileBlastUntil, tick + 80);
                    hasHostileLive = true;
                }
                if (dmg > 1.5f) liveThreats.add(new BlastThreat(entity.getEntityPos(), null, power, true, false, dmg));
            }
        }

        boolean hostileRetaliationActive = tick < hostileBlastUntil;
        boolean anyEnemyArmed = false;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!validTarget(player) || player.squaredDistanceTo(mc.player) > 100) continue;
            boolean armed = player.getMainHandStack().isOf(Items.END_CRYSTAL) || player.getOffHandStack().isOf(Items.END_CRYSTAL)
                    || player.getMainHandStack().isOf(Items.RESPAWN_ANCHOR) || player.getOffHandStack().isOf(Items.RESPAWN_ANCHOR)
                    || player.getMainHandStack().isOf(Items.GLOWSTONE) || player.getOffHandStack().isOf(Items.GLOWSTONE);
            if (armed) anyEnemyArmed = true;
            if (armed || (hostileRetaliationActive && hasHostileLive)) enemies.add(player);
        }

        Set<BlockPos> sites = new HashSet<>();
        BlockPos predicted = BlockPos.ofFloored(selfBox.getCenter().x, selfBox.minY, selfBox.getCenter().z);
        if ((hostileRetaliationActive || anyEnemyArmed) && !enemies.isEmpty()) {
            for (BlockPos center : List.of(playerBlock, predicted)) {
                for (BlockPos cursor : BlockPos.iterate(center.add(-3, -3, -3), center.add(3, 1, 3))) {
                    if (!isBase(cursor) || !crystalSpace(cursor) || sites.contains(cursor)) continue;
                    boolean reachable = false;
                    for (PlayerEntity enemy : enemies) if (distance(new Box(cursor), enemy.getEyePos()) <= 4.8) { reachable = true; break; }
                    if (!reachable) continue;
                    BlockPos base = cursor.toImmutable();
                    float dmg = selfThreatDamage(crystalPos(base), null, null, 6);
                    if (CrystalTactics.allowPreemptiveSiteDeny(hostileRetaliationActive, anyEnemyArmed, hasHostileLive,
                            dmg, maxSelfDamage.getValue(), selfHp)) {
                        sites.add(base);
                        siteThreats.add(new BlastThreat(crystalPos(base), null, 6, false, false, dmg));
                    }
                }
            }
        }

        liveThreats.sort((a, b) -> Float.compare(b.beforeDamage, a.beforeDamage));
        siteThreats.sort((a, b) -> Float.compare(b.beforeDamage, a.beforeDamage));
        List<BlastThreat> threats = new ArrayList<>();
        for (int i = 0; i < Math.min(6, liveThreats.size()); i++) threats.add(liveThreats.get(i));
        for (int i = 0; i < Math.min(6, siteThreats.size()); i++) threats.add(siteThreats.get(i));
        if (threats.isEmpty()) return null;

        boolean pressured = tick < dangerUntil && (!mc.player.isOnGround() || mc.player.hurtTime > 0 || mc.player.fallDistance > 1.5f);
        boolean anyDangerous = false;
        boolean anyLethalLive = false;
        for (BlastThreat t : threats) {
            float threshold = CrystalTactics.threatThreshold(maxSelfDamage.getValue(), selfHp, pressured, t.live, t.offensive);
            if (t.beforeDamage > threshold || t.beforeDamage >= selfHp - 1.5f) {
                anyDangerous = true;
                if (t.live && (t.beforeDamage >= selfHp * 0.65f || t.beforeDamage > maxSelfDamage.getValue())) {
                    anyLethalLive = true;
                }
            }
        }
        if (!anyDangerous) return null;

        Set<BlockPos> candidates = new HashSet<>();
        for (BlockPos base : sites) candidates.add(base.up());
        for (Direction side : SIDES) {
            candidates.add(playerBlock.offset(side));
            candidates.add(playerBlock.offset(side).up());
            candidates.add(predicted.offset(side));
            candidates.add(predicted.offset(side).up());
        }
        candidates.add(playerBlock.add(1, 0, 1));
        candidates.add(playerBlock.add(1, 0, -1));
        candidates.add(playerBlock.add(-1, 0, 1));
        candidates.add(playerBlock.add(-1, 0, -1));
        Vec3d feetCenter = mc.player.getEntityPos().add(0, 0.15, 0);
        Vec3d bodyCenter = mc.player.getEntityPos().add(0, 0.9, 0);
        for (BlastThreat t : threats) {
            if (!t.live) continue;
            for (Vec3d origin : new Vec3d[]{feetCenter, bodyCenter}) {
                Vec3d dir = t.pos.subtract(origin);
                double len = dir.length();
                if (len < 0.05) continue;
                Vec3d step = dir.multiply(1.0 / len);
                for (double d : new double[]{0.85, 1.45, 2.1}) {
                    if (d >= len) break;
                    BlockPos onLine = BlockPos.ofFloored(origin.add(step.multiply(d)));
                    candidates.add(onLine);
                    candidates.add(onLine.down());
                }
            }
        }

        double reach = placeReach();
        Action best = null;
        for (BlockPos pos : candidates) {
            if (distance(new Box(pos), mc.player.getEyePos()) > reach) continue;
            if (supports.blocked(pos.asLong(), now) || !guardSpace(pos, anyLethalLive)) continue;
            List<CrystalTactics.Threat> evaluated = new ArrayList<>(threats.size() + 1);
            for (BlastThreat t : threats) {
                float after = selfThreatDamage(t.pos, t.ignored, pos, t.power);
                evaluated.add(new CrystalTactics.Threat(t.beforeDamage, after, t.live, t.offensive));
            }
            if (guardItem == Items.OBSIDIAN && crystalSpaceIgnoring(pos, pos)) {
                float extra = selfThreatDamage(crystalPos(pos), null, pos, 6);
                if (extra > 1.0f) evaluated.add(new CrystalTactics.Threat(0f, extra, false, false));
            }
            float gain = CrystalTactics.scoreGuardPlacement(evaluated, maxSelfDamage.getValue(), selfHp, pressured);
            if (gain <= 0) continue;
            if (closesAllExits(pos, playerBlock)) gain -= 1.5f;
            if (pos.equals(lastAimPos)) gain += 0.25f;
            BlockHitResult hit = supportHit(pos);
            if (hit != null && (best == null || gain > best.score)) {
                Kind kind = sites.contains(pos.down()) ? Kind.DENY : Kind.GUARD;
                best = new Action(kind, pos, hit, null, gain);
            }
        }
        return best;
    }

    private boolean crystalSpaceIgnoring(BlockPos base, BlockPos virtualWall) {
        if (!mc.world.getWorldBorder().contains(base)) return false;
        BlockPos up = base.up();
        if (!up.equals(virtualWall) && !mc.world.getBlockState(up).isAir()) return false;
        Box box = new Box(up).stretch(0, 1, 0);
        return mc.world.getOtherEntities(null, box, this::blocksCrystalPlacement).isEmpty();
    }

    private boolean isOffensiveCrystal(EndCrystalEntity crystal) {
        if (lastPlacedBase != null && tick <= lastPlacedUntil && crystal.getBlockPos().down().equals(lastPlacedBase)) {
            return true;
        }
        if (target == null || enemyBox == null) return false;
        Eval eval = evalBlast(crystal.getEntityPos(), null, null, true, 6, null);
        return eval != null && (eval.lethal || (eval.enemyDamage >= eval.selfDamage && eval.selfDamage <= maxSelfDamage.getValue()));
    }

    private float selfThreatDamage(Vec3d pos, BlockPos ignored, BlockPos wall, float power) {
        float dmg = CrystalDamage.damage(pos, mc.player, mc.player.getBoundingBox(), ignored, wall, power, null);
        if (selfBox != null && !selfBox.equals(mc.player.getBoundingBox())) {
            dmg = Math.max(dmg, CrystalDamage.damage(pos, mc.player, selfBox, ignored, wall, power, null));
        }
        return dmg;
    }

    private boolean closesAllExits(BlockPos pos, BlockPos feet) {
        if (pos.getY() != feet.getY() || Math.abs(pos.getX() - feet.getX()) + Math.abs(pos.getZ() - feet.getZ()) != 1) return false;
        for (Direction side : SIDES) {
            BlockPos neighbor = feet.offset(side);
            if (!neighbor.equals(pos) && mc.world.getBlockState(neighbor).isReplaceable()) return false;
        }
        return true;
    }

    private boolean guardSpace(BlockPos pos, boolean allowTrapLastExit) {
        if (!blockSpace(pos)) return false;
        return allowTrapLastExit || !closesAllExits(pos, mc.player.getBlockPos());
    }

    private Item defenseItem() {
        if (mc.player.getOffHandStack().isOf(Items.OBSIDIAN) || CombatLock.findBestHotbarSlot(Items.OBSIDIAN) >= 0) {
            return Items.OBSIDIAN;
        }
        Item bestHotbar = solidBlock(mc.player.getOffHandStack().getItem()) ? mc.player.getOffHandStack().getItem() : null;
        float bestHotbarRes = bestHotbar instanceof BlockItem block ? block.getBlock().getBlastResistance() : -1;
        for (int i = 0; i < 9; i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !solidBlock(stack.getItem())) continue;
            float value = ((BlockItem) stack.getItem()).getBlock().getBlastResistance();
            if (value > bestHotbarRes) {
                bestHotbar = stack.getItem();
                bestHotbarRes = value;
            }
        }
        if (bestHotbar != null && (bestHotbarRes >= 4.5f || isHardAc() || !invObsidian.isValue())) {
            return bestHotbar;
        }
        if (isHardAc() || !invObsidian.isValue()) return bestHotbar;
        int bridge = CombatLock.pickBridgeHotbarSlot(mc.player.getInventory().getSelectedSlot());
        Item bestInv = null;
        float bestInvRes = bestHotbarRes;
        boolean needDrop = false;
        for (int i = 9; i < 36; i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !solidBlock(stack.getItem())) continue;
            float value = ((BlockItem) stack.getItem()).getBlock().getBlastResistance();
            if (value <= bestInvRes) continue;
            if (CombatLock.canSafeInvSwap(i, bridge)) {
                bestInv = stack.getItem();
                bestInvRes = value;
            } else if (bestHotbar == null && CombatLock.isInvStructurallySwappable(i, bridge)) {
                needDrop = true;
            }
        }
        if (bestInv != null) return bestInv;
        if (needDrop && bestHotbar == null) CombatLock.requestSprintDrop(false);
        return bestHotbar;
    }

    private boolean solidBlock(Item item) {
        if (!(item instanceof BlockItem block) || block.getBlock() instanceof FallingBlock) return false;
        var state = block.getBlock().getDefaultState();
        return state.isFullCube(mc.world, mc.player.getBlockPos()) && !state.hasBlockEntity()
                && !state.isOf(Blocks.TNT) && !state.isOf(Blocks.RESPAWN_ANCHOR)
                && !state.isOf(Blocks.SLIME_BLOCK) && !state.isOf(Blocks.HONEY_BLOCK)
                && !state.isOf(Blocks.MAGMA_BLOCK);
    }

    private Action web(boolean prepare) {
        WebAura aura = WebAura.getInstance();
        if (aura != null && aura.isState()) {
            if (tick < nextWeb) return null;
            webPlan = aura.plan(target);
            if (webPlan == null || !webSpace(webPlan.placePos())) return null;
            webOwner = aura;
            return new Action(Kind.WEB, webPlan.placePos(),
                    new BlockHitResult(webPlan.hitSpot(), webPlan.face(), webPlan.neighbor(), false), null, 1);
        }
        if (!prepare || !trapWeb.isValue() || tick < nextWeb || webSlot() < 0 && !mc.player.getOffHandStack().isOf(Items.COBWEB)
                || WebAura.isEntityWebbed(target)) return null;
        BlockPos predicted = BlockPos.ofFloored(enemyBox.getCenter().x, enemyBox.minY, enemyBox.getCenter().z);
        for (BlockPos pos : List.of(predicted, target.getBlockPos())) {
            if (!webSpace(pos) || webs.blocked(pos.asLong(), now) || reserves(pos)) continue;
            BlockHitResult hit = supportHit(pos);
            if (hit != null) return new Action(Kind.WEB, pos, hit, null, 1);
        }
        return null;
    }

    private Action trap(Action attack) {
        if (!trapTarget.isValue() || tick < nextTrap || !hasObsidian() || target == null) return null;
        BlockPos feet = target.getBlockPos();
        int enclosed = 0;
        for (Direction side : SIDES) {
            BlockPos adj = feet.offset(side);
            if (!mc.world.getBlockState(adj).isReplaceable() || !mc.world.getBlockState(adj.up()).isReplaceable()) {
                enclosed++;
            }
        }
        Vec3d diff = target.getEntityPos().subtract(mc.player.getEntityPos());
        Vec3d vel = motion.velocity(target);
        Vec3d away = new Vec3d(diff.x, 0, diff.z);
        double awayLenSq = away.lengthSquared();
        Vec3d awayDir = awayLenSq > 1e-4 ? away.normalize() : Vec3d.ZERO;
        double velAway = vel.x * awayDir.x + vel.z * awayDir.z;
        boolean escaping = velAway > 0.045 || (enclosed >= 2 && vel.y > 0.15);
        boolean pendingBase = preparedSite != null || !supports.keys().isEmpty();
        if (!CrystalTactics.shouldAttemptTrap(trapTarget.isValue(), hasObsidian(), tick < nextSupport,
                pendingBase, enclosed, WebAura.isEntityWebbed(target), escaping)) {
            return null;
        }
        Vec3d escape = awayDir;
        if (vel.horizontalLengthSquared() > 0.004) {
            Vec3d hVel = new Vec3d(vel.x, 0, vel.z).normalize();
            Vec3d blended = escape.multiply(0.45).add(hVel.multiply(0.55));
            escape = blended.lengthSquared() > 1e-4 ? blended.normalize() : hVel;
        }
        Vec3d eye = mc.player.getEyePos();
        double reach = placeReach();
        Action best = null;
        for (Direction side : SIDES) {
            double alignment = escape.x * side.getOffsetX() + escape.z * side.getOffsetZ();
            if (alignment < 0.15) continue;
            BlockPos pos = feet.offset(side).up();
            if (distanceToBlock(pos, eye) > reach) continue;
            if (!blockSpace(pos) || supports.blocked(pos.asLong(), now) || reserves(pos)) continue;
            BlockPos below = pos.down();
            if (isBase(below) || mc.world.getBlockState(below).isReplaceable()) continue;
            if (attack != null && score(crystalPos(attack.pos), null, pos, false) < attack.score * 0.8f) continue;
            boolean blocksBlast = false;
            for (EndCrystalEntity crystal : crystals) {
                if (damage(crystal.getEntityPos(), target, enemyBox, null, pos)
                        < damage(crystal.getEntityPos(), target, enemyBox, null, null) * 0.8f) blocksBlast = true;
            }
            if (blocksBlast) continue;
            BlockHitResult hit = supportHit(pos);
            float score = (float) alignment + 1.5f;
            if (hit != null && (best == null || score > best.score)) best = new Action(Kind.TRAP, pos, hit, null, score);
        }
        return best;
    }

    private Action reveal(Action shot) {
        if (!autoMine.isValue() || shot == null || target == null) return null;
        if (shot.kind != Kind.CRYSTAL && shot.kind != Kind.ANCHOR && shot.kind != Kind.CHARGE) {
            return null;
        }
        if (shot.lethal || shot.enemyDamage >= Math.max(minDamage.getValue() + 1.5f, 5.5f)) return null;
        boolean anchor = shot.kind == Kind.ANCHOR || shot.kind == Kind.CHARGE;
        Vec3d source = anchor ? shot.pos.toCenterPos() : crystalPos(shot.pos);
        CrystalTerrain.Mode detectedMode = terrain.mode(BlockPos.ofFloored(source), anchor, now);
        BlockPos ignored = anchor ? shot.pos : null;
        float power = anchor ? 5 : 6;
        BlockPos feet = target.getBlockPos();
        Vec3d feetVec = target.getEntityPos();
        Action best = null;
        double reach = placeReach();
        for (BlockPos cursor : BlockPos.iterate(feet.add(-1, -1, -1), feet.add(1, 1, 1))) {
            if (cursor.equals(shot.pos) || guarded.contains(cursor) || digs.blocked(cursor.asLong(), now)) continue;
            BlockState state = mc.world.getBlockState(cursor);
            if (state.isOf(Blocks.COBWEB) || !canMine(cursor, false)) continue;
            if (!CrystalTactics.shouldMineCoverForTerrain(state.getBlock().getBlastResistance(), terrainMode.getSelected(), detectedMode)) continue;
            float ticks = mineTicks(cursor);
            boolean continuing = cursor.equals(miningPos);
            BlockHitResult hit = visibleHit(cursor, true);
            if (hit == null || mc.player.getEyePos().distanceTo(hit.getPos()) > reach) continue;
            Eval bestAfter = evalBlast(source, ignored, null, false, power, cursor);
            boolean directBase = false;
            BlockPos below = cursor.down();
            if (isBase(below) && !CrystalDamage.wouldFloodSpace(cursor) && crystalSpaceIgnoring(below, cursor) && canBreakAt(below)) {
                Eval city = evalBlast(crystalPos(below), cursor, null, false, 6, cursor);
                if (city != null && (bestAfter == null || city.score > bestAfter.score)) {
                    bestAfter = city;
                    directBase = true;
                }
            }
            if (bestAfter == null) continue;
            if (!CrystalTactics.allowRevealMine(false, shot.enemyDamage, minDamage.getValue(),
                    bestAfter.enemyDamage, ticks, continuing)) continue;
            float score = CrystalTactics.scoreMineCandidate(
                    bestAfter.enemyDamage, shot.enemyDamage, ticks,
                    Math.abs(cursor.getY() - feetVec.y), continuing, directBase);
            if (best == null || score > best.score) best = new Action(Kind.MINE, cursor.toImmutable(), hit, null, score, bestAfter.enemyDamage, bestAfter.lethal);
        }
        return best;
    }

    private Action breach() {
        if (!autoMine.isValue() || target == null) return null;
        Action best = null;
        boolean obby = autoObsidian.isValue() && hasObsidian();
        Vec3d feetVec = target.getEntityPos();
        BlockPos feet = target.getBlockPos();
        float requiredDmg = Math.min(minDamage.getValue(), health(target));
        Set<BlockPos> candidates = new HashSet<>();
        candidates.add(feet);
        for (Direction side : SIDES) {
            BlockPos s = feet.offset(side);
            candidates.add(s);
            candidates.add(s.up());
            candidates.add(s.down());
        }
        double reach = placeReach();
        for (Vec3d point : List.of(feetVec.add(0, 0.2, 0), feetVec.add(0.3, 0.3, 0.3), feetVec.add(-0.3, 0.3, -0.3),
                feetVec.add(-0.3, 0.3, 0.3), feetVec.add(0.3, 0.3, -0.3), feetVec.add(0, 0.8, 0), target.getEyePos())) {
            BlockHitResult hit = ray(mc.player.getEyePos(), point);
            if (hit.getType() != HitResult.Type.BLOCK || mc.player.getEyePos().distanceTo(hit.getPos()) > reach) continue;
            candidates.add(hit.getBlockPos());
            for (Direction side : FACES) candidates.add(hit.getBlockPos().offset(side));
        }
        Vec3d eye = mc.player.getEyePos();
        double targetSpeedSq = motion.velocity(target).horizontalLengthSquared();
        boolean targetWebbed = WebAura.isEntityWebbed(target);
        for (BlockPos pos : candidates) {
            if (pos.toCenterPos().squaredDistanceTo(feetVec) > 12) continue;
            if (pos.equals(mc.player.getBlockPos().down()) || digs.blocked(pos.asLong(), now)) continue;
            BlockState state = mc.world.getBlockState(pos);
            if (guarded.contains(pos) || state.isOf(Blocks.COBWEB) || !canMine(pos, false)) continue;
            float ticks = mineTicks(pos);
            if (!CrystalTactics.shouldMineMovingTarget(targetSpeedSq, ticks, targetWebbed)) continue;
            if (!mc.world.getOtherEntities(mc.player, new Box(pos), FriendUtils::isFriend).isEmpty()) continue;
            BlockHitResult hit = visibleHit(pos, true);
            if (hit == null || eye.distanceTo(hit.getPos()) > reach) continue;
            float unlockedDamage = 0f;
            boolean directUnlock = false;
            BlockPos below = pos.down();
            if (isBase(below) && !CrystalDamage.wouldFloodSpace(pos) && crystalSpaceIgnoring(below, pos) && canBreakAt(below)) {
                Eval direct = evalBlast(crystalPos(below), pos, null, false, 6, pos);
                if (direct != null) {
                    unlockedDamage = Math.max(unlockedDamage, direct.enemyDamage);
                    directUnlock = true;
                }
            }
            if (obby && !isBase(pos) && crystalSpace(pos) && canBreakAt(pos)) {
                Box posAbove = new Box(pos.up()).stretch(0, 1, 0);
                if (!enemyBox.intersects(posAbove) && (enemyMidBox == null || !enemyMidBox.intersects(posAbove))) {
                    Eval directObby = evalBlast(crystalPos(pos), null, pos, false, 6, null);
                    if (directObby != null && directObby.enemyDamage > unlockedDamage) {
                        unlockedDamage = directObby.enemyDamage;
                        directUnlock = true;
                    }
                }
            }
            for (EndCrystalEntity crystal : crystals) {
                if (!crystal.isAlive() || !inBreakRange(crystal)) continue;
                Eval exposed = evalBlast(crystal.getEntityPos(), null, null, true, 6, pos);
                if (exposed != null) unlockedDamage = Math.max(unlockedDamage, exposed.enemyDamage);
            }
            for (Direction side : SIDES) {
                BlockPos adjBase = feet.offset(side).down();
                if (distanceToBlock(adjBase, eye) <= reach && (isBase(adjBase) || (obby && blockSpace(adjBase)))
                        && !CrystalDamage.wouldFloodSpace(adjBase.up())
                        && crystalSpaceIgnoring(adjBase, pos) && canBreakAt(adjBase)) {
                    Eval exposed = evalBlast(crystalPos(adjBase), pos, isBase(adjBase) ? null : adjBase, false, 6, pos);
                    if (exposed != null) unlockedDamage = Math.max(unlockedDamage, exposed.enemyDamage);
                }
                BlockPos outBase = pos.offset(side).down();
                if (distanceToBlock(outBase, eye) <= reach && (isBase(outBase) || (obby && blockSpace(outBase)))
                        && !CrystalDamage.wouldFloodSpace(outBase.up())
                        && crystalSpaceIgnoring(outBase, pos) && canBreakAt(outBase)) {
                    Eval exposed = evalBlast(crystalPos(outBase), pos, isBase(outBase) ? null : outBase, false, 6, pos);
                    if (exposed != null) unlockedDamage = Math.max(unlockedDamage, exposed.enemyDamage);
                }
            }
            if (unlockedDamage < requiredDmg) continue;
            float score = CrystalTactics.scoreMineCandidate(
                    unlockedDamage, 0f, ticks, Math.abs(pos.getY() - feetVec.y),
                    pos.equals(miningPos), directUnlock);
            if (best == null || score > best.score) best = new Action(Kind.MINE, pos.toImmutable(), hit, null, score, unlockedDamage, false);
        }
        return best;
    }

    private float score(Vec3d pos, BlockPos ignored, BlockPos virtual, boolean breaking) {
        return blastScore(pos, ignored, virtual, breaking, 6);
    }

    private float blastScore(Vec3d pos, BlockPos ignored, BlockPos virtual, boolean breaking, float power) {
        return blastScore(pos, ignored, virtual, breaking, power, null);
    }

    private float blastScore(Vec3d pos, BlockPos ignored, BlockPos virtual, boolean breaking, float power, BlockPos opened) {
        Eval eval = evalBlast(pos, ignored, virtual, breaking, power, opened);
        return eval == null ? -1 : eval.score;
    }

    private Eval evalBlast(Vec3d pos, BlockPos ignored, BlockPos virtual, boolean breaking, float power, BlockPos opened) {
        if (target == null) return null;
        float targetHp = health(target);
        boolean popOverdrive = isTargetPopOverdrive();
        boolean webbed = WebAura.isEntityWebbed(target);
        float required = CrystalTactics.effectiveRequiredDamage(
                minDamage.getValue(), targetHp, facePlace.isValue(), weakArmor(target), webbed, popOverdrive);
        float threshold = Math.min(required, targetHp);
        Box currBox = motion.authoritativeBox(target);
        if (currBox == null) currBox = target.getBoundingBox();
        float maxCurr = CrystalDamage.maxDamage(pos, target, currBox, power);
        float maxMid = enemyMidBox == null ? maxCurr : CrystalDamage.maxDamage(pos, target, enemyMidBox, power);
        float maxPred = enemyBox == null ? maxCurr : CrystalDamage.maxDamage(pos, target, enemyBox, power);
        if (Math.max(maxCurr, Math.max(maxMid, maxPred)) < threshold) return null;

        boolean ignoreTerrain = terrainMode.isSelected("Да")
                || (terrainMode.isSelected("Авто") && terrain.mode(BlockPos.ofFloored(pos), power == 5, now) == CrystalTerrain.Mode.BREAKS);
        CrystalDamage.DefenseProfile targetDef = CrystalDamage.DefenseProfile.of(target);
        float current = CrystalDamage.damageWithProfile(pos, target, currBox, targetDef, ignored, virtual, power, opened, ignoreTerrain);
        float mid = enemyMidBox == null || enemyMidBox.equals(currBox)
                ? current : CrystalDamage.damageWithProfile(pos, target, enemyMidBox, targetDef, ignored, virtual, power, opened, ignoreTerrain);
        float predicted = enemyBox == null || enemyBox.equals(currBox)
                ? current : CrystalDamage.damageWithProfile(pos, target, enemyBox, targetDef, ignored, virtual, power, opened, ignoreTerrain);
        float enemy = CrystalTactics.combineHorizonDamage(current, mid, predicted, breaking, enemyStability);
        if (enemy <= 0 || enemy < required && enemy < targetHp) return null;
        CrystalDamage.DefenseProfile selfDef = CrystalDamage.DefenseProfile.of(mc.player);
        float self = CrystalDamage.damageWithProfile(pos, mc.player, mc.player.getBoundingBox(), selfDef, ignored, virtual, power, opened, ignoreTerrain);
        if (selfBox != null && !selfBox.equals(mc.player.getBoundingBox())) {
            self = Math.max(self, CrystalDamage.damageWithProfile(pos, mc.player, selfBox, selfDef, ignored, virtual, power, opened, ignoreTerrain));
        }
        boolean hasTotem = mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        float selfLimit = CrystalTactics.effectiveMaxSelfDamage(maxSelfDamage.getValue(), health(mc.player), hasTotem, enemy >= targetHp);
        if (self > selfLimit || self >= health(mc.player) - 1) return null;
        for (PlayerEntity friend : friends) {
            float friendDamage = CrystalDamage.damage(pos, friend, friend.getBoundingBox(), ignored, virtual, power, opened, ignoreTerrain);
            if (friendDamage > maxSelfDamage.getValue() || friendDamage >= health(friend) - 1) return null;
        }
        Vec3d targetPos = motion.authoritativePos(target);
        Vec3d targetVel = motion.velocity(target);
        float intercept = 0f;
        if (targetVel.horizontalLengthSquared() > 0.0025) {
            Vec3d toCrystal = new Vec3d(pos.x - targetPos.x, 0, pos.z - targetPos.z);
            if (toCrystal.lengthSquared() > 1e-4) {
                intercept = (float) toCrystal.normalize().dotProduct(new Vec3d(targetVel.x, 0, targetVel.z).normalize());
            }
        }
        Vec3d playerToTarget = new Vec3d(targetPos.x - mc.player.getX(), 0, targetPos.z - mc.player.getZ());
        Vec3d crystalToTarget = new Vec3d(targetPos.x - pos.x, 0, targetPos.z - pos.z);
        float kbPin = (playerToTarget.lengthSquared() > 1e-4 && crystalToTarget.lengthSquared() > 1e-4)
                ? (float) (-crystalToTarget.normalize().dotProduct(playerToTarget.normalize())) : 0f;
        boolean feetLevel = Math.abs(pos.y - (enemyBox != null ? enemyBox.minY : currBox.minY)) <= 0.45;
        float score = CrystalTactics.scoreOffensiveBlast(enemy, self, targetHp, health(mc.player),
                target.hurtTime, intercept, kbPin, feetLevel, popOverdrive);
        return new Eval(score, enemy, self, enemy >= targetHp);
    }

    private float damage(Vec3d pos, LivingEntity entity, Box box, BlockPos ignored, BlockPos virtual) {
        return CrystalDamage.damage(pos, entity, box, ignored, virtual);
    }

    private boolean weakArmor(LivingEntity entity) {
        for (EquipmentSlot slot : ARMOR) {
            var stack = entity.getEquippedStack(slot);
            if (stack.isEmpty() || stack.isDamageable() && stack.getMaxDamage() - stack.getDamage() < stack.getMaxDamage() * 0.1f) return true;
        }
        return false;
    }

    private void execute() {
        Action action = pending;
        Action followUp = pendingFollowUp;
        pending = null;
        pendingFollowUp = null;
        if (action == null || !isState() || mc.player == null || mc.world == null || paused()) return;
        if (CombatLock.isInPostMoveWindow()) return;
        if (action.kind != Kind.GUARD && action.kind != Kind.DENY && !validTarget(target)) return;
        if (mc.player.age - tick > 1 || CombatLock.isActionLockedByOther(this)) return;
        if (action.kind == Kind.WEB && webPlan != null) {
            if (webOwner.executePlace(webPlan, this)) {
                webs.sent(action.pos.asLong(), clock(), ping());
                sentWebs++;
                nextWeb = tick + 4;
                lastAction = tick;
                view.sent();
            }
            return;
        }
        if ((isHardAc() || !rotations.isSelected("None")) && !AngleConnection.INSTANCE.isControlledBy(this)) return;
        if (action.kind == Kind.ANCHOR || action.kind == Kind.CHARGE || action.kind == Kind.DETONATE) {
            executeAnchor(action);
            return;
        }
        if (action.kind == Kind.BREAK) {
            if (isHardAc() && tick < hardAcNextAction) return;
            if (!action.crystal.isAlive() || !inBreakRange(action.crystal) || !aimed(action)) return;
            if (score(action.crystal.getEntityPos(), null, null, true) <= 0
                    && bestPlacementUnlockedBy(action.crystal) == null) return;
            int slot = weaponSlot();
            int selectedBefore = mc.player.getInventory().getSelectedSlot();
            if (slot == -2 || !prepareHardAcSlot(slot) || !CombatLock.tryLockAction(this)) return;
            boolean breakSwappedMainhand = slot >= 0 && slot != selectedBefore;
            if (!withSlot(isHardAc() ? -1 : slot, () -> {
                terrain.watch(action.crystal.getEntityPos(), false, ping(), clock());
                mc.getNetworkHandler().sendPacket(PlayerInteractEntityC2SPacket.attack(action.crystal, mc.player.isSneaking()));
                CombatLock.crystalAttack();
                if (isHardAc() || swing.isValue()) mc.player.swingHand(Hand.MAIN_HAND);
            })) return;
            attacks.sent(action.crystal.getId(), clock(), ping());
            sentBreaks++;
            cycle.attacked();
            hardAcSeed += 13L;
            int delay = isHardAc()
                    ? CrystalAntiCheat.hardAcDelayTicks(breakDelay.getInt(), hardAcSeed + tick)
                    : breakDelay.getInt();
            nextBreak = tick + delay;
            if (isHardAc()) {
                hardAcNextAction = tick + delay;
                hardAcReturnTick = tick + 4;
            } else if (followUp != null) {
                executeChainedCrystalPlace(followUp, action.crystal, breakSwappedMainhand);
            }
        } else {
            BlockHitResult hit = action.kind == Kind.WEB && webPlan != null ? action.hit : resolveBlockHit(action);
            if (hit == null) return;
            if (action.kind == Kind.MINE) {
                mine(action, hit);
                return;
            }
            if (shouldDelayDuplicatePlace(action)) return;
            if (isHardAc() && tick < hardAcNextAction) return;
            boolean crystal = action.kind == Kind.CRYSTAL;
            boolean web = action.kind == Kind.WEB;
            if (crystal) {
                boolean baseOk = isBase(action.pos) || (action.virtualBase && CrystalTactics.allowOptimisticBaseCrystal(
                        isHardAc(), supports.isInFlight(action.pos.asLong(), now), supports.attempts(action.pos.asLong()), blockSpace(action.pos)));
                boolean spaceOk = action.assumedAir != null
                        ? crystalSpaceIgnoring(action.pos, action.assumedAir)
                        : crystalSpace(action.pos);
                if (!baseOk || !spaceOk) return;
                if (blastScore(crystalPos(action.pos), action.assumedAir,
                        action.virtualBase ? action.pos : null, false, 6, action.assumedAir) <= 0) {
                    return;
                }
            } else {
                if (!(web ? webSpace(action.pos) : blockSpace(action.pos))) return;
                if (mc.world.getBlockState(hit.getBlockPos()).isReplaceable()) return;
            }
            if (action.kind == Kind.BASE) {
                BlockPos evalBase = action.preparedBase != null ? action.preparedBase : action.pos;
                if (score(crystalPos(evalBase), null, evalBase, false) <= 0) return;
            }
            boolean defense = action.kind == Kind.GUARD || action.kind == Kind.DENY;
            var item = crystal ? Items.END_CRYSTAL : web ? Items.COBWEB : defense ? guardItem : Items.OBSIDIAN;
            if (item == null) return;
            Hand hand = mc.player.getOffHandStack().isOf(item) ? Hand.OFF_HAND : Hand.MAIN_HAND;
            int slot = hand == Hand.OFF_HAND ? -1 : crystal ? crystalSlot()
                    : web ? webSlot() : defense ? safeItemSlot(item, invObsidian.isValue()) : obsidianSlot();
            if (slot < 0 && hand == Hand.MAIN_HAND || !prepareHardAcSlot(slot) || !CombatLock.tryLockAction(this)) return;
            if (!withSlot(isHardAc() ? -1 : slot, () -> {
                PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerInteractBlockC2SPacket(hand, hit, seq));
                if (isHardAc() || swing.isValue()) mc.player.swingHand(hand);
            })) return;
            markBlockPlaced();
            if (crystal) {
                if (action.pos.equals(preparedSite)) preparedSite = null;
                placements.sent(action.pos.asLong(), clock(), ping());
                pendingCrystalPos = action.pos;
                pendingCrystalUntil = tick + CrystalTactics.adaptiveSpawnWaitTicks(ping(), placements.latency());
                lastPlacedBase = action.pos;
                lastPlacedUntil = tick + 12;
                sentPlaces++;
                int delay = isHardAc()
                        ? CrystalAntiCheat.hardAcDelayTicks(placeDelay.getInt(), hardAcSeed + tick)
                        : placeDelay.getInt();
                nextPlace = tick + delay;
                if (isHardAc()) {
                    hardAcNextAction = tick + delay;
                    hardAcReturnTick = tick + 4;
                }
            } else if (web) {
                webs.sent(action.pos.asLong(), clock(), ping());
                nextWeb = tick + 4;
                sentWebs++;
                if (isHardAc()) {
                    hardAcNextAction = tick + CrystalAntiCheat.hardAcDelayTicks(2, hardAcSeed + tick);
                    hardAcReturnTick = tick + 4;
                }
            } else {
                supports.sent(action.pos.asLong(), clock(), ping());
                if (action.kind == Kind.BASE && target != null) {
                    preparedSite = action.preparedBase != null ? action.preparedBase : action.pos;
                    preparedTarget = target.getId();
                    preparedUntil = tick + 40;
                }
                nextSupport = tick + (action.kind == Kind.BASE ? (isHardAc() ? 2 : 1) : 4);
                if (action.kind == Kind.TRAP) { nextTrap = tick + 12; sentTraps++; }
                if (defense) { nextGuard = tick + (isHardAc() ? 2 : 1); sentGuards++; guarded.add(action.pos); }
                if (isHardAc()) {
                    hardAcNextAction = tick + CrystalAntiCheat.hardAcDelayTicks(placeDelay.getInt(), hardAcSeed + tick);
                    hardAcReturnTick = tick + 4;
                }
            }
        }
        lastAction = tick;
        view.sent();
    }

    private void executeChainedCrystalPlace(Action followUp, EndCrystalEntity brokenCrystal, boolean breakSwappedMainhand) {
        if (!multiActionCombo.isValue() || isHardAc() || !useCrystals.isValue() || !hasCrystals()) return;
        if (shouldDelayDuplicatePlace(followUp)) return;
        if (!isBase(followUp.pos) || !crystalSpaceIgnoringEntity(followUp.pos, brokenCrystal)) return;
        if (placements.blocked(followUp.pos.asLong(), now)) return;
        if (score(crystalPos(followUp.pos), null, null, false) <= 0) return;
        BlockHitResult placeHit = resolveBlockHit(followUp);
        if (placeHit == null) return;
        Hand hand = mc.player.getOffHandStack().isOf(Items.END_CRYSTAL) ? Hand.OFF_HAND : Hand.MAIN_HAND;
        int cSlot = hand == Hand.OFF_HAND ? -1 : crystalSlot();
        if (hand == Hand.MAIN_HAND && cSlot < 0) return;
        boolean placeNeedsSwap = hand == Hand.MAIN_HAND && cSlot != mc.player.getInventory().getSelectedSlot();
        if (!CrystalAntiCheat.canChainBreakIntoPlace(
                isHardAc(), tick, nextPlace, swapMode.isSelected("Legit"), breakSwappedMainhand, placeNeedsSwap)) {
            return;
        }
        if (!CombatLock.withChainedSlotSwap(this, cSlot, swapMode.isSelected("Legit"), () -> {
            PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerInteractBlockC2SPacket(hand, placeHit, seq));
            if (swing.isValue()) mc.player.swingHand(hand);
        })) return;
        markBlockPlaced();
        if (followUp.pos.equals(preparedSite)) preparedSite = null;
        placements.sent(followUp.pos.asLong(), clock(), ping());
        pendingCrystalPos = followUp.pos;
        pendingCrystalUntil = tick + CrystalTactics.adaptiveSpawnWaitTicks(ping(), placements.latency());
        lastPlacedBase = followUp.pos;
        lastPlacedUntil = tick + 12;
        sentPlaces++;
        nextPlace = tick + placeDelay.getInt();
    }

    private boolean aimed(Action action) {
        return aimedWithAngle(action, effectiveActionAngle());
    }

    private boolean aimedWithAngle(Action action, Angle angle) {
        Vec3d eye = mc.player.getEyePos();
        if (action.crystal == null) return resolveBlockHitWithAngle(action, angle) != null;
        if (!isHardAc() && rotations.isSelected("None")) return true;
        if (angle == null) return false;
        double reach = breakReach() - (isStrictGrim() ? 0.005 : 0.0);
        Box box = isHardAc() ? action.crystal.getBoundingBox().contract(0.03)
                : (isGrimMode() ? action.crystal.getBoundingBox().contract(0.015) : action.crystal.getBoundingBox());
        Vec3d dir = angle.toVector();
        Optional<Vec3d> hitOpt = box.contains(eye) ? Optional.of(eye) : box.raycast(eye, eye.add(dir.multiply(reach)));
        if (hitOpt.isEmpty()) return false;
        Vec3d pt = hitOpt.get();
        if (eye.distanceTo(pt) > reach) return false;
        if (ray(eye, pt).getType() != HitResult.Type.MISS && eye.distanceTo(pt) > effectiveWallRange()) return false;
        Vec3d serverEye = CombatLock.lastSentEyePos();
        if (serverEye.squaredDistanceTo(eye) > 1e-6) {
            Optional<Vec3d> srvOpt = box.contains(serverEye) ? Optional.of(serverEye) : box.raycast(serverEye, serverEye.add(dir.multiply(reach)));
            if (srvOpt.isEmpty()) return false;
            Vec3d srvPt = srvOpt.get();
            if (serverEye.distanceTo(srvPt) > reach - 0.01) return false;
            if (ray(serverEye, srvPt).getType() != HitResult.Type.MISS && serverEye.distanceTo(srvPt) > effectiveWallRange()) return false;
        }
        return true;
    }

    private boolean rayHitsPos(Angle angle, BlockPos pos, double reach) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(angle.toVector().multiply(reach));
        BlockHitResult hit = ray(eye, end);
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    private BlockHitResult resolveBlockHit(Action action) {
        return resolveBlockHitWithAngle(action, effectiveActionAngle());
    }

    private BlockHitResult resolveBlockHitWithAngle(Action action, Angle angle) {
        BlockHitResult result = resolveAimedBlockHit(action, angle);
        return result != null && placementFaceVisible(result, action != null && action.virtualBase) ? result : null;
    }

    private boolean placementFaceVisible(BlockHitResult hit) {
        return placementFaceVisible(hit, false);
    }

    private boolean placementFaceVisible(BlockHitResult hit, boolean virtualFullCube) {
        Box box;
        if (virtualFullCube) {
            box = new Box(hit.getBlockPos());
        } else {
            var shape = mc.world.getBlockState(hit.getBlockPos()).getOutlineShape(mc.world, hit.getBlockPos());
            if (shape.isEmpty()) return false;
            box = shape.getBoundingBox().offset(hit.getBlockPos());
        }
        Vec3d eye = mc.player.getEyePos();
        Vec3d serverEye = CombatLock.lastSentEyePos();
        double margin = 0.025;
        if (!faceOutside(box, hit.getSide(), serverEye, margin)) return false;
        return faceOutside(box, hit.getSide(), eye, margin);
    }

    private boolean faceOutside(Box box, Direction side, Vec3d eye, double margin) {
        return switch (side) {
            case UP -> eye.y >= box.maxY + margin;
            case DOWN -> eye.y <= box.minY - margin;
            case WEST -> eye.x <= box.minX - margin;
            case EAST -> eye.x >= box.maxX + margin;
            case NORTH -> eye.z <= box.minZ - margin;
            case SOUTH -> eye.z >= box.maxZ + margin;
        };
    }

    private BlockHitResult resolveAimedBlockHit(Action action, Angle angle) {
        if (action.crystal != null || action.hit == null) return null;
        Vec3d eye = mc.player.getEyePos();
        Vec3d serverEye = CombatLock.lastSentEyePos();
        double reach = placeReach();
        if (!isHardAc() && rotations.isSelected("None")) {
            if (action.kind == Kind.MINE && !CrystalAntiCheat.isFaceVisibleFromBothEyes(action.pos, action.hit.getSide(), serverEye, eye)) {
                return null;
            }
            return eye.distanceTo(action.hit.getPos()) <= reach && serverEye.distanceTo(action.hit.getPos()) <= reach ? action.hit : null;
        }
        if (angle == null) return null;
        double wallLimit = isHardAc() ? 0.0 : Math.min(reach, effectiveWallRange());
        Vec3d dir = angle.toVector();
        Vec3d end = eye.add(dir.multiply(reach));
        BlockPos vSolid = action.virtualBase ? action.pos : null;
        BlockHitResult hit = rayWithVirtual(eye, end, vSolid, action.assumedAir);
        boolean directTarget = action.kind == Kind.CRYSTAL || action.kind == Kind.DETONATE
                || action.kind == Kind.CHARGE || action.kind == Kind.MINE;
        if (directTarget) {
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(action.pos)
                    && eye.distanceTo(hit.getPos()) <= reach && serverEye.distanceTo(hit.getPos()) <= reach) {
                if (action.kind == Kind.MINE && !CrystalAntiCheat.isFaceVisibleFromBothEyes(action.pos, hit.getSide(), serverEye, eye)) {
                    return null;
                }
                return hit;
            }
            if (wallLimit > 0.0) {
                Optional<Vec3d> boxHit = new Box(action.pos).expand(0.004).raycast(serverEye, serverEye.add(dir.multiply(wallLimit)));
                if (boxHit.isPresent()) {
                    Direction face = action.hit.getSide();
                    Vec3d snapped = CrystalAntiCheat.snapHitToFace(action.pos, face, boxHit.get());
                    if (eye.distanceTo(snapped) <= wallLimit && serverEye.distanceTo(snapped) <= wallLimit
                            && (action.kind != Kind.MINE || CrystalAntiCheat.isFaceVisibleFromBothEyes(action.pos, face, serverEye, eye))) {
                        return new BlockHitResult(snapped, face, action.pos, false);
                    }
                }
            }
            return null;
        }
        if (hit.getType() == HitResult.Type.BLOCK && eye.distanceTo(hit.getPos()) <= reach && serverEye.distanceTo(hit.getPos()) <= reach) {
            BlockPos base = hit.getBlockPos();
            if (base.equals(action.hit.getBlockPos()) && hit.getSide() == action.hit.getSide()) {
                return hit;
            }
            BlockState baseState = mc.world.getBlockState(base);
            if (base.offset(hit.getSide()).equals(action.pos) && !baseState.isReplaceable()
                    && mc.world.getBlockEntity(base) == null && !(!mc.player.isSneaking() && isInteractable(baseState))) {
                return hit;
            }
        }
        if (wallLimit > 0.0) {
            BlockPos neighbor = action.hit.getBlockPos();
            BlockState baseState = mc.world.getBlockState(neighbor);
            if (neighbor.offset(action.hit.getSide()).equals(action.pos) && !baseState.isReplaceable()
                    && mc.world.getBlockEntity(neighbor) == null
                    && (mc.player.isSneaking() || !isInteractable(baseState))) {
                Optional<Vec3d> boxHit = new Box(neighbor).expand(0.004).raycast(serverEye, serverEye.add(dir.multiply(wallLimit)));
                if (boxHit.isPresent()) {
                    Direction face = action.hit.getSide();
                    Vec3d snapped = CrystalAntiCheat.snapHitToFace(neighbor, face, boxHit.get());
                    if (eye.distanceTo(snapped) <= wallLimit && serverEye.distanceTo(snapped) <= wallLimit) {
                        return new BlockHitResult(snapped, face, neighbor, false);
                    }
                }
            }
        }
        return null;
    }

    private boolean canSwapSlot(int slot, int hotbarButton) {
        if (isHardAc()) return false;
        return CombatLock.canSafeInvSwap(slot, hotbarButton);
    }

    private boolean withSlot(int slot, Runnable action) {
        return CombatLock.withSlotSwap(slot, swapMode.isSelected("Legit"), action);
    }

    private boolean canMine(BlockPos pos, boolean prepare) {
        BlockState state = mc.world.getBlockState(pos);
        ServerBlock confirmed = serverBlocks.get(pos);
        if (confirmed != null && confirmed.state != state) return false;
        if (state.isAir() || state.getHardness(mc.world, pos) < 0) return false;
        Box block = new Box(pos);
        if (block.intersects(mc.player.getBoundingBox().offset(0, -0.05, 0))
                || selfBox != null && block.intersects(selfBox.offset(0, -0.05, 0))) return false;
        int budget = prepare ? (meleeReachable() ? 14 : 25) : 70;
        return mineTicks(pos) <= budget;
    }

    private float mineTicks(BlockPos pos) {
        float delta = miningDelta(pos, bestTool(pos), true);
        return delta <= 0 ? Float.POSITIVE_INFINITY : Math.max(1.0f,
                (float) Math.ceil((pos.equals(miningPos) ? 1 - miningProgress : 1) / delta));
    }

    private int bestTool(BlockPos pos) {
        return bestTool(pos, false);
    }

    private int bestTool(BlockPos pos, boolean allowSprintDrop) {
        BlockState state = mc.world.getBlockState(pos);
        int selected = mc.player.getInventory().getSelectedSlot();
        int serverSlot = PlayerInteractionHelper.serverSlot();
        int bestHotbar = selected;
        float bestHotbarSpeed = miningDelta(pos, selected, true);
        for (int i = 0; i < 9; i++) {
            float value = miningDelta(pos, i, true);
            boolean serverTie = i == serverSlot && value >= bestHotbarSpeed * 0.99f && value > 0;
            if (value > bestHotbarSpeed * 1.05f || serverTie) {
                bestHotbar = i;
                bestHotbarSpeed = value;
            }
        }
        var hbStack = mc.player.getInventory().getStack(bestHotbar);
        boolean hbGood = hbStack.isSuitableFor(state) || (!state.isToolRequired() && bestHotbarSpeed >= 0.08f);
        if (hbGood || isHardAc() || !invObsidian.isValue()) {
            CombatLock.touchInvLease(bestHotbar);
            return bestHotbar;
        }
        int bridge = CombatLock.pickBridgeHotbarSlot(selected);
        int bestInv = -1;
        float bestInvSpeed = bestHotbarSpeed * 2.0f;
        boolean needDrop = false;
        for (int i = 9; i < 36; i++) {
            float value = miningDelta(pos, i, true);
            if (value <= bestInvSpeed) continue;
            if (canSwapSlot(i, bridge)) {
                bestInv = i;
                bestInvSpeed = value;
            } else if (CombatLock.isInvStructurallySwappable(i, bridge)) {
                needDrop = true;
            }
        }
        if (bestInv >= 9) return bestInv;
        if (allowSprintDrop && needDrop) CombatLock.requestSprintDrop(false);
        return bestHotbar;
    }

    private float miningDelta(BlockPos pos, int slot) {
        return miningDelta(pos, slot, false);
    }

    private float miningDelta(BlockPos pos, int slot, boolean planning) {
        BlockState state = mc.world.getBlockState(pos);
        if (!planning && slot == mc.player.getInventory().getSelectedSlot()) {
            return state.calcBlockBreakingDelta(mc.player, mc.world, pos);
        }
        float hardness = state.getHardness(mc.world, pos);
        if (hardness < 0) return 0;
        if (hardness == 0) return 1;
        var stack = mc.player.getInventory().getStack(slot);
        float speed = stack.getMiningSpeedMultiplier(state);
        if (speed > 1) {
            var enchants = stack.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
            for (var enchant : enchants.getEnchantments()) if (enchant.matchesKey(Enchantments.EFFICIENCY)) {
                int level = enchants.getLevel(enchant);
                speed += level * level + 1;
            }
        }
        if (StatusEffectUtil.hasHaste(mc.player)) speed *= 1 + 0.2f * (StatusEffectUtil.getHasteAmplifier(mc.player) + 1);
        if (mc.player.hasStatusEffect(StatusEffects.MINING_FATIGUE)) speed *= switch (mc.player.getStatusEffect(StatusEffects.MINING_FATIGUE).getAmplifier()) {
            case 0 -> 0.3f;
            case 1 -> 0.09f;
            case 2 -> 0.0027f;
            default -> 0.00081f;
        };
        speed *= (float) mc.player.getAttributeValue(EntityAttributes.BLOCK_BREAK_SPEED);
        if (mc.player.isSubmergedIn(FluidTags.WATER)) speed *= (float) mc.player.getAttributeValue(EntityAttributes.SUBMERGED_MINING_SPEED);
        boolean onGround = planning ? mc.player.isOnGround() : (mc.player.isOnGround() && CombatLock.lastSentOnGround());
        if (!onGround) {
            speed *= (planning && mc.player.fallDistance < 1.5f && !mc.player.isSubmergedIn(FluidTags.WATER)) ? 0.65f : 0.2f;
        }
        return speed / hardness / (!state.isToolRequired() || stack.isSuitableFor(state) ? 30 : 100);
    }

    private boolean canContinueActiveMine(BlockPos pos) {
        if (pos == null || mc.world == null || mc.player == null) return false;
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir() || state.isReplaceable() || state.getHardness(mc.world, pos) < 0) return false;
        if (miningState != null && state != miningState) return false;
        ServerBlock confirmed = serverBlocks.get(pos);
        if (confirmed != null && confirmed.state != state) return false;
        return distanceToBlock(pos, mc.player.getEyePos()) <= placeReach() + 0.35;
    }

    private void mine(Action action, BlockHitResult hit) {
        boolean continuing = action.pos.equals(miningPos);
        if (!(continuing ? canContinueActiveMine(action.pos) : canMine(action.pos, false)) || !CombatLock.tryLockAction(this)) return;
        Vec3d eye = mc.player.getEyePos();
        Vec3d serverEye = CombatLock.lastSentEyePos();
        if (!CrystalAntiCheat.isFaceVisibleFromBothEyes(action.pos, hit.getSide(), serverEye, eye)) return;
        if (!continuing) {
            if (!CrystalAntiCheat.canSendDigPacket(tick, lastDigPacketTick)) return;
            if (miningPos != null) {
                stopMining(true);
                return;
            }
            if (CombatLock.hasPendingSlotRestore()) return;
            Vec3d nextEye = eye.add(mc.player.getVelocity());
            if (!CrystalAntiCheat.isFaceVisibleFromEye(action.pos, hit.getSide(), nextEye)) return;
            int prev = mc.player.getInventory().getSelectedSlot();
            int tool = bestTool(action.pos, true);
            boolean useSilent = !isHardAc() && swapMode.isSelected("Packet");
            int targetHotbar = tool >= 9 ? CombatLock.pickBridgeHotbarSlot(prev) : tool;
            if (tool >= 9 && !canSwapSlot(tool, targetHotbar)) return;
            if (isHardAc()) {
                if (tool >= 9 || !prepareHardAcSlot(tool)) return;
            }
            if (!CombatLock.acquireMining(this)) return;
            if (tool >= 9) {
                int staged = CombatLock.stageInvItem(tool, targetHotbar);
                if (staged < 0) {
                    CombatLock.releaseMining(this);
                    return;
                }
                targetHotbar = staged;
            }
            miningPrev = prev;
            miningSlot = targetHotbar;
            miningInv = -1;
            miningSilent = useSilent;
            miningPos = action.pos;
            if (action.preparedBase != null) {
                preparedSite = action.preparedBase;
                preparedTarget = target.getId();
                preparedUntil = tick + 120;
            }
            miningFace = hit.getSide();
            miningState = mc.world.getBlockState(miningPos);
            CombatLock.touchInvLease(miningSlot);
            if (miningSilent) {
                CombatLock.setSilentMiningSlot(this, miningSlot);
            } else {
                InventoryUtils.selectSlot(miningSlot);
            }
            PlayerInteractionHelper.silentSlot(miningSlot);
            miningStarted = clock();
            miningEquipTick = tick;
            miningStartTick = miningStopTick = Integer.MIN_VALUE;
            miningProgress = 0;
            miningTicks = 0;
            miningMissTicks = 0;
            return;
        }
        CombatLock.touchInvLease(miningSlot);
        boolean slotDesynced = miningSilent
                ? PlayerInteractionHelper.serverSlot() != miningSlot
                : (mc.player.getInventory().getSelectedSlot() != miningSlot || PlayerInteractionHelper.serverSlot() != miningSlot);
        if (slotDesynced || mc.world.getBlockState(miningPos) != miningState) {
            stopMining(true);
            return;
        }
        if (miningStopTick != Integer.MIN_VALUE) {
            if (tick - miningStopTick > CrystalTactics.stopConfirmWaitTicks(ping())) stopMining(true);
            return;
        }
        if (miningStartTick == Integer.MIN_VALUE) {
            if (tick <= miningEquipTick || !axelotol.modules.impl.player.FastBreak.canStartDigging()
                    || !CrystalAntiCheat.canSendDigPacket(tick, lastDigPacketTick)) return;
            Direction startFace = CrystalAntiCheat.isFaceVisibleFromBothEyes(miningPos, hit.getSide(), serverEye, eye)
                    ? hit.getSide()
                    : (CrystalAntiCheat.isFaceVisibleFromBothEyes(miningPos, miningFace, serverEye, eye) ? miningFace : null);
            if (startFace == null) return;
            miningFace = startFace;
            miningStartTick = tick;
            lastDigPacketTick = tick;
            sentMines++;
            PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, miningPos, startFace, seq));
            float firstDelta = miningDelta(miningPos, miningSlot, false);
            if (firstDelta >= 1.0f) {
                miningTicks = 1;
                miningProgress = 1;
                miningStopTick = tick;
                digs.sent(miningPos.asLong(), clock(), ping());
            } else {
                miningTicks = 0;
                miningProgress = 0;
            }
            if (isHardAc() || swing.isValue()) mc.player.swingHand(Hand.MAIN_HAND);
            return;
        }
        miningTicks++;
        float delta = miningDelta(miningPos, miningSlot, false);
        miningProgress += delta;
        if (isHardAc() || swing.isValue()) mc.player.swingHand(Hand.MAIN_HAND);
        float targetProgress = delta >= 0.5f ? 1.0f : (isHardAc() ? 1.04f : 1.015f);
        if (miningProgress >= targetProgress) {
            if (CrystalAntiCheat.canFinishDigPacket(tick, miningStartTick, miningTicks, delta)
                    && CrystalAntiCheat.canSendDigPacket(tick, lastDigPacketTick)) {
                Direction stopFace = CrystalAntiCheat.isFaceVisibleFromBothEyes(miningPos, miningFace, serverEye, eye)
                        ? miningFace
                        : (CrystalAntiCheat.isFaceVisibleFromBothEyes(miningPos, hit.getSide(), serverEye, eye)
                        ? hit.getSide() : CrystalAntiCheat.bestVisibleFace(miningPos, serverEye));
                BlockPos stopPos = miningPos;
                lastDigPacketTick = tick;
                PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, stopPos, stopFace, seq));
                miningStopTick = tick;
                digs.sent(miningPos.asLong(), clock(), ping());
            }
        }
        lastAction = tick;
    }

    private void stopMining(boolean deferRestore) {
        if (miningPos != null && miningStartTick != Integer.MIN_VALUE && miningStopTick == Integer.MIN_VALUE
                && mc.getNetworkHandler() != null && mc.player != null
                && CrystalAntiCheat.canSendDigPacket(tick, lastDigPacketTick)) {
            BlockPos abortPos = miningPos;
            lastDigPacketTick = tick;
            PlayerInteractionHelper.sendSequencedPacket(seq -> new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK, abortPos, Direction.DOWN, seq));
        }
        restoreMining(deferRestore || miningSilent || miningInv >= 9);
    }

    private void restoreMining(boolean deferRestore) {
        boolean wasSilent = miningSilent;
        int prevSlot = miningPrev;
        int usedSlot = miningSlot;
        int invSlot = miningInv;
        CombatLock.clearSilentMiningSlot(this, false);
        CombatLock.releaseMining(this);
        if (deferRestore && (prevSlot >= 0 || invSlot >= 9)) {
            int baseline = wasSilent && mc.player != null ? mc.player.getInventory().getSelectedSlot() : prevSlot;
            CombatLock.deferMiningRestore(baseline, usedSlot, invSlot, !wasSilent);
        } else if (mc.player != null) {
            if (!wasSilent && prevSlot >= 0 && mc.player.getInventory().getSelectedSlot() == usedSlot) {
                InventoryUtils.selectSlot(prevSlot);
            }
            PlayerInteractionHelper.silentSlot(mc.player.getInventory().getSelectedSlot());
            if (mc.interactionManager != null && invSlot >= 9 && CombatLock.canSafeInvSwap(invSlot, usedSlot)) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, invSlot, usedSlot,
                        SlotActionType.SWAP, mc.player);
            }
        }
        miningPos = null;
        miningPrev = miningSlot = miningInv = -1;
        miningSilent = false;
        miningProgress = 0;
        miningTicks = 0;
        miningMissTicks = 0;
        miningStartTick = Integer.MIN_VALUE;
        miningEquipTick = miningStopTick = Integer.MIN_VALUE;
        miningState = null;
    }

    private int weaponSlot() {
        if (!mc.player.hasStatusEffect(StatusEffects.WEAKNESS)) {
            return mc.player.getAttributeValue(EntityAttributes.ATTACK_DAMAGE) > 0 ? -1 : -2;
        }
        int selected = mc.player.getInventory().getSelectedSlot();
        double effects = -4 * (mc.player.getStatusEffect(StatusEffects.WEAKNESS).getAmplifier() + 1);
        if (mc.player.hasStatusEffect(StatusEffects.STRENGTH)) {
            effects += 3 * (mc.player.getStatusEffect(StatusEffects.STRENGTH).getAmplifier() + 1);
        }
        double base = mc.player.getAttributeBaseValue(EntityAttributes.ATTACK_DAMAGE);
        if (slotAttackDamage(selected, base, effects) > 0) return -1;
        if (!antiWeakness.isValue()) return -2;
        int best = -2;
        double bestDamage = 0;
        for (int i = 0; i < 9; i++) {
            double damage = slotAttackDamage(i, base, effects);
            if (damage > bestDamage) { bestDamage = damage; best = i; }
        }
        if (best >= 0) {
            CombatLock.touchInvLease(best);
            return best;
        }
        if (isHardAc() || !invObsidian.isValue()) return -2;
        int bridge = CombatLock.pickBridgeHotbarSlot(selected);
        boolean needDrop = false;
        for (int i = 9; i < 36; i++) {
            double damage = slotAttackDamage(i, base, effects);
            if (damage <= bestDamage) continue;
            if (canSwapSlot(i, bridge)) {
                bestDamage = damage;
                best = i;
            } else if (CombatLock.isInvStructurallySwappable(i, bridge)) {
                needDrop = true;
            }
        }
        if (best < 0 && needDrop) CombatLock.requestSprintDrop(false);
        return best;
    }

    private double slotAttackDamage(int slot, double base, double effects) {
        var mods = mc.player.getInventory().getStack(slot)
                .getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        return mods.applyOperations(EntityAttributes.ATTACK_DAMAGE, base, EquipmentSlot.MAINHAND) + effects;
    }

    private boolean meleeReachable() {
        if (!syncMelee.isValue()) return false;
        kkkkk aura = kkkkk.getInstance();
        if (target == null || aura == null || !aura.isState() || kkkkk.target != target) return false;
        if (aura.isNoHitInInventory() && InventoryUtils.isScreenOpen()) return false;
        if (aura.options.isSelected("Не бить если ешь") && CombatLock.isEating()) return false;
        if (!aura.options.isSelected("Бить сквозь стены") && !mc.player.canSee(target)) return false;
        return distance(target.getBoundingBox(), mc.player.getEyePos()) <= Math.min(aura.effectiveReach(), mc.player.getEntityInteractionRange());
    }

    private int obsidianSlot() {
        return safeItemSlot(Items.OBSIDIAN, invObsidian.isValue());
    }

    private boolean hasObsidian() {
        return mc.player.getOffHandStack().isOf(Items.OBSIDIAN) || obsidianSlot() >= 0;
    }

    private int webSlot() {
        return safeItemSlot(Items.COBWEB, invObsidian.isValue());
    }

    private int crystalSlot() {
        return safeItemSlot(Items.END_CRYSTAL, invObsidian.isValue());
    }

    private boolean hasCrystals() {
        return useCrystals.isValue() && (mc.player.getOffHandStack().isOf(Items.END_CRYSTAL) || crystalSlot() >= 0);
    }

    private boolean isBase(BlockPos pos) {
        var state = mc.world.getBlockState(pos);
        return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
    }

    private boolean isEffectiveBase(BlockPos pos) {
        return isBase(pos) || CrystalTactics.allowOptimisticBaseCrystal(
                isHardAc(), supports.isInFlight(pos.asLong(), now), supports.attempts(pos.asLong()), blockSpace(pos));
    }

    private boolean blocksPlacement(Entity entity) {
        if (entity.isRemoved() || entity.isSpectator()) return false;
        if (entity instanceof EndCrystalEntity crystal && isCrystalClearing(crystal)) return false;
        return !(entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity
                || entity instanceof ProjectileEntity || entity instanceof AreaEffectCloudEntity
                || entity instanceof DisplayEntity);
    }

    private boolean blocksCrystalPlacement(Entity entity) {
        if (entity.isRemoved() || entity.isSpectator()) return false;
        return !(entity instanceof EndCrystalEntity crystal && isCrystalClearing(crystal));
    }

    private boolean crystalSpace(BlockPos pos) {
        if (!mc.world.getBlockState(pos.up()).isAir() || !mc.world.getWorldBorder().contains(pos)) return false;
        Box box = new Box(pos.up()).stretch(0, 1, 0);
        return mc.world.getOtherEntities(null, box, this::blocksCrystalPlacement).isEmpty();
    }

    private Box expectedCrystalBox(BlockPos base) {
        Vec3d c = crystalPos(base);
        return new Box(c.x - 1.0, c.y, c.z - 1.0, c.x + 1.0, c.y + 2.0, c.z + 1.0);
    }

    private boolean canBreakAt(BlockPos pos) {
        return resolveCrystalAimPoint(expectedCrystalBox(pos)) != null;
    }

    private boolean blockSpace(BlockPos pos) {
        if (!mc.world.getWorldBorder().contains(pos) || !mc.world.getBlockState(pos).isReplaceable()) return false;
        Box box = new Box(pos);
        return !box.intersects(mc.player.getBoundingBox())
                && (selfBox == null || !box.intersects(selfBox))
                && mc.world.getOtherEntities(null, box, this::blocksPlacement).isEmpty();
    }

    private boolean webSpace(BlockPos pos) {
        if (!mc.world.getWorldBorder().contains(pos) || !mc.world.getBlockState(pos).isReplaceable()) return false;
        Box box = new Box(pos);
        if (box.intersects(mc.player.getBoundingBox()) || selfBox != null && box.intersects(selfBox)) return false;
        for (PlayerEntity friend : friends) if (box.intersects(friend.getBoundingBox())) return false;
        return true;
    }

    public boolean reserves(BlockPos pos) {
        if (!isState() || mc.world == null) return false;
        long stamp = clock();
        if (anchors.blocked(pos.asLong(), stamp)) return true;
        for (long key : placements.keys()) {
            BlockPos base = BlockPos.fromLong(key);
            if (placements.blocked(key, stamp) && (pos.equals(base.up()) || pos.equals(base.up(2)))) return true;
        }
        for (EndCrystalEntity crystal : crystals) if (crystal.isAlive() && crystal.getBoundingBox().intersects(new Box(pos))) return true;
        return false;
    }

    private BlockHitResult placeHit(BlockPos pos) {
        return placeHitInternal(pos, expectedCrystalBox(pos).contract(0.03), null, null);
    }

    private BlockHitResult placeHitForCombo(BlockPos pos, EndCrystalEntity crystal) {
        return placeHitInternal(pos, crystal.getBoundingBox().contract(0.02), null, null);
    }

    private BlockHitResult placeHitVirtual(BlockPos pos, BlockPos virtualSolid, BlockPos virtualAir) {
        return placeHitInternal(pos, expectedCrystalBox(pos).contract(0.03), virtualSolid, virtualAir);
    }

    private BlockHitResult placeHitInternal(BlockPos pos, Box crystalBox, BlockPos virtualSolid, BlockPos virtualAir) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d serverEye = CombatLock.lastSentEyePos();
        double reach = placeReach();
        double brkReach = breakReach() - (isStrictGrim() ? 0.005 : 0.0);
        double wall = effectiveWallRange();
        boolean virtualCube = pos.equals(virtualSolid);
        Angle activeAngle = effectiveActionAngle();
        if (activeAngle != null) {
            Vec3d dir = activeAngle.toVector();
            BlockHitResult srvHit = rayWithVirtual(eye, eye.add(dir.multiply(reach)), virtualSolid, virtualAir);
            if (srvHit.getType() == HitResult.Type.BLOCK && srvHit.getBlockPos().equals(pos)
                    && eye.distanceTo(srvHit.getPos()) <= reach
                    && serverEye.distanceTo(srvHit.getPos()) <= reach
                    && placementFaceVisible(srvHit, virtualCube)
                    && angleHitsCrystalBox(activeAngle, crystalBox, eye, serverEye, brkReach, wall)) {
                return srvHit;
            }
        }
        Vec3d vel = mc.player.getVelocity();
        boolean moving = vel.horizontalLengthSquared() > 0.0025;
        Vec3d nextEye = moving ? eye.add(vel) : eye;
        Angle refAngle = activeAngle != null ? activeAngle : MathAngle.cameraAngle();
        BlockHitResult bestHit = null;
        float bestScore = Float.NEGATIVE_INFINITY;
        for (Direction side : FACES) {
            for (double[] probe : FACE_PROBES) {
                BlockHitResult hit = probeFaceHitVirtual(pos, side, probe[0], probe[1], eye, reach, virtualSolid, virtualAir);
                if (hit == null) continue;
                Angle snapped = MathAngle.calculateAngle(hit.getPos()).adjustSensitivity();
                Vec3d snappedDir = snapped.toVector();
                BlockHitResult gcdHit = rayWithVirtual(eye, eye.add(snappedDir.multiply(reach)), virtualSolid, virtualAir);
                boolean gcdLands = gcdHit.getType() == HitResult.Type.BLOCK && gcdHit.getBlockPos().equals(pos)
                        && eye.distanceTo(gcdHit.getPos()) <= reach && serverEye.distanceTo(gcdHit.getPos()) <= reach;
                boolean dualAim = gcdLands && angleHitsCrystalBox(snapped, crystalBox, eye, serverEye, brkReach, wall);
                Vec3d dir = hit.getPos().subtract(eye).normalize();
                boolean nextStable = !moving || (nextEye.distanceTo(hit.getPos()) <= reach - 0.04
                        && (crystalBox.contains(nextEye)
                        || crystalBox.raycast(nextEye, nextEye.add(hit.getPos().subtract(nextEye).normalize().multiply(brkReach))).isPresent()));
                double rotDiff = AngleConnection.computeRotationDifference(refAngle, snapped);
                double normalDot = -(dir.x * side.getOffsetX() + dir.y * side.getOffsetY() + dir.z * side.getOffsetZ());
                float score = (dualAim ? 26.0f : (gcdLands ? 3.0f : -2.0f))
                        + (nextStable ? 2.5f : 0.0f)
                        + (side == Direction.UP ? 4.0f : 0.0f)
                        + (float) (normalDot * 1.5)
                        - (float) (rotDiff * 0.03)
                        - (float) ((probe[0] * probe[0] + probe[1] * probe[1]) * 2.0);
                if (score > bestScore) {
                    bestScore = score;
                    bestHit = hit;
                }
            }
        }
        if (bestHit != null) return bestHit;
        return wallFaceHit(pos, eye, reach, virtualCube);
    }

    private BlockHitResult wallFaceHit(BlockPos pos, Vec3d eye, double reach) {
        return wallFaceHit(pos, eye, reach, false);
    }

    private BlockHitResult wallFaceHit(BlockPos pos, Vec3d eye, double reach, boolean virtualCube) {
        if (isHardAc()) return null;
        double limit = Math.min(reach, effectiveWallRange());
        if (limit <= 0.0) return null;
        BlockHitResult best = null;
        double bestDist = Double.MAX_VALUE;
        for (Direction face : FACES) {
            if (!CrystalAntiCheat.isFaceVisibleFromEye(pos, face, eye)) continue;
            Vec3d point = clampedFacePoint(pos, face, eye);
            double dist = eye.distanceTo(point);
            if (dist > limit || dist >= bestDist) continue;
            BlockHitResult hit = new BlockHitResult(point, face, pos, false);
            if (!placementFaceVisible(hit, virtualCube)) continue;
            best = hit;
            bestDist = dist;
        }
        return best;
    }

    private Vec3d clampedFacePoint(BlockPos pos, Direction face, Vec3d eye) {
        return CrystalAntiCheat.snapHitToFace(pos, face, eye);
    }

    private boolean isInteractable(BlockState state) {
        var block = state.getBlock();
        return block instanceof RespawnAnchorBlock || block instanceof CraftingTableBlock
                || block instanceof AnvilBlock || block instanceof DoorBlock
                || block instanceof TrapdoorBlock || block instanceof FenceGateBlock
                || block instanceof ButtonBlock || block instanceof LeverBlock
                || state.isOf(Blocks.STONECUTTER) || state.isOf(Blocks.GRINDSTONE)
                || state.isOf(Blocks.SMITHING_TABLE) || state.isOf(Blocks.LOOM)
                || state.isOf(Blocks.CARTOGRAPHY_TABLE) || state.isOf(Blocks.NOTE_BLOCK);
    }

    private BlockHitResult supportHit(BlockPos pos) {
        Vec3d eye = mc.player.getEyePos();
        double reach = placeReach();
        boolean sneaking = mc.player.isSneaking();
        Angle activeAngle = effectiveActionAngle();
        if (activeAngle != null) {
            BlockHitResult srvHit = ray(eye, eye.add(activeAngle.toVector().multiply(reach)));
            if (srvHit.getType() == HitResult.Type.BLOCK && eye.distanceTo(srvHit.getPos()) <= reach
                    && CombatLock.lastSentEyePos().distanceTo(srvHit.getPos()) <= reach
                    && placementFaceVisible(srvHit)) {
                BlockPos neighbor = srvHit.getBlockPos();
                if (neighbor.offset(srvHit.getSide()).equals(pos)) {
                    BlockState state = mc.world.getBlockState(neighbor);
                    if (!state.isReplaceable() && mc.world.getBlockEntity(neighbor) == null
                            && (sneaking || !isInteractable(state))) {
                        return srvHit;
                    }
                }
            }
        }
        Angle refAngle = activeAngle != null ? activeAngle : MathAngle.cameraAngle();
        BlockHitResult bestHit = null;
        float bestScore = Float.NEGATIVE_INFINITY;
        for (Direction side : SUPPORT_FACES) {
            BlockPos neighbor = pos.offset(side);
            var state = mc.world.getBlockState(neighbor);
            if (state.isReplaceable() || mc.world.getBlockEntity(neighbor) != null) continue;
            if (!sneaking && isInteractable(state)) continue;
            Direction hitFace = side.getOpposite();
            BlockHitResult hit = faceHit(neighbor, hitFace);
            if (hit == null) continue;
            float score = scoreFaceHit(hit, hitFace, eye, refAngle) + (side == Direction.DOWN ? 0.6f : 0.0f);
            if (score > bestScore) {
                bestScore = score;
                bestHit = hit;
            }
        }
        if (bestHit != null || isHardAc()) return bestHit;
        double wallLimit = Math.min(reach, effectiveWallRange());
        if (wallLimit <= 0.0) return null;
        for (Direction side : SUPPORT_FACES) {
            BlockPos neighbor = pos.offset(side);
            var state = mc.world.getBlockState(neighbor);
            if (state.isReplaceable() || mc.world.getBlockEntity(neighbor) != null) continue;
            if (!sneaking && isInteractable(state)) continue;
            Direction hitFace = side.getOpposite();
            if (!CrystalAntiCheat.isFaceVisibleFromEye(neighbor, hitFace, eye)) continue;
            Vec3d point = clampedFacePoint(neighbor, hitFace, eye);
            if (eye.distanceTo(point) > wallLimit) continue;
            BlockHitResult hit = new BlockHitResult(point, hitFace, neighbor, false);
            if (!placementFaceVisible(hit)) continue;
            float score = scoreFaceHit(hit, hitFace, eye, refAngle) + (side == Direction.DOWN ? 0.6f : 0.0f);
            if (score > bestScore) {
                bestScore = score;
                bestHit = hit;
            }
        }
        return bestHit;
    }

    private BlockHitResult visibleHit(BlockPos pos) {
        return visibleHit(pos, false);
    }

    private BlockHitResult visibleHitVirtual(BlockPos pos) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d serverEye = CombatLock.lastSentEyePos();
        double reach = placeReach();
        Angle activeAngle = effectiveActionAngle();
        Angle refAngle = activeAngle != null ? activeAngle : MathAngle.cameraAngle();
        BlockHitResult bestHit = null;
        float bestScore = Float.NEGATIVE_INFINITY;
        for (Direction side : FACES) {
            if (!CrystalAntiCheat.isFaceVisibleFromBothEyes(pos, side, serverEye, eye)) continue;
            for (double[] probe : FACE_PROBES) {
                BlockHitResult hit = probeFaceHitVirtual(pos, side, probe[0], probe[1], eye, reach, pos, null);
                if (hit == null) continue;
                float score = scoreFaceHit(hit, side, eye, refAngle);
                if (score > bestScore) {
                    bestScore = score;
                    bestHit = hit;
                }
                break;
            }
        }
        if (bestHit != null) return bestHit;
        return wallFaceHit(pos, eye, reach, true);
    }

    private BlockHitResult visibleHit(BlockPos pos, boolean allowWall) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d serverEye = CombatLock.lastSentEyePos();
        double reach = placeReach();
        Angle activeAngle = effectiveActionAngle();
        if (activeAngle != null) {
            BlockHitResult srvHit = ray(eye, eye.add(activeAngle.toVector().multiply(reach)));
            if (srvHit.getType() == HitResult.Type.BLOCK && srvHit.getBlockPos().equals(pos)
                    && eye.distanceTo(srvHit.getPos()) <= reach
                    && serverEye.distanceTo(srvHit.getPos()) <= reach
                    && CrystalAntiCheat.isFaceVisibleFromBothEyes(pos, srvHit.getSide(), serverEye, eye)
                    && placementFaceVisible(srvHit)) {
                return srvHit;
            }
        }
        Angle refAngle = activeAngle != null ? activeAngle : MathAngle.cameraAngle();
        BlockHitResult bestHit = null;
        float bestScore = Float.NEGATIVE_INFINITY;
        for (Direction side : FACES) {
            if (!CrystalAntiCheat.isFaceVisibleFromBothEyes(pos, side, serverEye, eye)) continue;
            BlockHitResult hit = faceHit(pos, side);
            if (hit == null) continue;
            float score = scoreFaceHit(hit, side, eye, refAngle);
            if (score > bestScore) {
                bestScore = score;
                bestHit = hit;
            }
        }
        if (bestHit != null) return bestHit;
        return allowWall ? wallFaceHit(pos, eye, reach) : null;
    }

    private float scoreFaceHit(BlockHitResult hit, Direction face, Vec3d eye, Angle refAngle) {
        Vec3d dir = hit.getPos().subtract(eye).normalize();
        double normalDot = -(dir.x * face.getOffsetX() + dir.y * face.getOffsetY() + dir.z * face.getOffsetZ());
        double rotDiff = AngleConnection.computeRotationDifference(refAngle, MathAngle.calculateAngle(hit.getPos()));
        return (float) (normalDot * 2.0 - rotDiff * 0.03 - eye.distanceTo(hit.getPos()) * 0.05);
    }

    private static final double[][] FACE_PROBES = {
            {0, 0}, {0.25, 0}, {-0.25, 0}, {0, 0.25}, {0, -0.25},
            {0.38, 0}, {-0.38, 0}, {0, 0.38}, {0, -0.38},
            {0.32, 0.32}, {0.32, -0.32}, {-0.32, 0.32}, {-0.32, -0.32},
            {0.44, 0}, {0.44, 0.24}, {0.44, -0.24},
            {0, 0.44}, {0.24, 0.44}, {-0.24, 0.44},
            {0.47, 0}, {-0.47, 0}, {0, 0.47}, {0, -0.47}
    };

    private BlockHitResult faceHit(BlockPos pos, Direction face) {
        Vec3d eye = mc.player.getEyePos();
        double reach = placeReach();
        for (double[] probe : FACE_PROBES) {
            BlockHitResult hit = probeFaceHit(pos, face, probe[0], probe[1], eye, reach);
            if (hit != null) return hit;
        }
        return null;
    }

    private BlockHitResult probeFaceHit(BlockPos pos, Direction face, double u, double v, Vec3d eye, double reach) {
        return probeFaceHitVirtual(pos, face, u, v, eye, reach, null, null);
    }

    private BlockHitResult probeFaceHitVirtual(BlockPos pos, Direction face, double u, double v, Vec3d eye,
                                               double reach, BlockPos virtualSolid, BlockPos virtualAir) {
        double fu = u;
        double fv = v;
        if (isHardAc() && u == 0 && v == 0) {
            fu = CrystalAntiCheat.hardAcFaceOffset(hardAcSeed + pos.asLong());
            fv = CrystalAntiCheat.hardAcFaceOffset((hardAcSeed + pos.asLong()) * 31L + face.ordinal());
        }
        Vec3d offset = switch (face.getAxis()) {
            case X -> new Vec3d(face.getOffsetX() * 0.499, fu, fv);
            case Y -> new Vec3d(fu, face.getOffsetY() * 0.499, fv);
            case Z -> new Vec3d(fu, fv, face.getOffsetZ() * 0.499);
        };
        Vec3d point = pos.toCenterPos().add(offset);
        if (eye.distanceTo(point) > reach || CombatLock.lastSentEyePos().distanceTo(point) > reach) return null;
        BlockHitResult hit = rayWithVirtual(eye, point, virtualSolid, virtualAir);
        boolean virtualCube = pos.equals(virtualSolid);
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) && hit.getSide() == face
                && placementFaceVisible(hit, virtualCube) ? hit : null;
    }

    private Vec3d resolveCrystalAimPoint(Box rawBox) {
        Vec3d eye = mc.player.getEyePos();
        double reach = breakReach() - 0.02;
        double wall = effectiveWallRange();
        if (rawBox.contains(eye)) return rawBox.getCenter();
        Box box = rawBox.contract(0.12, 0.08, 0.12);
        Vec3d clamped = new Vec3d(
                MathHelper.clamp(eye.x, box.minX, box.maxX),
                MathHelper.clamp(eye.y, box.minY, box.maxY),
                MathHelper.clamp(eye.z, box.minZ, box.maxZ)
        );
        Vec3d primary = eye.distanceTo(box.getCenter()) <= reach - 0.22
                ? clamped.lerp(box.getCenter(), 0.32)
                : clamped;
        Angle activeAngle = effectiveActionAngle();
        if (activeAngle != null) {
            Optional<Vec3d> hitOpt = rawBox.raycast(eye, eye.add(activeAngle.toVector().multiply(reach)));
            if (hitOpt.isPresent()) {
                Vec3d pt = hitOpt.get();
                double d = eye.distanceTo(pt);
                if (d <= reach && (d <= wall || ray(eye, pt).getType() == HitResult.Type.MISS)) {
                    return pt;
                }
            }
        }
        double primaryDist = eye.distanceTo(primary);
        if (primaryDist <= reach && (primaryDist <= wall || ray(eye, primary).getType() == HitResult.Type.MISS)) {
            return primary;
        }
        Vec3d center = box.getCenter();
        double dx = (box.maxX - box.minX) * 0.38;
        double dz = (box.maxZ - box.minZ) * 0.38;
        Vec3d[] probes = {
                new Vec3d(clamped.x, box.maxY - 0.05, clamped.z),
                new Vec3d(center.x, box.maxY - 0.05, center.z),
                center,
                new Vec3d(center.x, box.minY + 0.12, center.z),
                new Vec3d(center.x + dx, box.maxY - 0.1, center.z),
                new Vec3d(center.x - dx, box.maxY - 0.1, center.z),
                new Vec3d(center.x, box.maxY - 0.1, center.z + dz),
                new Vec3d(center.x, box.maxY - 0.1, center.z - dz),
                clamped
        };
        Vec3d bestVisible = null;
        double bestDist = Double.MAX_VALUE;
        for (Vec3d pt : probes) {
            double d = eye.distanceTo(pt);
            if (d > reach || d >= bestDist) continue;
            if (ray(eye, pt).getType() == HitResult.Type.MISS) {
                bestVisible = pt;
                bestDist = d;
            }
        }
        if (bestVisible != null) return bestVisible;
        if (wall <= 0.0) return null;
        Box tight = rawBox.contract(0.03);
        Vec3d wallPoint = new Vec3d(
                MathHelper.clamp(eye.x, tight.minX, tight.maxX),
                MathHelper.clamp(eye.y, tight.minY, tight.maxY),
                MathHelper.clamp(eye.z, tight.minZ, tight.maxZ)
        );
        return eye.distanceTo(wallPoint) <= Math.min(reach, wall) ? wallPoint : null;
    }

    private boolean inBreakRange(EndCrystalEntity crystal) {
        return resolveCrystalAimPoint(crystal.getBoundingBox()) != null;
    }

    private Vec3d crystalAim(EndCrystalEntity crystal) {
        Vec3d aim = resolveCrystalAimPoint(crystal.getBoundingBox());
        return aim != null ? aim : crystal.getBoundingBox().getCenter();
    }

    private BlockHitResult ray(Vec3d start, Vec3d end) {
        return mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
    }

    private BlockHitResult rayWithVirtual(Vec3d start, Vec3d end, BlockPos virtualSolid, BlockPos virtualAir) {
        if (virtualSolid == null && virtualAir == null) return ray(start, end);
        RaycastContext context = new RaycastContext(start, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player);
        return BlockView.raycast(start, end, context, (ctx, pos) -> {
            if (pos.equals(virtualAir)) return null;
            BlockState state = pos.equals(virtualSolid) ? Blocks.OBSIDIAN.getDefaultState() : mc.world.getBlockState(pos);
            if (state.isAir()) return null;
            return mc.world.raycastBlock(start, end, pos, ctx.getBlockShape(state, mc.world, pos), state);
        }, ctx -> {
            Vec3d d = start.subtract(end);
            return BlockHitResult.createMissed(end, Direction.getFacing(d.x, d.y, d.z), BlockPos.ofFloored(end));
        });
    }

    private double effectiveWallRange() { return isHardAc() ? 0.0 : wallRange.getValue(); }
    private double placeReach() {
        double max = mc.player.getBlockInteractionRange();
        if (isHardAc()) return Math.min(Math.min(placeRange.getValue(), 4.2), Math.max(1.0, max - 0.08));
        if (isGrimMode()) return Math.min(placeRange.getValue(), Math.max(1.0, max - 0.01));
        return Math.min(placeRange.getValue(), max);
    }
    private double breakReach() {
        double max = mc.player.getEntityInteractionRange();
        if (isHardAc()) return Math.min(Math.min(breakRange.getValue(), 3.4), Math.max(1.0, max - 0.08));
        if (isGrimMode()) return Math.min(breakRange.getValue(), Math.max(1.0, max - 0.01));
        return Math.min(breakRange.getValue(), max);
    }
    private float health(LivingEntity entity) { return entity.getHealth() + entity.getAbsorptionAmount(); }
    private long clock() { return System.nanoTime() / 1_000_000; }
    private int ping() {
        if (mc.getNetworkHandler() == null || mc.player == null) return 0;
        var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : entry.getLatency();
    }
    private Vec3d crystalPos(BlockPos pos) { return new Vec3d(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5); }
    private double distance(Box box, Vec3d point) {
        double x = Math.max(0, Math.max(box.minX - point.x, point.x - box.maxX));
        double y = Math.max(0, Math.max(box.minY - point.y, point.y - box.maxY));
        double z = Math.max(0, Math.max(box.minZ - point.z, point.z - box.maxZ));
        return Math.sqrt(x * x + y * y + z * z);
    }

    private double distanceToBlock(BlockPos pos, Vec3d point) {
        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();
        double x = Math.max(0, Math.max(bx - point.x, point.x - (bx + 1)));
        double y = Math.max(0, Math.max(by - point.y, point.y - (by + 1)));
        double z = Math.max(0, Math.max(bz - point.z, point.z - (bz + 1)));
        return Math.sqrt(x * x + y * y + z * z);
    }

    @EventHandler
    public void onRender3D(WorldRenderEvent event) {
        if (isState() && render.isValue() && mc.world != null) view.draw(renderColor.getColor());
    }

    public boolean hideExplosion(double x, double y, double z) {
        return isState() && compactExplosions.isValue() && target != null && mc.player != null
                && mc.player.squaredDistanceTo(x, y, z) < 144;
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (isState() && render.isValue() && renderInfo.isValue() && mc.world != null) view.drawInfo(renderColor.getColor());
    }

    private void show(Action action) {
        String title = switch (action.kind) {
            case BREAK, CRYSTAL -> target == null ? "Кристалл" : target.getName().getString();
            case BASE -> "Обсидиан";
            case MINE -> "Расчистка";
            case GUARD -> "Защита ног";
            case DENY -> "Блокировка кристалла";
            case TRAP -> "Ловушка";
            case WEB -> "Паутина";
            case ANCHOR -> "Якорь";
            case CHARGE -> "Зарядка якоря";
            case DETONATE -> "Взрыв якоря";
        };
        boolean crystal = action.kind == Kind.BREAK || action.kind == Kind.CRYSTAL;
        boolean anchor = action.kind == Kind.ANCHOR || action.kind == Kind.CHARGE || action.kind == Kind.DETONATE;
        Vec3d center = anchor ? action.pos.toCenterPos() : crystalPos(action.pos);
        BlockPos ignored = anchor ? action.pos : action.assumedAir;
        BlockPos virtual = action.virtualBase && crystal ? action.pos : null;
        float power = anchor ? 5 : 6;
        float self = crystal || anchor ? Math.max(CrystalDamage.damage(center, mc.player, selfBox, ignored, virtual, power, action.assumedAir),
                CrystalDamage.damage(center, mc.player, mc.player.getBoundingBox(), ignored, virtual, power, action.assumedAir)) : -1;
        view.show(action.pos, title, crystal || anchor ? CrystalDamage.damage(center, target, enemyBox, ignored, virtual, power, action.assumedAir) : -1,
                self,
                action.kind == Kind.MINE ? miningProgress : 0);
    }

    private enum Kind { BREAK, CRYSTAL, BASE, MINE, GUARD, DENY, TRAP, WEB, ANCHOR, CHARGE, DETONATE }
    private record Eval(float score, float enemyDamage, float selfDamage, boolean lethal) {}
    private record BlastThreat(Vec3d pos, BlockPos ignored, float power, boolean live, boolean offensive, float beforeDamage) {}
    private record NormalPreset(String rotations, String swapMode, float placeRange, float breakRange, float wallRange,
                                float placeDelay, float breakDelay, float chargeDelay, float prediction,
                                boolean instantBreak, boolean multiActionCombo,
                                boolean invObsidian, boolean autoMine, boolean trapTarget, boolean pauseEating,
                                boolean swing, boolean syncMelee) {}
    private record Action(Kind kind, BlockPos pos, BlockHitResult hit, EndCrystalEntity crystal, float score,
                          float enemyDamage, boolean lethal, BlockPos preparedBase, BlockPos assumedAir, boolean virtualBase) {
        private Action(Kind kind, BlockPos pos, BlockHitResult hit, EndCrystalEntity crystal, float score,
                       float enemyDamage, boolean lethal, BlockPos preparedBase) {
            this(kind, pos, hit, crystal, score, enemyDamage, lethal, preparedBase, null, false);
        }
        private Action(Kind kind, BlockPos pos, BlockHitResult hit, EndCrystalEntity crystal, float score,
                       float enemyDamage, boolean lethal) {
            this(kind, pos, hit, crystal, score, enemyDamage, lethal, null, null, false);
        }
        private Action(Kind kind, BlockPos pos, BlockHitResult hit, EndCrystalEntity crystal, float score) {
            this(kind, pos, hit, crystal, score, 0, false, null, null, false);
        }
    }
}
