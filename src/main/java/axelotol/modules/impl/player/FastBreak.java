package axelotol.modules.impl.player;

import lombok.Getter;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.PacketEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.util.Instance;

@Getter
@FunctionRegister(name = "FastBreak", category = ModuleCategory.PLAYER,
        description = "Сокращает паузу между блоками, сохраняя скорость добычи инструмента")
public class FastBreak extends ModuleStructure {
    private static long lastSlowFinish;
    private static double delayDebt;
    private final BooleanSetting grim = new BooleanSetting("Совместимость с Grim", "Ограничивать ускоренные серии и давать добыче восстановить паузу")
            .setValue(true);
    private final SliderSettings delay = new SliderSettings("Пауза между блоками", "Минимальная пауза после разрушения блока в тиках")
            .range(0, 5).setValue(0);

    public FastBreak() {
        settings(grim, delay);
        EventManager.register(new DigObserver());
    }

    public static FastBreak getInstance() {
        return Instance.get(FastBreak.class);
    }

    public static boolean canStartDigging() {
        FastBreak module = getInstance();
        if (module != null && module.isState() && module.grim.isValue()) return canAccelerateStart();
        return System.nanoTime() - lastSlowFinish >= 300_000_000L;
    }

    private static boolean canAccelerateStart() {
        double elapsed = (System.nanoTime() - lastSlowFinish) / 1_000_000.0;
        return elapsed >= 300 || elapsed >= 150 && delayDebt + 300 - elapsed <= 150;
    }

    private static class DigObserver {
        @EventHandler
        public void onPacket(PacketEvent event) {
            if (event.isSend() && !event.isCancelled() && mc.player != null
                    && event.getPacket() instanceof PlayerMoveC2SPacket move && move.changesPosition()) {
                axelotol.modules.impl.combat.CombatLock.noteSentPosition(new Vec3d(move.getX(mc.player.getX()), move.getY(mc.player.getY()), move.getZ(mc.player.getZ())));
            }
            if (event.isSend() && !event.isCancelled() && event.getPacket() instanceof PlayerActionC2SPacket packet) {
                long now = System.nanoTime();
                if (packet.getAction() == PlayerActionC2SPacket.Action.START_DESTROY_BLOCK) {
                    double elapsed = (now - lastSlowFinish) / 1_000_000.0;
                    delayDebt = elapsed >= 275 ? delayDebt * 0.9 : delayDebt + Math.max(0, 300 - elapsed);
                } else if (packet.getAction() == PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK) {
                    lastSlowFinish = now;
                }
            }
        }
    }

    public void shortenCooldown(BlockPos pos) {
        if (isState() && mc.player != null && mc.interactionManager != null
                && mc.world != null && !mc.player.isCreative() && !mc.player.isSpectator()) {
            if (grim.isValue() && !canAccelerateStart()) return;
            mc.interactionManager.blockBreakingCooldown = Math.min(mc.interactionManager.blockBreakingCooldown, delay.getInt());
        }
    }
}
