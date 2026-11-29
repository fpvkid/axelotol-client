package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import axelotol.modules.impl.combat.AntiBot;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.util.network.Interact;
import axelotol.util.repository.friend.FriendUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

public final class ScriptCombatApi {
    private static final Deque<Long> CLICKS = new ArrayDeque<>();

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public LivingEntity target() {
        LivingEntity t = kkkkk.target;
        return t != null && t.isAlive() ? t : null;
    }

    public LivingEntity auraTarget() {
        return target();
    }

    public Entity crosshair() {
        MinecraftClient mc = mc();
        if (mc == null || !(mc.crosshairTarget instanceof EntityHitResult hit)) return null;
        return hit.getEntity();
    }

    public boolean inCombat() {
        LivingEntity t = target();
        if (t != null) return true;
        MinecraftClient mc = mc();
        return mc != null && mc.player != null && mc.player.hurtTime > 0;
    }

    public boolean attacking() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null && aura.isState() && aura.isAttacking();
    }

    public double reach() {
        kkkkk aura = kkkkk.getInstance();
        return aura != null ? aura.attackRange.getValue() : 3.0;
    }

    public double cooldown() {
        MinecraftClient mc = mc();
        return mc != null && mc.player != null ? mc.player.getAttackCooldownProgress(0.5f) : 0;
    }

    public boolean canCrit() {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null) return false;
        var p = mc.player;
        return !p.isOnGround()
                && p.fallDistance > 0.0f
                && !p.isClimbing()
                && !p.isTouchingWater()
                && !p.hasStatusEffect(StatusEffects.BLINDNESS)
                && !p.hasVehicle()
                && p.getAttackCooldownProgress(0.5f) > 0.9f;
    }

    public int hurtTime() {
        MinecraftClient mc = mc();
        return mc != null && mc.player != null ? mc.player.hurtTime : 0;
    }

    public int targetHurtTime() {
        LivingEntity t = target();
        return t == null ? 0 : t.hurtTime;
    }

    public double targetHealth() {
        LivingEntity t = target();
        return t == null ? 0 : t.getHealth() + t.getAbsorptionAmount();
    }

    public String targetName() {
        LivingEntity t = target();
        return t == null ? "" : t.getName().getString();
    }

    public double targetDistance() {
        LivingEntity t = target();
        MinecraftClient mc = mc();
        if (t == null || mc == null || mc.player == null) return -1;
        return mc.player.distanceTo(t);
    }

    public boolean isBot(Entity entity) {
        return entity instanceof PlayerEntity player && AntiBot.isBot(player);
    }

    public boolean isFriend(Entity entity) {
        return entity != null && FriendUtils.isFriend(entity.getName().getString());
    }

    public boolean isEnemy(Entity entity) {
        MinecraftClient mc = mc();
        if (!(entity instanceof PlayerEntity player) || mc == null || mc.player == null) return false;
        if (player == mc.player || !player.isAlive()) return false;
        return !isFriend(player) && !isBot(player);
    }

    public List<PlayerEntity> enemies(double range) {
        List<PlayerEntity> result = new ArrayList<>();
        MinecraftClient mc = mc();
        if (mc == null || mc.world == null || mc.player == null) return result;
        double maxSq = range * range;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!isEnemy(player)) continue;
            if (mc.player.squaredDistanceTo(player) <= maxSq) result.add(player);
        }
        result.sort(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(p)));
        return result;
    }

    public PlayerEntity nearest(double range) {
        List<PlayerEntity> list = enemies(range);
        return list.isEmpty() ? null : list.getFirst();
    }

    public int totems() {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null) return 0;
        int total = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            var stack = inv.getStack(i);
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) total += stack.getCount();
        }
        return total;
    }

    public void attack(Entity entity) {
        MinecraftClient mc = mc();
        if (entity == null || mc == null || mc.player == null || mc.interactionManager == null) return;
        mc.interactionManager.attackEntity(mc.player, entity);
        mc.player.swingHand(Hand.MAIN_HAND);
        recordClick();
    }

    public void attackSafe(Entity entity, boolean swing) {
        if (entity == null) return;
        Interact.attack(entity, swing);
        recordClick();
    }

    public void swing() {
        MinecraftClient mc = mc();
        if (mc != null && mc.player != null) mc.player.swingHand(Hand.MAIN_HAND);
    }

    public void recordClick() {
        long now = System.currentTimeMillis();
        synchronized (CLICKS) {
            CLICKS.addLast(now);
            prune(now);
        }
    }

    public int cps() {
        long now = System.currentTimeMillis();
        synchronized (CLICKS) {
            prune(now);
            return CLICKS.size();
        }
    }

    private static void prune(long now) {
        while (!CLICKS.isEmpty() && now - CLICKS.peekFirst() > 1000L) CLICKS.removeFirst();
    }
}
