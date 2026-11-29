package axelotol.util.render.font;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.TextColor;
import net.minecraft.util.Identifier;
import axelotol.util.render.Render2D;
import axelotol.util.render.pipeline.Overlap;
import axelotol.util.render.pipeline.UboRing;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.OptionalInt;

public final class FontPipeline {

    private static final Logger LOGGER = LoggerFactory.getLogger("FontPipeline");
    private static final Identifier SHADER = Identifier.of("axelotol", "core/msdf");

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/msdf"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("FontData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    private static final int MAX_CHARS = 256;
    private static final int STRIDE = 16;
    private static final int HEADER = 8;
    private static final int BUFFER_SIZE = (HEADER + MAX_CHARS * STRIDE) * 4;

    private final UboRing ring = new UboRing("axelotol:font_uniform", BUFFER_SIZE);
    private final float[] batch = new float[MAX_CHARS * STRIDE];
    private final Styled styled = new Styled();
    private GpuTexture cachedTexture;
    private GpuTextureView cachedView;
    private ByteBuffer data;
    private FloatBuffer floats;
    private FontAtlas current;
    private int count;
    private boolean run;
    private float runX, runY, runX2, runY2;

    private void ensureInitialized() {
        if (data != null) return;
        data = MemoryUtil.memAlloc(BUFFER_SIZE);
        floats = data.asFloatBuffer();
    }

    private boolean begin(FontAtlas atlas, int color, float size) {
        if (size <= 0f || (color >>> 24) == 0 || MinecraftClient.getInstance().getFramebuffer() == null) return false;
        ensureInitialized();
        if (current != null && current != atlas) flush();
        current = atlas;
        return true;
    }

    private static float baseline(float top, Face face, float size, boolean upright) {
        float line = top + face.ascender * size;
        float scale = Render2D.getFixedGuiScale();
        return upright ? Math.round(line * scale) / scale : line;
    }

    void draw(FontAtlas atlas, Face face, String text, float x, float y, float size, int color,
              float degrees, float pivotX, float pivotY) {
        draw(atlas, face, text, x, y, size, color, degrees, pivotX, pivotY, 0f);
    }

    void draw(FontAtlas atlas, Face face, String text, float x, float y, float size, int color,
              float degrees, float pivotX, float pivotY, float tracking) {
        size *= Render2D.zoom();
        if (text == null || text.isEmpty() || !begin(atlas, color, size)) return;
        x = Render2D.tx(x);
        y = Render2D.ty(y);
        pivotX = Render2D.tx(pivotX);
        pivotY = Render2D.ty(pivotY);
        float scale = Render2D.getFixedGuiScale();
        boolean upright = degrees == 0f;
        float radians = (float) Math.toRadians(degrees);
        if (upright) x = Math.round(x * scale) / scale;
        float stretch = upright ? face.hint(size * scale) : 1f;
        float top = y;
        float baseline = baseline(top, face, size, upright);
        float cursor = x;
        int tint = color;
        int previous = -1;
        for (int i = 0; i < text.length(); ) {
            int skip = face.formatted ? Format.length(text, i) : 0;
            if (skip > 0) {
                tint = Format.color(text, i, color, tint);
                i += skip;
                continue;
            }
            int code = text.codePointAt(i);
            i += Character.charCount(code);
            if (code == '\n') {
                commitRun();
                cursor = x;
                top += face.lineHeight * size;
                baseline = baseline(top, face, size, upright);
                previous = -1;
                continue;
            }
            cursor += face.kern(previous, code) * size;
            previous = code;
            Glyph glyph = face.glyph(code);
            if (glyph == null) {
                cursor += size * 0.5f;
                continue;
            }
            if (glyph.visible()) quad(glyph, cursor, baseline, size, stretch, tint, radians, pivotX, pivotY);
            cursor += (glyph.advance + tracking) * size;
        }
        commitRun();
    }

    void draw(FontAtlas atlas, Face face, OrderedText text, float x, float y, float size, int color) {
        size *= Render2D.zoom();
        if (text == null || !begin(atlas, color, size)) return;
        x = Render2D.tx(x);
        y = Render2D.ty(y);
        float scale = Render2D.getFixedGuiScale();
        styled.face = face;
        styled.size = size;
        styled.stretch = face.hint(size * scale);
        styled.boldStretch = face.bold.hint(size * scale);
        styled.origin = Math.round(x * scale) / scale;
        styled.cursor = styled.origin;
        styled.top = y;
        styled.baseline = baseline(y, face, size, true);
        styled.color = color;
        styled.previous = -1;
        styled.last = null;
        text.accept(styled);
        commitRun();
        styled.face = null;
        styled.last = null;
    }

    private void quad(Glyph glyph, float cursor, float baseline, float size, float stretch, int color,
                      float radians, float pivotX, float pivotY) {
        FontAtlas atlas = current;
        if (count == MAX_CHARS) flush();
        float x = cursor + glyph.left * size;
        float y = baseline - glyph.top * size * stretch;
        float w = glyph.width * size;
        float h = glyph.height * size * stretch;
        if (radians == 0f) extendRun(x, y, x + w, y + h);
        else claim(x, y, w, h, radians, pivotX, pivotY);
        current = atlas;
        int base = count++ * STRIDE;
        batch[base] = x;
        batch[base + 1] = y;
        batch[base + 2] = w;
        batch[base + 3] = h;
        batch[base + 4] = glyph.u0;
        batch[base + 5] = glyph.v0;
        batch[base + 6] = glyph.u1;
        batch[base + 7] = glyph.v1;
        batch[base + 8] = (color >> 16 & 0xFF) / 255f;
        batch[base + 9] = (color >> 8 & 0xFF) / 255f;
        batch[base + 10] = (color & 0xFF) / 255f;
        batch[base + 11] = (color >>> 24) / 255f;
        batch[base + 12] = radians;
        batch[base + 13] = pivotX;
        batch[base + 14] = pivotY;
        batch[base + 15] = size * Render2D.getFixedGuiScale();
    }

    private void extendRun(float x, float y, float x2, float y2) {
        if (!run) {
            run = true;
            runX = x;
            runY = y;
            runX2 = x2;
            runY2 = y2;
            return;
        }
        runX = Math.min(runX, x);
        runY = Math.min(runY, y);
        runX2 = Math.max(runX2, x2);
        runY2 = Math.max(runY2, y2);
    }

    private void commitRun() {
        if (!run) return;
        run = false;
        Overlap.claim(Overlap.TEXT, runX, runY, runX2 - runX, runY2 - runY);
    }

    private static void claim(float x, float y, float w, float h, float radians, float pivotX, float pivotY) {
        if (radians == 0f) {
            Overlap.claim(Overlap.TEXT, x, y, w, h);
            return;
        }
        float dx = Math.max(Math.abs(x - pivotX), Math.abs(x + w - pivotX));
        float dy = Math.max(Math.abs(y - pivotY), Math.abs(y + h - pivotY));
        float r = (float) Math.sqrt(dx * dx + dy * dy);
        Overlap.claim(Overlap.TEXT, pivotX - r, pivotY - r, r * 2f, r * 2f);
    }

    void flush() {
        commitRun();
        FontAtlas atlas = current;
        int chars = count;
        current = null;
        count = 0;
        Overlap.reset(Overlap.TEXT);
        if (atlas == null || chars == 0) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) return;
        AbstractTexture texture = client.getTextureManager().getTexture(atlas.texture);
        GpuTextureView view = texture == null ? null : view(texture.getGlTexture());
        if (view == null) return;
        try {
            float scale = Render2D.getFixedGuiScale();
            floats.clear();
            floats.put(client.getWindow().getFramebufferWidth() / scale)
                    .put(client.getWindow().getFramebufferHeight() / scale).put(scale).put(0f)
                    .put(atlas.width).put(atlas.height).put(atlas.range).put(0f)
                    .put(batch, 0, chars * STRIDE);
            data.clear().limit(floats.position() * 4);
            GpuBufferSlice uniform = ring.write(data);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            try (RenderPass pass = encoder.createRenderPass(() -> "axelotol:font_pass",
                    client.getFramebuffer().getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                axelotol.util.render.shader.Scissor.apply(pass);
                pass.bindTexture("Sampler0", view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                pass.setUniform("FontData", uniform);
                pass.draw(0, chars * 6);
            }
        } catch (RuntimeException failed) {
            LOGGER.error("Font flush failed ({} glyphs)", chars, failed);
        }
    }

    private GpuTextureView view(GpuTexture texture) {
        if (texture == null) return null;
        if (texture.isClosed()) {
            if (cachedView != null) cachedView.close();
            cachedView = null;
            cachedTexture = null;
            return null;
        }
        if (cachedView != null && cachedTexture == texture) return cachedView;
        if (cachedView != null) cachedView.close();
        cachedTexture = texture;
        cachedView = RenderSystem.getDevice().createTextureView(texture);
        return cachedView;
    }

    void close() {
        ring.close();
        if (cachedView != null) cachedView.close();
        cachedView = null;
        cachedTexture = null;
        if (data != null) MemoryUtil.memFree(data);
        data = null;
        floats = null;
    }

    private final class Styled implements CharacterVisitor {
        private Face face, last;
        private float size, origin, cursor, top, baseline, stretch, boldStretch;
        private int color, previous;

        @Override
        public boolean accept(int index, Style style, int code) {
            if (code == '\n') {
                commitRun();
                cursor = origin;
                top += face.lineHeight * size;
                baseline = baseline(top, face, size, true);
                previous = -1;
                return true;
            }
            Face use = style.isBold() ? face.bold : face;
            if (use == last) cursor += use.kern(previous, code) * size;
            previous = code;
            last = use;
            Glyph glyph = use.glyph(code);
            if (glyph == null) {
                cursor += size * 0.5f;
                return true;
            }
            if (glyph.visible()) {
                quad(glyph, cursor, baseline, size, style.isBold() ? boldStretch : stretch,
                        tint(style), 0f, 0f, 0f);
            }
            cursor += glyph.advance * size;
            return true;
        }

        private int tint(Style style) {
            TextColor text = style.getColor();
            return text == null ? color : color & 0xFF000000 | text.getRgb() & 0xFFFFFF;
        }
    }
}
