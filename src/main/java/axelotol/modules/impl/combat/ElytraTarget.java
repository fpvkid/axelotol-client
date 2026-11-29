package axelotol.modules.impl.combat;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.FlightPath;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.*;
import axelotol.util.Instance;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.sounds.SoundManager;
import axelotol.util.string.PlayerInteractionHelper;

@FunctionRegister(name = "ElytraTarget", category = ModuleCategory.COMBAT, description = "Перехват цели на элитрах с синхронизацией наводки, ударов и фейерверков")
public class ElytraTarget extends ModuleStructure {
    public final SliderSettings elytraFindRange = new SliderSettings("Дистанция наводки", "Дальность захвата цели KillAura в полёте")
            .range(6, 64).setValue(32);
    public final SliderSettings elytraForward = new SliderSettings("Значение перегона", "Максимальное упреждение погони в тиках")
            .range(0, 6).setValue(3);
    public final BooleanSetting aimAssist = new BooleanSetting("Аим Ассист", "Согласовать направление полёта с целью KillAura").setValue(true);
    public final SelectSetting rotationMode = new SelectSetting("Режим ротаций", "Управление камерой при наведении")
            .value("Silent", "Legit").alias("Packet", "Silent").selected("Silent");
    public final BooleanSetting leadPrediction = new BooleanSetting("Упреждение движения", "Рассчитывать точку перехвата по скорости и повороту цели").setValue(true);
    private final SliderSettings turnSpeed = new SliderSettings("Скорость поворота", "Максимальный поворот за тик")
            .range(20, 120).setValue(75);
    private final BooleanSetting steadyAim = new BooleanSetting("Стабилизация удара", "Переходить на реальный хитбокс перед сближением").setValue(true);
    private final SliderSettings approach = new SliderSettings("Запас сближения", "Заранее прекращать перегон и буст рядом с целью")
            .range(0, 4).setValue(1.5f);
    public final BooleanSetting autoFireworkBoost = new BooleanSetting("Авто-фейерверк", "Ускоряться при погоне, когда цель впереди").setValue(true);
    public final SelectSetting fireworkSwapMode = new SelectSetting("Режим фейерверка", "Источник и способ переключения фейерверка")
            .value("Packet", "Legit", "Offhand").selected("Packet").visible(autoFireworkBoost::isValue);
    public final SliderSettings fireworkDelay = new SliderSettings("Задержка фейерверка", "Минимальный интервал запуска в миллисекундах")
            .range(300, 3000).setValue(1000).visible(autoFireworkBoost::isValue);
    private final BindSetting forward = new BindSetting("Кнопка перегона", "Включить или выключить дополнительное упреждение");
    public static boolean shouldElytraTarget = true;
    private final FlightPath path = new FlightPath();
    private LivingEntity target;
    private ClientPlayerEntity player;
    private Vec3d point;
    private int tick = -1, boostTick = -1, restoreTick = -1, restoreSlot = -1, rocketSlot = -1;
    private long boostAt;
    private boolean close;
    private volatile boolean corrected;
    private final RotateConstructor rotation = new RotateConstructor("Elytra") {
        @Override
        public Angle limitAngleChange(Angle current, Angle target, Vec3d vec, Entity entity) {
            Angle delta = MathAngle.calculateDelta(current, target);
            float yaw = delta.getYaw();
            float pitch = delta.getPitch();
            float length = (float) Math.hypot(yaw, pitch);
            float cap = turnSpeed.getValue();
            float scale = length > cap ? cap / length : 1;
            return new Angle(current.getYaw() + yaw * scale, MathHelper.clamp(current.getPitch() + pitch * scale, -90, 90));
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };

    public ElytraTarget() {
        settings(new GroupSetting("Наведение и Аим", "Захват и перехват цели").setValue(true)
                        .settings(elytraFindRange, aimAssist, rotationMode, turnSpeed, leadPrediction, elytraForward, steadyAim, approach, forward),
                new GroupSetting("Бусты и Фейерверк", "Ускорение с приоритетом атаки").setValue(true)
                        .settings(autoFireworkBoost, fireworkSwapMode, fireworkDelay));
    }

    public static ElytraTarget getInstance() {
        return Instance.get(ElytraTarget.class);
    }

    public boolean active() {
        return isState() && aimAssist.isValue() && mc.player != null && mc.player.isGliding();
    }

    public boolean legitRotation() {
        return active() && rotationMode.isSelected("Legit");
    }

    public RotateConstructor rotation() {
        return rotation;
    }

    public Vec3d aim(LivingEntity entity, Vec3d eye, float reach) {
        update(entity, eye, reach);
        return point == null ? FlightPath.point(entity.getBoundingBox(), eye) : point;
    }

    private void update(LivingEntity entity, Vec3d eye, float reach) {
        if (target != entity || player != mc.player) {
            clear();
            target = entity;
            player = mc.player;
        }
        if (tick == player.age) return;
        tick = player.age;
        path.update(entity.getEntityPos(), tick);
        Vec3d center = entity.getBoundingBox().getCenter();
        Vec3d currentEye = player.getEyePos();
        double distance = currentEye.distanceTo(FlightPath.point(entity.getBoundingBox(), currentEye));
        double relative = player.getVelocity().subtract(path.velocity()).length();
        close = distance <= reach + approach.getValue() + Math.min(2, relative);
        if (distance <= reach || close && steadyAim.isValue() || !leadPrediction.isValue() || !shouldElytraTarget) {
            Vec3d nearest = FlightPath.point(entity.getBoundingBox(), eye);
            point = eye.distanceTo(center) <= reach - 0.20 ? nearest.lerp(center, 0.45) : nearest;
            return;
        }
        Vec3d lead = path.lead(center.subtract(eye), player.getVelocity().length(), elytraForward.getValue());
        Vec3d next = center.add(lead);
        var trace = mc.world.raycast(new RaycastContext(center, next, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, player));
        point = trace.getType() == HitResult.Type.MISS ? next : trace.getPos().lerp(center, 0.15);
    }

    public void afterMove() {
        kkkkk aura = kkkkk.getInstance();
        if (!active() || aura == null || !aura.isState() || kkkkk.target == null) return;
        LivingEntity entity = kkkkk.target;
        if (entity != target || player != mc.player || !entity.isAlive() || entity.isRemoved()
                || mc.world.getEntityById(entity.getId()) != entity) return;
        if (legitRotation() && AngleConnection.INSTANCE.isControlledBy(aura)) {
            Angle angle = AngleConnection.INSTANCE.getOutgoingAngle();
            mc.player.setYaw(angle.getYaw());
            mc.player.setPitch(angle.getPitch());
        }
        if (!autoFireworkBoost.isValue() || close || point == null || restoreSlot >= 0) return;
        Vec3d eye = mc.player.getEyePos();
        if (eye.distanceTo(FlightPath.point(entity.getBoundingBox(), eye)) <= aura.effectiveReach() + approach.getValue()) return;
        if (mc.player.age < boostTick || System.nanoTime() < boostAt || !mc.player.isAlive() || mc.currentScreen != null) return;
        if (CombatLock.isEating() || CombatLock.isUtilityBusy() || CombatLock.isTotemDanger()
                || CombatLock.isInteractionBlocked() || CombatLock.hasPendingSlotRestore()
                || CombatLock.isActionLocked() || !AngleConnection.INSTANCE.isControlledBy(aura)) return;
        Vec3d delta = point.subtract(mc.player.getEyePos());
        if (delta.lengthSquared() < 1 || AngleConnection.INSTANCE.getOutgoingAngle().toVector().dotProduct(delta.normalize()) < 0.85) return;
        var trace = mc.world.raycast(new RaycastContext(mc.player.getEyePos(),
                mc.player.getEyePos().add(delta.normalize().multiply(Math.min(6, delta.length()))),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (trace.getType() != HitResult.Type.MISS) return;
        boost();
    }

    private void boost() {
        Hand hand = mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET) ? Hand.OFF_HAND : Hand.MAIN_HAND;
        if (fireworkSwapMode.isSelected("Offhand") && hand != Hand.OFF_HAND) return;
        int slot = hand == Hand.MAIN_HAND ? InventoryUtils.findHotbarItem(Items.FIREWORK_ROCKET) : -1;
        if (hand == Hand.MAIN_HAND && slot < 0) return;
        ItemStack stack = hand == Hand.OFF_HAND ? mc.player.getOffHandStack() : mc.player.getInventory().getStack(slot);
        if (mc.player.getItemCooldownManager().isCoolingDown(stack) || !CombatLock.tryLockAction(this)) return;
        int previous = mc.player.getInventory().getSelectedSlot();
        if (slot >= 0 && slot != previous) {
            if (fireworkSwapMode.isSelected("Legit")) {
                restoreSlot = previous;
                rocketSlot = slot;
                restoreTick = mc.player.age;
                CombatLock.setPendingRestoreSlot(previous);
                mc.player.getInventory().setSelectedSlot(slot);
            }
            PlayerInteractionHelper.silentSlot(slot);
        }
        try {
            PlayerInteractionHelper.interactItem(hand, AngleConnection.INSTANCE.getOutgoingAngle());
        } finally {
            if (slot >= 0 && restoreSlot < 0) PlayerInteractionHelper.silentSlot(previous);
        }
        var fireworks = stack.get(DataComponentTypes.FIREWORKS);
        int duration = fireworks == null ? 1 : fireworks.flightDuration();
        boostTick = mc.player.age + 10 * (1 + duration) + 12;
        boostAt = System.nanoTime() + (long) (fireworkDelay.getValue() * 1_000_000);
    }

    private void restore() {
        if (restoreSlot >= 0 && player == mc.player && mc.player != null) {
            if (mc.player.getInventory().getSelectedSlot() == rocketSlot) mc.player.getInventory().setSelectedSlot(restoreSlot);
            PlayerInteractionHelper.silentSlot(mc.player.getInventory().getSelectedSlot());
            CombatLock.clearPendingRestoreSlot();
        }
        restoreSlot = rocketSlot = restoreTick = -1;
    }

    private void clear() {
        restore();
        target = null;
        player = null;
        point = null;
        close = false;
        tick = -1;
        path.reset();
    }

    @Override
    public void activate() {
        clear();
        boostTick = -1;
        boostAt = 0;
        corrected = false;
    }

    @Override
    public void deactivate() {
        clear();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (restoreSlot >= 0 && (mc.player == null || mc.player.age != restoreTick)) restore();
        if (corrected) {
            clear();
            boostAt = System.nanoTime() + 1_000_000_000L;
            corrected = false;
        }
        kkkkk aura = kkkkk.getInstance();
        if (!active() || aura == null || !aura.isState() || kkkkk.target == null) clear();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) corrected = true;
    }

    @EventHandler
    public void onWorld(WorldChangeEvent event) {
        clear();
        boostTick = -1;
    }

    @EventHandler
    public void onLeft(GameLeftEvent event) {
        clear();
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (forward.getKey() != -1 && mc.currentScreen == null && event.isKeyDown(forward.getKey())) {
            shouldElytraTarget = !shouldElytraTarget;
            SoundManager.playSound(shouldElytraTarget ? SoundManager.MODULE_ENABLE : SoundManager.MODULE_DISABLE, 1, 1);
        }
    }
}
