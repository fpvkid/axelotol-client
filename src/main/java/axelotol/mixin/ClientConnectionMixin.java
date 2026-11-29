package axelotol.mixin;

import net.minecraft.network.ClientConnection;
import net.minecraft.network.listener.PacketListener;
import net.minecraft.network.packet.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.events.api.EventManager;
import axelotol.events.impl.PacketEvent;
import axelotol.modules.impl.movement.GuiMove;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;

@Mixin(ClientConnection.class)
public class ClientConnectionMixin {

    @Inject(method = "handlePacket", at = @At("HEAD"), cancellable = true)
    private static <T extends PacketListener> void handlePacketPre(Packet<T> packet, PacketListener listener, CallbackInfo info) {
        if (packet == null) return;

        try {
            if (packet instanceof net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket velPacket) {
                net.minecraft.util.math.Vec3d vel = velPacket.getVelocity();
                if (vel == null ||
                    Double.isNaN(vel.x) || Double.isInfinite(vel.x) || Math.abs(vel.x) > 1000.0 ||
                    Double.isNaN(vel.y) || Double.isInfinite(vel.y) || Math.abs(vel.y) > 1000.0 ||
                    Double.isNaN(vel.z) || Double.isInfinite(vel.z) || Math.abs(vel.z) > 1000.0) {
                    info.cancel();
                    triggerAlert("Велосити", "velocity");
                    return;
                }
            }

            if (packet instanceof net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket posPacket) {
                if (posPacket.change() != null && posPacket.change().position() != null) {
                    net.minecraft.util.math.Vec3d pos = posPacket.change().position();
                    float yaw = posPacket.change().yaw();
                    float pitch = posPacket.change().pitch();
                    if (Double.isNaN(pos.x) || Double.isInfinite(pos.x) || Math.abs(pos.x) > 3.2E7 ||
                        Double.isNaN(pos.y) || Double.isInfinite(pos.y) || Math.abs(pos.y) > 20000.0 ||
                        Double.isNaN(pos.z) || Double.isInfinite(pos.z) || Math.abs(pos.z) > 3.2E7 ||
                        Float.isNaN(yaw) || Float.isInfinite(yaw) || Math.abs(yaw) > 1E7f ||
                        Float.isNaN(pitch) || Float.isInfinite(pitch) || Math.abs(pitch) > 1E7f) {
                        info.cancel();
                        triggerAlert("Ротация/Коорд", "rotation");
                        return;
                    }
                }
            }

            if (packet instanceof net.minecraft.network.packet.s2c.play.ChunkLoadDistanceS2CPacket chunkPacket) {
                int distance = chunkPacket.getDistance();
                if (distance > 32 || distance < 2) {
                    info.cancel();
                    triggerAlert("Чанки", "chunks");
                    return;
                }
            }

            if (packet instanceof net.minecraft.network.packet.s2c.play.SimulationDistanceS2CPacket simPacket) {
                int distance = simPacket.simulationDistance();
                if (distance > 32 || distance < 0) {
                    info.cancel();
                    triggerAlert("Симуляция", "simulation");
                    return;
                }
            }
        } catch (Throwable ignored) {}

        if (EventManager.hasPacketListeners) {
            PacketEvent packetEvent = new PacketEvent(packet, PacketEvent.Type.RECEIVE);
            EventManager.callEvent(packetEvent);
            if (packetEvent.isCancelled()) {
                info.cancel();
            }
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void sendPre(Packet<?> packet, CallbackInfo info) {
        if (EventManager.hasPacketListeners) {
            PacketEvent packetEvent = new PacketEvent(packet, PacketEvent.Type.SEND);
            EventManager.callEvent(packetEvent);
            if (packetEvent.isCancelled()) {
                info.cancel();
                return;
            }
        }
        if (packet instanceof net.minecraft.network.packet.c2s.common.CommonPongC2SPacket pong) {
            var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
            if (criticals != null && criticals.queuePong((ClientConnection) (Object) this, pong)) {
                info.cancel();
                return;
            }
        }
        if (packet instanceof net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket
                || packet instanceof net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket) {
            var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
            if (criticals != null && criticals.batchMove((ClientConnection) (Object) this, packet)) {
                info.cancel();
                return;
            }
        }
        if (packet instanceof ClickSlotC2SPacket || packet instanceof CloseHandledScreenC2SPacket
                || packet instanceof PlayerInteractBlockC2SPacket) {
            GuiMove guiMove = GuiMove.getInstance();
            if (guiMove != null && guiMove.queue(packet)) info.cancel();
        }
    }

    @Unique
    private static void triggerAlert(String type, String idSuffix) {
        try {
            net.minecraft.client.MinecraftClient.getInstance().execute(() -> {
                try {
                    axelotol.screens.hud.Notifications notifications = axelotol.screens.hud.Notifications.getInstance();
                    if (notifications != null) {
                        notifications.addNotificationUnique("crash:" + idSuffix, "Внимание: Администратор пытался крашнуть игру (" + type + ")", 8000L);
                    }
                    axelotol.screens.hud.StatusBarCenter.get().crashAttemptBlocked(type);
                } catch (Throwable ignored) {}
            });
        } catch (Throwable ignored) {}
    }
}
