package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import axelotol.events.impl.PacketEvent;
import axelotol.util.string.PlayerInteractionHelper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ScriptPacketApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public boolean isSend(PacketEvent event) {
        return event != null && event.isSend();
    }

    public boolean isReceive(PacketEvent event) {
        return event != null && !event.isSend();
    }

    public void cancel(PacketEvent event) {
        if (event != null) event.setCancelled(true);
    }

    public boolean cancelled(PacketEvent event) {
        return event != null && event.isCancelled();
    }

    public String name(Object packet) {
        Packet<?> value = unwrap(packet);
        return value == null ? "" : value.getClass().getSimpleName();
    }

    public boolean is(Object packet, String match) {
        if (match == null) return false;
        return name(packet).toLowerCase(Locale.ROOT).contains(match.toLowerCase(Locale.ROOT));
    }

    public Packet<?> raw(PacketEvent event) {
        return event == null ? null : event.getPacket();
    }

    public void replace(PacketEvent event, Packet<?> packet) {
        if (event != null && packet != null) event.setPacket(packet);
    }

    public void send(Packet<?> packet) {
        if (packet == null || MC.getNetworkHandler() == null) return;
        MC.getNetworkHandler().sendPacket(packet);
    }

    public void sendSilent(Packet<?> packet) {
        if (packet == null || MC.getNetworkHandler() == null) return;
        PlayerInteractionHelper.sendPacketWithOutEvent(packet);
    }

    public Object field(Object packet, String name) {
        Packet<?> value = unwrap(packet);
        if (value == null || name == null) return null;
        for (Class<?> type = value.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(value);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public List<String> fields(Object packet) {
        List<String> names = new ArrayList<>();
        Packet<?> value = unwrap(packet);
        if (value == null) return names;
        for (Class<?> type = value.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
            try {
                for (Field field : type.getDeclaredFields()) {
                    if (!field.isSynthetic() && !names.contains(field.getName())) names.add(field.getName());
                }
            } catch (Throwable ignored) {
            }
        }
        return names;
    }

    public Packet<?> move(double x, double y, double z, boolean onGround) {
        if (MC.player == null) return null;
        return new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, onGround, MC.player.horizontalCollision);
    }

    public Packet<?> moveFull(double x, double y, double z, double yaw, double pitch, boolean onGround) {
        if (MC.player == null) return null;
        return new PlayerMoveC2SPacket.Full(x, y, z, (float) yaw, (float) pitch, onGround, MC.player.horizontalCollision);
    }

    public Packet<?> look(double yaw, double pitch, boolean onGround) {
        if (MC.player == null) return null;
        return new PlayerMoveC2SPacket.Full(MC.player.getX(), MC.player.getY(), MC.player.getZ(),
                (float) yaw, (float) pitch, onGround, MC.player.horizontalCollision);
    }

    public Packet<?> ground(boolean onGround) {
        if (MC.player == null) return null;
        return new PlayerMoveC2SPacket.OnGroundOnly(onGround, MC.player.horizontalCollision);
    }

    public Packet<?> slot(int hotbar) {
        return new UpdateSelectedSlotC2SPacket(Math.max(0, Math.min(8, hotbar)));
    }

    public Packet<?> swing(boolean offhand) {
        return new HandSwingC2SPacket(offhand ? Hand.OFF_HAND : Hand.MAIN_HAND);
    }

    public Packet<?> useItem(boolean offhand) {
        if (MC.player == null) return null;
        return new PlayerInteractItemC2SPacket(offhand ? Hand.OFF_HAND : Hand.MAIN_HAND, 0,
                MC.player.getYaw(), MC.player.getPitch());
    }

    public Packet<?> command(String mode) {
        if (MC.player == null) return null;
        return new ClientCommandC2SPacket(MC.player, mode(mode));
    }

    public Packet<?> action(String action, double x, double y, double z, String face) {
        return new PlayerActionC2SPacket(action(action), BlockPos.ofFloored(x, y, z), face(face));
    }

    public Packet<?> closeScreen() {
        if (MC.player == null) return null;
        return new CloseHandledScreenC2SPacket(MC.player.currentScreenHandler.syncId);
    }

    private static Packet<?> unwrap(Object packet) {
        if (packet instanceof PacketEvent event) return event.getPacket();
        return packet instanceof Packet<?> value ? value : null;
    }

    private static Direction face(String name) {
        return name == null ? Direction.DOWN : ScriptInteractApi.direction(name);
    }

    private static ClientCommandC2SPacket.Mode mode(String name) {
        if (name == null) return ClientCommandC2SPacket.Mode.START_SPRINTING;
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "stopsprint", "stop_sprinting" -> ClientCommandC2SPacket.Mode.STOP_SPRINTING;
            case "elytra", "fly", "start_fall_flying" -> ClientCommandC2SPacket.Mode.START_FALL_FLYING;
            case "open_inventory", "inventory" -> ClientCommandC2SPacket.Mode.OPEN_INVENTORY;
            case "stop_sleeping", "wake" -> ClientCommandC2SPacket.Mode.STOP_SLEEPING;
            case "jump", "start_riding_jump" -> ClientCommandC2SPacket.Mode.START_RIDING_JUMP;
            case "stop_riding_jump" -> ClientCommandC2SPacket.Mode.STOP_RIDING_JUMP;
            default -> ClientCommandC2SPacket.Mode.START_SPRINTING;
        };
    }

    private static PlayerActionC2SPacket.Action action(String name) {
        if (name == null) return PlayerActionC2SPacket.Action.START_DESTROY_BLOCK;
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "abort", "abort_destroy_block" -> PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK;
            case "stop", "stop_destroy_block" -> PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK;
            case "drop", "drop_item" -> PlayerActionC2SPacket.Action.DROP_ITEM;
            case "dropall", "drop_all_items" -> PlayerActionC2SPacket.Action.DROP_ALL_ITEMS;
            case "release", "release_use_item" -> PlayerActionC2SPacket.Action.RELEASE_USE_ITEM;
            case "swap", "swap_item_with_offhand" -> PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND;
            default -> PlayerActionC2SPacket.Action.START_DESTROY_BLOCK;
        };
    }
}
