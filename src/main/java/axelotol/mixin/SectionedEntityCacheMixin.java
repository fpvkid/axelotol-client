package axelotol.mixin;

import net.minecraft.world.entity.SectionedEntityCache;
import net.minecraft.util.math.Box;
import net.minecraft.util.function.LazyIterationConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import org.spongepowered.asm.mixin.Unique;

@Mixin(SectionedEntityCache.class)
public class SectionedEntityCacheMixin {

    @Unique
    private static long lastWarnTime = 0L;

    @Inject(method = "forEachInBox", at = @At("HEAD"), cancellable = true)
    private void onForEachInBox(Box box, LazyIterationConsumer<?> consumer, CallbackInfo ci) {
        if (box == null) {
            ci.cancel();
            return;
        }

        boolean invalid = false;
        String type = "Переполнение";

        if (Double.isNaN(box.minX) || Double.isNaN(box.minY) || Double.isNaN(box.minZ) ||
            Double.isNaN(box.maxX) || Double.isNaN(box.maxY) || Double.isNaN(box.maxZ) ||
            Double.isInfinite(box.minX) || Double.isInfinite(box.minY) || Double.isInfinite(box.minZ) ||
            Double.isInfinite(box.maxX) || Double.isInfinite(box.maxY) || Double.isInfinite(box.maxZ)) {
            invalid = true;
            type = "Невалидные коорд.";
        } else {
            double maxCoord = 3.2E7;
            if (Math.abs(box.minX) > maxCoord || Math.abs(box.maxX) > maxCoord ||
                Math.abs(box.minZ) > maxCoord || Math.abs(box.maxZ) > maxCoord ||
                Math.abs(box.minY) > 20000.0 || Math.abs(box.maxY) > 20000.0) {
                invalid = true;
            }
        }

        if (invalid) {
            ci.cancel();
            long now = System.currentTimeMillis();
            if (now - lastWarnTime > 8000L) {
                lastWarnTime = now;
                try {
                    axelotol.screens.hud.Notifications notifications = axelotol.screens.hud.Notifications.getInstance();
                    if (notifications != null) {
                        notifications.addNotificationUnique("crash:cache", "Внимание: Администратор пытался крашнуть игру (" + type + ")", 8000L);
                    }
                    axelotol.screens.hud.StatusBarCenter.get().crashAttemptBlocked(type);
                } catch (Throwable ignored) {}
            }
        }
    }
}
