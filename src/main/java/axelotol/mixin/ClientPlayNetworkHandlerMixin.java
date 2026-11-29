package axelotol.mixin;

import net.minecraft.client.MinecraftClient;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.ChunkLoadDistanceS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.SimulationDistanceS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.sound.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.util.IMinecraft;
import axelotol.events.api.EventManager;
import axelotol.events.impl.ChatEvent;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.impl.render.Particles;

import axelotol.screens.hud.Notifications;
import axelotol.screens.hud.StatusBarCenter;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin implements IMinecraft {

    @Unique
    private static final int MAX_SAFE_CHUNK_DISTANCE = 32;

    @Shadow
    private ClientWorld world;

    @Shadow
    private Scoreboard scoreboard;

    @Shadow
    private static ItemStack getActiveDeathProtector(PlayerEntity player) {
        return null;
    }

    @Unique
    private boolean worldNotNull;

    @Inject(method = "onChunkLoadDistance", at = @At("HEAD"), cancellable = true)
    private void onChunkLoadDistanceHead(ChunkLoadDistanceS2CPacket packet, CallbackInfo ci) {
        try {
            int distance = packet.getDistance();
            if (distance > MAX_SAFE_CHUNK_DISTANCE || distance < 2) {
                ci.cancel();
                Notifications notifications = Notifications.getInstance();
                if (notifications != null) {
                    notifications.addNotificationUnique("crash:chunks", "Внимание: Администратор пытался крашнуть игру (Чанки)", 8000L);
                }
                StatusBarCenter.get().crashAttemptBlocked("Чанки");
            }
        } catch (Throwable ignored) {
            ci.cancel();
        }
    }

    @Inject(method = "onSimulationDistance", at = @At("HEAD"), cancellable = true)
    private void onSimulationDistanceHead(SimulationDistanceS2CPacket packet, CallbackInfo ci) {
        try {
            int distance = packet.simulationDistance();
            if (distance > MAX_SAFE_CHUNK_DISTANCE || distance < 0) {
                ci.cancel();
                Notifications notifications = Notifications.getInstance();
                if (notifications != null) {
                    notifications.addNotificationUnique("crash:simulation", "Внимание: Администратор пытался крашнуть игру (Симуляция)", 8000L);
                }
                StatusBarCenter.get().crashAttemptBlocked("Симуляция");
            }
        } catch (Throwable ignored) {
            ci.cancel();
        }
    }

    @Inject(method = "onEntityVelocityUpdate", at = @At("HEAD"), cancellable = true)
    private void onEntityVelocityUpdateHead(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        try {
            net.minecraft.util.math.Vec3d vel = packet.getVelocity();
            if (vel == null ||
                Double.isNaN(vel.x) || Double.isInfinite(vel.x) || Math.abs(vel.x) > 1000.0 ||
                Double.isNaN(vel.y) || Double.isInfinite(vel.y) || Math.abs(vel.y) > 1000.0 ||
                Double.isNaN(vel.z) || Double.isInfinite(vel.z) || Math.abs(vel.z) > 1000.0) {
                ci.cancel();
                Notifications notifications = Notifications.getInstance();
                if (notifications != null) {
                    notifications.addNotificationUnique("crash:velocity", "Внимание: Администратор пытался крашнуть игру (Велосити)", 8000L);
                }
                StatusBarCenter.get().crashAttemptBlocked("Велосити");
            }
        } catch (Throwable ignored) {
            ci.cancel();
        }
    }

    @Inject(method = "onPlayerPositionLook", at = @At("HEAD"), cancellable = true)
    private void onPlayerPositionLookHead(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
        try {
            if (packet.change() == null || packet.change().position() == null) {
                ci.cancel();
                return;
            }
            net.minecraft.util.math.Vec3d pos = packet.change().position();
            float yaw = packet.change().yaw();
            float pitch = packet.change().pitch();

            if (Double.isNaN(pos.x) || Double.isInfinite(pos.x) || Math.abs(pos.x) > 3.2E7 ||
                Double.isNaN(pos.y) || Double.isInfinite(pos.y) || Math.abs(pos.y) > 20000.0 ||
                Double.isNaN(pos.z) || Double.isInfinite(pos.z) || Math.abs(pos.z) > 3.2E7 ||
                Float.isNaN(yaw) || Float.isInfinite(yaw) || Math.abs(yaw) > 1E7f ||
                Float.isNaN(pitch) || Float.isInfinite(pitch) || Math.abs(pitch) > 1E7f) {
                ci.cancel();
                Notifications notifications = Notifications.getInstance();
                if (notifications != null) {
                    notifications.addNotificationUnique("crash:rotation", "Внимание: Администратор пытался крашнуть игру (Ротация/Коорд)", 8000L);
                }
                StatusBarCenter.get().crashAttemptBlocked("Ротация/Коорд");
            }
        } catch (Throwable ignored) {
            ci.cancel();
        }
    }

    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void onSendChatMessage(String message, CallbackInfo ci) {
        ChatEvent event = new ChatEvent(message);
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @Shadow
    public abstract net.minecraft.network.ClientConnection getConnection();

    @Inject(method = "onGameJoin", at = @At("HEAD"), cancellable = true)
    private void onGameJoinHead(GameJoinS2CPacket packet, CallbackInfo info) {
        worldNotNull = world != null;
    }

    @Inject(method = "onGameJoin", at = @At("TAIL"))
    private void onGameJoinTail(GameJoinS2CPacket packet, CallbackInfo info) {
        if (worldNotNull) {
            EventManager.callEvent(GameLeftEvent.get());
        }
    }

    @Inject(method = "onGameJoin", at = @At("RETURN"))
    private void onGameJoin(GameJoinS2CPacket packet, CallbackInfo ci) {
        EventManager.callEvent(WorldChangeEvent.get());
    }

    @Inject(method = "onPlayerRespawn", at = @At("RETURN"))
    private void onPlayerRespawn(PlayerRespawnS2CPacket packet, CallbackInfo ci) {
        EventManager.callEvent(WorldChangeEvent.get());
    }

    @Inject(method = "onEntityStatus", at = @At("HEAD"), cancellable = true)
    private void onEntityStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
        if (packet.getStatus() == 35) {
            Entity entity = packet.getEntity(mc.world);
            if (entity != null) {
                Particles particlesMod = Particles.getInstance();
                if (particlesMod != null && particlesMod.isState() && particlesMod.triggers.isSelected("Тотем")) {
                    particlesMod.onTotemPop(entity);

                    mc.world.playSoundClient(entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ITEM_TOTEM_USE, entity.getSoundCategory(), 1.0F, 1.0F, false);

                    if (entity == mc.player) {
                        mc.gameRenderer.showFloatingItem(getActiveDeathProtector(mc.player));
                    }

                    ci.cancel();
                }
            }
        }
    }

    @Inject(method = "onTeam", at = @At("HEAD"), cancellable = true)
    private void onTeamHead(TeamS2CPacket packet, CallbackInfo ci) {

        if (!MinecraftClient.getInstance().isOnThread()) return;
        if (packet == null || packet.getTeamName() == null) return;
        if (packet.getTeamOperation() != TeamS2CPacket.Operation.ADD && (scoreboard == null || scoreboard.getTeam(packet.getTeamName()) == null)) {
            ci.cancel();
        }
    }

    @Inject(method = "onEntityPassengersSet", at = @At("HEAD"), cancellable = true)
    private void onEntityPassengersSetHead(EntityPassengersSetS2CPacket packet, CallbackInfo ci) {
        if (!MinecraftClient.getInstance().isOnThread()) return;
        if (packet == null) return;
        if (world != null && world.getEntityById(packet.getEntityId()) == null) {
            ci.cancel();
        }
    }

    @Redirect(method = "setPublicSession", at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;warn(Ljava/lang/String;Ljava/lang/Object;)V"))
    private void suppressMissingServicesKeyWarn(org.slf4j.Logger instance, String message, Object arg) {
    }

    @Redirect(method = "onPlayerList", at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;warn(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V"))
    private void suppressPlayerInfoUpdateWarn(org.slf4j.Logger instance, String message, Object arg1, Object arg2) {
    }
}
