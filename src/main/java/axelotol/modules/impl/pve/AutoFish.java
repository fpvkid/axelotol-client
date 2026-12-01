package axelotol.modules.impl.pve;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;
import axelotol.util.timer.StopWatch;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

import java.util.concurrent.ThreadLocalRandom;

@FunctionRegister(name = "AutoFish", category = ModuleCategory.PVE, description = "Автоматическая рыбалка с обходом античитов и анти-AFK")
public class AutoFish extends ModuleStructure {

    public final SelectSetting bypass = new SelectSetting("Обход", "Профиль задержек сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.SPOOKYTIME.label);

    public final BooleanSetting antiAfk = new BooleanSetting("Анти-AFK", "Лёгкое движение камеры при перезабросе")
            .setValue(true);

    private final StopWatch timer = new StopWatch();
    private boolean recastPending = false;
    private long nextDelayMs = 250L;
    private double lastBobberY = Double.NaN;

    public AutoFish() {
        super();
        settings(bypass, antiAfk);
    }

    public static AutoFish getInstance() {
        return Instance.get(AutoFish.class);
    }

    @Override
    public void deactivate() {
        recastPending = false;
        lastBobberY = Double.NaN;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (!mc.player.getMainHandStack().isOf(Items.FISHING_ROD)) return;

        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());

        if (recastPending) {
            if (timer.finished(nextDelayMs)) {
                if (antiAfk.isValue()) {
                    float yawOffset = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 1.4F;
                    float pitchOffset = (ThreadLocalRandom.current().nextFloat() - 0.5F) * 0.8F;
                    float gcd = MathAngle.liveGcd();
                    float nextYaw = MathAngle.snapYaw(mc.player.getYaw(), mc.player.getYaw() + yawOffset, gcd);
                    float nextPitch = MathAngle.snapPitch(mc.player.getPitch(),
                            net.minecraft.util.math.MathHelper.clamp(mc.player.getPitch() + pitchOffset, -89.5F, 89.5F), gcd);
                    mc.player.setYaw(nextYaw);
                    mc.player.setPitch(nextPitch);
                }
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                mc.player.swingHand(Hand.MAIN_HAND);
                recastPending = false;
                lastBobberY = Double.NaN;
                timer.reset();
                nextDelayMs = 600L + profile.nextDelayMs();
            }
            return;
        }

        FishingBobberEntity hook = mc.player.fishHook;
        if (hook == null) {
            if (timer.finished(nextDelayMs)) {
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                mc.player.swingHand(Hand.MAIN_HAND);
                timer.reset();
                nextDelayMs = 750L + profile.nextDelayMs();
                lastBobberY = Double.NaN;
            }
            return;
        }

        if (hook.age < 25) {
            lastBobberY = hook.getY();
            return;
        }

        double currentY = hook.getY();
        boolean inWater = hook.isTouchingWater() || mc.world.getFluidState(hook.getBlockPos()).isStill();
        boolean bite = inWater && (hook.getVelocity().y < -0.04
                || (!Double.isNaN(lastBobberY) && (lastBobberY - currentY) > 0.06));
        lastBobberY = currentY;

        if (bite && timer.finished(profile.minDelayMs)) {
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
            recastPending = true;
            timer.reset();
            nextDelayMs = 220L + profile.nextDelayMs();
        }
    }
}
