package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.GlassHandsRenderEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.render.shader.GlassHandsRenderer;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "GlassHands", category = ModuleCategory.RENDER, description = "Оптические шейдеры на руках и предметах")
public class GlassHands extends ModuleStructure {
    private static GlassHands instance;

    SelectSetting style = new SelectSetting("Стиль", "Материал шейдера")
            .value("Кристалл", "Аметист", "Хром", "Неон", "Аврора", "Космос", "Лава", "Сияние")
            .selected("Кристалл");

    ColorSetting color = new ColorSetting("Цвет", "Акцентный цвет материала")
            .value(0xFF60CDFF);

    SliderSettings opacity = new SliderSettings("Прозрачность", "Плотность материала")
            .range(0.15F, 1.0F).setValue(0.78F);

    SliderSettings glowStrength = new SliderSettings("Сила сияния", "Яркость свечения вокруг рук и предметов")
            .range(0.0F, 3.0F).setValue(1.35F).visible(() -> style.isSelected("Сияние"));

    BooleanSetting trail = new BooleanSetting("След", "Плавно затухающий световой след при движении рук и предметов")
            .setValue(false).visible(() -> style.isSelected("Сияние"));

    public GlassHands() {
        super();
        settings(style, color, opacity, glowStrength, trail);
        instance = this;
    }

    public static GlassHands getInstance() {
        return instance;
    }

    @Override
    public void activate() {
        super.activate();
        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer != null) {
            renderer.invalidate();
            renderer.setEnabled(true);
            syncRenderer(renderer);
        }
    }

    @Override
    public void deactivate() {
        super.deactivate();
        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer != null) renderer.setEnabled(false);
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        if (!isState()) return;
        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer != null) {
            renderer.invalidate();
            renderer.setEnabled(true);
            syncRenderer(renderer);
        }
    }

    @EventHandler
    public void onGlassHandsRender(GlassHandsRenderEvent event) {
        if (!isState()) return;
        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer == null) return;
        if (event.getPhase() == GlassHandsRenderEvent.Phase.PRE) {
            syncRenderer(renderer);
            renderer.captureSceneBeforeHands();
        } else if (event.getPhase() == GlassHandsRenderEvent.Phase.POST) {
            renderer.captureSceneAfterHands();
            renderer.render();
            renderer.finishCapture();
        }
    }

    private void syncRenderer(GlassHandsRenderer renderer) {
        int id;
        float glow;
        switch (style.getSelected()) {
            case "Аметист" -> { id = 1; glow = 0.95f; }
            case "Хром" -> { id = 2; glow = 0.72f; }
            case "Неон" -> { id = 3; glow = 1.22f; }
            case "Аврора" -> { id = 4; glow = 1.08f; }
            case "Космос" -> { id = 5; glow = 1.15f; }
            case "Лава" -> { id = 6; glow = 1.18f; }
            case "Сияние" -> { id = 7; glow = glowStrength.getValue(); }
            default -> { id = 0; glow = 0.85f; }
        }
        renderer.configure(id, color.getColor(), opacity.getValue(), glow, id == 7 && trail.isValue());
    }
}
