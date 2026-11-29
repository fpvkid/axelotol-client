package axelotol.modules.impl.render;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;

@FunctionRegister(name = "Spijner", category = ModuleCategory.RENDER, description = "Визуально вращает модель персонажа на 360 градусов", extendedAccess = true)
public class Spijner extends ModuleStructure {
    private static Spijner instance;

    public final SliderSettings speed = new SliderSettings("Скорость", "Скорость вращения персонажа")
            .range(1f, 40f).setValue(10f);
    public final SelectSetting mode = new SelectSetting("Режим", "Направление вращения")
            .value("По часовой", "Против часовой", "Туда-обратно").selected("По часовой");
    public final BooleanSetting f5Only = new BooleanSetting("Только в F5", "Вращать только при виде от 3-го лица").setValue(true);
    public final BooleanSetting inGui = new BooleanSetting("В инвентаре", "Вращать модель в окне инвентаря").setValue(false);
    public final BooleanSetting pitch = new BooleanSetting("Наклон", "Покачивание по вертикали").setValue(false);
    public final SliderSettings pitchSpeed = new SliderSettings("Скорость наклона", "Частота покачивания")
            .range(0.5f, 5f).setValue(1.5f);
    public final SliderSettings pitchAngle = new SliderSettings("Угол наклона", "Максимальный угол наклона")
            .range(5f, 45f).setValue(15f);

    private float yaw;
    private long lastTime = -1L;

    public Spijner() {
        instance = this;
        settings(speed, mode, f5Only, inGui, pitch, pitchSpeed, pitchAngle);
    }

    public static Spijner getInstance() {
        return instance;
    }

    public float getYaw() {
        long now = System.currentTimeMillis();
        if (lastTime == -1L || (mc != null && mc.isPaused())) {
            lastTime = now;
            return yaw;
        }
        float dt = Math.min((now - lastTime) / 1000f, 0.1f);
        lastTime = now;
        float spd = speed.getValue() * 36f;
        String m = mode.getSelected();
        if ("Против часовой".equals(m)) {
            yaw = (yaw - spd * dt) % 360f;
        } else if ("Туда-обратно".equals(m)) {
            yaw = (float) (Math.sin(now * 0.001 * speed.getValue()) * 180f);
        } else {
            yaw = (yaw + spd * dt) % 360f;
        }
        return yaw;
    }

    public void applyTransform(MatrixStack matrices) {
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(getYaw()));
        if (pitch.isValue()) {
            float p = (float) Math.sin(System.currentTimeMillis() * 0.001 * pitchSpeed.getValue()) * pitchAngle.getValue();
            matrices.translate(0f, 0.9f, 0f);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p));
            matrices.translate(0f, -0.9f, 0f);
        }
    }
}
