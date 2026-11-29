package axelotol.modules.impl.render;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.SetScreenEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.ui.Ease;

import java.util.Map;
import java.util.WeakHashMap;

@FunctionRegister(name = "ScreenAnimations", category = ModuleCategory.RENDER, description = "Анимация появления игровых экранов: инвентарь и чат")
public class ScreenAnimations extends ModuleStructure {
    private final MultiSelectSetting elements = new MultiSelectSetting("Элементы", "Какие экраны анимировать")
            .value("Инвентарь", "Чат")
            .selected("Инвентарь", "Чат");
    private final SelectSetting style = new SelectSetting("Анимация", "Тип появления экрана")
            .value("Масштаб + Снизу", "Масштаб", "Снизу", "Сверху")
            .selected("Масштаб + Снизу");
    private final SliderSettings duration = new SliderSettings("Длительность", "Время анимации в миллисекундах")
            .range(80f, 600f)
            .setValue(240f);

    private final Map<Screen, Long> opened = new WeakHashMap<>();

    public ScreenAnimations() {
        settings(elements, style, duration);
    }

    public static ScreenAnimations getInstance() {
        return Instance.get(ScreenAnimations.class);
    }

    @EventHandler
    public void onSetScreen(SetScreenEvent event) {
        Screen screen = event.getScreen();
        if (screen == null || !tracked(screen)) return;
        opened.put(screen, Util.getMeasuringTimeMs());
    }

    private boolean tracked(Screen screen) {
        if (screen instanceof HandledScreen) return elements.isSelected("Инвентарь");
        if (screen instanceof ChatScreen) return elements.isSelected("Чат");
        return false;
    }

    public boolean push(DrawContext context, Screen screen) {
        if (!isState() || screen == null) return false;
        Long start = opened.get(screen);
        if (start == null) {
            if (tracked(screen)) opened.put(screen, Util.getMeasuringTimeMs());
            return false;
        }
        long life = (long) duration.getValue();
        float raw = (Util.getMeasuringTimeMs() - start) / (float) life;
        if (raw >= 1f) {
            opened.remove(screen);
            return false;
        }
        float p = Ease.outCubic(Ease.clamp01(raw));
        float cx = screen.width * 0.5f, cy = screen.height * 0.5f;
        float scale = 1f, offsetY = 0f;
        if (style.isSelected("Масштаб") || style.isSelected("Масштаб + Снизу")) {
            scale = MathHelper.lerp(p, 0.86f, 1f);
        }
        if (style.isSelected("Снизу") || style.isSelected("Масштаб + Снизу")) {
            offsetY = (1f - p) * screen.height * 0.06f;
        } else if (style.isSelected("Сверху")) {
            offsetY = -(1f - p) * screen.height * 0.06f;
        }
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(cx, cy + offsetY);
        context.getMatrices().scale(scale, scale);
        context.getMatrices().translate(-cx, -cy);
        return true;
    }

    public void pop(DrawContext context) {
        context.getMatrices().popMatrix();
    }

    public static boolean begin(DrawContext context, Screen screen) {
        ScreenAnimations module = getInstance();
        return module != null && module.push(context, screen);
    }

    public static void end(DrawContext context, boolean pushed) {
        if (!pushed) return;
        ScreenAnimations module = getInstance();
        if (module != null) module.pop(context);
    }
}
