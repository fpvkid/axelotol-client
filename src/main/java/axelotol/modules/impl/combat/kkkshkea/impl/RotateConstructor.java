package axelotol.modules.impl.combat.kkkshkea.impl;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.util.IMinecraft;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;

@Getter
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public abstract class RotateConstructor implements IMinecraft {
    private static final float GCD_AT_HALF_SENS = 0.15f;

    String name;

    protected float sensScale() {
        return MathHelper.clamp(MathAngle.liveGcd() / GCD_AT_HALF_SENS, 0.92f, 1.45f);
    }

    protected float capStep(float cap) {
        return cap * sensScale();
    }

    protected float clampToward(float step, float delta) {
        if (Math.abs(delta) <= 1.0E-4f) return 0f;
        if (step * delta <= 0f) {
            step = Math.copySign(Math.min(Math.abs(delta), Math.max(0.08f, Math.abs(step))), delta);
        }
        return delta >= 0f ? MathHelper.clamp(step, 0f, delta) : MathHelper.clamp(step, delta, 0f);
    }

    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle) {
        return limitAngleChange(currentAngle, targetAngle, null, null);
    }

    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d) {
        return limitAngleChange(currentAngle, targetAngle, vec3d, null);
    }

    public void reset() {
    }

    public abstract Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity);

    public abstract Vec3d randomValue();
}
