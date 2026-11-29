package axelotol.modules.impl.movement;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.move.MoveUtil;
import axelotol.util.timer.StopWatch;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "Jesus", category = ModuleCategory.MOVEMENT, description = "Позволяет передвигаться по воде")
public class Jesus extends ModuleStructure {

    SelectSetting mode = new SelectSetting("Режим", "Выберите режим передвижения по воде")
            .value("Matrix", "Grim OLD")
            .selected("Matrix");

    StopWatch timer = new StopWatch();

    @NonFinal
    boolean isMoving;

    @NonFinal
    int tickCounter = 0;

    float melonBallSpeed = 0.44F;

    public Jesus() {
        super();
        settings(mode);
    }

    @Override
    public void deactivate() {
        tickCounter = 0;
    }

    @EventHandler
    public void tick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;

        if (mode.isSelected("Matrix")) {
            handleMatrixMode();
        } else if (mode.isSelected("Grim OLD")) {
            handleGrimOldMode();
        }
    }
    private void handleMatrixMode() {
        if (mc.player.isTouchingWater() || mc.player.isInLava()) {
            StatusEffectInstance speedEffect = mc.player.getStatusEffect(StatusEffects.SPEED);
            StatusEffectInstance slowEffect = mc.player.getStatusEffect(StatusEffects.SLOWNESS);
            ItemStack offHandItem = mc.player.getOffHandStack();

            String itemName = offHandItem.getName().getString();
            float appliedSpeed = 0F;

            if (itemName.contains("Ломтик Дыни") && speedEffect != null && speedEffect.getAmplifier() == 2) {
                appliedSpeed = 0.4283F * 1.15F;
            } else {
                if (speedEffect != null) {
                    if (speedEffect.getAmplifier() == 2) {
                        appliedSpeed = melonBallSpeed * 1.15F;
                    } else if (speedEffect.getAmplifier() == 1) {
                        appliedSpeed = melonBallSpeed;
                    }
                } else {
                    appliedSpeed = melonBallSpeed * 0.68F;
                }
            }

            if (slowEffect != null) {
                appliedSpeed *= 0.85f;
            }

            MoveUtil.setVelocity(appliedSpeed);

            isMoving = mc.options.forwardKey.isPressed()
                    || mc.options.backKey.isPressed()
                    || mc.options.leftKey.isPressed()
                    || mc.options.rightKey.isPressed();

            if (!isMoving) {
                mc.player.setVelocity(0.0, mc.player.getVelocity().y, 0.0);
            }

            double yMotion = mc.options.jumpKey.isPressed() ? 0.019 : 0.003;
            mc.player.setVelocity(mc.player.getVelocity().x, yMotion, mc.player.getVelocity().z);
        }
    }
    private void handleGrimOldMode() {
        if (mc.player.isTouchingWater()) {
            mc.player.setVelocity(mc.player.getVelocity().x, 0.11, mc.player.getVelocity().z);
            MoveUtil.setVelocity(0.25f);
        }
    }
}
