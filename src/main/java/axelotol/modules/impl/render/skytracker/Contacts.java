package axelotol.modules.impl.render.skytracker;

import net.minecraft.block.ShapeContext;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.util.ColorUtil;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Contacts {
    static final int WORLD_LIMIT = 6;
    private static final Comparator<Contact> NEAREST = Comparator.comparingDouble((Contact c) -> c.distance)
            .thenComparingInt(c -> c.player.getId());
    private final Map<UUID, Contact> tracked = new LinkedHashMap<>();
    final List<Contact> ordered = new ArrayList<>();
    Contact focus;
    int count;
    private ClientWorld world;
    private PlayerEntity observer;
    private Vec3d origin;
    private long lastFrame;
    private int tick;

    public void clear() {
        tracked.clear();
        ordered.clear();
        focus = null;
        world = null;
        observer = null;
        origin = null;
        count = tick = 0;
        lastFrame = 0L;
    }

    public void tick(ClientWorld world, PlayerEntity observer, double range, double height,
                     boolean friends, boolean ground) {
        Vec3d position = observer.getEntityPos();
        if (this.world != world || this.observer != observer
                || origin != null && origin.squaredDistanceTo(position) > 1024.0) clear();
        this.world = world;
        this.observer = observer;
        origin = position;
        tick++;
        ordered.clear();

        for (PlayerEntity player : world.getPlayers()) {
            if (player == observer || player.getUuid().equals(observer.getUuid()) || !valid(player)) continue;
            Contact contact = tracked.get(player.getUuid());
            if (contact != null && contact.player != player) {
                tracked.remove(player.getUuid());
                contact = null;
            }
            Vec3d target = player.getEntityPos();
            double above = target.y - position.y;
            double distanceSq = target.squaredDistanceTo(position);
            if (!SkyMath.contains(above, distanceSq, height, range, contact != null && contact.active)) continue;
            boolean friend = FriendUtils.isFriend(player);
            if (friend && !friends) continue;
            if (contact == null) {
                contact = new Contact(player);
                tracked.put(player.getUuid(), contact);
            }
            contact.active = true;
            contact.seen = tick;
            contact.friend = friend;
            contact.above = above;
            contact.distance = Math.sqrt(distanceSq);
            ordered.add(contact);
        }
        var iterator = tracked.values().iterator();
        while (iterator.hasNext()) {
            Contact contact = iterator.next();
            if (contact.seen == tick) continue;
            contact.active = false;
            if (!valid(contact.player) || tick - contact.seen > 8 || contact.opacity <= 0.001f) iterator.remove();
        }
        ordered.sort(NEAREST);
        count = ordered.size();
        Contact nearest = count == 0 ? null : ordered.getFirst();
        if (focus == null || !focus.active || !ordered.contains(focus)) {
            focus = nearest;
        } else if (nearest != null && SkyMath.closer(nearest.distance, focus.distance)) {
            focus = nearest;
        }
        if (focus != null && focus != nearest) {
            ordered.remove(focus);
            ordered.addFirst(focus);
        }
        if (ground) {
            for (int i = 0; i < Math.min(count, WORLD_LIMIT); i++) findGround(ordered.get(i));
        }
        for (Contact contact : tracked.values()) {
            if (!contact.active) ordered.add(contact);
        }
    }

    public void frame(ClientWorld world, PlayerEntity observer, float partialTicks, float yaw) {
        if (this.world != world || this.observer != observer) {
            clear();
            return;
        }
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 1f / 60f : MathHelper.clamp((now - lastFrame) / 1_000_000_000f, 0f, 0.1f);
        lastFrame = now;
        Vec3d self = observer.getLerpedPos(partialTicks);
        boolean motion = Ui.motion();
        for (Contact contact : ordered) {
            if (!valid(contact.player)) {
                contact.active = false;
                contact.fade.snap(0f);
            }
            if (contact.active) {
                contact.position = contact.player.getLerpedPos(partialTicks);
                contact.above = contact.position.y - self.y;
                contact.distance = contact.position.distanceTo(self);
            }
            double dx = contact.position.x - self.x;
            double dz = contact.position.z - self.z;
            contact.overhead = SkyMath.overhead(dx * dx + dz * dz, contact.overhead);
            contact.angle = SkyMath.bearing(dx, dz, yaw);
            if (!motion) contact.fade.snap(contact.active ? 1f : 0f);
            contact.opacity = contact.fade.toward(contact.active).update(dt);
        }
    }

    private boolean valid(PlayerEntity player) {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator() && player.getEntityWorld() == world;
    }

    private void findGround(Contact contact) {
        Vec3d pos = contact.player.getEntityPos();
        if (contact.sample != null && tick - contact.groundTick < 3
                && contact.sample.squaredDistanceTo(pos) < 4.0) return;
        contact.sample = pos;
        contact.groundTick = tick;
        contact.ground = null;
        if (!world.getChunkManager().isChunkLoaded(MathHelper.floor(pos.x) >> 4, MathHelper.floor(pos.z) >> 4)) return;
        contact.ground = Ground.find(world, pos, ShapeContext.of(contact.player));
    }

    static final class Contact {
        final PlayerEntity player;
        final String name;
        final Spring fade = new Spring(0f, 28f);
        Vec3d position;
        Vec3d ground;
        Vec3d sample;
        double above, distance;
        float angle, opacity;
        int seen, groundTick;
        boolean friend, active, overhead;

        Contact(PlayerEntity player) {
            this.player = player;
            String raw = ColorUtil.FORMATTING_CODE_PATTERN.matcher(player.getName().getString())
                    .replaceAll("").replace('\n', ' ').replace('\r', ' ').strip();
            name = NameProtect.replace(raw);
            position = player.getEntityPos();
        }

        Vec3d anchor() {
            if (ground == null || sample.squaredDistanceTo(position) > 4.0) return position;
            return new Vec3d(position.x, Math.min(position.y, ground.y), position.z);
        }
    }
}
