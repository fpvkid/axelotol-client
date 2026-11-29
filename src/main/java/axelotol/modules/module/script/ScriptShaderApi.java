package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ScriptShaderApi {
    private static final String CHROMA = """
            #version 330 core
            in vec2 vUv; out vec4 fragColor;
            uniform float uTime; uniform vec2 uResolution; uniform vec4 uRect; uniform float uAmount;
            void main() {
              vec2 uv = vUv;
              float a = uAmount * 0.02;
              fragColor = vec4(uv.x + a, uv.y, 1.0 - uv.x + a * sin(uTime), 0.18);
            }
            """;
    private static final String DISTORT = """
            #version 330 core
            in vec2 vUv; out vec4 fragColor;
            uniform float uTime; uniform vec2 uResolution; uniform vec4 uRect; uniform float uAmount;
            void main() {
              vec2 uv = vUv;
              uv.x += sin((uv.y + uTime) * 12.0) * uAmount * 0.04;
              fragColor = vec4(uv, 0.4, 0.16);
            }
            """;

    private final List<Glsl> owned = new ArrayList<>();
    private Glsl chroma;
    private Glsl distort;

    public Glsl compile(String fragment, String vertex) {
        Glsl glsl = Glsl.compile(fragment, vertex);
        if (!glsl.ok()) ScriptConsole.error(glsl.error());
        else synchronized (owned) { owned.add(glsl); }
        return glsl;
    }

    public Glsl fromFile(String fragPath, String vertPath) {
        try {
            Path frag = resolve(fragPath);
            String fs = Files.readString(frag, StandardCharsets.UTF_8);
            String vs = vertPath == null || vertPath.isBlank() ? "" : Files.readString(resolve(vertPath), StandardCharsets.UTF_8);
            return compile(fs, vs);
        } catch (Exception e) {
            ScriptConsole.error("shader file: " + e.getMessage());
            return compile("", "");
        }
    }

    private static Path resolve(String raw) {
        Path direct = Path.of(raw);
        if (direct.isAbsolute() || Files.isRegularFile(direct)) return direct;
        Path inScripts = AxelotolPaths.scripts().resolve(raw).normalize();
        if (Files.isRegularFile(inScripts)) return inScripts;
        return direct;
    }

    public void uniform(Glsl shader, String name, Object value) {
        if (shader != null) shader.set(name, value);
    }

    public void draw(Glsl shader, double x, double y, double w, double h, double radius) {
        if (shader == null || !shader.ok()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        float sw = mc.getWindow().getScaledWidth();
        float sh = mc.getWindow().getScaledHeight();
        Render2D.flushBatches();
        shader.draw((float) x, (float) y, (float) w, (float) h, sw, sh,
                (System.currentTimeMillis() % 1000000L) / 1000f,
                (float) mc.mouse.getScaledX(mc.getWindow()),
                (float) mc.mouse.getScaledY(mc.getWindow()),
                (float) radius);
        if (radius > 0) {
            Ui.hairline((float) x, (float) y, (float) w, (float) h, (float) radius, UiTheme.line(80));
        }
    }

    public void kawase(double x, double y, double w, double h, double radius) {
        Render2D.blur((float) x, (float) y, (float) w, (float) h, 14f, (float) radius, UiTheme.sheen(180));
    }

    public void glass(double x, double y, double w, double h, double radius) {
        Ui.glass((float) x, (float) y, (float) w, (float) h, (float) radius, 220);
    }

    public void bloom(double x, double y, double w, double h, double radius) {
        Render2D.blur((float) x, (float) y, (float) w, (float) h, 18f, (float) radius, UiTheme.accentWash(90, 0.55f));
        Ui.fill((float) x, (float) y, (float) w, (float) h, (float) radius, UiTheme.accentWash(40, 0.2f));
    }

    public void chroma(double amount) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (chroma == null) chroma = compile(CHROMA, "");
        chroma.set("uAmount", (float) amount);
        draw(chroma, 0, 0, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), 0);
    }

    public void distort(double amount) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (distort == null) distort = compile(DISTORT, "");
        distort.set("uAmount", (float) amount);
        draw(distort, 0, 0, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), 0);
    }

    public void fullscreen(Glsl shader) {
        MinecraftClient mc = MinecraftClient.getInstance();
        draw(shader, 0, 0, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), 0);
    }

    public void closeAll() {
        List<Glsl> copy;
        synchronized (owned) {
            copy = new ArrayList<>(owned);
            owned.clear();
        }
        chroma = null;
        distort = null;
        for (Glsl shader : copy) {
            try {
                shader.delete();
            } catch (Throwable ignored) {
            }
        }
    }
}
