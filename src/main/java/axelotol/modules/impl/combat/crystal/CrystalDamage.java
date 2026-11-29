package axelotol.modules.impl.combat.crystal;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;
import axelotol.util.IMinecraft;

public final class CrystalDamage implements IMinecraft {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private CrystalDamage() {}

    public static float damage(Vec3d source, LivingEntity entity, Box box, BlockPos ignored, BlockPos virtual) {
        return damage(source, entity, box, ignored, virtual, 6);
    }

    public static float damage(Vec3d source, LivingEntity entity, Box box, BlockPos ignored, BlockPos virtual, float power) {
        return damage(source, entity, box, ignored, virtual, power, null);
    }

    public static float damage(Vec3d source, LivingEntity entity, Box box, BlockPos ignored, BlockPos virtual, float power, BlockPos opened) {
        return damage(source, entity, box, ignored, virtual, power, opened, false);
    }

    public record DefenseProfile(float armor, float toughness, int resistance, int protection, int difficulty) {
        public static DefenseProfile of(LivingEntity entity) {
            int resistance = entity.hasStatusEffect(StatusEffects.RESISTANCE)
                    ? entity.getStatusEffect(StatusEffects.RESISTANCE).getAmplifier() + 1 : 0;
            int protection = CrystalDamage.protection(entity);
            float armor = Math.max(entity.getArmor(), (float) entity.getAttributeValue(EntityAttributes.ARMOR));
            float toughness = (float) entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
            int difficulty = (entity instanceof PlayerEntity && mc.world != null
                    ? mc.world.getDifficulty() : Difficulty.NORMAL).getId();
            return new DefenseProfile(armor, toughness, resistance, protection, difficulty);
        }
    }

    public static float maxDamage(Vec3d source, LivingEntity entity, Box box, float power) {
        if (mc.world == null || entity == null || box == null || entity.isInvulnerable() || entity.isSpectator()
                || entity instanceof PlayerEntity player && player.isCreative()) return 0;
        Vec3d feet = new Vec3d((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5);
        double distance = feet.distanceTo(source);
        float rawMax = raw(distance, 1.0, power);
        if (rawMax <= 0.05f) return 0;
        DefenseProfile def = DefenseProfile.of(entity);
        if (def.resistance >= 5) return 0;
        return reduce(rawMax, def.armor, def.toughness, def.resistance, def.protection, def.difficulty);
    }

    public static float damage(Vec3d source, LivingEntity entity, Box box, BlockPos ignored, BlockPos virtual,
                               float power, BlockPos opened, boolean ignoreDestructibleTerrain) {
        if (mc.world == null || entity == null || box == null || entity.isInvulnerable() || entity.isSpectator()
                || entity instanceof PlayerEntity player && player.isCreative()) return 0;
        DefenseProfile def = DefenseProfile.of(entity);
        return damageWithProfile(source, entity, box, def, ignored, virtual, power, opened, ignoreDestructibleTerrain);
    }

    public static float damageWithProfile(Vec3d source, LivingEntity entity, Box box, DefenseProfile def,
                                          BlockPos ignored, BlockPos virtual, float power, BlockPos opened,
                                          boolean ignoreDestructibleTerrain) {
        if (mc.world == null || entity == null || box == null || def == null || def.resistance >= 5) return 0;
        Vec3d feet = new Vec3d((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5);
        double distance = feet.distanceTo(source);
        float rawMax = raw(distance, 1.0, power);
        if (rawMax <= 0.05f) return 0;
        float maxPossible = reduce(rawMax, def.armor, def.toughness, def.resistance, def.protection, def.difficulty);
        if (maxPossible <= 0.05f) return 0;
        double exposure = exposure(source, entity, box, ignored, virtual, opened, power, ignoreDestructibleTerrain);
        if (exposure <= 0.0) return 0;
        if (exposure >= 0.999) return maxPossible;
        return reduce(raw(distance, exposure, power), def.armor, def.toughness, def.resistance, def.protection, def.difficulty);
    }

    private static int protection(LivingEntity entity) {
        int protection = 0;
        for (EquipmentSlot slot : ARMOR) {
            var enchants = entity.getEquippedStack(slot).getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
            for (var enchant : enchants.getEnchantments()) {
                if (enchant.matchesKey(Enchantments.PROTECTION)) protection += enchants.getLevel(enchant);
                if (enchant.matchesKey(Enchantments.BLAST_PROTECTION)) protection += 2 * enchants.getLevel(enchant);
            }
        }
        return protection;
    }

    public static float raw(double distance, double exposure) {
        return raw(distance, exposure, 6);
    }

    public static float raw(double distance, double exposure, float power) {
        if (power <= 0 || distance > power * 2) return 0;
        double impact = (1 - Math.max(0, distance) / (power * 2)) * Math.clamp(exposure, 0, 1);
        return (float) ((impact * impact + impact) * 7 * power + 1);
    }

    public static float reduce(float damage, float armor, float toughness, int resistance, int protection, int difficulty) {
        if (difficulty == 0) return 0;
        if (difficulty == 1) damage = Math.min(damage, damage / 2 + 1);
        if (difficulty == 3) damage *= 1.5f;
        float reduction = Math.clamp(armor - damage / (2 + toughness / 4), armor * 0.2f, 20);
        damage *= 1 - reduction / 25;
        damage *= Math.max(0, 1 - Math.max(0, resistance) * 0.2f);
        return Math.max(0, damage * (1 - Math.clamp(protection, 0, 20) / 25f));
    }

    private static float exposure(Vec3d source, LivingEntity entity, Box box, BlockPos ignored, BlockPos virtual,
                                  BlockPos opened, float power, boolean ignoreDestructibleTerrain) {
        boolean removeSoftCover = ignoreDestructibleTerrain && !hasWaterNearSource(source);
        double dx = 1 / (box.getLengthX() * 2 + 1);
        double dy = 1 / (box.getLengthY() * 2 + 1);
        double dz = 1 / (box.getLengthZ() * 2 + 1);
        double ox = (1 - Math.floor(1 / dx) * dx) / 2;
        double oz = (1 - Math.floor(1 / dz) * dz) / 2;
        double destroyRadiusSq = power >= 6.0f ? 6.25 : 4.5;
        RaycastContext sharedCtx = new RaycastContext(source, source, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity);
        int clear = 0, count = 0;
        for (double x = 0; x <= 1; x += dx) {
            double sx = MathHelper.lerp(x, box.minX, box.maxX) + ox;
            for (double y = 0; y <= 1; y += dy) {
                double sy = MathHelper.lerp(y, box.minY, box.maxY);
                for (double z = 0; z <= 1; z += dz) {
                    Vec3d start = new Vec3d(sx, sy, MathHelper.lerp(z, box.minZ, box.maxZ) + oz);
                    boolean blocked = BlockView.raycast(start, source, sharedCtx, (ctx, pos) -> {
                        if (pos.equals(ignored) || pos.equals(opened)) return null;
                        BlockState state;
                        if (pos.equals(virtual)) {
                            state = Blocks.OBSIDIAN.getDefaultState();
                        } else {
                            state = mc.world.getBlockState(pos);
                            if (state.isAir()) return null;
                            if (removeSoftCover && state.getFluidState().isEmpty()
                                    && state.getHardness(mc.world, pos) >= 0
                                    && state.getBlock().getBlastResistance() <= 6.0f
                                    && pos.toCenterPos().squaredDistanceTo(source) <= destroyRadiusSq) {
                                return null;
                            }
                        }
                        BlockHitResult hit = mc.world.raycastBlock(start, source, pos, ctx.getBlockShape(state, mc.world, pos), state);
                        return hit == null ? null : Boolean.TRUE;
                    }, ctx -> Boolean.FALSE);
                    if (!blocked) clear++;
                    count++;
                }
            }
        }
        return count == 0 ? 0 : (float) clear / count;
    }

    public static boolean hasWaterNearSource(Vec3d source) {
        if (mc.world == null) return false;
        BlockPos center = BlockPos.ofFloored(source);
        for (BlockPos pos : BlockPos.iterate(center.add(-1, -1, -1), center.add(1, 1, 1))) {
            if (mc.world.getFluidState(pos).isIn(FluidTags.WATER)) return true;
        }
        return false;
    }

    public static boolean wouldFloodSpace(BlockPos pos) {
        if (mc.world == null || pos == null) return false;
        if (!mc.world.getFluidState(pos).isEmpty()) return true;
        if (mc.world.getFluidState(pos.up()).isIn(FluidTags.WATER)) return true;
        for (Direction side : HORIZONTAL) {
            FluidState fs = mc.world.getFluidState(pos.offset(side));
            if (fs.isIn(FluidTags.WATER) && (fs.isStill() || fs.getLevel() > 1)) return true;
        }
        return false;
    }
}
