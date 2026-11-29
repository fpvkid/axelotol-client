package axelotol.modules.impl.combat;

import lombok.Getter;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPosition;
import net.minecraft.entity.TrackedPosition;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.combat.backtrack.BacktrackVisual;
import axelotol.modules.impl.combat.backtrack.FreezeQueue;
import axelotol.modules.impl.combat.kkkshkea.target.TargetRules;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.repository.friend.FriendUtils;
import java.util.Set;

@FunctionRegister(name = "Backtrack", category = ModuleCategory.COMBAT, description = "Задержка обновлений позиции противника")
public final class Backtrack extends ModuleStructure {
    @Getter
    private final SliderSettings delay = new SliderSettings("Задержка", "Время удержания позиции в миллисекундах")
            .range(50, 5000).setValue(450);
    @Getter
    private final SliderSettings captureRange = new SliderSettings("Захват", "Дистанция до хитбокса для начала задержки")
            .range(1f, 6f).setValue(3f);
    @Getter
    private final SliderSettings holdRange = new SliderSettings("Удержание", "Максимальная дистанция до полученной от сервера позиции")
            .range(3f, 50f).setValue(50f);
    @Getter
    private final BooleanSetting resetOnHit = new BooleanSetting("Сброс при уроне", "Применять обновления при получении урона")
            .setValue(true);
    @Getter
    private final BooleanSetting visual = new BooleanSetting("Визуализация", "Удерживаемый хитбокс, полученная позиция и время задержки")
            .setValue(true);
    @Getter
    private final ColorSetting color = new ColorSetting("Цвет", "Цвет удерживаемой позиции")
            .value(0xFF60CDFF).setColorMode(ColorSetting.CLIENT_MODE).visible(visual::isValue);
    private final FreezeQueue<Packet<?>> queue = new FreezeQueue<>(512);
    private final BacktrackVisual display = new BacktrackVisual();
    private final TrackedPosition tracked = new TrackedPosition();
    private PlayerEntity target;
    private PlayerEntity manual;
    private ClientPlayNetworkHandler listener;
    private ClientWorld world;
    private EntityPosition real;
    private Vec3d frozen;
    private Vec3d velocity;
    private long manualUntil;
    private long nextHold;
    private boolean replay;

    public Backtrack() {
        settings(delay, captureRange, holdRange, resetOnHit, visual, color);
    }

    public static Backtrack getInstance() {
        return Instance.get(Backtrack.class);
    }

    @Override
    public void deactivate() {
        reset(true);
        display.clear();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.getTarget() instanceof PlayerEntity player && valid(player)) {
            manual = player;
            manualUntil = now() + 1500;
        }
    }

    public void beforeInput() {
        if (!isState()) return;
        check(now());
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState()) return;
        if (holding() && (listener != mc.getNetworkHandler() || world != mc.world)) flush(false);
        if (holding()) {
            target.setPosition(frozen);
            target.setVelocity(Vec3d.ZERO);
        }
    }

    @EventHandler
    public void onWorld(WorldChangeEvent event) {
        reset(false);
        display.clear();
    }

    @EventHandler
    public void onLeave(GameLeftEvent event) {
        reset(false);
        display.clear();
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (!isState() || !visual.isValue() || mc.world == null || mc.player == null
                || axelotol.util.panic.SelfDestructGuard.shouldSuppressHud()) {
            display.clear();
            return;
        }
        if (holding() && valid(target) && world == mc.world) {
            Box box = target.getBoundingBox().offset(frozen.subtract(target.getEntityPos()));
            display.hold(box, real.position(), queue.remaining(now()), delay.getInt());
        }
        display.render(color.getColor());
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (isState() && visual.isValue() && !mc.options.hudHidden
                && !axelotol.util.panic.SelfDestructGuard.shouldSuppressHud()) display.label(color.getColor());
    }

    public boolean holding() {
        return queue.size() > 0;
    }

    public Vec3d realPos() {
        return real != null ? real.position() : null;
    }

    public boolean receive(Packet<?> packet, ClientPlayNetworkHandler handler) {
        if (!mc.isOnThread() || !isState() || replay) return false;
        if (holding() && (listener != handler || world != mc.world)) flush(false);
        if (packet instanceof GameJoinS2CPacket || packet instanceof PlayerRespawnS2CPacket) {
            reset(false);
            return false;
        }
        if (packet instanceof PlayerPositionLookS2CPacket) {
            reset(true);
            return false;
        }
        if (packet instanceof EntitiesDestroyS2CPacket destroy && target != null
                && destroy.getEntityIds().contains(target.getId())) {
            reset(false);
            return false;
        }
        long now = now();
        check(now);
        if (packet instanceof CommonPingS2CPacket) return holding() && enqueue(packet, now);
        if (mc.world == null || mc.player == null || handler != mc.getNetworkHandler()) return false;
        Entity entity = entity(packet);
        if (!(entity instanceof PlayerEntity player)) return false;
        if (holding()) {
            if (player != target) return false;
            update(packet);
            double actualDist = distance(real.position());
            double frozenDist = distance(frozen);
            if (actualDist > holdRange.getValue() || actualDist + 0.05 < frozenDist) {
                return release(packet);
            }
            return enqueue(packet, now);
        }
        if (now < nextHold || player != selected(now) || !valid(player) || player.hasVehicle()) return false;
        boolean moved = packet instanceof EntityS2CPacket move && move.isPositionChanged()
                || packet instanceof EntityPositionSyncS2CPacket || packet instanceof EntityPositionS2CPacket;
        if (!moved || resetOnHit.isValue() && mc.player.hurtTime > 0) return false;
        EntityPosition base = EntityPosition.fromEntity(player);
        real = new EntityPosition(player.getTrackedPosition().getPos(), base.deltaMovement(), base.yaw(), base.pitch());
        if (distance(real.position()) > captureRange.getValue() + 0.05) {
            real = null;
            return false;
        }
        tracked.setPos(real.position());
        update(packet);
        double actualDist = distance(real.position());
        double shownDist = distance(player.getEntityPos());
        if (real.position().squaredDistanceTo(player.getEntityPos()) < 0.0025
                || shownDist > captureRange.getValue() || actualDist <= shownDist + 0.05
                || actualDist > holdRange.getValue()) {
            real = null;
            return false;
        }
        target = player;
        listener = handler;
        world = mc.world;
        frozen = player.getEntityPos();
        velocity = player.getVelocity();
        player.getInterpolator().clear();
        player.setVelocity(Vec3d.ZERO);
        return enqueue(packet, now);
    }

    private Entity entity(Packet<?> packet) {
        if (packet instanceof EntityS2CPacket move) return move.getEntity(mc.world);
        if (packet instanceof EntityPositionSyncS2CPacket move) return mc.world.getEntityById(move.id());
        if (packet instanceof EntityPositionS2CPacket move) return mc.world.getEntityById(move.entityId());
        if (packet instanceof EntitySetHeadYawS2CPacket head) return head.getEntity(mc.world);
        if (packet instanceof EntityVelocityUpdateS2CPacket vel) return mc.world.getEntityById(vel.getEntityId());
        return null;
    }

    private void update(Packet<?> packet) {
        if (packet instanceof EntityS2CPacket move) {
            Vec3d pos = move.isPositionChanged() ? tracked.withDelta(move.getDeltaX(), move.getDeltaY(), move.getDeltaZ()) : real.position();
            real = new EntityPosition(pos, real.deltaMovement(), move.hasRotation() ? move.getYaw() : real.yaw(),
                    move.hasRotation() ? move.getPitch() : real.pitch());
        } else if (packet instanceof EntityPositionSyncS2CPacket move) {
            real = move.values();
        } else if (packet instanceof EntityPositionS2CPacket move) {
            real = EntityPosition.apply(real, move.change(), move.relatives());
        } else if (packet instanceof EntityVelocityUpdateS2CPacket vel) {
            real = new EntityPosition(real.position(), vel.getVelocity(), real.yaw(), real.pitch());
        }
        tracked.setPos(real.position());
    }

    private boolean enqueue(Packet<?> packet, long now) {
        if (queue.offer(normalize(packet), now, delay.getInt())) return true;
        return release(packet);
    }

    private Packet<?> normalize(Packet<?> packet) {
        return packet instanceof EntityPositionS2CPacket move
                ? new EntityPositionS2CPacket(move.entityId(), real, Set.of(), move.onGround()) : packet;
    }

    private boolean release(Packet<?> packet) {
        Packet<?> next = normalize(packet);
        var handler = listener;
        flush(true);
        if (next == packet) return false;
        replay = true;
        try {
            apply(next, handler);
        } finally {
            replay = false;
        }
        return true;
    }

    private void check(long now) {
        if (!holding()) return;
        if (world != mc.world || listener != mc.getNetworkHandler() || !valid(target)) {
            flush(false);
            return;
        }
        PlayerEntity chosen = selected(now);
        if (queue.ready(now) || chosen != null && chosen != target || target.hasVehicle()
                || resetOnHit.isValue() && mc.player.hurtTime > 0
                || distance(real.position()) > holdRange.getValue() || distance(frozen) > captureRange.getValue()) flush(true);
    }

    private PlayerEntity selected(long now) {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && kkkkk.target instanceof PlayerEntity player && valid(player)) return player;
        return now <= manualUntil && valid(manual) ? manual : null;
    }

    private boolean valid(PlayerEntity player) {
        return mc.player != null && mc.world != null && TargetRules.valid(player, mc.player, mc.world::getEntityById)
                && !FriendUtils.isFriend(player) && !AntiBot.isBot(player);
    }

    private double distance(Vec3d pos) {
        double half = target != null ? target.getWidth() * 0.5 : 0.3;
        double height = target != null ? target.getHeight() : 1.8;
        Box box = new Box(pos.x - half, pos.y, pos.z - half, pos.x + half, pos.y + height, pos.z + half);
        Vec3d eye = mc.player.getEyePos();
        return eye.distanceTo(new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX),
                MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ)));
    }

    public void reset(boolean movement) {
        if (!mc.isOnThread()) {
            mc.execute(() -> reset(movement));
            return;
        }
        flush(movement);
        manual = null;
        manualUntil = 0;
    }

    private void flush(boolean movement) {
        if (!holding()) return;
        display.release();
        var packets = queue.drain();
        var handler = listener;
        boolean current = handler == mc.getNetworkHandler() && handler.getConnection().isOpen();
        boolean apply = movement && current && world == mc.world && valid(target);
        if (apply && velocity != null) target.setVelocity(velocity);
        target = null;
        listener = null;
        world = null;
        real = null;
        frozen = null;
        velocity = null;
        nextHold = now() + 150;
        replay = true;
        try {
            if (current) for (Packet<?> packet : packets) {
                if (apply || packet instanceof CommonPingS2CPacket) apply(packet, handler);
            }
        } finally {
            replay = false;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends PacketListener> void apply(Packet<T> packet, PacketListener handler) {
        packet.apply((T) handler);
        if (packet instanceof EntityPositionS2CPacket move && handler instanceof ClientPlayNetworkHandler play) {
            Entity entity = play.getWorld().getEntityById(move.entityId());
            if (entity != null) entity.updateTrackedPosition(move.change().position().x, move.change().position().y, move.change().position().z);
        }
    }

    private static long now() {
        return System.nanoTime() / 1_000_000;
    }
}
