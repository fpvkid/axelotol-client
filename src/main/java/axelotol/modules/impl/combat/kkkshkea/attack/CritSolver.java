package axelotol.modules.impl.combat.kkkshkea.attack;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.Box;
import axelotol.events.api.types.EventListener;
import axelotol.util.IMinecraft;
import axelotol.util.player.PlayerSimulation;
import axelotol.util.string.PlayerInteractionHelper;

public final class CritSolver implements IMinecraft {

    public enum Environment {
        NATURAL,
        WEB,
        WATER,
        LAVA,
        CLIMBING,
        LOW_CEILING,
        GLIDING,
        BLINDNESS,
        SLOW_FALLING,
        LEVITATION,
        VEHICLE,
        FLYING,
        RESTRICTED_POSE
    }

    public static final float MIN_FALL = 0.0f;
    private static final float MIN_FALL_STRICT = 0.0125f;
    private static final int HORIZON = 8;

    private long stateStamp = Long.MIN_VALUE;
    private Environment environment = Environment.RESTRICTED_POSE;
    private boolean webbed;
    private boolean inWater;
    private boolean lowCeiling;
    private boolean ascending;
    private boolean descending;
    private boolean airborne;
    private boolean onGround;
    private boolean climbing;
    private boolean sprinting;
    private boolean blinded;
    private boolean vanillaCritPose;
    private float fallDistance;

    private final boolean[] futureCrit = new boolean[HORIZON + 1];
    private final boolean[] futureValid = new boolean[HORIZON + 1];

    public void invalidate() {
        stateStamp = Long.MIN_VALUE;
        for (int i = 0; i <= HORIZON; i++) {
            futureValid[i] = false;
        }
    }

    private void sync() {
        if (mc.player == null || mc.world == null) {
            environment = Environment.RESTRICTED_POSE;
            return;
        }
        long stamp = mc.player.age;
        if (stamp == stateStamp
                && onGround == mc.player.isOnGround()
                && Math.abs(fallDistance - (float) mc.player.fallDistance) <= 1.0E-4f
                && sprinting == (mc.player.isSprinting() || EventListener.serverSprint)) {
            return;
        }
        stateStamp = stamp;
        for (int i = 0; i <= HORIZON; i++) {
            futureValid[i] = false;
        }

        onGround = mc.player.isOnGround();
        airborne = !onGround;
        fallDistance = (float) mc.player.fallDistance;
        double vy = mc.player.getVelocity().y;
        ascending = airborne && vy > 0.01;
        descending = airborne && (vy <= 0.0 || fallDistance > 0.0f);

        climbing = mc.player.isClimbing();
        sprinting = mc.player.isSprinting() || EventListener.serverSprint;
        blinded = mc.player.hasStatusEffect(StatusEffects.BLINDNESS);
        webbed = computeWebbed();
        boolean touchingWater = mc.player.isTouchingWater() || mc.player.isSubmergedInWater() || mc.player.isSwimming();
        boolean bobbingOnWater = !onGround && !touchingWater && fallDistance <= 0.01f
                && (mc.world.getFluidState(mc.player.getBlockPos()).isIn(FluidTags.WATER)
                || mc.world.getFluidState(mc.player.getBlockPos().down()).isIn(FluidTags.WATER)
                && mc.player.getY() - Math.floor(mc.player.getY()) <= 0.45);
        inWater = touchingWater || bobbingOnWater;
        lowCeiling = onGround && computeLowCeiling();
        environment = computeEnvironment();

        vanillaCritPose = !onGround
                && fallDistance > 0.0f
                && !climbing
                && !mc.player.isTouchingWater()
                && !blinded
                && !mc.player.hasVehicle();
    }

    private boolean computeWebbed() {
        Box body = mc.player.getBoundingBox().contract(1.0E-3);
        return PlayerInteractionHelper.isBoxInBlock(body, Blocks.COBWEB)
                || PlayerInteractionHelper.isBoxInBlock(body, Blocks.POWDER_SNOW);
    }

    private boolean computeLowCeiling() {
        Box jumpSpace = mc.player.getBoundingBox().offset(0.0, 0.62, 0.0).contract(1.0E-3);
        return mc.world.getBlockCollisions(mc.player, jumpSpace).iterator().hasNext();
    }

    private Environment computeEnvironment() {
        if (webbed) return Environment.WEB;
        if (inWater) return Environment.WATER;
        if (mc.player.isInLava()) return Environment.LAVA;
        if (mc.player.isClimbing()) return Environment.CLIMBING;
        if (mc.player.isGliding()) return Environment.GLIDING;
        if (mc.player.hasVehicle()) return Environment.VEHICLE;
        if (mc.player.getAbilities().flying) return Environment.FLYING;
        if (mc.player.hasStatusEffect(StatusEffects.BLINDNESS)) return Environment.BLINDNESS;
        if (mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)) return Environment.SLOW_FALLING;
        if (mc.player.hasStatusEffect(StatusEffects.LEVITATION)) return Environment.LEVITATION;
        if (onGround && !PlayerInteractionHelper.canChangeIntoPose(EntityPose.STANDING, mc.player.getEntityPos())) {
            return Environment.RESTRICTED_POSE;
        }
        if (lowCeiling) return Environment.LOW_CEILING;
        return Environment.NATURAL;
    }

    public Environment environment() {
        sync();
        return environment;
    }

    public boolean isNatural() {
        return environment() == Environment.NATURAL;
    }

    public boolean cannotCritHere() {
        sync();
        return environment == Environment.WEB
                || environment == Environment.WATER
                || environment == Environment.LAVA
                || environment == Environment.CLIMBING
                || environment == Environment.BLINDNESS
                || effectPreventsCrit()
                || environment == Environment.VEHICLE
                || environment == Environment.FLYING
                || environment == Environment.RESTRICTED_POSE;
    }

    public boolean isWebbed() {
        sync();
        return webbed;
    }

    public boolean isInWater() {
        sync();
        return inWater;
    }

    public boolean isAscending() {
        sync();
        return ascending;
    }

    public boolean isDescending() {
        sync();
        return descending;
    }

    public boolean isAirborne() {
        sync();
        return airborne;
    }

    public boolean isOnGround() {
        sync();
        return onGround;
    }

    public boolean isSprinting() {
        sync();
        return sprinting;
    }

    public float fallDistance() {
        sync();
        return fallDistance;
    }

    public boolean isCritPositionNow() {
        sync();
        return vanillaCritPose;
    }

    public boolean isVanillaCritNow() {
        sync();
        return vanillaCritPose && !sprinting;
    }

    public boolean isStrictCritNow() {
        sync();
        return vanillaCritPose && fallDistance > MIN_FALL_STRICT;
    }

    public boolean willBeCritIn(int ticks) {
        if (ticks <= 0) {
            return isCritPositionNow();
        }
        sync();
        if (ticks > HORIZON || environment != Environment.NATURAL
                && environment != Environment.SLOW_FALLING && environment != Environment.LEVITATION) {
            return false;
        }
        if (futureValid[ticks]) {
            return futureCrit[ticks];
        }
        PlayerSimulation sim = PlayerSimulation.simulateLocalPlayer(ticks);
        boolean result = sim.fallDistance > 0.0f
                && !sim.onGround
                && !sim.isClimbing()
                && !sim.player.isTouchingWater()
                && !sim.hasStatusEffect(StatusEffects.BLINDNESS)
                && !sim.player.hasVehicle();
        futureCrit[ticks] = result;
        futureValid[ticks] = true;
        return result;
    }

    public boolean willBeCritWithin(int ticks) {
        for (int i = 0; i <= Math.min(ticks, HORIZON); i++) {
            if (willBeCritIn(i)) {
                return true;
            }
        }
        return false;
    }

    public boolean canRecoverFall() {
        sync();
        return environment == Environment.NATURAL && !lowCeiling;
    }

    public boolean cannotCritEvenFalling() {
        sync();
        return environment == Environment.WEB
                || environment == Environment.WATER
                || environment == Environment.LAVA
                || environment == Environment.CLIMBING
                || environment == Environment.BLINDNESS
                || effectPreventsCrit()
                || environment == Environment.VEHICLE
                || environment == Environment.FLYING
                || lowCeiling;
    }

    public boolean isRisingPhase() {
        sync();
        return airborne && !vanillaCritPose && mc.player != null && (mc.player.getVelocity().y > -0.01 || fallDistance <= 0.0f);
    }

    private boolean effectPreventsCrit() {
        return (environment == Environment.SLOW_FALLING || environment == Environment.LEVITATION)
                && !vanillaCritPose;
    }

    public int ticksUntilCrit() {
        sync();
        for (int i = 0; i <= HORIZON; i++) {
            if (willBeCritIn(i)) {
                return i;
            }
        }
        return -1;
    }

    public String debugState() {
        sync();
        return String.format(java.util.Locale.US,
                "env=%s g=%b fall=%.3f asc=%b desc=%b critNow=%b wc1=%b tCrit=%d rec=%b",
                environment.name(), onGround, fallDistance, ascending, descending,
                vanillaCritPose, willBeCritIn(1), ticksUntilCrit(), canRecoverFall());
    }
}
