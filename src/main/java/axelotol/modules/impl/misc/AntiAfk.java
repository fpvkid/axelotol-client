package axelotol.modules.impl.misc;

import net.minecraft.util.Hand;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;

@FunctionRegister(name = "AntiAFK", category = ModuleCategory.MISC, description = "Имитирует редкую активность только после долгого простоя")
public final class AntiAfk extends ModuleStructure {
    private final SliderSettings idleSeconds = new SliderSettings("Время простоя", "Через сколько секунд бездействия выполнить действие")
            .range(15, 300).setValue(60);
    private final MultiSelectSetting actions = new MultiSelectSetting("Действия", "Безопасные действия для защиты от AFK")
            .value("Взмах рукой", "Поворот", "Прыжок")
            .selected("Взмах рукой", "Поворот");

    private long lastActivity;
    private double lastX;
    private double lastY;
    private double lastZ;
    private float lastYaw;
    private boolean turnRight;

    public AntiAfk() {
        settings(idleSeconds, actions);
    }

    @Override
    public void activate() {
        resetActivity();
    }

    @Override
    public void deactivate() {
        lastActivity = 0L;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            lastActivity = 0L;
            return;
        }

        if (lastActivity == 0L) {
            resetActivity();
            return;
        }

        if (hasPlayerActivity()) {
            resetActivity();
            return;
        }

        long interval = idleSeconds.getInt() * 1000L;
        if (System.currentTimeMillis() - lastActivity < interval) return;

        if (actions.isSelected("Взмах рукой")) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        if (actions.isSelected("Поворот")) {
            mc.player.setYaw(mc.player.getYaw() + (turnRight ? 3f : -3f));
            turnRight = !turnRight;
        }
        if (actions.isSelected("Прыжок") && mc.player.isOnGround() && !mc.player.isSneaking() && !mc.player.hasVehicle()) {
            mc.player.jump();
        }
        resetActivity();
    }

    private boolean hasPlayerActivity() {
        double dx = mc.player.getX() - lastX;
        double dy = mc.player.getY() - lastY;
        double dz = mc.player.getZ() - lastZ;
        boolean moved = dx * dx + dy * dy + dz * dz > 0.0004;
        boolean turned = Math.abs(mc.player.getYaw() - lastYaw) > 1f;
        boolean keyPressed = mc.options.forwardKey.isPressed() || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed() || mc.options.rightKey.isPressed()
                || mc.options.jumpKey.isPressed() || mc.options.attackKey.isPressed()
                || mc.options.useKey.isPressed();
        return moved || turned || keyPressed;
    }

    private void resetActivity() {
        lastActivity = System.currentTimeMillis();
        if (mc.player == null) return;
        lastX = mc.player.getX();
        lastY = mc.player.getY();
        lastZ = mc.player.getZ();
        lastYaw = mc.player.getYaw();
    }
}
