package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.joml.Vector3f;

public final class SkeletonPreview extends TurnTable {

    public SkeletonPreview() {
        super(180f);
    }

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(102f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);

        ColorSetting color = SettingPreviews.color(module, "Цвет");
        int base = SettingPreviews.opaqueOf(color, 0xFFFFFFFF);
        int line = UiTheme.alpha(base, (int) (alpha * (225f / 255f)));

        update();
        float pad = g.scaled(6f);
        PlayerStage.Placement placement = PlayerStage.render(context, x + pad, y + pad,
                w - pad * 2f, h - pad * 2f, yaw(), pitch(), 2.15f);

        float[] points = placement == null ? null : bonePoints(placement);
        if (points == null) {
            Ui.textCentered(Lang.t("preview.unavailable"), x + w * 0.5f, y + h * 0.5f,
                    g.metaSize, UiTheme.textFaint(alpha));
            return;
        }
        float thickness = 1.15f / Render2D.getFixedGuiScale();
        context.createNewRootLayer();
        for (int i = 0; i < points.length; i += 4) {
            segment(context, points[i], points[i + 1], points[i + 2], points[i + 3], thickness, line);
        }
    }

    private void segment(DrawContext context, float ax, float ay, float bx, float by, float thickness, int color) {
        float dx = bx - ax;
        float dy = by - ay;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.05f) return;
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(ax, ay);
        context.getMatrices().rotate((float) Math.atan2(dy, dx));
        context.getMatrices().translate(0f, -thickness * 0.5f);
        context.getMatrices().scale(length, thickness);
        context.fill(0, 0, 1, 1, color);
        context.getMatrices().popMatrix();
    }

    private float[] bonePoints(PlayerStage.Placement placement) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!(placement.state() instanceof PlayerEntityRenderState state)) return null;
        if (!(mc.getEntityRenderDispatcher().getRenderer(state) instanceof PlayerEntityRenderer<?> renderer)) {
            return null;
        }

        PlayerEntityModel model = renderer.getModel();
        model.setAngles(state);

        MatrixStack matrices = new MatrixStack();
        matrices.translate(placement.centerX(), placement.feetY(), 0f);
        float px = placement.pxPerBlock();
        matrices.scale(px, -px, px);
        matrices.scale(state.baseScale, state.baseScale, state.baseScale);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180f - state.bodyYaw));
        if (state.usingRiptide) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90f - state.pitch));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(state.age * -75f));
        } else if (state.isGliding) {
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(state.getGlidingProgress() * (-90f - state.pitch)));
            if (state.applyFlyingRotation) matrices.multiply(RotationAxis.POSITIVE_Y.rotation(state.flyingRotation));
        } else if (state.leaningPitch > 0f) {
            float pitch = state.touchingWater ? -90f - state.pitch : -90f;
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.lerp(state.leaningPitch, 0f, pitch)));
            if (state.isSwimming) matrices.translate(0f, -1f, 0.3f);
        }
        matrices.scale(-0.9375f, -0.9375f, 0.9375f);
        matrices.translate(0f, -1.501f, 0f);
        model.getRootPart().applyTransform(matrices);

        float[] headTop = point(matrices, model.head, 0f, -4f, 0f);
        float[] headJoint = point(matrices, model.head, 0f, 0f, 0f);
        float[] leftShoulder = point(matrices, model.leftArm, 0f, 0f, 0f);
        float[] rightShoulder = point(matrices, model.rightArm, 0f, 0f, 0f);
        float[] leftHand = point(matrices, model.leftArm, 0f, 11.35f, 0f);
        float[] rightHand = point(matrices, model.rightArm, 0f, 11.35f, 0f);
        float[] pelvis = point(matrices, model.body, 0f, 12f, 0f);
        float[] leftHip = point(matrices, model.leftLeg, 0f, 0f, 0f);
        float[] rightHip = point(matrices, model.rightLeg, 0f, 0f, 0f);
        float[] leftFoot = point(matrices, model.leftLeg, 0f, 12f, 0f);
        float[] rightFoot = point(matrices, model.rightLeg, 0f, 12f, 0f);
        float[] shoulderCenter = {(leftShoulder[0] + rightShoulder[0]) * 0.5f,
                (leftShoulder[1] + rightShoulder[1]) * 0.5f};
        float[] hipCenter = {(leftHip[0] + rightHip[0]) * 0.5f, (leftHip[1] + rightHip[1]) * 0.5f};

        return new float[]{
                headTop[0], headTop[1], headJoint[0], headJoint[1],
                headJoint[0], headJoint[1], shoulderCenter[0], shoulderCenter[1],
                leftShoulder[0], leftShoulder[1], rightShoulder[0], rightShoulder[1],
                leftShoulder[0], leftShoulder[1], leftHand[0], leftHand[1],
                rightShoulder[0], rightShoulder[1], rightHand[0], rightHand[1],
                shoulderCenter[0], shoulderCenter[1], pelvis[0], pelvis[1],
                pelvis[0], pelvis[1], hipCenter[0], hipCenter[1],
                leftHip[0], leftHip[1], rightHip[0], rightHip[1],
                leftHip[0], leftHip[1], leftFoot[0], leftFoot[1],
                rightHip[0], rightHip[1], rightFoot[0], rightFoot[1]
        };
    }

    private float[] point(MatrixStack matrices, ModelPart part, float x, float y, float z) {
        matrices.push();
        part.applyTransform(matrices);
        Vector3f vector = new Vector3f(x / 16f, y / 16f, z / 16f);
        matrices.peek().getPositionMatrix().transformPosition(vector);
        matrices.pop();
        return new float[]{vector.x, vector.y};
    }
}
