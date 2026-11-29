package axelotol.modules.impl.cosmetics.pet;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.cosmetics.CosmeticView;
import axelotol.modules.impl.cosmetics.Pets;
import axelotol.modules.impl.cosmetics.model.Look;
import axelotol.modules.impl.cosmetics.model.Models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class PetWorld {
    private record Draw(PetMotion.Frame frame, float clock, float turn, boolean flying, int light, List<PetShadow.Piece> shadow) {}
    private final Map<UUID, PetMotion> pets = new HashMap<>();
    private final List<Draw> frames = new ArrayList<>();
    private ClientWorld world;
    private Look look;
    private float size;

    public void clear() {
        pets.clear();
        frames.clear();
        world = null;
        look = null;
    }

    public void tick(Pets module) {
        MinecraftClient client = MinecraftClient.getInstance();
        Look selected = Models.find(Models.PETS, module.model.getSelected());
        if (client.world != world || selected != look) clear();
        if (!module.isState() || client.world == null || client.player == null || selected == null) {
            clear();
            return;
        }
        world = client.world;
        look = selected;
        size = module.scale.getValue();
        PetTerrain terrain = new PetTerrain(world, size * 0.2, PetRenderer.shape(look).height() * size);
        Set<UUID> active = new HashSet<>();
        for (PlayerEntity owner : world.getPlayers()) {
            if (!CosmeticView.visible(owner, module, module.targets) || owner.squaredDistanceTo(client.player) > 4096) continue;
            active.add(owner.getUuid());
            PetMotion motion = pets.computeIfAbsent(owner.getUuid(), uuid -> new PetMotion(uuid.hashCode()));
            boolean flying = flying(module, owner);
            double angle = Math.toRadians(owner.bodyYaw);
            double distance = module.distance.getValue();
            double side = module.position.isSelected("Слева") ? -distance : distance;
            double behind = 0.6;
            if (module.position.isSelected("За спиной")) {
                side = 0;
                behind = distance;
            } else if (module.position.isSelected("Орбита")) {
                side = Math.cos(owner.age * 0.025) * distance;
                behind = Math.sin(owner.age * 0.025) * distance;
            }
            Vec3d goal = owner.getEntityPos().add(-Math.cos(angle) * side + Math.sin(angle) * behind,
                    flying ? module.height.getValue() : 0, -Math.sin(angle) * side - Math.cos(angle) * behind);
            motion.tick(goal, flying, module.roam.isValue(), module.speed.getValue(), terrain);
        }
        pets.keySet().retainAll(active);
    }

    private boolean flying(Pets module, PlayerEntity owner) {
        return module.behavior.isSelected("Полёт") || module.behavior.isSelected("Естественно")
                && (PetRenderer.flies(look) || owner.isGliding() || owner.isSwimming());
    }

    public void capture(Pets module, Frustum frustum, float delta) {
        frames.clear();
        MinecraftClient client = MinecraftClient.getInstance();
        if (!module.isState() || world == null || client.world != world || client.player == null
                || look != Models.find(Models.PETS, module.model.getSelected())) {
            clear();
            return;
        }
        size = module.scale.getValue();
        double radius = PetRenderer.shape(look).reach() * size + 0.3;
        for (PlayerEntity owner : world.getPlayers()) {
            PetMotion motion = pets.get(owner.getUuid());
            if (motion == null || !CosmeticView.visible(owner, module, module.targets)) continue;
            PetMotion.Frame frame = motion.frame(delta);
            if (frame == null) continue;
            Vec3d center = frame.pos().add(0, PetRenderer.shape(look).foot() * size, 0);
            if (!frustum.isVisible(new Box(center.subtract(radius, radius, radius), center.add(radius, radius, radius)))) continue;
            boolean animated = module.animate.isValue();
            Vec3d facing = owner.getLerpedPos(delta).subtract(frame.pos());
            float turn = (float) Math.toDegrees(Math.atan2(-facing.x, facing.z)) - frame.yaw();
            turn = Math.clamp((turn % 360 + 540) % 360 - 180, -35, 35) * (1 - frame.stride());
            if (!animated) frame = new PetMotion.Frame(frame.pos(), frame.yaw(), 0, 0, 0, 0, 0, 0);
            frames.add(new Draw(frame, animated ? (owner.age + delta) / 20 : 0, animated ? turn : 0,
                    flying(module, owner), WorldRenderer.getLightmapCoordinates(world, BlockPos.ofFloored(center)),
                    client.options.getEntityShadows().getValue() ? PetShadow.capture(world, frame.pos(), size) : List.of()));
        }
    }

    public void render(MatrixStack stack, OrderedRenderCommandQueue queue, Vec3d camera) {
        for (Draw draw : frames) {
            PetMotion.Frame frame = draw.frame();
            Vec3d offset = frame.pos().subtract(camera);
            stack.push();
            stack.translate(offset.x, offset.y, offset.z);
            PetShadow.draw(stack, queue, draw.shadow(), size);
            stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - frame.yaw()));
            stack.scale(-1, -1, 1);
            PetRenderer.draw(stack, queue, draw.light(), look, size, draw.clock(), frame, draw.turn(), draw.flying());
            stack.pop();
        }
    }
}
