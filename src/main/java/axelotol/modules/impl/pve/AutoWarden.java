package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.render.WardenESP;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.autobrew.AStarPathfinder;
import axelotol.util.autobrew.BlockInteractionHelper;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.autobrew.BotMovementController.MoveResult;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.move.MoveUtil;
import axelotol.util.network.Network;
import axelotol.util.render.Render3D;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

@FunctionRegister(name = "AutoWarden", category = ModuleCategory.PVE, description = "Фулл бот под данж Вардена на FunTime: учёт 30с КД сундука, инвиз, отход, /spawn, эндер-сундук и возврат")
public class AutoWarden extends ModuleStructure {

    private enum BotPhase {
        LOOTING,
        COOLDOWN_RETREAT,
        LEAVING_WAIT_TP,
        AT_SPAWN_STASH,
        AT_SPAWN_RETURN,
        AT_SPAWN_WAIT
    }

    private enum LocationZone {
        WARDEN_DUNGEON,
        SPAWN,
        UNKNOWN
    }

    private static final long CHEST_CLICK_GRACE_MS = 2_000L;
    private static final long SPAWN_TP_WARMUP_RETRY_MS = 9_000L;

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final BooleanSetting silent = new BooleanSetting("Сайлент", "Серверная наводка без поворота камеры")
            .setValue(true);

    public final SelectSetting lootMode = new SelectSetting("Лут", "Фильтр предметов под FunTime")
            .value("Богатый", "Средний", "Бедный", "Всё")
            .selected("Средний")
            .preview(AutoWarden::lootPreviewFor);

    public final SliderSettings reactionSpeed = new SliderSettings("Скорость реакции", "Задержка реакции и базовый интервал лута (мс)")
            .range(80, 450)
            .setValue(180);

    public final BooleanSetting autoInvis = new BooleanSetting("Авто-инвиз", "Пить или кидать зелье невидимости")
            .setValue(true);

    public final BooleanSetting autoEat = new BooleanSetting("Авто-еда", "Автоматически есть при низком голоде или HP")
            .setValue(true);

    public final BooleanSetting autoLeave = new BooleanSetting("Авто-лив", "Отходить при КД и уходить при подходе/атаке врага")
            .setValue(true);

    public final BooleanSetting ignorePlayers = new BooleanSetting("Игнор игроков", "Не обращать внимания и не ливать от других игроков")
            .setValue(false)
            .visible(autoLeave::isValue);

    public final TextSetting leaveCommand = new TextSetting("Команда лива", "Команда ухода при опасности или полном инвентаре (напр. /spawn, /hub)")
            .setText("/spawn");

    public final SliderSettings enemyRadius = new SliderSettings("Дистанция врага", "На какой дистанции враг считается опасным")
            .range(6, 40)
            .setValue(16)
            .visible(() -> autoLeave.isValue() && !ignorePlayers.isValue());

    public final SliderSettings leaveHp = new SliderSettings("Мин. HP", "Порог HP для срочного отхода и лива")
            .range(4, 14)
            .setValue(7);

    public final SelectSetting spawnAction = new SelectSetting("На спавне", "Что делать после успешного лива на спавн")
            .value("Сложить в Эндер-сундук", "Ждать на спавне")
            .selected("Сложить в Эндер-сундук");

    public final SelectSetting zoneMode = new SelectSetting("Зона", "Режим определения Спавн / Данж Вардена")
            .value("Авто", "Данж Вардена", "Спавн")
            .selected("Авто");

    public final TextSetting returnCommand = new TextSetting("Команда возврата", "Команда ТП на Вардена после ЭЧ (напр. /home или /warp)")
            .setText("/home");

    public final SelectSetting typeSpeed = new SelectSetting("Печать команд", "Скорость набора команд /spawn и возврата по буквам")
            .value("Медленно", "Средне", "Быстро")
            .selected("Средне");

    public final SliderSettings radius = new SliderSettings("Радиус сундуков", "Дистанция поиска сундуков и эндер-сундука")
            .range(8, 256)
            .setValue(48);

    public final BooleanSetting autoSneak = new BooleanSetting("Авто-шифт", "Прижимать Shift рядом со скалком и врагами")
            .setValue(true);

    public final SelectSetting wardenReaction = new SelectSetting("Реакция на Вардена", "Что делать, если Варден рядом")
            .value("Игнорировать", "Отходить на шифте", "Замирать на шифте")
            .selected("Игнорировать");

    public final SliderSettings wardenSafeDist = new SliderSettings("Дистанция Вардена", "Дистанция реакции на Вардена")
            .range(4, 24)
            .setValue(11)
            .visible(() -> !"Игнорировать".equals(wardenReaction.getSelected()));

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать целевой сундук")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final Set<BlockPos> lootedChests = new HashSet<>();
    private final Map<BlockPos, Long> ignoredChests = new HashMap<>();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch chestStuckTimer = new StopWatch();
    private final StopWatch notifyTimer = new StopWatch();
    private final StopWatch sculkScanTimer = new StopWatch();
    private final StopWatch zoneScanTimer = new StopWatch();
    private final StopWatch typingTimer = new StopWatch();
    private final Random random = new Random();
    private LocationZone cachedZone = LocationZone.UNKNOWN;
    private String typingCommand;
    private int typingIndex;
    private long nextTypeDelayMs;
    private Runnable typingOnComplete;
    private WardenEntity cachedNearWarden;
    private int cachedWardenAge = Integer.MIN_VALUE;
    private boolean cachedSculkNear;

    private BotPhase phase = BotPhase.LOOTING;
    private BlockPos chestTarget;
    private BlockPos stashTarget;
    private boolean openedStashChest;
    private boolean drinkingInvis;
    private boolean pendingSplashInvis;
    private boolean eatingFood;
    private int savedSlot = -1;
    private int lastContainerSyncId = -1;
    private int lastClickedSlot = -1;
    private long nextDelayMs = 140L;

    private long chestCooldownUntil;
    private long leaveSentAt;
    private long returnSentAt;
    private Vec3d tpOriginPos;
    private ClientWorld tpOriginWorld;
    private String leaveReason = "";
    private boolean leaveForStashOnly;

    private final PveBypass.CameraState cameraState = new PveBypass.CameraState();
    private Vec3d aimPoint;
    private PveBypass.AimHint aimHint = PveBypass.AimHint.TRACK;

    public AutoWarden() {
        super();
        settings(bypass, silent, lootMode, reactionSpeed, autoInvis, autoEat, autoLeave, ignorePlayers, leaveCommand, enemyRadius, leaveHp,
                spawnAction, zoneMode, returnCommand, typeSpeed, radius, autoSneak, wardenReaction, wardenSafeDist, highlight);
    }

    public static AutoWarden getInstance() {
        return Instance.get(AutoWarden.class);
    }

    @Override
    public void activate() {
        resetRuntimeState();
    }

    @Override
    public void deactivate() {
        movement.halt();
        resetRuntimeState();
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    private void resetRuntimeState() {
        lootedChests.clear();
        ignoredChests.clear();
        phase = BotPhase.LOOTING;
        chestTarget = null;
        stashTarget = null;
        openedStashChest = false;
        pendingSplashInvis = false;
        chestCooldownUntil = 0L;
        lastContainerSyncId = -1;
        lastClickedSlot = -1;
        leaveSentAt = 0L;
        returnSentAt = 0L;
        tpOriginPos = null;
        tpOriginWorld = null;
        leaveReason = "";
        leaveForStashOnly = false;
        typingCommand = null;
        typingIndex = 0;
        typingOnComplete = null;
        aimPoint = null;
        cameraState.reset();
        releaseUseKey();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        lootedChests.clear();
        ignoredChests.clear();
        chestTarget = null;
        stashTarget = null;
        pendingSplashInvis = false;
        aimPoint = null;
        cameraState.reset();
        releaseUseKey();
        movement.halt();

        if (phase == BotPhase.LEAVING_WAIT_TP) {
            onArrivedAtSpawn();
        } else if (phase == BotPhase.AT_SPAWN_RETURN) {
            phase = BotPhase.LOOTING;
            Chat.info("AutoWarden: вернулся в данж.");
        } else {
            phase = BotPhase.LOOTING;
            chestCooldownUntil = 0L;
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getPacket() instanceof GameMessageS2CPacket msg) {
            String text = msg.content().getString().toLowerCase(Locale.ROOT);
            if ((text.contains("сундук") || text.contains("боя") || text.contains("pvp") || text.contains("пвп"))
                    && (text.contains("кд") || text.contains("режим") || text.contains("нельзя") || text.contains("подожд"))) {
                chestCooldownUntil = Math.max(chestCooldownUntil, System.currentTimeMillis() + 5_000L);
            }
        }
    }

    private void releaseUseKey() {
        if (drinkingInvis || eatingFood) {
            if (mc.options != null) {
                mc.options.useKey.setPressed(false);
            }
            if (savedSlot >= 0 && savedSlot < 9 && mc.player != null) {
                mc.player.getInventory().setSelectedSlot(savedSlot);
            }
        }
        drinkingInvis = false;
        eatingFood = false;
        savedSlot = -1;
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;

        if (phase == BotPhase.LEAVING_WAIT_TP || phase == BotPhase.AT_SPAWN_RETURN || phase == BotPhase.AT_SPAWN_WAIT) {
            movement.halt();
            return;
        }

        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (phase == BotPhase.COOLDOWN_RETREAT) {
            PlayerEntity enemy = findNearestEnemy(enemyRadius.getValue() + 10.0);
            if (enemy != null) {
                Vec3d away = mc.player.getEntityPos().subtract(enemy.getEntityPos());
                double horiz = Math.hypot(away.x, away.z);
                if (horiz > 0.1) {
                    Vec3d target = mc.player.getEntityPos().add(away.x / horiz * 8.0, 0.0, away.z / horiz * 8.0);
                    PlayerInput retreat = walkDirectlyTo(target, event.getInput(), true);
                    event.setInput(autoSneak.isValue()
                            ? new PlayerInput(retreat.forward(), retreat.backward(), retreat.left(), retreat.right(), retreat.jump(), true, false)
                            : retreat);
                    return;
                }
            }
            if (autoSneak.isValue()) {
                PlayerInput cur = event.getInput();
                event.setInput(new PlayerInput(cur.forward(), cur.backward(), cur.left(), cur.right(), cur.jump(), true, false));
            }
            return;
        }

        if (phase == BotPhase.AT_SPAWN_STASH) {
            if (stashTarget != null) {
                Vec3d spot = BlockInteractionHelper.findVisibleSpot(stashTarget);
                if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                    PveBypass.applyMovementOrWalk(movement, stashTarget, profile, event);
                }
            }
            return;
        }

        // LOOTING phase
        WardenEntity nearWarden = findNearestWarden();
        if (nearWarden != null) {
            String react = wardenReaction.getSelected();
            if ("Замирать на шифте".equals(react)) {
                movement.halt();
                event.setInput(new PlayerInput(false, false, false, false, false, true, false));
                return;
            }
            if ("Отходить на шифте".equals(react)) {
                Vec3d away = mc.player.getEntityPos().subtract(nearWarden.getEntityPos());
                double horiz = Math.hypot(away.x, away.z);
                if (horiz > 0.1) {
                    Vec3d step = mc.player.getEntityPos().add(away.x / horiz * 6.0, 0.0, away.z / horiz * 6.0);
                    PlayerInput move = walkDirectlyTo(step, event.getInput(), false);
                    event.setInput(new PlayerInput(move.forward(), move.backward(), move.left(), move.right(), move.jump(), true, false));
                    return;
                }
            }
        }

        if (chestTarget != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(chestTarget);
            if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                PveBypass.applyMovementOrWalk(movement, chestTarget, profile, event);
            }
        }

        if (autoSneak.isValue() && isSculkOrWardenNear()) {
            PlayerInput cur = event.getInput();
            event.setInput(new PlayerInput(cur.forward(), cur.backward(), cur.left(), cur.right(), cur.jump(), true, false));
        }
    }

    private PlayerInput walkDirectlyTo(Vec3d targetPos, PlayerInput original, boolean allowSprint) {
        Vec3d relative = targetPos.subtract(mc.player.getEntityPos());
        double horizSq = relative.x * relative.x + relative.z * relative.z;
        if (horizSq < 0.05) {
            return original;
        }
        double degrees = MathHelper.wrapDegrees(
                MoveUtil.getDegreesRelativeToView(relative, mc.player.getYaw()));
        boolean jump = mc.player.horizontalCollision && mc.player.isOnGround();
        boolean sprint = allowSprint && mc.player.isOnGround() && Math.abs(degrees) < 42.0 && horizSq > 4.0;
        PlayerInput base = new PlayerInput(false, false, false, false, jump, false, sprint);
        return MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F);
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (pendingSplashInvis) {
            aimPoint = mc.player.getEntityPos().add(0, -1.5, 0);
            aimHint = PveBypass.AimHint.PRECISION;
            applySilentOrRelease(aimPoint, "splash", aimHint, profile);
            return;
        }

        if (drinkingInvis || eatingFood || phase == BotPhase.COOLDOWN_RETREAT
                || phase == BotPhase.LEAVING_WAIT_TP || phase == BotPhase.AT_SPAWN_RETURN || phase == BotPhase.AT_SPAWN_WAIT) {
            aimPoint = null;
            holdOrRelease(profile);
            return;
        }

        BlockPos target = (phase == BotPhase.AT_SPAWN_STASH) ? stashTarget : chestTarget;
        if (target == null) {
            aimPoint = null;
            holdOrRelease(profile);
            return;
        }

        Vec3d spot = BlockInteractionHelper.findVisibleSpot(target);
        if (spot != null && mc.player.getEyePos().squaredDistanceTo(spot) <= profile.reach * profile.reach) {
            aimPoint = spot;
            aimHint = PveBypass.AimHint.PRECISION;
            applySilentOrRelease(spot, target, aimHint, profile);
        } else {
            Vec3d walkLook = PveBypass.getWalkLookPoint(movement, target);
            aimPoint = walkLook;
            aimHint = PveBypass.AimHint.TRACK;
            if (walkLook != null) {
                applySilentOrRelease(walkLook, "walk", aimHint, profile);
            } else {
                holdOrRelease(profile);
            }
        }
    }

    private void applySilentOrRelease(Vec3d target, Object key, PveBypass.AimHint hint, PveBypass.Profile profile) {
        if (silent.isValue()) {
            PveBypass.rotateTo(target, key, hint, profile, this);
        } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    private void holdOrRelease(PveBypass.Profile profile) {
        if (silent.isValue()) {
            PveBypass.holdSilent(this, profile);
        } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        long now = System.currentTimeMillis();

        // Синхронизация таймера КД с BossBar (30с PvP / КД сундука)
        syncCooldownFromBossBar(now);

        // 0. Очеловеченный набор команды по буквам в чате
        if (tickCommandTyping()) {
            return;
        }

        // Синхронизация фазы с реальной локацией (спавн / данж Вардена)
        syncLocationPhase(now);

        // 1. Завершение активного питья/еды
        if (drinkingInvis || eatingFood) {
            if (!mc.player.isUsingItem() && actionTimer.finished(250L)) {
                releaseUseKey();
            } else {
                mc.options.useKey.setPressed(true);
                return;
            }
        }

        // 2. В данже: авто-инвиз и авто-еда
        if ((phase == BotPhase.LOOTING || phase == BotPhase.COOLDOWN_RETREAT) && mc.currentScreen == null) {
            if (autoInvis.isValue() && needsInvisibility() && tryUseInvisibility(profile)) {
                return;
            }
            if (autoEat.isValue() && needsFood() && tryEatFood(profile)) {
                return;
            }
        }

        // 3. Проверка угроз в данже
        if (phase == BotPhase.LOOTING && autoLeave.isValue()) {
            String danger = detectEnemyOrLowHp();
            if (danger != null) {
                leaveReason = danger;
                leaveForStashOnly = false;
                chestTarget = null;
                if (mc.currentScreen instanceof GenericContainerScreen) {
                    mc.player.closeHandledScreen();
                }
                if (isLeaveCooldownActive(now)) {
                    phase = BotPhase.COOLDOWN_RETREAT;
                    warnThrottled("Опасность (" + danger + "), жду спада КД сундука...");
                } else {
                    startLeavingToSpawn(now);
                }
                return;
            }
        }

        // 4. Состояние ожидания спада КД перед /spawn
        if (phase == BotPhase.COOLDOWN_RETREAT) {
            if (mc.currentScreen instanceof GenericContainerScreen) {
                mc.player.closeHandledScreen();
                return;
            }
            if (!isLeaveCooldownActive(now)) {
                startLeavingToSpawn(now);
            }
            return;
        }

        // 5. Ожидание 7с телепорта на спавн (без получения урона от игроков)
        if (phase == BotPhase.LEAVING_WAIT_TP) {
            if (hasTeleported() || detectLocationZone() == LocationZone.SPAWN) {
                onArrivedAtSpawn();
                return;
            }
            if (mc.player.hurtTime > 0 && findNearestEnemy(enemyRadius.getValue() + 12.0) != null) {
                // Урон сбил 7с таймер телепорта — переотправляем после удара
                leaveSentAt = 0L;
            }
            if (!isLeaveCooldownActive(now) && typingCommand == null && (leaveSentAt == 0L || now - leaveSentAt >= SPAWN_TP_WARMUP_RETRY_MS)) {
                sendLeaveCommand(now);
            }
            return;
        }

        // 6. Ожидание на спавне
        if (phase == BotPhase.AT_SPAWN_WAIT) {
            movement.halt();
            return;
        }

        // 7. Открытый контейнер (лут данжа или ЭЧ на спавне)
        if (mc.currentScreen instanceof GenericContainerScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            if (phase == BotPhase.LOOTING) {
                // Страховочное окно на приход BossBar PvP-режима после открытия сундука
                chestCooldownUntil = Math.max(chestCooldownUntil, now + CHEST_CLICK_GRACE_MS);
            }
            if (handler.syncId != lastContainerSyncId) {
                lastContainerSyncId = handler.syncId;
                lastClickedSlot = -1;
                actionTimer.reset();
                // Человеческая задержка реакции на только что открытый сундук (в мс)
                nextDelayMs = Math.round(reactionSpeed.getValue() * (1.15 + random.nextDouble() * 0.45));
                return;
            }
            if (!PveBypass.isMovementCleanForInv()) {
                movement.halt();
                return;
            }
            if (!actionTimer.finished(nextDelayMs)) return;
            int containerSlots = handler.getRows() * 9;

            if (phase == BotPhase.AT_SPAWN_STASH) {
                openedStashChest = true;
                int slot = pickNextChestSlot(handler, containerSlots, handler.slots.size(), true);
                if (slot != -1) {
                    mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                    actionTimer.reset();
                    nextDelayMs = nextLootClickDelayMs(lastClickedSlot, slot, profile);
                    lastClickedSlot = slot;
                    return;
                }
                mc.player.closeHandledScreen();
                lastContainerSyncId = -1;
                lastClickedSlot = -1;
                stashTarget = null;
                actionTimer.reset();
                nextDelayMs = nextHumanDelay(profile) + 160L;
                startReturnFromSpawn(now);
                return;
            }

            int slot = pickNextChestSlot(handler, 0, containerSlots, false);
            if (slot != -1) {
                mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
                actionTimer.reset();
                nextDelayMs = nextLootClickDelayMs(lastClickedSlot, slot, profile);
                lastClickedSlot = slot;
                return;
            }

            if (chestTarget != null) {
                lootedChests.add(chestTarget);
                chestTarget = null;
            }
            mc.player.closeHandledScreen();
            lastContainerSyncId = -1;
            lastClickedSlot = -1;
            actionTimer.reset();
            nextDelayMs = nextHumanDelay(profile) + 150L;
            return;
        }
        lastContainerSyncId = -1;
        lastClickedSlot = -1;

        // 8. Складывание в физический Эндер-сундук на спавне
        if (phase == BotPhase.AT_SPAWN_STASH) {
            if (!hasAnyStashableLoot()) {
                stashTarget = null;
                startReturnFromSpawn(now);
                return;
            }
            if (stashTarget == null || mc.world.getBlockState(stashTarget).getBlock() != Blocks.ENDER_CHEST) {
                stashTarget = findNearestEnderChest(Math.max(Math.round(radius.getValue()), 140));
                if (stashTarget == null) {
                    warnThrottled("Эндер-сундук на спавне не найден, жду...");
                    movement.halt();
                    return;
                }
                List<BlockPos> stands = AStarPathfinder.resolveStandPositions(stashTarget);
                navigateLongRange(stands.isEmpty() ? stashTarget : stands.get(0));
            }
            interactWithBlock(stashTarget, profile, false);
            return;
        }

        // 9. Возврат со спавна по заданной команде
        if (phase == BotPhase.AT_SPAWN_RETURN) {
            if (hasTeleported() || detectLocationZone() == LocationZone.WARDEN_DUNGEON) {
                phase = BotPhase.LOOTING;
                lootedChests.clear();
                ignoredChests.clear();
                chestTarget = null;
                Chat.info("AutoWarden: вернулся в данж, продолжаю лут.");
                return;
            }
            if (typingCommand == null && now - returnSentAt >= SPAWN_TP_WARMUP_RETRY_MS) {
                startReturnFromSpawn(now);
            }
            return;
        }

        // 10. Проверка переполнения инвентаря в данже -> уход на /spawn к Эндер-сундуку
        if ("Сложить в Эндер-сундук".equals(spawnAction.getSelected()) && countFreeSlots() <= 2 && hasAnyStashableLoot()) {
            leaveReason = "полный инвентарь";
            leaveForStashOnly = true;
            chestTarget = null;
            if (isLeaveCooldownActive(now)) {
                phase = BotPhase.COOLDOWN_RETREAT;
                warnThrottled("Инвентарь полон, жду спада КД перед /spawn...");
            } else {
                startLeavingToSpawn(now);
            }
            return;
        }

        // 11. Остановка при реакции на Вардена
        if (!"Игнорировать".equals(wardenReaction.getSelected()) && findNearestWarden() != null) {
            return;
        }

        // 12. Выбор лучшего сундука (сначала уже открытые, затем с минимальным таймером)
        ignoredChests.entrySet().removeIf(e -> e.getValue() <= now);
        if (chestTarget != null && (!isChestBlock(mc.world.getBlockState(chestTarget).getBlock()) || lootedChests.contains(chestTarget))) {
            chestTarget = null;
        }
        if (chestTarget != null && !isChestLockedByTimer(chestTarget) && chestStuckTimer.finished(8000L)) {
            ignoredChests.put(chestTarget, now + 10_000L);
            chestTarget = null;
        }
        if (chestTarget == null) {
            chestTarget = findBestChest(Math.round(radius.getValue()));
            chestStuckTimer.reset();
            if (chestTarget == null) {
                movement.halt();
                return;
            }
            List<BlockPos> stands = AStarPathfinder.resolveStandPositions(chestTarget);
            navigateLongRange(stands.isEmpty() ? chestTarget : stands.get(0));
        }

        // Подход к закрытому сундуку с таймером (ждём 00:00, не кликаем раньше времени)
        if (isChestLockedByTimer(chestTarget)) {
            double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(chestTarget));
            if (distSq > 9.0) {
                movement.tick(2.4);
            } else {
                movement.halt();
            }
            chestStuckTimer.reset();
            return;
        }

        interactWithBlock(chestTarget, profile, true);
    }

    private void startLeavingToSpawn(long now) {
        phase = BotPhase.LEAVING_WAIT_TP;
        tpOriginPos = mc.player.getEntityPos();
        tpOriginWorld = mc.world;
        sendLeaveCommand(now);
        Chat.warn("AutoWarden: ухожу (" + leaveReason + ")...");
    }

    private void sendLeaveCommand(long now) {
        if (mc.player == null || mc.player.networkHandler == null) return;
        String raw = leaveCommand.getText() == null ? "" : leaveCommand.getText().trim();
        String cmd = raw.isEmpty() ? "/spawn" : (raw.startsWith("/") ? raw : "/" + raw);
        leaveSentAt = now;
        queueHumanizedCommand(cmd, () -> leaveSentAt = System.currentTimeMillis());
    }

    private boolean hasTeleported() {
        if (mc.player == null || mc.world == null) return false;
        if (tpOriginWorld != null && mc.world != tpOriginWorld) return true;
        return tpOriginPos != null && mc.player.getEntityPos().squaredDistanceTo(tpOriginPos) > 1600.0;
    }

    private void syncLocationPhase(long now) {
        LocationZone zone = detectLocationZone();
        if (zone == LocationZone.SPAWN && (phase == BotPhase.LOOTING || phase == BotPhase.COOLDOWN_RETREAT)) {
            onArrivedAtSpawn();
        } else if (zone == LocationZone.WARDEN_DUNGEON
                && (phase == BotPhase.AT_SPAWN_STASH || phase == BotPhase.AT_SPAWN_WAIT || phase == BotPhase.AT_SPAWN_RETURN)) {
            phase = BotPhase.LOOTING;
            stashTarget = null;
            Chat.info("AutoWarden: обнаружен данж Вардена, начинаю лут.");
        }
    }

    private LocationZone detectLocationZone() {
        String mode = zoneMode.getSelected();
        if ("Данж Вардена".equals(mode)) {
            cachedZone = LocationZone.WARDEN_DUNGEON;
            return cachedZone;
        }
        if ("Спавн".equals(mode)) {
            cachedZone = LocationZone.SPAWN;
            return cachedZone;
        }
        if (mc.player == null || mc.world == null) return LocationZone.UNKNOWN;
        if (!zoneScanTimer.finished(400L)) {
            return cachedZone;
        }
        zoneScanTimer.reset();

        Scoreboard scoreboard = mc.world.getScoreboard();
        ScoreboardObjective sidebar = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (sidebar != null) {
            String title = sidebar.getDisplayName().getString().toLowerCase(Locale.ROOT);
            if (title.contains("спавн") || title.contains("spawn") || title.contains("лобби") || title.contains("lobby")) {
                cachedZone = LocationZone.SPAWN;
                return cachedZone;
            }
            for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(sidebar)) {
                String line = (entry.name() != null ? entry.name().getString() : entry.owner()).toLowerCase(Locale.ROOT);
                if (line.contains("спавн") || line.contains("spawn") || line.contains("лобби") || line.contains("lobby")) {
                    cachedZone = LocationZone.SPAWN;
                    return cachedZone;
                }
                if (line.contains("варден") || line.contains("warden") || line.contains("древн")) {
                    cachedZone = LocationZone.WARDEN_DUNGEON;
                    return cachedZone;
                }
            }
        }

        if (!mc.world.getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(128), e -> e.isAlive()).isEmpty()) {
            cachedZone = LocationZone.WARDEN_DUNGEON;
            return cachedZone;
        }

        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 32);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 32);
        int minCx = (ox - 110) >> 4;
        int maxCx = (ox + 110) >> 4;
        int minCz = (oz - 110) >> 4;
        int maxCz = (oz + 110) >> 4;
        boolean foundSculk = false;
        boolean foundEnderChest = false;
        boolean foundTimedChest = false;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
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
                    if (!foundSculk && section.hasAny(s -> isWardenDungeonBlock(s.getBlock()))) {
                        foundSculk = true;
                    }
                    if (!foundEnderChest && section.hasAny(s -> s.isOf(Blocks.ENDER_CHEST))) {
                        foundEnderChest = true;
                    }
                    if (!foundTimedChest && !foundSculk && Math.abs(cx - (ox >> 4)) <= 3 && Math.abs(cz - (oz >> 4)) <= 3
                            && section.hasAny(s -> isChestBlock(s.getBlock()))) {
                        int yStart = Math.max(sectionY, minY) - sectionY;
                        int yEnd = Math.min(sectionY + 15, maxY) - sectionY;
                        for (int ly = yStart; ly <= yEnd && !foundTimedChest; ly++) {
                            int wy = sectionY + ly;
                            for (int lx = 0; lx < 16 && !foundTimedChest; lx++) {
                                for (int lz = 0; lz < 16; lz++) {
                                    if (!isChestBlock(section.getBlockState(lx, ly, lz).getBlock())) continue;
                                    if (WardenESP.findTimerSecondsAbove(new BlockPos(baseX + lx, wy, baseZ + lz)) >= 0) {
                                        foundTimedChest = true;
                                        break;
                                    }
                                }
                            }
                        }
                    }
                    if (foundSculk || foundTimedChest) break;
                }
                if (foundSculk || foundTimedChest) break;
            }
            if (foundSculk || foundTimedChest) break;
        }

        if (foundSculk || foundTimedChest) {
            cachedZone = LocationZone.WARDEN_DUNGEON;
        } else if (foundEnderChest) {
            cachedZone = LocationZone.SPAWN;
        } else {
            cachedZone = LocationZone.UNKNOWN;
        }
        return cachedZone;
    }

    private static boolean isWardenDungeonBlock(Block b) {
        return b == Blocks.SCULK
                || b == Blocks.SCULK_VEIN
                || b == Blocks.SCULK_CATALYST
                || b == Blocks.SCULK_SHRIEKER
                || b == Blocks.SCULK_SENSOR
                || b == Blocks.CALIBRATED_SCULK_SENSOR
                || b == Blocks.REINFORCED_DEEPSLATE;
    }

    private void onArrivedAtSpawn() {
        lootedChests.clear();
        ignoredChests.clear();
        chestTarget = null;
        stashTarget = null;
        chestCooldownUntil = 0L;
        typingCommand = null;
        typingOnComplete = null;
        movement.halt();
        if ("Сложить в Эндер-сундук".equals(spawnAction.getSelected())) {
            if (hasAnyStashableLoot()) {
                phase = BotPhase.AT_SPAWN_STASH;
                openedStashChest = false;
                Chat.info("AutoWarden: на спавне, иду к Эндер-сундуку.");
            } else {
                startReturnFromSpawn(System.currentTimeMillis());
            }
        } else {
            phase = BotPhase.AT_SPAWN_WAIT;
            Chat.info("AutoWarden: в безопасности на спавне, жду.");
        }
    }

    private void startReturnFromSpawn(long now) {
        String raw = returnCommand.getText() == null ? "" : returnCommand.getText().trim();
        if (raw.isEmpty() || mc.player == null || mc.player.networkHandler == null) {
            phase = BotPhase.AT_SPAWN_WAIT;
            Chat.info("AutoWarden: сложил лут, остаюсь на спавне.");
            return;
        }
        String cmd = raw.startsWith("/") ? raw.substring(1) : raw;
        if (cmd.isEmpty()) {
            phase = BotPhase.AT_SPAWN_WAIT;
            return;
        }
        phase = BotPhase.AT_SPAWN_RETURN;
        tpOriginPos = mc.player.getEntityPos();
        tpOriginWorld = mc.world;
        returnSentAt = now;
        queueHumanizedCommand("/" + cmd, () -> {
            returnSentAt = System.currentTimeMillis();
            Chat.info("AutoWarden: возвращаюсь командой /" + cmd);
        });
    }

    private void queueHumanizedCommand(String fullCommand, Runnable onComplete) {
        if (fullCommand == null || fullCommand.isBlank() || mc.player == null) return;
        String normalized = fullCommand.startsWith("/") ? fullCommand : "/" + fullCommand;
        if (normalized.equals(typingCommand)) return;
        typingCommand = normalized;
        typingIndex = 0;
        typingOnComplete = onComplete;
        typingTimer.reset();
        nextTypeDelayMs = nextOpenChatDelayMs();
    }

    private boolean tickCommandTyping() {
        if (typingCommand == null) return false;
        if (mc.player == null || mc.player.networkHandler == null) {
            typingCommand = null;
            typingOnComplete = null;
            return false;
        }
        movement.halt();
        if (mc.currentScreen == null) {
            mc.setScreen(new ChatScreen("", false));
            typingTimer.reset();
            nextTypeDelayMs = nextOpenChatDelayMs();
            return true;
        }
        if (!(mc.currentScreen instanceof ChatScreen)) {
            return true;
        }
        if (!typingTimer.finished(nextTypeDelayMs)) {
            return true;
        }
        if (typingIndex < typingCommand.length()) {
            char ch = typingCommand.charAt(typingIndex++);
            mc.currentScreen.charTyped(new CharInput(ch, 0));
            typingTimer.reset();
            nextTypeDelayMs = (typingIndex >= typingCommand.length()) ? nextEnterDelayMs() : nextCharDelayMs();
            return true;
        }
        String toSend = typingCommand.startsWith("/") ? typingCommand.substring(1) : typingCommand;
        Runnable callback = typingOnComplete;
        typingCommand = null;
        typingIndex = 0;
        typingOnComplete = null;
        mc.setScreen(null);
        mc.player.networkHandler.sendChatCommand(toSend);
        if (callback != null) {
            callback.run();
        }
        return true;
    }

    private long nextOpenChatDelayMs() {
        return switch (typeSpeed.getSelected()) {
            case "Медленно" -> 75L + random.nextInt(45);
            case "Быстро" -> 15L + random.nextInt(20);
            default -> 40L + random.nextInt(30);
        };
    }

    private long nextCharDelayMs() {
        return switch (typeSpeed.getSelected()) {
            case "Медленно" -> 80L + random.nextInt(45);
            case "Быстро" -> 14L + random.nextInt(15);
            default -> 38L + random.nextInt(28);
        };
    }

    private long nextEnterDelayMs() {
        return switch (typeSpeed.getSelected()) {
            case "Медленно" -> 60L + random.nextInt(40);
            case "Быстро" -> 12L + random.nextInt(16);
            default -> 30L + random.nextInt(25);
        };
    }

    private void syncCooldownFromBossBar(long now) {
        if (Network.isPvp() || hasCooldownBossBar()) {
            chestCooldownUntil = Math.max(chestCooldownUntil, now + 600L);
        }
    }

    private boolean hasCooldownBossBar() {
        if (mc.inGameHud == null || mc.inGameHud.getBossBarHud() == null) return false;
        for (ClientBossBar bar : mc.inGameHud.getBossBarHud().bossBars.values()) {
            String name = bar.getName().getString().toLowerCase(Locale.ROOT);
            if (name.contains("pvp") || name.contains("пвп") || name.contains("режим боя")
                    || name.contains("сундук") || name.contains("кд")) {
                return true;
            }
        }
        return false;
    }

    private boolean isLeaveCooldownActive(long now) {
        return now < chestCooldownUntil || Network.isPvp() || hasCooldownBossBar();
    }

    private String detectEnemyOrLowHp() {
        if (mc.player.getHealth() + mc.player.getAbsorptionAmount() <= leaveHp.getValue()) {
            return "низкое HP";
        }
        if (ignorePlayers.isValue()) {
            return null;
        }
        double approachRad = enemyRadius.getValue();
        PlayerEntity closeEnemy = findNearestEnemy(approachRad);
        if (closeEnemy != null) {
            return "игрок рядом (" + closeEnemy.getName().getString() + ")";
        }
        if (mc.player.hurtTime > 0 && findNearestEnemy(approachRad + 14.0) != null) {
            return "атака игрока";
        }
        return null;
    }

    private PlayerEntity findNearestEnemy(double maxDist) {
        if (mc.world == null || mc.player == null) return null;
        PlayerEntity best = null;
        double bestSq = maxDist * maxDist;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive() || p.isSpectator()) continue;
            if (FriendUtils.isFriend(p.getName().getString())) continue;
            double dSq = mc.player.squaredDistanceTo(p);
            if (dSq <= bestSq) {
                bestSq = dSq;
                best = p;
            }
        }
        return best;
    }

    private void interactWithBlock(BlockPos pos, PveBypass.Profile profile, boolean dungeonChest) {
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(pos);
        if (spot != null && mc.player.getEyePos().squaredDistanceTo(spot) <= profile.reach * profile.reach) {
            movement.halt();
            if (silent.isValue() && !AngleConnection.INSTANCE.isControlledBy(this)) {
                return;
            }
            Angle needed = MathAngle.calculateAngle(spot);
            Angle server = AngleConnection.INSTANCE.getServerAngle();
            BlockHitResult serverHit = raycastBlock(server, pos, profile.reach);
            Angle active = silent.isValue() ? AngleConnection.INSTANCE.getRotation() : MathAngle.cameraAngle();
            boolean settled = serverHit != null
                    ? raycastBlock(active, pos, profile.reach) != null
                    : (!profile.smoothRotate && CombatLock.isServerRotationSettled(needed, profile.settleDeg));
            if (!settled) {
                return;
            }
            if (actionTimer.finished(nextDelayMs)) {
                actionTimer.reset();
                nextDelayMs = nextHumanDelay(profile) + 120L;
                BlockHitResult hit = serverHit != null
                        ? serverHit
                        : new BlockHitResult(spot, BlockInteractionHelper.resolveFace(pos, spot), pos, false);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
                if (dungeonChest) {
                    // Короткое окно ожидания пакета BossBar PvP-режима сразу после клика
                    chestCooldownUntil = Math.max(chestCooldownUntil, System.currentTimeMillis() + CHEST_CLICK_GRACE_MS);
                }
            }
        } else {
            MoveResult res = movement.tick(Math.max(1.2, profile.reach - 0.8));
            if (res == MoveResult.ARRIVED || res == MoveResult.STUCK || res == MoveResult.UNREACHABLE) {
                if (res == MoveResult.ARRIVED && mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) > profile.reach * profile.reach) {
                    List<BlockPos> stands = AStarPathfinder.resolveStandPositions(pos);
                    if (navigateLongRange(stands.isEmpty() ? pos : stands.get(0))) {
                        return;
                    }
                }
                List<BlockPos> stands = AStarPathfinder.resolveStandPositions(pos);
                if (stands.isEmpty() || !navigateLongRange(stands.get(0))) {
                    movement.halt();
                    if (dungeonChest) {
                        ignoredChests.put(pos, System.currentTimeMillis() + 8_000L);
                        chestTarget = null;
                    }
                }
            }
        }
    }

    private boolean navigateLongRange(BlockPos dest) {
        if (dest == null || mc.player == null || mc.world == null) return false;
        double distSq = mc.player.getBlockPos().getSquaredDistance(dest);
        if (distSq > 484.0) {
            BlockPos mid = findIntermediateStand(dest);
            if (mid != null && movement.navigateTo(mid) && !movement.getPath().isEmpty()) {
                return true;
            }
        }
        if (movement.navigateTo(dest) && !movement.getPath().isEmpty()) {
            return true;
        }
        if (distSq > 100.0) {
            BlockPos mid = findIntermediateStand(dest);
            if (mid != null && movement.navigateTo(mid) && !movement.getPath().isEmpty()) {
                return true;
            }
        }
        movement.halt();
        return false;
    }

    private BlockPos findIntermediateStand(BlockPos dest) {
        Vec3d origin = mc.player.getEntityPos();
        Vec3d diff = Vec3d.ofCenter(dest).subtract(origin);
        double horiz = Math.hypot(diff.x, diff.z);
        if (horiz < 1.0) return null;
        double step = Math.min(18.0, Math.max(8.0, horiz * 0.45));
        int baseX = MathHelper.floor(origin.x + (diff.x / horiz) * step);
        int baseZ = MathHelper.floor(origin.z + (diff.z / horiz) * step);
        int py = mc.player.getBlockPos().getY();
        for (int dy = 0; dy <= 4; dy++) {
            for (int yOff : (dy == 0 ? new int[]{0} : new int[]{dy, -dy})) {
                for (int r = 0; r <= 4; r++) {
                    for (int ox = -r; ox <= r; ox++) {
                        for (int oz = -r; oz <= r; oz++) {
                            if (r > 0 && Math.abs(ox) != r && Math.abs(oz) != r) continue;
                            BlockPos probe = new BlockPos(baseX + ox, py + yOff, baseZ + oz);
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

    private BlockHitResult raycastBlock(Angle angle, BlockPos pos, double reach) {
        if (angle == null || mc.player == null || mc.world == null) return null;
        Vec3d eyes = mc.player.getEyePos();
        Vec3d end = eyes.add(angle.toVector().multiply(reach));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eyes, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
            return hit;
        }
        return null;
    }

    private boolean isChestLockedByTimer(BlockPos pos) {
        return WardenESP.findTimerSecondsAbove(pos) > 0;
    }

    private boolean needsInvisibility() {
        StatusEffectInstance eff = mc.player.getStatusEffect(StatusEffects.INVISIBILITY);
        return eff == null || eff.getDuration() < 120;
    }

    private boolean tryUseInvisibility(PveBypass.Profile profile) {
        if (!actionTimer.finished(profile.minDelayMs)) return false;

        int drinkSlot = findInvisSlot(false);
        if (drinkSlot != -1) {
            if (drinkSlot >= 9) {
                return pullInventorySlotToHotbar(drinkSlot, profile);
            }
            savedSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(drinkSlot);
            drinkingInvis = true;
            mc.options.useKey.setPressed(true);
            actionTimer.reset();
            return true;
        }

        int splashSlot = findInvisSlot(true);
        if (splashSlot != -1) {
            if (splashSlot >= 9) {
                return pullInventorySlotToHotbar(splashSlot, profile);
            }
            pendingSplashInvis = true;
            Angle server = AngleConnection.INSTANCE.getServerAngle();
            Angle active = silent.isValue() ? AngleConnection.INSTANCE.getRotation() : MathAngle.cameraAngle();
            if (server == null || server.getPitch() < 65.0F || active.getPitch() < 65.0F) {
                return true;
            }
            pendingSplashInvis = false;
            int prev = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(splashSlot);
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
            mc.player.getInventory().setSelectedSlot(prev);
            actionTimer.reset();
            nextDelayMs = nextHumanDelay(profile) + 200L;
            return true;
        }

        pendingSplashInvis = false;
        return false;
    }

    private int findInvisSlot(boolean splash) {
        Item target = splash ? Items.SPLASH_POTION : Items.POTION;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isOf(target)) continue;
            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents == null) continue;
            for (StatusEffectInstance inst : contents.getEffects()) {
                if (inst.getEffectType().equals(StatusEffects.INVISIBILITY)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private boolean needsFood() {
        return mc.player.getHungerManager().getFoodLevel() <= 14 || mc.player.getHealth() <= 13.0F;
    }

    private boolean tryEatFood(PveBypass.Profile profile) {
        if (!actionTimer.finished(profile.minDelayMs)) return false;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !stack.contains(DataComponentTypes.FOOD)) continue;
            if (i >= 9) {
                return pullInventorySlotToHotbar(i, profile);
            }
            savedSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(i);
            eatingFood = true;
            mc.options.useKey.setPressed(true);
            actionTimer.reset();
            return true;
        }
        return false;
    }

    private boolean pullInventorySlotToHotbar(int invSlot, PveBypass.Profile profile) {
        if (!PveBypass.isMovementCleanForInv()) {
            movement.halt();
            return true;
        }
        int targetHotbar = findHotbarSwapSlot();
        mc.interactionManager.clickSlot(
                mc.player.playerScreenHandler.syncId,
                invSlot,
                targetHotbar,
                SlotActionType.SWAP,
                mc.player
        );
        actionTimer.reset();
        nextDelayMs = nextHumanDelay(profile);
        return true;
    }

    private int findHotbarSwapSlot() {
        for (int i = 8; i >= 0; i--) {
            if (mc.player.getInventory().getStack(i).isEmpty()) return i;
        }
        return 8;
    }

    private int countFreeSlots() {
        int free = 0;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) free++;
        }
        return free;
    }

    private boolean hasAnyStashableLoot() {
        for (int i = 0; i < 36; i++) {
            if (shouldStash(mc.player.getInventory().getStack(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean shouldStash(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.contains(DataComponentTypes.FOOD)) return false;
        Item item = stack.getItem();
        if (item == Items.POTION || item == Items.SPLASH_POTION || item == Items.TOTEM_OF_UNDYING) return false;
        return shouldTake(stack);
    }

    private boolean shouldTake(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String mode = lootMode.getSelected();
        if ("Всё".equals(mode)) return true;

        boolean rich = isRichLoot(stack);
        if ("Богатый".equals(mode)) return rich;

        boolean medium = rich || isMediumLoot(stack);
        if ("Средний".equals(mode)) return medium;

        // Бедный: забирает также базовые ресурсы и зелья
        return medium || isPoorLoot(stack);
    }

    private static SelectSetting.ItemPreview lootPreviewFor(String option) {
        return switch (option) {
            case "Богатый" -> new SelectSetting.ItemPreview(
                    "Лут · Богатый",
                    "Только топ-дроп: сферы, талисманы, отмычки, элитры, незерит",
                    List.of(
                            new ItemStack(Items.ELYTRA),
                            new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                            new ItemStack(Items.TOTEM_OF_UNDYING),
                            new ItemStack(Items.PLAYER_HEAD),
                            new ItemStack(Items.TRIAL_KEY),
                            new ItemStack(Items.TRIPWIRE_HOOK),
                            new ItemStack(Items.NETHERITE_INGOT),
                            new ItemStack(Items.ANCIENT_DEBRIS),
                            new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
                            new ItemStack(Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE),
                            new ItemStack(Items.TRIDENT),
                            new ItemStack(Items.ECHO_SHARD)
                    )
            );
            case "Средний" -> new SelectSetting.ItemPreview(
                    "Лут · Средний",
                    "Богатый + алмазы, изумруды, гэплы, книги, опыт, пёрлы",
                    List.of(
                            new ItemStack(Items.ELYTRA),
                            new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                            new ItemStack(Items.TOTEM_OF_UNDYING),
                            new ItemStack(Items.PLAYER_HEAD),
                            new ItemStack(Items.TRIAL_KEY),
                            new ItemStack(Items.NETHERITE_INGOT),
                            new ItemStack(Items.GOLDEN_APPLE),
                            new ItemStack(Items.DIAMOND),
                            new ItemStack(Items.EMERALD),
                            new ItemStack(Items.EXPERIENCE_BOTTLE),
                            new ItemStack(Items.ENDER_PEARL),
                            new ItemStack(Items.ENCHANTED_BOOK),
                            new ItemStack(Items.GOLD_INGOT),
                            new ItemStack(Items.GOLDEN_CARROT),
                            new ItemStack(Items.SCULK_CATALYST)
                    )
            );
            case "Бедный" -> new SelectSetting.ItemPreview(
                    "Лут · Бедный",
                    "Средний + железо, аметист, зелья, стрелы, базовые ресы",
                    List.of(
                            new ItemStack(Items.TOTEM_OF_UNDYING),
                            new ItemStack(Items.DIAMOND),
                            new ItemStack(Items.GOLDEN_APPLE),
                            new ItemStack(Items.EXPERIENCE_BOTTLE),
                            new ItemStack(Items.ENCHANTED_BOOK),
                            new ItemStack(Items.IRON_INGOT),
                            new ItemStack(Items.AMETHYST_SHARD),
                            new ItemStack(Items.COAL),
                            new ItemStack(Items.POTION),
                            new ItemStack(Items.SPLASH_POTION),
                            new ItemStack(Items.ARROW),
                            new ItemStack(Items.NAME_TAG)
                    )
            );
            default -> new SelectSetting.ItemPreview(
                    "Лут · Всё",
                    "Забирает абсолютно все предметы из сундука",
                    List.of(
                            new ItemStack(Items.CHEST),
                            new ItemStack(Items.HOPPER),
                            new ItemStack(Items.ELYTRA),
                            new ItemStack(Items.DIAMOND),
                            new ItemStack(Items.IRON_INGOT),
                            new ItemStack(Items.BONE)
                    )
            );
        };
    }

    private boolean isRichLoot(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.ELYTRA
                || item == Items.ENCHANTED_GOLDEN_APPLE
                || item == Items.TOTEM_OF_UNDYING
                || item == Items.NETHERITE_INGOT
                || item == Items.NETHERITE_SCRAP
                || item == Items.ANCIENT_DEBRIS
                || item == Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE
                || item == Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE
                || item == Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE
                || item == Items.TRIDENT
                || item == Items.ECHO_SHARD
                || item == Items.DISC_FRAGMENT_5
                || item == Items.MUSIC_DISC_5
                || item == Items.MUSIC_DISC_OTHERSIDE
                || item == Items.PLAYER_HEAD
                || item == Items.TRIPWIRE_HOOK
                || item == Items.TRIAL_KEY
                || item == Items.OMINOUS_TRIAL_KEY) {
            return true;
        }
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        return name.contains("сфер") || name.contains("талисман") || name.contains("отмыч")
                || name.contains("ключ") || name.contains("рун") || name.contains("артефакт");
    }

    private boolean isMediumLoot(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.GOLDEN_APPLE
                || item == Items.DIAMOND
                || item == Items.DIAMOND_BLOCK
                || item == Items.EMERALD
                || item == Items.EMERALD_BLOCK
                || item == Items.EXPERIENCE_BOTTLE
                || item == Items.ENDER_PEARL
                || item == Items.ENCHANTED_BOOK
                || item == Items.GOLD_INGOT
                || item == Items.GOLD_BLOCK
                || item == Items.GOLDEN_CARROT
                || item == Items.DIAMOND_HORSE_ARMOR
                || item == Items.SCULK_CATALYST
                || stack.hasEnchantments();
    }

    private boolean isPoorLoot(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.IRON_INGOT
                || item == Items.IRON_BLOCK
                || item == Items.AMETHYST_SHARD
                || item == Items.COAL
                || item == Items.BONE
                || item == Items.ARROW
                || item == Items.SPECTRAL_ARROW
                || item == Items.STRING
                || item == Items.GUNPOWDER
                || item == Items.NAME_TAG
                || item == Items.SADDLE
                || item == Items.LEAD
                || item == Items.POTION
                || item == Items.SPLASH_POTION;
    }

    private BlockPos findBestChest(int rad) {
        LocationZone zone = detectLocationZone();
        if (zone == LocationZone.SPAWN) {
            return null;
        }
        boolean requireTimer = zone != LocationZone.WARDEN_DUNGEON;
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 28);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 28);
        int radSq = rad * rad;
        int chunkRad = (rad + 15) >> 4;
        int centerCx = ox >> 4;
        int centerCz = oz >> 4;

        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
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
                                if (lootedChests.contains(mutable) || ignoredChests.containsKey(mutable)) continue;
                                int timerSecs = WardenESP.findTimerSecondsAbove(mutable);
                                if (requireTimer && timerSecs < 0) continue;
                                double dist = Math.sqrt(origin.getSquaredDistance(mutable));
                                // Открытые сундуки всегда в приоритете; среди закрытых берём с меньшим таймером
                                double score = (timerSecs > 0 ? 10_000.0 + timerSecs * 25.0 : 0.0) + dist;
                                if (score < bestScore) {
                                    bestScore = score;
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

    private BlockPos findNearestEnderChest(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 24);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 24);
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
                    if (!section.hasAny(state -> state.isOf(Blocks.ENDER_CHEST))) continue;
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
                                if (!section.getBlockState(lx, ly, lz).isOf(Blocks.ENDER_CHEST)) continue;
                                mutable.set(wx, wy, wz);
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
        return b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST;
    }

    private WardenEntity findNearestWarden() {
        if ("Игнорировать".equals(wardenReaction.getSelected()) || mc.world == null || mc.player == null) {
            return null;
        }
        if (cachedWardenAge != mc.player.age) {
            cachedWardenAge = mc.player.age;
            double safe = wardenSafeDist.getValue();
            List<WardenEntity> list = mc.world.getEntitiesByClass(
                    WardenEntity.class,
                    mc.player.getBoundingBox().expand(safe),
                    e -> e.isAlive()
            );
            cachedNearWarden = list.isEmpty() ? null : list.get(0);
        }
        return cachedNearWarden;
    }

    private boolean isSculkOrWardenNear() {
        if (findNearestWarden() != null) return true;
        if (!sculkScanTimer.finished(250L)) {
            return cachedSculkNear;
        }
        sculkScanTimer.reset();
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 4);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 4);
        int minCx = (ox - 8) >> 4;
        int maxCx = (ox + 8) >> 4;
        int minCz = (oz - 8) >> 4;
        int maxCz = (oz + 8) >> 4;
        boolean found = false;
        outer:
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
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
                    if (!section.hasAny(s -> isSculkTrigger(s.getBlock()))) continue;
                    int yStart = Math.max(sectionY, minY) - sectionY;
                    int yEnd = Math.min(sectionY + 15, maxY) - sectionY;
                    for (int ly = yStart; ly <= yEnd; ly++) {
                        for (int lx = 0; lx < 16; lx++) {
                            int wx = baseX + lx;
                            if (Math.abs(wx - ox) > 8) continue;
                            for (int lz = 0; lz < 16; lz++) {
                                int wz = baseZ + lz;
                                if (Math.abs(wz - oz) > 8) continue;
                                if (isSculkTrigger(section.getBlockState(lx, ly, lz).getBlock())) {
                                    found = true;
                                    break outer;
                                }
                            }
                        }
                    }
                }
            }
        }
        cachedSculkNear = found;
        return found;
    }

    private static boolean isSculkTrigger(Block b) {
        return b == Blocks.SCULK_SHRIEKER || b == Blocks.SCULK_SENSOR || b == Blocks.CALIBRATED_SCULK_SENSOR;
    }

    private int pickNextChestSlot(GenericContainerScreenHandler handler, int start, int end, boolean stash) {
        int bestSlot = -1;
        double bestScore = Double.MAX_VALUE;
        for (int i = start; i < end; i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (stack.isEmpty()) continue;
            if (stash ? !shouldStash(stack) : !shouldTake(stack)) continue;

            double score;
            if (lastClickedSlot < 0) {
                // Первый клик не всегда по самому 0-му слоту: приоритет ценным предметам + небольшой разброс
                score = (!stash && isRichLoot(stack) ? -6.0 : 0.0) + random.nextDouble() * 5.0;
            } else {
                int prevCol = lastClickedSlot % 9;
                int prevRow = lastClickedSlot / 9;
                int col = i % 9;
                int row = i / 9;
                double dist = Math.hypot(col - prevCol, row - prevRow);
                score = dist + random.nextDouble() * 1.4;
            }
            if (score < bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private long nextLootClickDelayMs(int fromSlot, int toSlot, PveBypass.Profile profile) {
        double dist = 1.5;
        if (fromSlot >= 0 && toSlot >= 0) {
            dist = Math.hypot((toSlot % 9) - (fromSlot % 9), (toSlot / 9) - (fromSlot / 9));
        }
        double gauss = MathHelper.clamp(0.5 + random.nextGaussian() * 0.22, 0.0, 1.0);
        long base = Math.max(45L, Math.round(reactionSpeed.getValue())) + Math.round((gauss - 0.5) * 60.0);
        long travel = Math.round(dist * (12.0 + random.nextDouble() * 8.0));
        long microPause = random.nextInt(10) == 0 ? 75L + random.nextInt(85) : 0L;
        return Math.max(45L, base + travel + microPause);
    }

    private long nextHumanDelay(PveBypass.Profile profile) {
        return profile.nextDelayMs() + random.nextInt(35);
    }

    private void warnThrottled(String msg) {
        if (notifyTimer.finished(4000L)) {
            notifyTimer.reset();
            Chat.warn("AutoWarden: " + msg);
        }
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
        BlockPos t = (phase == BotPhase.AT_SPAWN_STASH) ? stashTarget : chestTarget;
        if (t != null) {
            int color = (phase == BotPhase.AT_SPAWN_STASH)
                    ? ColorUtil.getColor(190, 110, 255, 230)
                    : ColorUtil.getColor(0, 230, 210, 230);
            Render3D.drawBox(new Box(t), color, 2.0F, true, true, false);
        }
    }
}
