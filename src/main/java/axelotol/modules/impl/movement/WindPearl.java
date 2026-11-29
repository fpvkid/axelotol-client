package axelotol.modules.impl.movement;

import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.events.impl.HotBarScrollEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.movement.windpearl.WindPlan;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.clickgui.impl.settingsrender.BindComponent;
import axelotol.util.Instance;
import axelotol.util.math.TaskPriority;
import axelotol.util.player.PearlAim;
import axelotol.util.player.ThrowItem;
import org.lwjgl.glfw.GLFW;

@FunctionRegister(name = "WindPearl", category = ModuleCategory.MOVEMENT, description = "Пёрка вверх и заряд ветра в неё с подбором высоты для 1.21.11")
public final class WindPearl extends ModuleStructure {
    private enum Stage { IDLE, PEARL, TRACK, TELEPORT }
    private final BindSetting key = new BindSetting("Кнопка комбо", "Запустить пёрку и заряд ветра; повторное нажатие отменяет ожидание");
    private final SliderSettings height = new SliderSettings("Высота подъёма", "Блоки над точкой старта; ближайший доступный тайминг, высота приблизительная")
            .range(10, 28).setValue(16);
    private final BooleanSetting fromInventory = new BooleanSetting("Из инвентаря", "Брать пёрку и заряд из инвентаря с возвратом слота").setValue(true);
    private Stage stage = Stage.IDLE;
    private ClientWorld world;
    private EnderPearlEntity pearl;
    private Angle aim;
    private volatile boolean teleported;
    private Vec3d start;
    private Vec3d pearlOrigin;
    private Vec3d pearlVelocity;
    private double targetY;
    private int started;

    public WindPearl() {
        settings(key, height, fromInventory);
    }

    public static WindPearl getInstance() {
        return Instance.get(WindPearl.class);
    }

    public boolean isRunning() {
        return stage != Stage.IDLE;
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (event.action() != GLFW.GLFW_PRESS || key.getKey() < 0 || mc.currentScreen != null) return;
        boolean mouse = event.type() == InputUtil.Type.MOUSE && key.getType() == 0;
        boolean keyboard = event.type() == InputUtil.Type.KEYSYM && key.getType() == 1;
        int code = mouse && key.getKey() == BindComponent.MIDDLE_MOUSE_BIND ? GLFW.GLFW_MOUSE_BUTTON_MIDDLE : key.getKey();
        if ((mouse || keyboard) && event.key() == code) start();
    }

    @EventHandler
    public void onScroll(HotBarScrollEvent event) {
        if (key.getType() != 2 || mc.currentScreen != null) return;
        if ((key.getKey() == BindComponent.SCROLL_UP_BIND && event.getVertical() > 0)
                || (key.getKey() == BindComponent.SCROLL_DOWN_BIND && event.getVertical() < 0)) {
            event.setCancelled(true);
            start();
        }
    }

    private void start() {
        if (!isState() || mc.player == null || mc.world == null) return;
        if (isRunning()) {
            reset();
            return;
        }
        if (CombatLock.isUtilityBusy() || CombatLock.isTotemDanger() || CombatLock.isInteractionBlocked()
                || CombatLock.hasPendingSlotRestore() || CombatLock.isActionLockedByOther(this)) return;
        if (mc.player.getHealth() <= 5 || mc.player.isTouchingWater()) {
            Chat.warn("WindPearl: нужно больше 5 HP и выход из воды");
            return;
        }
        if (!ThrowItem.ready(Items.ENDER_PEARL, fromInventory.isValue())
                || !ThrowItem.ready(Items.WIND_CHARGE, fromInventory.isValue())) {
            Chat.warn("WindPearl: нужны пёрка и заряд ветра без кулдауна");
            return;
        }
        world = mc.world;
        started = mc.player.age;
        start = mc.player.getEntityPos();
        targetY = start.y + height.getValue();
        aim = new Angle(mc.player.getYaw(), -90);
        teleported = false;
        pearl = null;
        stage = Stage.PEARL;
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) aura.onPearlHunterStart();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isRunning()) return;
        if (mc.player == null || mc.world != world || !mc.player.isAlive() || mc.currentScreen != null
                || CombatLock.isTotemDanger() || CombatLock.isInteractionBlocked()) {
            reset();
            return;
        }
        int elapsed = mc.player.age - started;
        if (elapsed > 100) {
            fail("не дождался телепорта");
            return;
        }
        if (stage == Stage.PEARL) {
            Vec3d inherited = inheritedMotion();
            Vec3d origin = mc.player.getEyePos().add(0, -0.1, 0);
            Vec3d velocity = new Vec3d(0, 1.5, 0).add(inherited);
            WindPlan.Shot plan = WindPlan.solve(origin, velocity, 0, mc.player.getEyePos(), inherited, targetY);
            if (plan == null || plan.error() > 2.5 || !clearPearlPath(origin, velocity, plan.ticks())) {
                fail("нет свободной траектории на выбранную высоту; остановись или уменьши высоту");
                return;
            }
            if (!CombatLock.tryLockAction(this)) return;
            if (!ThrowItem.ready(Items.WIND_CHARGE, fromInventory.isValue())
                    || !ThrowItem.use(Items.ENDER_PEARL, aim, fromInventory.isValue())) {
                fail("предмет недоступен");
                return;
            }
            pearlOrigin = origin;
            pearlVelocity = velocity;
            Chat.info("WindPearl: расчётный подъём " + Math.round((plan.height() - start.y) * 10) / 10.0 + " блоков");
            started = mc.player.age;
            stage = Stage.TRACK;
        } else if (stage == Stage.TRACK) {
            if ((pearl != null && pearl.isRemoved()) || teleported) {
                fail("пёрка столкнулась раньше заряда");
                return;
            }
            Vec3d position = pearlOrigin;
            Vec3d velocity = pearlVelocity;
            for (int tick = 0; tick < elapsed; tick++) {
                velocity = PearlAim.step(velocity);
                position = position.add(velocity);
            }
            if (pearl != null) {
                position = pearl.getEntityPos();
                velocity = pearl.getVelocity();
            }
            WindPlan.Shot plan = WindPlan.solve(position, velocity, elapsed,
                    mc.player.getEyePos(), inheritedMotion(), targetY);
            if (plan == null || plan.error() > 2.5) {
                fail("траектория изменилась, заряд не потрачен");
                return;
            }
            aim = MathAngle.fromVec3d(plan.velocity());
            if (plan.delay() > 0 || !CombatLock.tryLockAction(this)) return;
            Vec3d endpoint = mc.player.getEyePos().add(plan.velocity().add(inheritedMotion()).multiply(plan.ticks()));
            if (!clearLine(mc.player.getEyePos(), endpoint)
                    || !ThrowItem.use(Items.WIND_CHARGE, aim, fromInventory.isValue())) {
                fail("заряд недоступен или путь перекрыт");
                return;
            }
            stage = Stage.TELEPORT;
        } else if (teleported && pearl != null && pearl.isRemoved()) {
            double rise = mc.player.getY() - start.y;
            if (Math.abs(mc.player.getY() - targetY) <= 2.5) {
                Chat.ok("WindPearl: подъём на " + Math.round(rise * 10) / 10.0 + " блоков");
            } else {
                Chat.warn("WindPearl: фактический подъём " + Math.round(rise * 10) / 10.0 + " блоков, высота не достигнута");
            }
            reset();
        }
    }

    private Vec3d inheritedMotion() {
        Vec3d motion = mc.player.getMovement();
        return new Vec3d(motion.x, mc.player.isOnGround() ? 0 : motion.y, motion.z);
    }

    private boolean clearPearlPath(Vec3d position, Vec3d velocity, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            velocity = PearlAim.step(velocity);
            Vec3d next = position.add(velocity);
            if (!clearLine(position, next)) return false;
            position = next;
        }
        return true;
    }

    private boolean clearLine(Vec3d from, Vec3d to) {
        return mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.ANY, mc.player)).getType() == HitResult.Type.MISS;
    }

    @EventHandler
    public void onSpawn(EntitySpawnEvent event) {
        if (isRunning() && pearl == null && event.getEntity() instanceof EnderPearlEntity spawned
                && spawned.getOwner() == mc.player) pearl = spawned;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) teleported = true;
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (!isRunning() || event.getType() != EventType.PRE || mc.player == null) return;
        if (CombatLock.tryAcquireRotation(this)) {
            AngleConnection.INSTANCE.rotateTo(aim, 1, CombatLock.PACKET_CONFIG, TaskPriority.HIGH_IMPORTANCE_3, this);
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (isRunning()) event.inputNone();
    }

    private void fail(String reason) {
        Chat.warn("WindPearl: " + reason);
        reset();
    }

    private void reset() {
        if (isRunning() && !AngleConnection.INSTANCE.isControlledByOther(this)) AngleConnection.INSTANCE.startReturning();
        stage = Stage.IDLE;
        world = null;
        pearl = null;
        aim = null;
        start = null;
        pearlOrigin = null;
        pearlVelocity = null;
        teleported = false;
    }

    @Override
    public void deactivate() {
        reset();
    }
}
