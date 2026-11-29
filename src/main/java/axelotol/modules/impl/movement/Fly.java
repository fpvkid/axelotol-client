package axelotol.modules.impl.movement;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.timer.StopWatch;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "Fly", category = ModuleCategory.MOVEMENT, description = "Позволяет летать выбранным режимом")
public class Fly extends ModuleStructure {
    public static Fly getInstance() {
        return Instance.get(Fly.class);
    }

    SelectSetting mode = new SelectSetting("Режим", "Выберите режим полета")
            .value("Vanilla", "Velocity", "Matrix")
            .selected("Vanilla");

    SliderSettings speedXZ = new SliderSettings("Скорость XZ", "Горизонтальная скорость")
            .setValue(1.5F).range(0.1F, 10.0F);
    SliderSettings speedY = new SliderSettings("Скорость Y", "Вертикальная скорость")
            .setValue(1.0F).range(0.0F, 10.0F);

    @NonFinal
    StopWatch timer = new StopWatch();

    public Fly() {
        super();
        settings(mode, speedXZ, speedY);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (!state || mc.player == null || mc.world == null) return;

        if (mode.isSelected("Vanilla")) {
            mc.player.getAbilities().allowFlying = true;
            mc.player.getAbilities().flying = true;
            mc.player.getAbilities().setFlySpeed(speedXZ.getValue() * 0.05F);
        } else if (mode.isSelected("Velocity")) {
            mc.player.getAbilities().allowFlying = false;
            mc.player.getAbilities().flying = false;
            double motionY = 0.0;
            if (mc.options.jumpKey.isPressed()) {
                motionY = speedY.getValue();
            } else if (mc.options.sneakKey.isPressed()) {
                motionY = -speedY.getValue();
            }
            setMotion(speedXZ.getValue());
            Vec3d v = mc.player.getVelocity();
            mc.player.setVelocity(v.x, motionY, v.z);
        } else if (mode.isSelected("Matrix")) {
            mc.player.getAbilities().allowFlying = false;
            mc.player.getAbilities().flying = false;
            double motionY = -0.01;
            if (mc.options.jumpKey.isPressed()) {
                motionY = 0.42;
            } else if (mc.options.sneakKey.isPressed()) {
                motionY = -0.42;
            }
            setMotion(speedXZ.getValue() * 0.5f);
            Vec3d v = mc.player.getVelocity();
            mc.player.setVelocity(v.x, motionY, v.z);
        }
    }
    private void setMotion(float speed) {
        float yaw = mc.player.getYaw();
        float f = mc.player.forwardSpeed;
        float s = mc.player.sidewaysSpeed;
        float speedScale = speed / 3.0F;
        double x = 0.0;
        double z = 0.0;
        if (f != 0.0F || s != 0.0F) {
            float yawRad = yaw * ((float)Math.PI / 180.0F);
            x = -MathHelper.sin(yawRad) * speedScale * f + MathHelper.cos(yawRad) * speedScale * s;
            z = MathHelper.cos(yawRad) * speedScale * f + MathHelper.sin(yawRad) * speedScale * s;
        }
        mc.player.setVelocity(x, mc.player.getVelocity().y, z);
    }

    @Override
    public void deactivate() {
        super.deactivate();
        timer.reset();
        if (mc.player != null) {
            if (!mc.player.isCreative() && !mc.player.isSpectator()) {
                mc.player.getAbilities().allowFlying = false;
                mc.player.getAbilities().flying = false;
            }
            mc.player.getAbilities().setFlySpeed(0.05F);
        }
    }
}
