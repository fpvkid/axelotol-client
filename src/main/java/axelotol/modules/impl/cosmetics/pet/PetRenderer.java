package axelotol.modules.impl.cosmetics.pet;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import axelotol.modules.impl.cosmetics.model.Look;
import axelotol.modules.impl.cosmetics.model.ModelShape;
import axelotol.modules.impl.cosmetics.model.Models;
import axelotol.modules.impl.cosmetics.model.ModelSurface;

import java.util.Map;
import java.util.stream.Collectors;

public final class PetRenderer {
    private static final Map<String, ModelShape> SHAPES = Models.PETS.stream().collect(Collectors.toUnmodifiableMap(Look::id, ModelShape::of));

    private PetRenderer() {}

    public static ModelShape shape(Look look) {
        return SHAPES.get(look.id());
    }

    public static boolean flies(Look look) {
        return switch (look.id()) {
            case "dragon_pet", "owl_pet", "robo_bee", "star_ray" -> true;
            default -> false;
        };
    }

    public static void draw(MatrixStack stack, OrderedRenderCommandQueue queue, int light, Look look, float size,
                            float clock, PetMotion.Frame frame, float turn, boolean flying) {
        float phase = frame.phase(), stride = frame.stride();
        float bob = flying ? (float) Math.sin(clock * 3) * 0.035f : Math.abs((float) Math.sin(phase)) * stride * 0.025f;
        stack.push();
        stack.translate(0, -bob, 0);
        body(stack, look.id(), clock, frame, flying);
        stack.translate(0, -shape(look).foot() * size, 0);
        stack.scale(size / 16, size / 16, size / 16);
        for (Look.Part part : look.parts()) {
            stack.push();
            stack.translate(part.offsetX(), part.offsetY(), part.offsetZ());
            pose(stack, part.motion(), clock, phase, flying ? stride * 0.2f : stride, turn, look.id().equals("robo_bee"));
            airborne(stack, part.motion(), frame);
            queue.submitCustom(stack, ModelSurface.layer(), (entry, vertices) -> part.mesh().render(entry, vertices, light));
            stack.pop();
        }
        stack.pop();
    }

    public static void body(MatrixStack stack, String id, float clock, PetMotion.Frame frame, boolean flying) {
        float squash = frame.impact() * 0.17f + frame.crouch() * 0.14f - frame.hop() * Math.abs(frame.rise()) * 0.06f;
        if (id.equals("slime_pet")) squash = squash * 1.6f + (float) Math.sin(frame.phase() * 2) * frame.stride() * 0.09f;
        float breath = (float) Math.sin(clock * 2.2f) * 0.009f * (1 - frame.stride()) * (1 - frame.hop());
        stack.scale(1 + squash * 0.4f + breath, 1 - squash, 1 + squash * 0.4f + breath);
        float pitch = flying ? -frame.rise() * 8 : -frame.rise() * frame.hop() * 12;
        stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        stack.multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.sin(frame.phase()) * frame.stride() * 0.025f * (1 - frame.hop())));
    }

    public static void airborne(MatrixStack stack, Look.Motion motion, PetMotion.Frame frame) {
        float tuck = frame.hop() * (0.38f + Math.max(0, frame.rise()) * 0.35f);
        switch (motion) {
            case STEP, COUNTER_STEP -> {
                stack.translate(0, -frame.hop() * 0.6f, 0);
                stack.multiply(RotationAxis.POSITIVE_X.rotation(motion == Look.Motion.STEP ? -tuck : tuck * 0.6f));
            }
            case LOOK -> stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-frame.rise() * frame.hop() * 8));
            case TAIL -> stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(frame.rise() * frame.hop() * 15));
            default -> { }
        }
    }

    public static void pose(MatrixStack stack, Look.Motion motion, float clock, float phase, float stride, float turn, boolean fast) {
        float flap = (float) Math.sin(clock * (fast ? 32 : 7)) * (fast ? 0.65f : 0.45f);
        float step = (float) Math.sin(phase) * stride * 0.65f;
        switch (motion) {
            case LEFT_FLAP -> stack.multiply(RotationAxis.POSITIVE_Z.rotation(flap));
            case RIGHT_FLAP -> stack.multiply(RotationAxis.POSITIVE_Z.rotation(-flap));
            case LEFT_WING -> stack.multiply(RotationAxis.POSITIVE_Y.rotation(flap * 0.5f));
            case RIGHT_WING -> stack.multiply(RotationAxis.POSITIVE_Y.rotation(-flap * 0.5f));
            case TAIL -> stack.multiply(RotationAxis.POSITIVE_Y.rotation((float) Math.sin(clock * 3.8f) * (0.16f + stride * 0.2f)));
            case STEP -> {
                stack.translate(0, -Math.max(0, (float) Math.sin(phase)) * stride * 0.55f, 0);
                stack.multiply(RotationAxis.POSITIVE_X.rotation(step));
            }
            case COUNTER_STEP -> {
                stack.translate(0, -Math.max(0, (float) -Math.sin(phase)) * stride * 0.55f, 0);
                stack.multiply(RotationAxis.POSITIVE_X.rotation(-step));
            }
            case LOOK -> {
                stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(turn));
                stack.multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.sin(clock * 1.3f) * 0.045f * (1 - stride)));
            }
            default -> { }
        }
    }
}
