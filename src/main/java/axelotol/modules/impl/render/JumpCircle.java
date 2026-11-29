package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.JumpEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.IMinecraft;
import axelotol.util.render.shader.Shockwave3D;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "JumpCircle", category = ModuleCategory.RENDER, description = "Рисует круг при прыжке")
public class JumpCircle extends ModuleStructure implements IMinecraft {

    private static final long LIFE_MS = 1000L;

    final SelectSetting mode = new SelectSetting("Режим", "Стиль отрисовки круга")
            .value("Неон", "Тонкий")
            .selected("Неон");
    final SliderSettings size = new SliderSettings("Размер", "Максимальный размер круга")
            .range(0.5f, 5.0f)
            .setValue(2.2f);
    final SliderSettings speed = new SliderSettings("Скорость", "Скорость анимации кругов")
            .range(0.5f, 3.0f)
            .setValue(1.0f);
    final ColorSetting color = new ColorSetting("Цвет", "Цвет круга")
            .value(0xFF00AAFF)
            .setColorMode(ColorSetting.CLIENT_MODE);

    final GroupSetting mainGroup = new GroupSetting("Настройки", "Основные параметры кругов при прыжке")
            .setValue(true)
            .settings(mode, size, speed, color);

    private final List<Ring> rings = new ArrayList<>();

    public JumpCircle() {
        super();
        settings(mainGroup);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        rings.clear();
    }

    @EventHandler
    public void onJump(JumpEvent event) {
        if (event.getPlayer() != mc.player) return;
        Vec3d pos = new Vec3d(mc.player.getX(), mc.player.getY() + 0.015, mc.player.getZ());
        int m = mode.isSelected("Тонкий") ? 1 : 0;
        rings.add(new Ring(pos, System.currentTimeMillis(), ThreadLocalRandom.current().nextFloat(), m));
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (rings.isEmpty()) return;
        long now = System.currentTimeMillis();
        long life = (long) (LIFE_MS / Math.max(0.1f, speed.getValue()));
        for (int i = rings.size() - 1; i >= 0; i--) {
            if (now - rings.get(i).start >= life) rings.remove(i);
        }
        if (rings.isEmpty() || !Shockwave3D.available()) return;

        float r = size.getValue() * 1.15f;
        for (int i = 0, n = rings.size(); i < n; i++) {
            Ring ring = rings.get(i);
            Shockwave3D.ring(ring.pos, r, (now - ring.start) / (float) life, ring.seed, ring.mode);
        }
        int tint = color.getColor();
        Shockwave3D.flush(tint, (tint >>> 24) / 255f);
    }

    private record Ring(Vec3d pos, long start, float seed, int mode) {}
}
