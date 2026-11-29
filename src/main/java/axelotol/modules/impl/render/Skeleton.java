package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.math.Projection;
import axelotol.util.render.Render3D;
import axelotol.util.repository.friend.FriendUtils;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "Skeleton", category = ModuleCategory.RENDER, description = "Отображает 3D скелет игроков")
public class Skeleton extends ModuleStructure {

    public static Skeleton getInstance() {
        return Instance.get(Skeleton.class);
    }

    MultiSelectSetting targets = new MultiSelectSetting("Цели", "Сущности для отображения скелета")
            .value("Игроки", "Друзья", "Себя")
            .selected("Игроки", "Друзья");

    ColorSetting color = new ColorSetting("Цвет", "Цвет скелета")
            .value(0xFFFFFFFF);

    private static final MatrixStack STACK = new MatrixStack();
    private static final Vector3f SCRATCH = new Vector3f();
    private static final float[] POINTS = new float[33];
    private static final double MAX_DIST_SQ = 128.0 * 128.0;

    private static final int HEAD_TOP = 0;
    private static final int HEAD_JOINT = 3;
    private static final int LEFT_SHOULDER = 6;
    private static final int RIGHT_SHOULDER = 9;
    private static final int LEFT_HAND = 12;
    private static final int RIGHT_HAND = 15;
    private static final int PELVIS = 18;
    private static final int LEFT_HIP = 21;
    private static final int RIGHT_HIP = 24;
    private static final int LEFT_FOOT = 27;
    private static final int RIGHT_FOOT = 30;

    public Skeleton() {
        super();
        settings(targets, color);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (mc.world == null || mc.player == null) return;
        float tickDelta = e.getPartialTicks();
        boolean self = targets.isSelected("Себя");
        boolean friends = targets.isSelected("Друзья");
        boolean others = targets.isSelected("Игроки");
        boolean firstPerson = mc.options.getPerspective().isFirstPerson();
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        int baseColor = color.getColorNoAlpha();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == null || player.isRemoved() || !player.isAlive()) continue;
            boolean isSelf = player == mc.player;
            if (isSelf && (!self || firstPerson)) continue;
            boolean isFriend = !isSelf && FriendUtils.isFriend(player);
            if (isFriend && !friends) continue;
            if (!isSelf && !isFriend && !others) continue;

            double px = MathHelper.lerp(tickDelta, player.lastX, player.getX());
            double py = MathHelper.lerp(tickDelta, player.lastY, player.getY());
            double pz = MathHelper.lerp(tickDelta, player.lastZ, player.getZ());
            double dx = px - camera.x, dy = py - camera.y, dz = pz - camera.z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < 1.0 || distSq > MAX_DIST_SQ) continue;

            float halfW = player.getWidth() * 0.5F;
            float height = player.getHeight();
            if (!Projection.inFrustum(px - halfW, py, pz - halfW, px + halfW, py + height, pz + halfW)) continue;

            drawSkeleton(player, px, py, pz, tickDelta, isFriend ? 0xFF00FF00 : baseColor);
        }
    }

    private void drawSkeleton(PlayerEntity player, double px, double py, double pz, float tickDelta, int baseColor) {
        if (!(mc.getEntityRenderDispatcher().getAndUpdateRenderState(player, tickDelta) instanceof PlayerEntityRenderState state)) return;
        if (!(mc.getEntityRenderDispatcher().getRenderer(state) instanceof PlayerEntityRenderer<?> renderer)) return;
        PlayerEntityModel model = renderer.getModel();
        model.setAngles(state);

        STACK.push();
        Vec3d offset = renderer.getPositionOffset(state);
        STACK.translate(px + offset.x, py + offset.y, pz + offset.z);
        STACK.scale(state.baseScale, state.baseScale, state.baseScale);
        STACK.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - state.bodyYaw));
        if (state.usingRiptide) {
            STACK.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F - state.pitch));
            STACK.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(state.age * -75.0F));
        } else if (state.isGliding) {
            STACK.multiply(RotationAxis.POSITIVE_X.rotationDegrees(state.getGlidingProgress() * (-90.0F - state.pitch)));
            if (state.applyFlyingRotation) {
                STACK.multiply(RotationAxis.POSITIVE_Y.rotation(state.flyingRotation));
            }
        } else if (state.leaningPitch > 0.0F) {
            float targetPitch = state.touchingWater ? -90.0F - state.pitch : -90.0F;
            STACK.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.lerp(state.leaningPitch, 0.0F, targetPitch)));
            if (state.isSwimming) {
                STACK.translate(0.0F, -1.0F, 0.3F);
            }
        }

        STACK.scale(-0.9375F, -0.9375F, 0.9375F);
        STACK.translate(0.0F, -1.501F, 0.0F);
        model.getRootPart().applyTransform(STACK);

        modelPoint(HEAD_TOP, model.head, 0.0F, -4.0F, 0.0F);
        modelPoint(HEAD_JOINT, model.head, 0.0F, 0.0F, 0.0F);
        modelPoint(LEFT_SHOULDER, model.leftArm, 0.0F, 0.0F, 0.0F);
        modelPoint(RIGHT_SHOULDER, model.rightArm, 0.0F, 0.0F, 0.0F);
        modelPoint(LEFT_HAND, model.leftArm, 0.0F, 11.35F, 0.0F);
        modelPoint(RIGHT_HAND, model.rightArm, 0.0F, 11.35F, 0.0F);
        modelPoint(PELVIS, model.body, 0.0F, 12.0F, 0.0F);
        modelPoint(LEFT_HIP, model.leftLeg, 0.0F, 0.0F, 0.0F);
        modelPoint(RIGHT_HIP, model.rightLeg, 0.0F, 0.0F, 0.0F);
        modelPoint(LEFT_FOOT, model.leftLeg, 0.0F, 12.0F, 0.0F);
        modelPoint(RIGHT_FOOT, model.rightLeg, 0.0F, 12.0F, 0.0F);
        STACK.pop();

        float shoulderX = (POINTS[LEFT_SHOULDER] + POINTS[RIGHT_SHOULDER]) * 0.5f;
        float shoulderY = (POINTS[LEFT_SHOULDER + 1] + POINTS[RIGHT_SHOULDER + 1]) * 0.5f;
        float shoulderZ = (POINTS[LEFT_SHOULDER + 2] + POINTS[RIGHT_SHOULDER + 2]) * 0.5f;
        float hipX = (POINTS[LEFT_HIP] + POINTS[RIGHT_HIP]) * 0.5f;
        float hipY = (POINTS[LEFT_HIP + 1] + POINTS[RIGHT_HIP + 1]) * 0.5f;
        float hipZ = (POINTS[LEFT_HIP + 2] + POINTS[RIGHT_HIP + 2]) * 0.5f;

        int col = ColorUtil.withAlpha(baseColor, 225);
        bone(HEAD_TOP, HEAD_JOINT, col);
        boneTo(HEAD_JOINT, shoulderX, shoulderY, shoulderZ, col);
        bone(LEFT_SHOULDER, RIGHT_SHOULDER, col);
        bone(LEFT_SHOULDER, LEFT_HAND, col);
        bone(RIGHT_SHOULDER, RIGHT_HAND, col);
        boneFrom(shoulderX, shoulderY, shoulderZ, PELVIS, col);
        boneTo(PELVIS, hipX, hipY, hipZ, col);
        bone(LEFT_HIP, RIGHT_HIP, col);
        bone(LEFT_HIP, LEFT_FOOT, col);
        bone(RIGHT_HIP, RIGHT_FOOT, col);
    }

    private void modelPoint(int slot, ModelPart part, float x, float y, float z) {
        STACK.push();
        part.applyTransform(STACK);
        SCRATCH.set(x / 16.0F, y / 16.0F, z / 16.0F);
        STACK.peek().getPositionMatrix().transformPosition(SCRATCH);
        STACK.pop();
        POINTS[slot] = SCRATCH.x;
        POINTS[slot + 1] = SCRATCH.y;
        POINTS[slot + 2] = SCRATCH.z;
    }

    private void bone(int a, int b, int color) {
        line(POINTS[a], POINTS[a + 1], POINTS[a + 2], POINTS[b], POINTS[b + 1], POINTS[b + 2], color);
    }

    private void boneTo(int a, float x, float y, float z, int color) {
        line(POINTS[a], POINTS[a + 1], POINTS[a + 2], x, y, z, color);
    }

    private void boneFrom(float x, float y, float z, int b, int color) {
        line(x, y, z, POINTS[b], POINTS[b + 1], POINTS[b + 2], color);
    }

    private void line(float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        Render3D.drawLine(x1, y1, z1, x2, y2, z2, 0xB0000000, 0xB0000000, 2.4F, false);
        Render3D.drawLine(x1, y1, z1, x2, y2, z2, color, color, 1.15F, false);
    }
}
