package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ScriptPlayerApi {
    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public boolean present() {
        MinecraftClient mc = mc();
        return mc != null && mc.player != null && mc.world != null;
    }

    public String name() {
        return present() ? mc().player.getName().getString() : "";
    }

    public String uuid() {
        return present() ? mc().player.getUuidAsString() : "";
    }

    public double x() {
        return present() ? mc().player.getX() : 0;
    }

    public double y() {
        return present() ? mc().player.getY() : 0;
    }

    public double z() {
        return present() ? mc().player.getZ() : 0;
    }

    public ScriptVec pos() {
        return present() ? ScriptVec.of(mc().player.getEntityPos()) : new ScriptVec(0, 0, 0);
    }

    public ScriptVec eyes() {
        return present() ? ScriptVec.of(mc().player.getEyePos()) : new ScriptVec(0, 0, 0);
    }

    public ScriptVec velocity() {
        return present() ? ScriptVec.of(mc().player.getVelocity()) : new ScriptVec(0, 0, 0);
    }

    public double yaw() {
        return present() ? mc().player.getYaw() : 0;
    }

    public double pitch() {
        return present() ? mc().player.getPitch() : 0;
    }

    public double health() {
        return present() ? mc().player.getHealth() : 0;
    }

    public double maxHealth() {
        return present() ? mc().player.getMaxHealth() : 20;
    }

    public double absorption() {
        return present() ? mc().player.getAbsorptionAmount() : 0;
    }

    public double totalHealth() {
        return health() + absorption();
    }

    public int hunger() {
        return present() ? mc().player.getHungerManager().getFoodLevel() : 0;
    }

    public double saturation() {
        return present() ? mc().player.getHungerManager().getSaturationLevel() : 0;
    }

    public int level() {
        return present() ? mc().player.experienceLevel : 0;
    }

    public double xp() {
        return present() ? mc().player.experienceProgress : 0;
    }

    public int armor() {
        return present() ? mc().player.getArmor() : 0;
    }

    public int air() {
        return present() ? mc().player.getAir() : 0;
    }

    public int hurtTime() {
        return present() ? mc().player.hurtTime : 0;
    }

    public int age() {
        return present() ? mc().player.age : 0;
    }

    public double fallDistance() {
        return present() ? mc().player.fallDistance : 0;
    }

    public double speed() {
        if (!present()) return 0;
        Vec3d v = mc().player.getVelocity();
        return Math.hypot(v.x, v.z) * 20.0;
    }

    public boolean onGround() {
        return present() && mc().player.isOnGround();
    }

    public boolean inWater() {
        return present() && mc().player.isTouchingWater();
    }

    public boolean inLava() {
        return present() && mc().player.isInLava();
    }

    public boolean sprinting() {
        return present() && mc().player.isSprinting();
    }

    public boolean sneaking() {
        return present() && mc().player.isSneaking();
    }

    public boolean swimming() {
        return present() && mc().player.isSwimming();
    }

    public boolean gliding() {
        return present() && mc().player.isGliding();
    }

    public boolean usingItem() {
        return present() && mc().player.isUsingItem();
    }

    public int useTicks() {
        return present() ? mc().player.getItemUseTime() : 0;
    }

    public double cooldown() {
        return present() ? mc().player.getAttackCooldownProgress(0.5f) : 0;
    }

    public boolean canCrit() {
        if (!present()) return false;
        var p = mc().player;
        return !p.isOnGround()
                && p.fallDistance > 0.0f
                && !p.isClimbing()
                && !p.isTouchingWater()
                && !p.hasStatusEffect(StatusEffects.BLINDNESS)
                && !p.hasVehicle()
                && p.getAttackCooldownProgress(0.5f) > 0.9f;
    }

    public String held() {
        if (!present()) return "";
        ItemStack stack = mc().player.getMainHandStack();
        return stack.isEmpty() ? "" : Registries.ITEM.getId(stack.getItem()).toString();
    }

    public String offhand() {
        if (!present()) return "";
        ItemStack stack = mc().player.getOffHandStack();
        return stack.isEmpty() ? "" : Registries.ITEM.getId(stack.getItem()).toString();
    }

    public int slot() {
        return present() ? mc().player.getInventory().getSelectedSlot() : 0;
    }

    public int totems() {
        if (!present()) return 0;
        int total = 0;
        var inv = mc().player.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) total += stack.getCount();
        }
        return total;
    }

    public List<String> effects() {
        List<String> out = new ArrayList<>();
        if (!present()) return out;
        for (StatusEffectInstance inst : mc().player.getStatusEffects()) {
            var id = Registries.STATUS_EFFECT.getId(inst.getEffectType().value());
            if (id != null) out.add(id.toString());
        }
        return out;
    }

    public boolean hasEffect(String effectId) {
        return effectAmp(effectId) >= 0;
    }

    public int effectAmp(String effectId) {
        if (!present() || effectId == null || effectId.isBlank()) return -1;
        String needle = effectId.trim().toLowerCase(Locale.ROOT);
        for (StatusEffectInstance inst : mc().player.getStatusEffects()) {
            var id = Registries.STATUS_EFFECT.getId(inst.getEffectType().value());
            if (id == null) continue;
            if (id.toString().equalsIgnoreCase(needle) || id.getPath().equalsIgnoreCase(needle)) {
                return inst.getAmplifier();
            }
        }
        return -1;
    }

    public Entity lookingAt() {
        if (!present()) return null;
        HitResult hit = mc().crosshairTarget;
        return hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
    }

    public ScriptVec lookingBlock() {
        if (!present()) return null;
        HitResult hit = mc().crosshairTarget;
        return hit instanceof BlockHitResult blockHit ? ScriptVec.of(blockHit.getBlockPos()) : null;
    }
}
