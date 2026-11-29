package axelotol.modules.impl.movement;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.move.MoveUtil;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "WaterSpeed", category = ModuleCategory.MOVEMENT, description = "Ускоряет движение в воде")
public class WaterSpeed extends ModuleStructure {

    public static WaterSpeed getInstance() {
        return Instance.get(WaterSpeed.class);
    }

    SliderSettings speed = new SliderSettings("Скорость", "Горизонтальная скорость плавания")
            .range(1.0f, 5.0f)
            .setValue(1.5f);

    SliderSettings verticalSpeed = new SliderSettings("Вертикальная скорость", "Вертикальная скорость плавания")
            .range(1.0f, 3.0f)
            .setValue(1.2f);

    BooleanSetting swimOnly = new BooleanSetting("Только при плавании", "Ускоряет только в режиме плавания (анимации)").setValue(true);

    public WaterSpeed() {
        super();
        settings(speed, verticalSpeed, swimOnly);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) return;

        if (mc.player.isTouchingWater()) {
            if (swimOnly.isValue() && !mc.player.isSwimming()) return;

            double horizontalSpeed = speed.getValue() * 0.15;
            double[] motion = MoveUtil.calculateDirection(horizontalSpeed);
            if (MoveUtil.hasPlayerMovement()) {
                mc.player.setVelocity(motion[0], mc.player.getVelocity().y, motion[1]);
            }

            if (mc.options.jumpKey.isPressed()) {
                mc.player.setVelocity(mc.player.getVelocity().x, verticalSpeed.getValue() * 0.2, mc.player.getVelocity().z);
            } else if (mc.options.sneakKey.isPressed()) {
                mc.player.setVelocity(mc.player.getVelocity().x, -verticalSpeed.getValue() * 0.2, mc.player.getVelocity().z);
            }
        }
    }
}
