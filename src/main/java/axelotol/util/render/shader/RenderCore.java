package axelotol.util.render.shader;

import net.minecraft.client.MinecraftClient;
import axelotol.util.render.font.FontRenderer;
import axelotol.util.render.pipeline.*;

public class RenderCore {

    private final RectPipeline rectPipeline;
    private final BeveledRectPipeline beveledRectPipeline;
    private final OutlinePipeline outlinePipeline;
    private final BeveledOutlinePipeline beveledOutlinePipeline;
    private final GlowOutlinePipeline glowOutlinePipeline;
    private final EspBoxPipeline espBoxPipeline;
    private final CrosshairPipeline crosshairPipeline;
    private final AuraGlowPipeline auraGlowPipeline;
    private final TexturePipeline texturePipeline;
    private final BlurPipeline blurPipeline;
    private final KawaseBlurPipeline kawaseBlurPipeline;
    private final GlassHandsRenderer glassHandsRenderer;
    private final FontRenderer fontRenderer;

    private boolean arcInitialized = false;
    private boolean arcOutlineInitialized = false;

    public RenderCore() {
        this.rectPipeline = new RectPipeline();
        this.beveledRectPipeline = new BeveledRectPipeline();
        this.outlinePipeline = new OutlinePipeline();
        this.beveledOutlinePipeline = new BeveledOutlinePipeline();
        this.glowOutlinePipeline = new GlowOutlinePipeline();
        this.espBoxPipeline = new EspBoxPipeline();
        this.crosshairPipeline = new CrosshairPipeline();
        this.auraGlowPipeline = new AuraGlowPipeline();
        this.texturePipeline = new TexturePipeline();
        this.blurPipeline = new BlurPipeline();
        this.kawaseBlurPipeline = new KawaseBlurPipeline();
        this.glassHandsRenderer = new GlassHandsRenderer();
        this.fontRenderer = new FontRenderer();
    }

    private void ensureArcInitialized() {
        if (arcInitialized) return;
        arcInitialized = true;
        Arc2D.init();
    }

    private void ensureArcOutlineInitialized() {
        if (arcOutlineInitialized) return;
        arcOutlineInitialized = true;
        ArcOutline2D.init();
    }

    public void initArc() {
        ensureArcInitialized();
    }

    public void initArcOutline() {
        ensureArcOutlineInitialized();
    }

    public RectPipeline getRectPipeline() {
        return rectPipeline;
    }

    public BeveledRectPipeline getBeveledRectPipeline() {
        return beveledRectPipeline;
    }

    public OutlinePipeline getOutlinePipeline() {
        return outlinePipeline;
    }

    public BeveledOutlinePipeline getBeveledOutlinePipeline() {
        return beveledOutlinePipeline;
    }

    public GlowOutlinePipeline getGlowOutlinePipeline() {
        return glowOutlinePipeline;
    }

    public EspBoxPipeline getEspBoxPipeline() {
        return espBoxPipeline;
    }

    public CrosshairPipeline getCrosshairPipeline() {
        return crosshairPipeline;
    }

    public AuraGlowPipeline getAuraGlowPipeline() {
        return auraGlowPipeline;
    }

    public TexturePipeline getTexturePipeline() {
        return texturePipeline;
    }

    public BlurPipeline getBlurPipeline() {
        return blurPipeline;
    }

    public KawaseBlurPipeline getKawaseBlurPipeline() {
        return kawaseBlurPipeline;
    }

    public GlassHandsRenderer getGlassHandsRenderer() {
        return glassHandsRenderer;
    }

    public FontRenderer getFontRenderer() {
        return fontRenderer;
    }

    public void flushText() {
        fontRenderer.flush();
    }

    public MinecraftClient getClient() {
        return MinecraftClient.getInstance();
    }

    public void close() {
        ArmorFx.close();
        CrystalFx.close();
        rectPipeline.close();
        beveledRectPipeline.close();
        outlinePipeline.close();
        beveledOutlinePipeline.close();
        glowOutlinePipeline.close();
        espBoxPipeline.close();
        crosshairPipeline.close();
        auraGlowPipeline.close();
        texturePipeline.close();
        blurPipeline.close();
        kawaseBlurPipeline.close();
        glassHandsRenderer.close();
        FrameGenRenderer.getInstance().close();
        fontRenderer.close();
        Arc2D.shutdown();
        ArcOutline2D.shutdown();
    }
}
