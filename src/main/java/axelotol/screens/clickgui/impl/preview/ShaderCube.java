package axelotol.screens.clickgui.impl.preview;

import net.minecraft.util.math.Box;
import axelotol.util.render.AfterGui;
import axelotol.util.render.Render2D;
import axelotol.util.render.shader.WaterCaustic3D;
import org.joml.Matrix4f;

public final class ShaderCube {

    private static final Box UNIT = new Box(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5);

    private ShaderCube() {
    }

    public static boolean render(float centerX, float centerY, float size, int color, int patternColor,
                                 float alpha, float time, float scale, String mode) {
        float viewportW = Render2D.getFixedScaledWidth();
        float viewportH = Render2D.getFixedScaledHeight();
        if (viewportW <= 0f || viewportH <= 0f || size <= 0f) return false;
        float x = Render2D.tx(centerX), y = Render2D.ty(centerY), s = size * Render2D.zoom();
        AfterGui.add(() -> {
            try {
                Matrix4f projection = new Matrix4f().ortho(0f, viewportW, viewportH, 0f, -8192f, 8192f);
                Matrix4f modelView = new Matrix4f()
                        .translate(x, y, 0f)
                        .scale(s, s, s)
                        .rotateX((float) Math.toRadians(-30d))
                        .rotateY((float) Math.toRadians(225d));
                WaterCaustic3D.begin();
                WaterCaustic3D.boxLocal(UNIT);
                WaterCaustic3D.endCustom(projection, modelView, color, patternColor, alpha, time, scale, mode);
            } catch (Throwable ignored) {
            }
        });
        return true;
    }
}
