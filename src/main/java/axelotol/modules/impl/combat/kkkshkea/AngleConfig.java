package axelotol.modules.impl.combat.kkkshkea;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.kkkshkea.impl.LinearConstructor;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AngleConfig {
    public static final AngleConfig DEFAULT = new AngleConfig(LinearConstructor.INSTANCE, true, true);
    public final boolean moveCorrection, freeCorrection;
    RotateConstructor angleSmooth;
    int resetThreshold = 1;

    public AngleConfig(boolean moveCorrection, boolean freeCorrection) {
        this(LinearConstructor.INSTANCE, moveCorrection, freeCorrection);
    }

    public AngleConfig(boolean moveCorrection) {
        this(LinearConstructor.INSTANCE, moveCorrection, true);
    }

    public AngleConfig(RotateConstructor angleSmooth, boolean moveCorrection, boolean freeCorrection) {
        this.angleSmooth = angleSmooth;
        this.moveCorrection = moveCorrection;
        this.freeCorrection = freeCorrection;
    }

    public AngleConstructor createRotationPlan(Angle angle, Vec3d vec, Entity entity, int reset) {
        return new AngleConstructor(angle, vec, entity, angleSmooth, reset, resetThreshold, moveCorrection, freeCorrection);
    }

    public AngleConstructor createRotationPlan(Angle angle, Vec3d vec, Entity entity, boolean moveCorrection, boolean freeCorrection) {
        return new AngleConstructor(angle, vec, entity, angleSmooth, 1, resetThreshold, moveCorrection, freeCorrection);
    }
}
