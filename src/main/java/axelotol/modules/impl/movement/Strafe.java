package axelotol.modules.impl.movement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConfig;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.math.TaskPriority;
import axelotol.util.move.MoveUtil;

@FunctionRegister(name = "Strafe", category = ModuleCategory.MOVEMENT, description = "Улучшает стрейфы и управление движением")
public class Strafe extends ModuleStructure {

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    public SelectSetting mode = new SelectSetting("Режим", "Выберите тип стрейфов")
            .value("FunTime", "Matrix", "Grim")
            .selected("FunTime");
    SliderSettings speed = new SliderSettings("Скорость", "Выберите скорость для стрейфа")
            .setValue(0.42F).range(0F, 1F).visible(() -> mode.isSelected("Matrix"));
    SliderSettings turnSpeed = new SliderSettings("Плавность", "Скорость поворота на сервере для обхода FunTime")
            .setValue(85F).range(25F, 180F).visible(() -> mode.isSelected("FunTime"));
    BooleanSetting autoJump = new BooleanSetting("Авто прыжок", "Автоматически прыгает при движении")
            .setValue(false).visible(() -> mode.isSelected("FunTime"));
    BooleanSetting sprint = new BooleanSetting("Авто спринт", "Поддерживает спринт при стрейфе в сторону или назад")
            .setValue(true).visible(() -> mode.isSelected("FunTime"));

    private float lastYaw, lastPitch;
    private final Angle rot = new Angle(0, 0);
    private final RotateConstructor ftRotate = new RotateConstructor("FunTimeStrafe") {
        @Override
        public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float maxYaw = turnSpeed.getValue();
            float yawStep = MathHelper.clamp(delta.getYaw(), -maxYaw, maxYaw);
            float pitchStep = MathHelper.clamp(delta.getPitch(), -maxYaw, maxYaw);
            return new Angle(currentAngle.getYaw() + yawStep, currentAngle.getPitch() + pitchStep);
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };
    private final AngleConfig ftConfig = new AngleConfig(ftRotate, true, true);

    public Strafe() {
        super();
        settings(mode, speed, turnSpeed, autoJump, sprint);
    }

    public static Strafe getInstance() {
        return Instance.get(Strafe.class);
    }

    private boolean canFunTimeStrafe() {
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return false;
        if (mc.player.hasVehicle() || mc.player.isGliding() || mc.player.isTouchingWater()
                || mc.player.isInLava() || mc.player.isClimbing() || mc.player.isSneaking()) return false;
        if (mc.player.isUsingItem()) return false;
        if (kkkkk.getInstance() != null && kkkkk.getInstance().target != null) return false;
        return MoveUtil.hasPlayerMovement();
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (!isState() || !mode.isSelected("FunTime") || !canFunTimeStrafe()) return;
        if (sprint.isValue() && !mc.player.horizontalCollision
                && mc.player.getHungerManager().getFoodLevel() > 6) {
            event.setSprinting(true);
        }
        if (autoJump.isValue() && mc.player.isOnGround()) {
            event.setJumping(true);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;

        boolean moving = MoveUtil.hasPlayerMovement();

        float yaw = mc.player.getYaw();

        if (mode.isSelected("FunTime")) {
            handleFunTimeMode();
        } else if (mode.isSelected("Matrix")) {
            handleMatrixMode(moving, yaw);
        } else if (mode.isSelected("Grim")) {
            handleGrimMode(moving, yaw);
        }

        lastYaw = yaw;
        lastPitch = 0;
    }

    private void handleFunTimeMode() {
        if (!canFunTimeStrafe()) return;
        float moveYaw = MoveUtil.moveYaw(mc.player.getYaw());
        rot.setYaw(moveYaw);
        rot.setPitch(mc.player.getPitch());
        AngleConnection.INSTANCE.rotateTo(rot, ftConfig, TaskPriority.HIGH_IMPORTANCE_1, this);
    }
    private void handleMatrixMode(boolean moving, float yaw) {
        if (moving) {
            yaw = MoveUtil.moveYaw(mc.player.getYaw());
            double motion = speed.getValue() * 1.5f;
            MoveUtil.setVelocity(motion);
        } else {
            MoveUtil.setVelocity(0);
        }
        mc.player.setVelocity(mc.player.getVelocity().x, mc.player.getVelocity().y, mc.player.getVelocity().z);
    }
    private void handleGrimMode(boolean moving, float yaw) {
        if (moving) {
            yaw = MoveUtil.moveYaw(mc.player.getYaw());
            rot.setYaw(yaw);
            rot.setPitch(mc.player.getPitch());
            if (kkkkk.getInstance().target == null) {
                AngleConnection.INSTANCE.rotateTo(rot, AngleConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_1, this);
            }
        }
    }

    @Override
    public void activate() {
        super.activate();
        lastYaw = mc.player != null ? mc.player.getYaw() : 0;
        lastPitch = mc.player != null ? mc.player.getPitch() : 0;
    }
}
