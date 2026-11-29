package axelotol.modules.impl.combat.kkkshkea;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.IMinecraft;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.player.PearlAim;
import axelotol.util.player.ThrowItem;
import axelotol.util.string.PlayerInteractionHelper;

public final class PearlFinish implements IMinecraft {
    private enum Stage { IDLE, FLIGHT, DROP, STRIKE }
    private final kkkkk aura;
    private Stage stage = Stage.IDLE;
    private ClientWorld world;
    private LivingEntity target;
    private EnderPearlEntity pearl;
    private volatile boolean teleported;
    private Vec3d origin;
    private double dropY;
    private int started;
    private int savedSlot = -1;
    private int maceSlot = -1;
    private long nextTry;

    public PearlFinish(kkkkk aura) {
        this.aura = aura;
    }

    public LivingEntity target() {
        return target;
    }

    public boolean busy() {
        return stage != Stage.IDLE;
    }

    public boolean pausesAttack() {
        return stage == Stage.FLIGHT || stage == Stage.DROP;
    }

    public void tick(LivingEntity candidate, boolean enabled, float health, float range, float selfHealth) {
        if (mc.player == null || mc.world == null) {
            reset();
            return;
        }
        if (stage == Stage.IDLE) {
            if (enabled && System.currentTimeMillis() >= nextTry) start(candidate, health, range, selfHealth);
            return;
        }
        if (!enabled || mc.world != world || !mc.player.isAlive() || !target.isAlive() || target.isRemoved()
                || mc.currentScreen != null || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty() || CombatLock.isTotemDanger()
                || mc.player.age - started > 80) {
            reset();
            return;
        }
        if (stage == Stage.FLIGHT) {
            if (!teleported || pearl == null || !pearl.isRemoved()) return;
            if (mc.player.getEntityPos().squaredDistanceTo(origin) < 4
                    || mc.player.squaredDistanceTo(target) > 25) {
                reset();
                return;
            }
            equip();
        } else if (stage == Stage.DROP) {
            if (mc.player.getEquippedStack(EquipmentSlot.CHEST).contains(DataComponentTypes.GLIDER)) return;
            if (!mc.player.isOnGround() && !mc.player.isGliding()
                    && mc.player.getY() < dropY - 0.02 && mc.player.getVelocity().y < 0) stage = Stage.STRIKE;
            if (mc.player.age - started > 12) reset();
        } else if (mc.player.age - started > 20 || mc.player.getInventory().getSelectedSlot() != maceSlot) {
            reset();
        }
    }

    private void start(LivingEntity candidate, float health, float range, float selfHealth) {
        if (candidate == null || !candidate.isAlive() || !candidate.isGliding() || !mc.player.isGliding()) return;
        if (candidate.getHealth() + candidate.getAbsorptionAmount() > health
                || mc.player.getHealth() <= Math.max(5, selfHealth)) return;
        double distance = mc.player.distanceTo(candidate);
        if (distance < 4 || distance > range || CombatLock.isUtilityBusy() || CombatLock.isTotemDanger()
                || CombatLock.isInteractionBlocked() || CombatLock.isEating() || CombatLock.hasPendingSlotRestore()) return;
        if (!ThrowItem.ready(Items.ENDER_PEARL, true) || chestSlot() < 0) return;
        int mace = InventoryUtils.findItemInHotbar(Items.MACE);
        if (mace < 0) return;
        nextTry = System.currentTimeMillis() + 250;
        Vec3d start = mc.player.getEyePos().add(0, -0.1, 0);
        Vec3d inherited = mc.player.getMovement();
        Vec3d motion = candidate.getEntityPos().subtract(candidate.lastX, candidate.lastY, candidate.lastZ);
        if (motion.lengthSquared() > 9) return;
        PearlAim.Shot shot = PearlAim.solve(start, inherited, candidate.getBoundingBox().getCenter(), motion);
        if (shot == null || shot.error() > 0.16 || !clearPath(start, shot.velocity().add(inherited), shot.ticks())) return;
        if (!CombatLock.tryLockAction(aura)) return;
        aura.onPearlHunterStart();
        origin = mc.player.getEntityPos();
        world = mc.world;
        target = candidate;
        maceSlot = mace;
        started = mc.player.age;
        teleported = false;
        pearl = null;
        stage = Stage.FLIGHT;
        if (!ThrowItem.use(Items.ENDER_PEARL, MathAngle.fromVec3d(shot.velocity()), true)) reset();
        nextTry = System.currentTimeMillis() + 4000;
    }

    private boolean clearPath(Vec3d position, Vec3d velocity, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            velocity = PearlAim.step(velocity);
            Vec3d next = position.add(velocity);
            if (mc.world.raycast(new RaycastContext(position, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.ANY, mc.player)).getType() != HitResult.Type.MISS) return false;
            position = next;
        }
        return true;
    }

    private int chestSlot() {
        for (int slot = 0; slot < 36; slot++) {
            var stack = mc.player.getInventory().getStack(slot);
            var equipped = stack.get(DataComponentTypes.EQUIPPABLE);
            if (equipped != null && equipped.slot() == EquipmentSlot.CHEST
                    && !stack.contains(DataComponentTypes.GLIDER)) return slot;
        }
        return -1;
    }

    private void equip() {
        int chest = chestSlot();
        if (chest < 0 || !mc.player.getInventory().getStack(maceSlot).isOf(Items.MACE)) {
            reset();
            return;
        }
        if (!CombatLock.tryLockAction(aura)) return;
        InventoryUtils.swap(InventoryUtils.wrapSlot(chest), 6);
        if (mc.player.getEquippedStack(EquipmentSlot.CHEST).contains(DataComponentTypes.GLIDER)) {
            reset();
            return;
        }
        savedSlot = mc.player.getInventory().getSelectedSlot();
        InventoryUtils.selectSlot(maceSlot);
        PlayerInteractionHelper.silentSlot(maceSlot);
        mc.player.stopGliding();
        Vec3d velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x, Math.min(velocity.y, -0.08), velocity.z);
        dropY = mc.player.getY();
        started = mc.player.age;
        stage = Stage.DROP;
    }

    public void onSpawn(EntitySpawnEvent event) {
        if (stage == Stage.FLIGHT && pearl == null && event.getEntity() instanceof EnderPearlEntity spawned
                && spawned.getOwner() == mc.player) pearl = spawned;
    }

    public void onPacket(PacketEvent event) {
        if (!event.isSend() && event.getPacket() instanceof PlayerPositionLookS2CPacket) teleported = true;
    }

    public void onInput(InputEvent event) {
        if (stage != Stage.DROP && stage != Stage.STRIKE) return;
        event.setDirectionalLow(false, false, false, false);
        event.setJumping(false);
        event.setSprinting(false);
    }

    public void onHit(LivingEntity entity) {
        if (stage != Stage.STRIKE || entity != target || !mc.player.getMainHandStack().isOf(Items.MACE)) return;
        NotificationCenter.notifySwap("Aura", "Комбинация: Пёрка > Нагрудник > Булава");
        reset();
    }

    public void reset() {
        if (mc.player != null && mc.world == world && savedSlot >= 0
                && mc.player.getInventory().getSelectedSlot() == maceSlot) {
            InventoryUtils.selectSlot(savedSlot);
            PlayerInteractionHelper.silentSlot(savedSlot);
        }
        stage = Stage.IDLE;
        target = null;
        pearl = null;
        world = null;
        origin = null;
        teleported = false;
        savedSlot = -1;
        maceSlot = -1;
    }
}
