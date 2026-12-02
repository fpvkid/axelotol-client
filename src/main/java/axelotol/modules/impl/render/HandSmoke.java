package axelotol.modules.impl.render;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.GlassHandsRenderEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.render.shader.GlassHandsRenderer;

@FunctionRegister(
        name = "HandSmoke",
        category = ModuleCategory.RENDER,
        description = "Движущееся FBM-свечение и дым по контуру рук и оружия (как в EvoVis)"
)
public class HandSmoke extends ModuleStructure {
    private static HandSmoke instance;

    private final ColorSetting color = new ColorSetting("Цвет", "Основной цвет контурного дыма/свечения")
            .value(0xFF60CDFF);

    private final SliderSettings glowStrength = new SliderSettings("Сила свечения", "Яркость и толщина контура")
            .range(0.3f, 3.0f).setValue(1.55f);

    private final BooleanSetting trail = new BooleanSetting("След", "Плавно затухающий дымовой шлейф при движении")
            .setValue(true);

    public HandSmoke() {
        settings(color, glowStrength, trail);
        instance = this;
    }

    public static HandSmoke getInstance() {
        return instance;
    }

    @Override
    public void activate() {
        super.activate();
        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer != null) {
            renderer.invalidate();
            renderer.setEnabled(true);
            sync(renderer);
        }
    }

    @Override
    public void deactivate() {
        super.deactivate();
        GlassHands glass = GlassHands.getInstance();
        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer != null && (glass == null || !glass.isState())) {
            renderer.setEnabled(false);
        }
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        if (!isState()) return;
        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer != null) {
            renderer.invalidate();
            renderer.setEnabled(true);
            sync(renderer);
        }
    }

    @EventHandler
    public void onGlassHandsRender(GlassHandsRenderEvent event) {
        if (!isState()) return;
        GlassHands glass = GlassHands.getInstance();
        if (glass != null && glass.isState()) return; // GlassHands уже управляет захватом кадра

        GlassHandsRenderer renderer = GlassHandsRenderer.getInstance();
        if (renderer == null) return;
        if (event.getPhase() == GlassHandsRenderEvent.Phase.PRE) {
            sync(renderer);
            renderer.captureSceneBeforeHands();
        } else if (event.getPhase() == GlassHandsRenderEvent.Phase.POST) {
            renderer.captureSceneAfterHands();
            renderer.render();
            renderer.finishCapture();
        }
    }

    private void sync(GlassHandsRenderer renderer) {
        renderer.configure(8, color.getColor(), 0.9f, glowStrength.getValue(), trail.isValue());
    }
}
