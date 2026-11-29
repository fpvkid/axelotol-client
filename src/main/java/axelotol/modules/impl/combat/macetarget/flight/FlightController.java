package axelotol.modules.impl.combat.macetarget.flight;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.macetarget.prediction.TargetPredictor;
import axelotol.modules.impl.combat.macetarget.state.MaceState.Stage;

@Getter
@Setter
public class FlightController {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private final TargetPredictor predictor;
    private boolean predictionEnabled = true;
    private float height = 30.0f;

    public FlightController(TargetPredictor predictor) {
        this.predictor = predictor;
    }

    public Vec3d getTargetPosition(LivingEntity target, Stage stage) {
        if (target == null) return Vec3d.ZERO;
        if (predictionEnabled && predictor.isMoving()) {
            return predictor.getPredictedPosition(target, stage).add(0.0, target.getHeight() * 0.6, 0.0);
        }
        return target.getBoundingBox().getCenter();
    }

    public Angle calculateAngle(LivingEntity target, Stage stage) {
        if (target == null || mc.player == null) {
            return MathAngle.cameraAngle();
        }
        Vec3d eye = mc.player.getEyePos();
        Vec3d targetPos = getTargetPosition(target, stage);

        return switch (stage) {
            case FLYING_UP -> {
                double dy = mc.player.getY() - target.getY();
                double remainingY = Math.max(8.0, height - Math.max(0.0, dy) + 6.0);
                Vec3d apex = new Vec3d(targetPos.x, mc.player.getY() + remainingY, targetPos.z);
                Angle angle = MathAngle.fromVec3d(apex.subtract(eye));
                if (dy < height * 0.5f) {
                    angle.setPitch(MathHelper.clamp(angle.getPitch(), -82.0f, -55.0f));
                }
                yield angle;
            }
            case TARGETTING -> MathAngle.fromVec3d(targetPos.subtract(eye));
            case ATTACKING -> {
                Box box = target.getBoundingBox().contract(0.05);
                Vec3d lead = predictionEnabled ? predictor.getSmoothedVelocity().multiply(0.65) : Vec3d.ZERO;
                Vec3d bestPoint = new Vec3d(
                        MathHelper.clamp(eye.x + lead.x, box.minX, box.maxX),
                        MathHelper.clamp(eye.y + mc.player.getVelocity().y * 0.35, box.minY + target.getHeight() * 0.35, box.maxY),
                        MathHelper.clamp(eye.z + lead.z, box.minZ, box.maxZ)
                );
                yield MathAngle.fromVec3d(bestPoint.subtract(eye));
            }
            default -> MathAngle.cameraAngle();
        };
    }
}
