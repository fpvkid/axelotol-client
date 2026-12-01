package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.InputEvent;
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
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.autobrew.AStarPathfinder;
import axelotol.util.autobrew.BlockInteractionHelper;
import axelotol.util.autobrew.BotMovementController;
import axelotol.util.render.Render3D;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@FunctionRegister(name = "AutoWarden", category = ModuleCategory.PVE, description = "Фулл бот под данж Вардена на FunTime: инвиз, авто-еда, авто-лив, лут по таймеру и складывание")
public class AutoWarden extends ModuleStructure {

    private static final Pattern TIMER_PATTERN = Pattern.compile("(\\d{1,2}):(\\d{2})");

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final BooleanSetting silent = new BooleanSetting("Сайлент", "Серверная наводка без поворота камеры")
            .setValue(true);

    public final SelectSetting lootMode = new SelectSetting("Лут", "Что забирать из сундуков")
            .value("Ценное", "Всё подряд")
            .selected("Ценное");

    public final BooleanSetting autoInvis = new BooleanSetting("Авто-инвиз", "Пить или кидать зелье невидимости, если заканчивается")
            .setValue(true);

    public final BooleanSetting autoEat = new BooleanSetting("Авто-еда", "Автоматически есть при низком голоде или HP")
            .setValue(true);

    public final BooleanSetting autoLeave = new BooleanSetting("Авто-лив", "Уходить при появлении врага или критическом HP")
            .setValue(true);

    public final SelectSetting leaveAction = new SelectSetting("Режим лива", "Как уходить при опасности")
            .value("/spawn", "/hub", "Disconnect")
            .selected("/spawn");

    public final SliderSettings enemyRadius = new SliderSettings("Радиус врагов", "Дистанция обнаружения чужих игроков")
            .range(12, 48)
            .setValue(24);

    public final SliderSettings leaveHp = new SliderSettings("Мин. HP", "Порог HP для авто-лива")
            .range(4, 14)
            .setValue(7);

    public final SelectSetting stashMode = new SelectSetting("Складывание", "Куда складывать лут при заполнении инвентаря")
            .value("Выключено", "Эндер-сундук / Шалкер", "Команда /ec")
            .selected("Эндер-сундук / Шалкер");

    public final SliderSettings radius = new SliderSettings("Радиус сундуков", "Дистанция поиска сундуков")
            .range(8, 64)
            .setValue(44);

    public final BooleanSetting autoSneak = new BooleanSetting("Авто-шифт", "Прижимать Shift рядом со скалком и Варденом")
            .setValue(true);

    public final SliderSettings wardenSafeDist = new SliderSettings("Дистанция Вардена", "Останавливаться, если Варден ближе")
            .range(4, 24)
            .setValue(11);

    public final BooleanSetting highlight = new BooleanSetting("Подсветка", "Подсвечивать целевой сундук")
            .setValue(true);

    private final BotMovementController movement = new BotMovementController();
    private final Set<BlockPos> lootedChests = new HashSet<>();
    private final java.util.Map<BlockPos, Long> ignoredChests = new java.util.HashMap<>();
    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch repathTimer = new StopWatch();
    private final StopWatch chestStuckTimer = new StopWatch();
    private final StopWatch leaveCooldown = new StopWatch();

    private BlockPos chestTarget;
    private BlockPos stashTarget;
    private boolean stashing;
    private boolean drinkingInvis;
    private boolean pendingSplashInvis;
    private boolean eatingFood;
    private int savedSlot = -1;
    private long nextDelayMs = 140L;
    private final PveBypass.CameraState cameraState = new PveBypass.CameraState();
    private Vec3d aimPoint;
    private PveBypass.AimHint aimHint = PveBypass.AimHint.TRACK;

    public AutoWarden() {
        super();
        settings(bypass, silent, lootMode, autoInvis, autoEat, autoLeave, leaveAction, enemyRadius, leaveHp,
                stashMode, radius, autoSneak, wardenSafeDist, highlight);
    }

    public static AutoWarden getInstance() {
        return Instance.get(AutoWarden.class);
    }

    @Override
    public void activate() {
        lootedChests.clear();
        ignoredChests.clear();
        chestTarget = null;
        stashTarget = null;
        stashing = false;
        drinkingInvis = false;
        pendingSplashInvis = false;
        eatingFood = false;
        savedSlot = -1;
        aimPoint = null;
        cameraState.reset();
    }

    @Override
    public void deactivate() {
        movement.halt();
        chestTarget = null;
        stashTarget = null;
        stashing = false;
        pendingSplashInvis = false;
        aimPoint = null;
        cameraState.reset();
        releaseUseKey();
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        lootedChests.clear();
        ignoredChests.clear();
        chestTarget = null;
        stashTarget = null;
        stashing = false;
        pendingSplashInvis = false;
        aimPoint = null;
        cameraState.reset();
        releaseUseKey();
        if (AngleConnection.INSTANCE.isControlledBy(this)) {
            AngleConnection.INSTANCE.release(this);
        }
    }

    private void releaseUseKey() {
        if (drinkingInvis || eatingFood) {
            mc.options.useKey.setPressed(false);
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

        boolean danger = isSculkOrWardenNear();
        if (isWardenTooClose()) {
            movement.halt();
            if (autoSneak.isValue()) {
                event.setInput(new PlayerInput(false, false, false, false, false, true, false));
            }
            return;
        }

        BlockPos walkTarget = stashing ? stashTarget : chestTarget;
        if (walkTarget != null) {
            PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(walkTarget);
            if (spot == null || mc.player.getEyePos().squaredDistanceTo(spot) > profile.reach * profile.reach) {
                PveBypass.applyMovementOrWalk(movement, walkTarget, profile, event);
            }
        }

        if (autoSneak.isValue() && danger) {
            PlayerInput cur = event.getInput();
            event.setInput(new PlayerInput(cur.forward(), cur.backward(), cur.left(), cur.right(), cur.jump(), true, false));
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof GenericContainerScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (pendingSplashInvis) {
            aimPoint = mc.player.getEntityPos().add(0, -1.5, 0);
            aimHint = PveBypass.AimHint.PRECISION;
            if (silent.isValue()) {
                PveBypass.rotateTo(aimPoint, "splash", PveBypass.AimHint.PRECISION, profile, this);
            } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }

        BlockPos target = stashing ? stashTarget : chestTarget;
        if (target == null) {
            aimPoint = null;
            if (silent.isValue()) {
                PveBypass.holdSilent(this, profile);
            } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
            return;
        }
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(target);
        if (spot != null && mc.player.getEyePos().squaredDistanceTo(spot) <= profile.reach * profile.reach) {
            aimPoint = spot;
            aimHint = PveBypass.AimHint.PRECISION;
            if (silent.isValue()) {
                PveBypass.rotateTo(spot, target, PveBypass.AimHint.PRECISION, profile, this);
            } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
        } else {
            Vec3d walkLook = PveBypass.getWalkLookPoint(movement, target);
            aimPoint = walkLook;
            aimHint = PveBypass.AimHint.TRACK;
            if (silent.isValue()) {
                if (walkLook != null) {
                    PveBypass.rotateTo(walkLook, "walk", PveBypass.AimHint.TRACK, profile, this);
                } else {
                    PveBypass.holdSilent(this, profile);
                }
            } else if (AngleConnection.INSTANCE.isControlledBy(this)) {
                AngleConnection.INSTANCE.release(this);
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        // 0. Авто-лив при опасности (враг или низкое HP)
        if (autoLeave.isValue() && checkAutoLeave()) {
            return;
        }

        // 1. Завершение активного питья/еды
        if (drinkingInvis || eatingFood) {
            if (!mc.player.isUsingItem() && actionTimer.finished(250L)) {
                releaseUseKey();
            } else {
                mc.options.useKey.setPressed(true);
                return;
            }
        }

        // 2. Авто-инвиз (если нет эффекта или осталось < 5 сек)
        if (autoInvis.isValue() && needsInvisibility() && mc.currentScreen == null) {
            if (tryUseInvisibility(profile)) {
                return;
            }
        }

        // 3. Авто-еда (голод <= 14 или HP <= 13)
        if (autoEat.isValue() && needsFood() && mc.currentScreen == null) {
            if (tryEatFood(profile)) {
                return;
            }
        }

        // 4. Работа с открытым контейнером (лут или складывание)
        if (mc.currentScreen instanceof GenericContainerScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler) {
            if (!actionTimer.finished(nextDelayMs)) return;
            int containerSlots = handler.getRows() * 9;

            if (stashing) {
                for (int i = containerSlots; i < handler.slots.size(); i++) {
                    ItemStack stack = handler.getSlot(i).getStack();
                    if (stack.isEmpty() || !shouldStash(stack)) continue;
                    mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                    actionTimer.reset();
                    nextDelayMs = profile.nextDelayMs();
                    return;
                }
                stashing = false;
                stashTarget = null;
                mc.player.closeHandledScreen();
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs() + 100L;
                return;
            }

            for (int i = 0; i < containerSlots; i++) {
                ItemStack stack = handler.getSlot(i).getStack();
                if (stack.isEmpty() || !shouldTake(stack)) continue;
                mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs();
                return;
            }
            if (chestTarget != null) {
                lootedChests.add(chestTarget);
                chestTarget = null;
            }
            mc.player.closeHandledScreen();
            actionTimer.reset();
            nextDelayMs = profile.nextDelayMs() + 90L;
            return;
        }

        // 5. Проверка переполнения инвентаря -> складывание
        if (!"Выключено".equals(stashMode.getSelected()) && countFreeSlots() <= 3) {
            if ("Команда /ec".equals(stashMode.getSelected())) {
                if (actionTimer.finished(600L) && mc.player.networkHandler != null) {
                    stashing = true;
                    mc.player.networkHandler.sendChatCommand("ec");
                    actionTimer.reset();
                    nextDelayMs = 450L;
                }
                return;
            }
            stashTarget = findNearestStashContainer(Math.round(radius.getValue()));
            if (stashTarget != null) {
                stashing = true;
                interactWithBlock(stashTarget, profile);
                return;
            }
        }
        stashing = false;

        if (isWardenTooClose()) {
            movement.halt();
            return;
        }

        // 6. Поиск ближайшего сундука и проверка таймера над ним
        long now = System.currentTimeMillis();
        ignoredChests.entrySet().removeIf(e -> e.getValue() <= now);
        if (chestTarget != null && (!isChestBlock(mc.world.getBlockState(chestTarget).getBlock()) || lootedChests.contains(chestTarget))) {
            chestTarget = null;
        }
        if (chestTarget != null && !isChestLockedByTimer(chestTarget) && chestStuckTimer.finished(7000L)) {
            ignoredChests.put(chestTarget, now + 10_000L);
            chestTarget = null;
        }
        if (chestTarget == null || repathTimer.finished(1200L)) {
            repathTimer.reset();
            chestTarget = findNearestChest(Math.round(radius.getValue()));
            chestStuckTimer.reset();
            if (chestTarget == null) {
                movement.halt();
                return;
            }
            List<BlockPos> stands = AStarPathfinder.resolveStandPositions(chestTarget);
            movement.navigateTo(stands.isEmpty() ? chestTarget : stands.get(0));
        }

        // Если над сундуком висит таймер (ещё закрыт) — подходим, но не открываем раньше времени!
        if (isChestLockedByTimer(chestTarget)) {
            double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(chestTarget));
            if (distSq > 9.0) {
                movement.tick(2.5);
            } else {
                movement.halt();
            }
            return;
        }

        interactWithBlock(chestTarget, profile);
    }

    private BlockHitResult raycastChest(Angle angle, BlockPos pos, double reach) {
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

    private void interactWithBlock(BlockPos pos, PveBypass.Profile profile) {
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(pos);
        if (spot != null && mc.player.getEyePos().squaredDistanceTo(spot) <= profile.reach * profile.reach) {
            movement.halt();
            if (silent.isValue() && !AngleConnection.INSTANCE.isControlledBy(this)) {
                return;
            }
            Angle needed = MathAngle.calculateAngle(spot);
            Angle server = AngleConnection.INSTANCE.getServerAngle();
            BlockHitResult serverHit = raycastChest(server, pos, profile.reach);
            Angle active = silent.isValue() ? AngleConnection.INSTANCE.getRotation() : MathAngle.cameraAngle();
            boolean settled = serverHit != null
                    ? raycastChest(active, pos, profile.reach) != null
                    : (!profile.smoothRotate && CombatLock.isServerRotationSettled(needed, profile.settleDeg));
            if (!settled) {
                return;
            }
            if (actionTimer.finished(nextDelayMs)) {
                actionTimer.reset();
                nextDelayMs = profile.nextDelayMs() + 120L;
                BlockHitResult hit = serverHit != null
                        ? serverHit
                        : new BlockHitResult(spot, BlockInteractionHelper.resolveFace(pos, spot), pos, false);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        } else {
            movement.tick(profile.reach - 0.6);
        }
    }

    private boolean isChestLockedByTimer(BlockPos pos) {
        String timer = WardenESP.findTimerAbove(pos);
        if (timer == null) return false;
        String lower = timer.toLowerCase();
        if (lower.contains("открыт") || lower.contains("готов") || lower.contains("00:00")) {
            return false;
        }
        Matcher m = TIMER_PATTERN.matcher(timer);
        if (m.find()) {
            int mins = Integer.parseInt(m.group(1));
            int secs = Integer.parseInt(m.group(2));
            return (mins * 60 + secs) > 0;
        }
        return lower.contains("сек") || lower.contains("закрыт");
    }

    private boolean checkAutoLeave() {
        if (!leaveCooldown.finished(3000L)) return false;
        boolean lowHp = mc.player.getHealth() + mc.player.getAbsorptionAmount() <= leaveHp.getValue();
        boolean enemyNear = false;
        double eRad = enemyRadius.getValue();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive() || p.isSpectator()) continue;
            if (FriendUtils.isFriend(p.getName().getString())) continue;
            if (mc.player.distanceTo(p) <= eRad) {
                enemyNear = true;
                break;
            }
        }
        if (!lowHp && !enemyNear) return false;

        leaveCooldown.reset();
        String reason = enemyNear ? "рядом игрок" : "низкое HP";
        Chat.warn("AutoWarden: авто-лив (" + reason + ")!");
        switch (leaveAction.getSelected()) {
            case "/hub" -> {
                if (mc.player.networkHandler != null) mc.player.networkHandler.sendChatCommand("hub");
            }
            case "Disconnect" -> {
                if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getConnection() != null) {
                    mc.getNetworkHandler().getConnection().disconnect(Text.of("AutoWarden: " + reason));
                }
            }
            default -> {
                if (mc.player.networkHandler != null) mc.player.networkHandler.sendChatCommand("spawn");
            }
        }
        setState(false);
        return true;
    }

    private boolean needsInvisibility() {
        StatusEffectInstance eff = mc.player.getStatusEffect(StatusEffects.INVISIBILITY);
        return eff == null || eff.getDuration() < 100;
    }

    private boolean tryUseInvisibility(PveBypass.Profile profile) {
        if (!actionTimer.finished(profile.minDelayMs)) return false;
        int splashSlot = findInvisSlot(true);
        if (splashSlot != -1) {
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
            nextDelayMs = profile.nextDelayMs() + 200L;
            return true;
        }
        pendingSplashInvis = false;
        int drinkSlot = findInvisSlot(false);
        if (drinkSlot != -1) {
            savedSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(drinkSlot);
            drinkingInvis = true;
            mc.options.useKey.setPressed(true);
            actionTimer.reset();
            return true;
        }
        return false;
    }

    private int findInvisSlot(boolean splash) {
        Item target = splash ? Items.SPLASH_POTION : Items.POTION;
        for (int i = 0; i < 9; i++) {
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
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !stack.contains(DataComponentTypes.FOOD)) continue;
            savedSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(i);
            eatingFood = true;
            mc.options.useKey.setPressed(true);
            actionTimer.reset();
            return true;
        }
        return false;
    }

    private int countFreeSlots() {
        int free = 0;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) free++;
        }
        return free;
    }

    private boolean shouldStash(ItemStack stack) {
        if (stack.contains(DataComponentTypes.FOOD)) return false;
        Item item = stack.getItem();
        if (item == Items.POTION || item == Items.SPLASH_POTION || item == Items.TOTEM_OF_UNDYING) return false;
        return shouldTake(stack);
    }

    private boolean shouldTake(ItemStack stack) {
        if ("Всё подряд".equals(lootMode.getSelected())) return true;
        Item item = stack.getItem();
        return item == Items.ELYTRA
                || item == Items.ENCHANTED_GOLDEN_APPLE
                || item == Items.GOLDEN_APPLE
                || item == Items.TOTEM_OF_UNDYING
                || item == Items.NETHERITE_INGOT
                || item == Items.NETHERITE_SCRAP
                || item == Items.ANCIENT_DEBRIS
                || item == Items.DIAMOND
                || item == Items.EMERALD
                || item == Items.EXPERIENCE_BOTTLE
                || item == Items.ENDER_PEARL
                || item == Items.ECHO_SHARD
                || item == Items.DISC_FRAGMENT_5
                || item == Items.ENCHANTED_BOOK
                || item == Items.TRIDENT
                || stack.hasEnchantments();
    }

    private BlockPos findNearestChest(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 12);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 12);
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
                                if (lootedChests.contains(mutable) || ignoredChests.containsKey(mutable)) continue;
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

    private BlockPos findNearestStashContainer(int rad) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -6; dy <= 6; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    Block b = mc.world.getBlockState(pos).getBlock();
                    if (b != Blocks.ENDER_CHEST && !b.getTranslationKey().contains("shulker_box")) continue;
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

    private boolean isWardenTooClose() {
        double safe = wardenSafeDist.getValue();
        return !mc.world.getEntitiesByClass(
                WardenEntity.class,
                mc.player.getBoundingBox().expand(safe),
                e -> e.isAlive()
        ).isEmpty();
    }

    private boolean isSculkOrWardenNear() {
        if (isWardenTooClose()) return true;
        BlockPos origin = mc.player.getBlockPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    Block b = mc.world.getBlockState(origin.add(dx, dy, dz)).getBlock();
                    if (b == Blocks.SCULK_SHRIEKER || b == Blocks.SCULK_SENSOR || b == Blocks.CALIBRATED_SCULK_SENSOR) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!silent.isValue() && aimPoint != null) {
            PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
            PveBypass.rotateCameraFrame(aimPoint, cameraState, aimHint, profile);
        } else {
            cameraState.reset();
        }
        if (!highlight.isValue()) return;
        BlockPos t = stashing ? stashTarget : chestTarget;
        if (t != null) {
            int color = stashing ? ColorUtil.getColor(190, 110, 255, 230) : ColorUtil.getColor(0, 230, 210, 230);
            Render3D.drawBox(new Box(t), color, 2.0F, true, true, false);
        }
    }
}
