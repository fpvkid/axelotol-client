package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Vec3d;
import axelotol.util.math.DamageUtils;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.repository.staff.StaffUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ScriptEntityApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public String name(Entity entity) {
        return entity == null ? "" : entity.getName().getString();
    }

    public String type(Entity entity) {
        return entity == null ? "" : Registries.ENTITY_TYPE.getId(entity.getType()).toString();
    }

    public int id(Entity entity) {
        return entity == null ? -1 : entity.getId();
    }

    public double dist(Entity entity) {
        if (entity == null || MC.player == null) return Double.MAX_VALUE;
        return MC.player.distanceTo(entity);
    }

    public double flatDist(Entity entity) {
        if (entity == null || MC.player == null) return Double.MAX_VALUE;
        return Math.hypot(entity.getX() - MC.player.getX(), entity.getZ() - MC.player.getZ());
    }

    public ScriptVec pos(Entity entity) {
        return entity == null ? new ScriptVec(0, 0, 0) : ScriptVec.of(entity.getEntityPos());
    }

    public ScriptVec eyes(Entity entity) {
        return entity == null ? new ScriptVec(0, 0, 0) : ScriptVec.of(entity.getEyePos());
    }

    public ScriptVec velocity(Entity entity) {
        return entity == null ? new ScriptVec(0, 0, 0) : ScriptVec.of(entity.getVelocity());
    }

    public double speed(Entity entity) {
        if (entity == null) return 0;
        Vec3d velocity = entity.getVelocity();
        return Math.hypot(velocity.x, velocity.z) * 20.0;
    }

    public double health(Entity entity) {
        return entity instanceof LivingEntity living ? living.getHealth() : 0;
    }

    public double maxHealth(Entity entity) {
        return entity instanceof LivingEntity living ? living.getMaxHealth() : 0;
    }

    public double absorption(Entity entity) {
        return entity instanceof LivingEntity living ? living.getAbsorptionAmount() : 0;
    }

    public int armor(Entity entity) {
        return entity instanceof LivingEntity living ? living.getArmor() : 0;
    }

    public double yaw(Entity entity) {
        return entity == null ? 0 : entity.getYaw();
    }

    public double pitch(Entity entity) {
        return entity == null ? 0 : entity.getPitch();
    }

    public double width(Entity entity) {
        return entity == null ? 0 : entity.getWidth();
    }

    public double height(Entity entity) {
        return entity == null ? 0 : entity.getHeight();
    }

    public boolean alive(Entity entity) {
        return entity != null && entity.isAlive();
    }

    public boolean onGround(Entity entity) {
        return entity != null && entity.isOnGround();
    }

    public boolean sneaking(Entity entity) {
        return entity != null && entity.isSneaking();
    }

    public boolean sprinting(Entity entity) {
        return entity != null && entity.isSprinting();
    }

    public boolean invisible(Entity entity) {
        return entity != null && entity.isInvisible();
    }

    public boolean visible(Entity entity) {
        return entity != null && MC.player != null && MC.player.canSee(entity);
    }

    public boolean isPlayer(Entity entity) {
        return entity instanceof PlayerEntity;
    }

    public boolean isLiving(Entity entity) {
        return entity instanceof LivingEntity;
    }

    public boolean isMob(Entity entity) {
        return entity instanceof MobEntity;
    }

    public boolean isHostile(Entity entity) {
        return entity instanceof MobEntity && !(entity instanceof AnimalEntity);
    }

    public boolean isItem(Entity entity) {
        return entity instanceof ItemEntity;
    }

    public boolean isSelf(Entity entity) {
        return entity != null && entity == MC.player;
    }

    public boolean friend(Entity entity) {
        return entity instanceof PlayerEntity && FriendUtils.isFriend(name(entity));
    }

    public boolean staff(Entity entity) {
        return entity instanceof PlayerEntity && StaffUtils.isStaff(name(entity));
    }

    public String held(Entity entity) {
        return entity instanceof LivingEntity living ? item(living.getEquippedStack(EquipmentSlot.MAINHAND)) : "";
    }

    public String offhand(Entity entity) {
        return entity instanceof LivingEntity living ? item(living.getEquippedStack(EquipmentSlot.OFFHAND)) : "";
    }

    public String gear(Entity entity, String slot) {
        if (!(entity instanceof LivingEntity living)) return "";
        return item(living.getEquippedStack(equipment(slot)));
    }

    public String stackOf(Entity entity) {
        return entity instanceof ItemEntity item ? item(item.getStack()) : "";
    }

    public int effect(Entity entity, String effectId) {
        if (!(entity instanceof LivingEntity living) || effectId == null) return 0;
        String target = effectId.toLowerCase(Locale.ROOT);
        for (StatusEffectInstance instance : living.getStatusEffects()) {
            if (effectName(instance).equals(target)) return instance.getAmplifier() + 1;
        }
        return 0;
    }

    public List<String> effects(Entity entity) {
        List<String> names = new ArrayList<>();
        if (!(entity instanceof LivingEntity living)) return names;
        for (StatusEffectInstance instance : living.getStatusEffects()) {
            names.add(effectName(instance));
        }
        return names;
    }

    public double crystalDamage(double x, double y, double z, Entity entity) {
        if (!(entity instanceof LivingEntity living)) return 0;
        return DamageUtils.calculateDamage(new Vec3d(x, y, z), living);
    }

    public double exposure(double x, double y, double z, Entity entity) {
        return entity == null ? 0 : DamageUtils.getExposure(new Vec3d(x, y, z), entity);
    }

    public Entity byName(String playerName) {
        if (MC.world == null || playerName == null) return null;
        for (PlayerEntity player : MC.world.getPlayers()) {
            if (player.getName().getString().equalsIgnoreCase(playerName)) return player;
        }
        return null;
    }

    public Entity byId(int entityId) {
        return MC.world == null ? null : MC.world.getEntityById(entityId);
    }

    public List<Entity> all(double radius) {
        return collect(radius, entity -> entity != MC.player);
    }

    public List<Entity> players(double radius) {
        return collect(radius, entity -> entity instanceof PlayerEntity && entity != MC.player);
    }

    public List<Entity> hostiles(double radius) {
        return collect(radius, this::isHostile);
    }

    public List<Entity> animals(double radius) {
        return collect(radius, entity -> entity instanceof AnimalEntity);
    }

    public List<Entity> items(double radius) {
        return collect(radius, entity -> entity instanceof ItemEntity);
    }

    public List<Entity> living(double radius) {
        return collect(radius, entity -> entity instanceof LivingEntity && entity != MC.player);
    }

    public List<Entity> ofType(String typeId, double radius) {
        String target = typeId == null ? "" : (typeId.contains(":") ? typeId : "minecraft:" + typeId).toLowerCase(Locale.ROOT);
        return collect(radius, entity -> type(entity).equals(target));
    }

    public Entity closest(List<?> list) {
        if (list == null || list.isEmpty()) return null;
        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Object item : list) {
            Entity e = unwrapEntity(item);
            if (e == null) continue;
            double d = dist(e);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    public Entity weakest(List<?> list) {
        if (list == null || list.isEmpty()) return null;
        Entity best = null;
        double bestHp = Double.MAX_VALUE;
        for (Object item : list) {
            Entity e = unwrapEntity(item);
            if (e == null) continue;
            double hp = health(e) + absorption(e);
            if (hp < bestHp) {
                bestHp = hp;
                best = e;
            }
        }
        return best;
    }

    private static Entity unwrapEntity(Object raw) {
        if (raw instanceof org.mozilla.javascript.Wrapper w) raw = w.unwrap();
        return raw instanceof Entity e ? e : null;
    }

    private List<Entity> collect(double radius, java.util.function.Predicate<Entity> filter) {
        List<Entity> found = new ArrayList<>();
        if (MC.world == null || MC.player == null) return found;
        double limit = radius <= 0 ? Double.MAX_VALUE : radius;
        for (Entity entity : MC.world.getEntities()) {
            if (!filter.test(entity) || dist(entity) > limit) continue;
            found.add(entity);
        }
        found.sort(Comparator.comparingDouble(this::dist));
        return found;
    }

    private static String effectName(StatusEffectInstance instance) {
        return instance.getEffectType().getKey().map(key -> key.getValue().getPath()).orElse("");
    }

    private static String item(ItemStack stack) {
        return stack == null || stack.isEmpty() ? "" : Registries.ITEM.getId(stack.getItem()).toString();
    }

    private static EquipmentSlot equipment(String slot) {
        if (slot == null) return EquipmentSlot.MAINHAND;
        return switch (slot.toLowerCase(Locale.ROOT)) {
            case "head", "helmet" -> EquipmentSlot.HEAD;
            case "chest", "chestplate" -> EquipmentSlot.CHEST;
            case "legs", "leggings" -> EquipmentSlot.LEGS;
            case "feet", "boots" -> EquipmentSlot.FEET;
            case "offhand" -> EquipmentSlot.OFFHAND;
            default -> EquipmentSlot.MAINHAND;
        };
    }
}
