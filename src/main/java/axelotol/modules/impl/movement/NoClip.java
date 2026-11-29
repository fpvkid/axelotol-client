package axelotol.modules.impl.movement;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.entity.Dismounting;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.item.BoatItem;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;
import axelotol.util.move.HardGate;

@FunctionRegister(name = "NoClip", category = ModuleCategory.MOVEMENT, description = "Лодка — тонкие преграды; Hard — шаг сквозь дверь рядом с лодкой, шалкером или happy ghast")
public class NoClip extends ModuleStructure {

    SelectSetting mode = new SelectSetting("Режим", "Лодка — забор, решётка, панель; Hard — дверь при активном допуске Grim")
            .value("Лодка", "Hard")
            .selected("Лодка");

    private volatile Stage stage = Stage.FIND;
    private AbstractBoatEntity boat;
    private Direction direction;
    private Box wall, space;
    private Vec3d spot, exit;
    private int ticks, settled, slot = -1, previous = -1;
    private volatile boolean confirmed;
    private boolean across;

    public NoClip() {
        super();
        settings(mode);
    }

    public static NoClip getInstance() {
        return Instance.get(NoClip.class);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null || !mc.player.isAlive()) {
            setState(false);
            return;
        }
        if (mode.isSelected("Hard")) {
            hardTick();
            return;
        }
        if (++ticks > 100) {
            stop("Не удалось пройти: нет места или сервер отклонил действие");
            return;
        }
        switch (stage) {
            case FIND -> find();
            case BACK -> {
                face();
                if (!space.expand(0.1).intersects(mc.player.getBoundingBox())) next(Stage.PLACE);
            }
            case PLACE -> {
                aim(spot);
                mc.player.getInventory().setSelectedSlot(slot);
                if (ticks >= 4) {
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    next(Stage.SPAWN);
                }
            }
            case SPAWN -> {
                for (var entity : mc.world.getEntities()) {
                    if (entity instanceof AbstractBoatEntity candidate && !candidate.hasPassengers()
                            && candidate.getEntityPos().squaredDistanceTo(spot) < 0.25) {
                        boat = candidate;
                        next(Stage.AIM);
                        break;
                    }
                }
                if (ticks >= 30) stop("Сервер не разрешил поставить лодку");
            }
            case AIM -> {
                if (!available()) return;
                aim(boat.getBoundingBox().getCenter());
                if (ticks >= 4) {
                    var hit = new EntityHitResult(boat, boat.getBoundingBox().getCenter());
                    var result = mc.interactionManager.interactEntityAtLocation(mc.player, boat, hit, Hand.MAIN_HAND);
                    if (!result.isAccepted()) mc.interactionManager.interactEntity(mc.player, boat, Hand.MAIN_HAND);
                    next(Stage.MOUNT);
                }
            }
            case MOUNT -> {
                if (mc.player.getVehicle() == boat) next(Stage.DRIVE);
                else if (mc.player.hasVehicle() || ticks >= 30) stop("Не удалось сесть в лодку");
            }
            case DRIVE -> {
                if (!available()) return;
                if (mc.player.getVehicle() != boat) {
                    stop("Посадка в лодку прервана");
                    return;
                }
                face();
                if ((!across && gap() < -0.02) || mc.player.squaredDistanceTo(wall.getCenter()) > 36) {
                    stop("Лодка сместилась от преграды");
                    return;
                }
                if ((across || gap() <= 0.01) && Math.abs(turn()) < 3) settled++;
                else settled = 0;
                if (settled >= 5) {
                    exit = exit();
                    if (exit == null) stop("Высадка здесь не проходит; нужна лодка за преградой со свободным выходом");
                    else next(Stage.EXIT);
                }
            }
            case EXIT -> {
                face();
                if (!mc.player.hasVehicle() && confirmed && ticks >= 8) {
                    boolean crossed = far(mc.player.getEntityPos()) && mc.player.getEntityPos().squaredDistanceTo(exit) < 1;
                    setState(false);
                    if (crossed) Chat.ok("NoClip: проход выполнен");
                    else Chat.warn("NoClip: сервер не подтвердил проход");
                }
            }
        }
    }

    private void hardTick() {
        if (!mc.player.isOnGround() || mc.player.hasVehicle() || mc.player.isGliding()
                || mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isUsingItem()) {
            stop("Встань на землю перед дверью");
            return;
        }
        if (!HardGate.active(mc.player)) {
            stop("Hard: нужна лодка, шалкер или happy ghast в 1 блоке");
            return;
        }
        direction = Direction.fromHorizontalDegrees(mc.player.getYaw());
        Vec3d base = mc.player.getEntityPos();
        Vec3d from = base.add(0, 0.9, 0);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(from, from.add(axis().multiply(3.2)),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            stop("Наведись на дверь в пределах трёх блоков");
            return;
        }
        BlockState state = mc.world.getBlockState(hit.getBlockPos());
        if (!(state.getBlock() instanceof DoorBlock)) {
            stop("Hard работает только с дверью");
            return;
        }
        Box door = state.getCollisionShape(mc.world, hit.getBlockPos()).getBoundingBox().offset(hit.getBlockPos());
        double thickness = direction.getAxis() == Direction.Axis.X ? door.getLengthX() : door.getLengthZ();
        if (thickness > 0.30) {
            stop("Дверь слишком толстая для шага");
            return;
        }
        double bound = direction.getAxis() == Direction.Axis.X
                ? (sign() > 0 ? door.maxX : door.minX)
                : (sign() > 0 ? door.maxZ : door.minZ);
        double plane = bound + sign() * (mc.player.getWidth() / 2.0 + 0.05);
        Vec3d destination = direction.getAxis() == Direction.Axis.X
                ? new Vec3d(plane, base.y, base.z)
                : new Vec3d(base.x, base.y, plane);
        double step = base.distanceTo(destination);
        if (step > 1.05) {
            stop("Подойди ближе к двери");
            return;
        }
        Box moved = mc.player.getBoundingBox().offset(destination.subtract(base));
        if (!mc.world.isSpaceEmpty(mc.player, moved)) {
            stop("За дверью нет места");
            return;
        }
        mc.player.setPosition(destination.x, destination.y, destination.z);
        mc.player.setVelocity(0.0, mc.player.getVelocity().y, 0.0);
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                destination.x, destination.y, destination.z, mc.player.isOnGround(), mc.player.horizontalCollision));
        Chat.ok("NoClip Hard: шаг " + String.format(java.util.Locale.ROOT, "%.2f", step) + " блока");
        setState(false);
    }

    private void find() {
        if ((!mc.player.isOnGround() && !mc.player.hasVehicle()) || mc.player.isGliding()
                || mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isUsingItem()) {
            stop("Встань на землю перед тонкой преградой");
            return;
        }
        direction = Direction.fromHorizontalDegrees(mc.player.getYaw());
        Vec3d base = mc.player.getVehicle() instanceof AbstractBoatEntity current ? current.getEntityPos() : mc.player.getEntityPos();
        Vec3d from = base.add(0, 0.9, 0);
        var hit = mc.world.raycast(new RaycastContext(from, from.add(axis().multiply(4)), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player));
        var state = mc.world.getBlockState(hit.getBlockPos());
        if (hit.getType() != HitResult.Type.BLOCK || !(state.getBlock() instanceof DoorBlock
                || state.getBlock() instanceof FenceBlock || state.getBlock() instanceof PaneBlock)) {
            stop("Посмотри на дверь, забор, решётку или стеклянную панель");
            return;
        }
        wall = state.getCollisionShape(mc.world, hit.getBlockPos()).getBoundingBox().offset(hit.getBlockPos());
        if ((direction.getAxis() == Direction.Axis.X ? wall.getLengthX() : wall.getLengthZ()) > 0.25) {
            stop("Нужен прямой тонкий участок преграды");
            return;
        }
        if (mc.player.hasVehicle()) {
            if (mc.player.getVehicle() instanceof AbstractBoatEntity current) {
                boat = current;
                next(Stage.DRIVE);
            } else stop("Нужна лодка");
            return;
        }
        for (boolean beyond : new boolean[]{true, false}) for (var entity : mc.world.getEntities()) {
            if (!(entity instanceof AbstractBoatEntity candidate) || candidate.hasPassengers() || mc.player.squaredDistanceTo(candidate) > 16) continue;
            if (far(candidate.getEntityPos()) != beyond) continue;
            double distance = wall.getCenter().subtract(candidate.getEntityPos()).dotProduct(axis());
            Vec3d side = candidate.getEntityPos().subtract(base);
            double lateral = direction.getAxis() == Direction.Axis.X ? Math.abs(side.z) : Math.abs(side.x);
            if (Math.abs(distance) > 2 || lateral > 1.25) continue;
            var sight = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), candidate.getBoundingBox().getCenter(),
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            var obstacle = mc.world.getBlockState(sight.getBlockPos()).getBlock();
            if (sight.getType() != HitResult.Type.MISS && !(obstacle instanceof DoorBlock || obstacle instanceof FenceBlock || obstacle instanceof PaneBlock)) continue;
            boat = candidate;
            across = beyond;
            next(Stage.AIM);
            return;
        }
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getStack(i).getItem() instanceof BoatItem) {
            slot = i;
            break;
        }
        if (slot < 0) {
            stop("Поставь лодку перед преградой или положи её в хотбар");
            return;
        }
        double half = EntityType.OAK_BOAT.getWidth() / 2.0;
        double edge = entry() - sign() * (half + 0.04);
        for (double shift : new double[]{0, 0.25, -0.25, 0.5, -0.5, 0.75, -0.75}) {
            Vec3d point = direction.getAxis() == Direction.Axis.X ? new Vec3d(edge, base.y, base.z + shift) : new Vec3d(base.x + shift, base.y, edge);
            Box box = new Box(point.x - half, point.y, point.z - half, point.x + half, point.y + EntityType.OAK_BOAT.getHeight(), point.z + half);
            if (!mc.world.isSpaceEmpty(mc.player, box.contract(0.0001))) continue;
            var floor = BlockPos.ofFloored(point).down();
            if (mc.world.getBlockState(floor).getCollisionShape(mc.world, floor).isEmpty()) continue;
            spot = point;
            space = box;
            previous = mc.player.getInventory().getSelectedSlot();
            next(Stage.BACK);
            return;
        }
        stop("Перед преградой не хватает места для лодки");
    }

    private boolean available() {
        if (boat != null && !boat.isRemoved() && boat.getEntityWorld() == mc.world) return true;
        stop("Лодка исчезла");
        return false;
    }

    private Vec3d exit() {
        double reach = (boat.getWidth() * MathHelper.SQUARE_ROOT_OF_TWO + mc.player.getWidth() + 0.00001) * 0.5;
        Vec3d point = boat.getEntityPos().add(axis().multiply(reach));
        var upper = BlockPos.ofFloored(point.x, boat.getBoundingBox().maxY, point.z);
        for (var pos : new BlockPos[]{upper, upper.down()}) {
            double height = mc.world.getDismountHeight(pos);
            if (!Dismounting.canDismountInBlock(height)) continue;
            Vec3d candidate = new Vec3d(point.x, pos.getY() + height, point.z);
            if (far(candidate) && Dismounting.canPlaceEntityAt(mc.world, candidate, mc.player, EntityPose.STANDING)) return candidate;
        }
        return null;
    }

    private boolean far(Vec3d point) {
        double bound = direction.getAxis() == Direction.Axis.X ? (sign() > 0 ? wall.maxX : wall.minX) : (sign() > 0 ? wall.maxZ : wall.minZ);
        return (coordinate(point) - bound) * sign() > mc.player.getWidth() / 2.0 + 0.001;
    }

    private double gap() {
        return (entry() - coordinate(boat.getEntityPos())) * sign() - boat.getWidth() / 2.0;
    }

    private double entry() {
        return direction.getAxis() == Direction.Axis.X ? (sign() > 0 ? wall.minX : wall.maxX) : (sign() > 0 ? wall.minZ : wall.maxZ);
    }

    private double coordinate(Vec3d point) {
        return direction.getAxis() == Direction.Axis.X ? point.x : point.z;
    }

    private int sign() {
        return direction.getOffsetX() + direction.getOffsetZ();
    }

    private Vec3d axis() {
        return new Vec3d(direction.getOffsetX(), 0, direction.getOffsetZ());
    }

    private float turn() {
        return MathHelper.wrapDegrees(direction.getPositiveHorizontalDegrees() - boat.getYaw());
    }

    private void face() {
        yaw(direction.getPositiveHorizontalDegrees());
        mc.player.setPitch(0);
    }

    private void aim(Vec3d point) {
        Vec3d delta = point.subtract(mc.player.getEyePos());
        yaw((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))));
    }

    private void yaw(float target) {
        mc.player.setYaw(mc.player.getYaw() + MathHelper.wrapDegrees(target - mc.player.getYaw()));
    }

    @EventHandler(Priority.LOWEST)
    public void onInput(InputEvent event) {
        if (mode.isSelected("Hard")) return;
        if (mc.player == null || mc.currentScreen != null || stage == Stage.FIND) return;
        boolean drive = stage == Stage.DRIVE && boat != null;
        float angle = drive ? turn() : 0;
        event.setDirectional(drive && !across && gap() > 0.01 && Math.abs(angle) < 10, stage == Stage.BACK,
                drive && angle < -2, drive && angle > 2, stage == Stage.EXIT && mc.player.hasVehicle(), false, false);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mode.isSelected("Hard")) return;
        if (stage == Stage.EXIT && !event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) confirmed = true;
    }

    @EventHandler
    public void onWorld(WorldChangeEvent event) {
        setState(false);
    }

    @EventHandler
    public void onLeave(GameLeftEvent event) {
        setState(false);
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        if (mc.player != null && previous >= 0 && mc.player.getInventory().getSelectedSlot() == slot) mc.player.getInventory().setSelectedSlot(previous);
        reset();
    }

    private void next(Stage value) {
        stage = value;
        ticks = 0;
    }

    private void stop(String reason) {
        setState(false);
        Chat.warn("NoClip: " + reason);
    }

    private void reset() {
        stage = Stage.FIND;
        boat = null;
        wall = space = null;
        spot = exit = null;
        ticks = settled = 0;
        slot = previous = -1;
        confirmed = false;
        across = false;
    }

    private enum Stage {
        FIND, BACK, PLACE, SPAWN, AIM, MOUNT, DRIVE, EXIT
    }
}
