package axelotol.modules.impl.combat;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventListener;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.InteractEntityEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.attack.CritWindow;
import axelotol.util.Instance;
import axelotol.util.network.TickQueue;

@FunctionRegister(name = "Criticals", category = ModuleCategory.COMBAT, description = "Наносит критические удары в фазе падения с точной синхронизацией момента атаки")
public class Criticals extends ModuleStructure {
    private LivingEntity target;
    private int deadline;
    private final CritWindow window = new CritWindow();
    private boolean manual, releasing;
    private volatile boolean corrected;
    private int heldAge, slot;
    private final TickQueue<CommonPongC2SPacket> pongs = new TickQueue<>();
    private ClientConnection batch;

    public Criticals() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> endTick());
    }

    public static Criticals getInstance() {
        return Instance.get(Criticals.class);
    }

    private boolean auraHandles(LivingEntity entity) {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && (aura.isAttacking() || kkkkk.target == entity);
    }

    public boolean prepare(LivingEntity entity) {
        if (!isState() || !eligible()) return true;
        if (auraHandles(entity) && !effects()) return mc.player.getAttackCooldownProgress(0) >= 1.0f;
        if (mc.player.isOnGround()) {
            clear();
            return true;
        }
        if (ready()) return true;
        if (entity == null || !entity.isAlive() || !inRange(entity)) return false;
        if (target != entity) {
            clear();
            target = entity;
            deadline = mc.player.age + 24;
        }
        return false;
    }

    public boolean requiresPostMove() {
        return isState() && eligible() && effects() && !mc.player.isOnGround();
    }

    public boolean isBuildingCrit() {
        return target != null;
    }

    @EventHandler
    public void onInteract(InteractEntityEvent event) {
        if (releasing || event.isCancelled() || !(event.getEntity() instanceof LivingEntity entity)) return;
        if (auraHandles(entity)) {
            clear();
            if (requiresPostMove() && ready()) holdPongs();
            return;
        }
        if (eligible() && effects() && !mc.player.isOnGround() && entity.isAlive() && inRange(entity)) {
            if (target != entity || !manual) {
                target = entity;
                deadline = mc.player.age + 24;
                slot = mc.player.getInventory().getSelectedSlot();
            }
            manual = true;
            event.setCancelled(true);
            return;
        }
        if (prepare(entity)) {
            clear();
            return;
        }
        event.setCancelled(true);
        manual = true;
        slot = mc.player.getInventory().getSelectedSlot();
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (target == null || !eligible() || corrected) return;
        event.setSprinting(false);
        mc.player.setSprinting(false);
    }

    public void beforeInput() {
        pongs.expire(connection(), System.nanoTime());
        if (corrected) {
            reset();
            return;
        }
        if (target != null && (!eligible() || mc.player.isOnGround() || !target.isAlive() || target.isRemoved()
                || mc.player.age > deadline || !inRange(target)
                || manual && slot != mc.player.getInventory().getSelectedSlot())) clear();
        if (!effects()) release(false);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (target != null && (!eligible() || mc.player.isOnGround() || !target.isAlive() || target.isRemoved()
                || mc.player.age > deadline || !inRange(target)
                || manual && slot != mc.player.getInventory().getSelectedSlot())) clear();
    }

    private void endTick() {
        if (!isState() || mc.player == null) return;
        try {
            if (mc.player.age > heldAge) pongs.flush(connection());
            kkkkk aura = kkkkk.getInstance();
            if (aura != null && aura.isState() && requiresPostMove()) aura.postMovePulse();
            if (effects()) release(true);
        } finally {
            flushBatch();
        }
    }

    private void release(boolean late) {
        if (!manual || target == null || !ready() || !inRange(target) || !mc.player.canSee(target)) return;
        if (mc.player.age > deadline || !target.isAlive() || target.isRemoved()
                || slot != mc.player.getInventory().getSelectedSlot()) {
            clear();
            return;
        }
        var look = late ? AngleConnection.INSTANCE.getOutgoingAngle().toVector() : mc.player.getRotationVec(1);
        if (target.getBoundingBox().raycast(mc.player.getEyePos(), mc.player.getEyePos()
                .add(look.multiply(mc.player.getEntityInteractionRange()))).isEmpty()) {
            clear();
            return;
        }
        LivingEntity entity = target;
        clear();
        releasing = true;
        try {
            if (late) {
                ClientConnection conn = connection();
                if (conn == null || !conn.isOpen()) return;
                holdPongs();
            }
            mc.interactionManager.attackEntity(mc.player, entity);
            mc.player.swingHand(Hand.MAIN_HAND);
        } finally {
            releasing = false;
        }
    }

    public void afterMove() {
        if (isState() && mc.player != null) window.afterMove(mc.player.age, falling());
    }

    private boolean ready() {
        return !corrected && mc.player != null && window.ready(mc.player.age, effects(), falling(),
                mc.player.isSprinting() || EventListener.serverSprint, mc.player.getAttackCooldownProgress(0));
    }

    private boolean effects() {
        return mc.player != null && (mc.player.isGliding() || mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || mc.player.hasStatusEffect(StatusEffects.LEVITATION));
    }

    private ClientConnection connection() {
        return mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getConnection();
    }

    private void holdPongs() {
        ClientConnection conn = connection();
        if (conn == null || !conn.isOpen()) return;
        heldAge = mc.player.age;
        pongs.open(conn, System.nanoTime(), pong -> conn.send(pong, null));
    }

    public boolean queuePong(ClientConnection conn, CommonPongC2SPacket packet) {
        return isState() && pongs.offer(conn, packet, System.nanoTime());
    }

    public boolean batchMove(ClientConnection conn, Packet<?> packet) {
        if (!isState() || !mc.isOnThread() || conn != connection()) return false;
        if (mc.player != null && packet instanceof PlayerMoveC2SPacket move && move.changesPosition()) {
            window.sentPosition(mc.player.age, !move.isOnGround() && falling());
        }
        kkkkk aura = kkkkk.getInstance();
        boolean pending = target != null || aura != null && aura.isState() && kkkkk.target != null;
        if (packet instanceof PlayerMoveC2SPacket move && move.changesPosition()
                && pending && effects() && falling() && !corrected
                && mc.player.getAttackCooldownProgress(0) >= 1.0f) batch = conn;
        else if (!(packet instanceof ClientTickEndC2SPacket) || batch != conn) return false;
        conn.send(packet, null, false);
        return true;
    }

    private void flushBatch() {
        ClientConnection conn = batch;
        batch = null;
        if (conn != null && conn.isOpen()) conn.flush();
    }

    private boolean falling() {
        return eligible() && !mc.player.isOnGround() && mc.player.fallDistance > 0;
    }

    private boolean eligible() {
        return mc.player != null && mc.world != null && mc.currentScreen == null && !mc.player.isUsingItem()
                && !mc.player.isTouchingWater() && !mc.player.isInLava() && !mc.player.isClimbing()
                && !mc.player.hasVehicle() && !mc.player.getAbilities().flying
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                && !AutoTotem.getInstance().isSwapping();
    }

    private boolean inRange(LivingEntity entity) {
        return entity.getBoundingBox().squaredMagnitude(mc.player.getEyePos())
                <= Math.pow(mc.player.getEntityInteractionRange(), 2);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() && event.getPacket() instanceof HandSwingC2SPacket && manual && target != null && !releasing) {
            event.setCancelled(true);
        }
        if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) corrected = true;
    }

    @EventHandler
    public void onWorld(WorldChangeEvent event) {
        reset();
    }

    @EventHandler
    public void onLeave(GameLeftEvent event) {
        reset();
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        reset();
    }

    private void clear() {
        target = null;
        manual = false;
    }

    private void reset() {
        flushBatch();
        pongs.flush(connection());
        clear();
        window.reset();
        corrected = false;
    }
}
