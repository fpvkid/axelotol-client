package axelotol.events.api.types;

import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.PlayerInput;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.UsingItemEvent;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.impl.combat.CombatLock;

public class EventListener implements Listener {
    public static boolean serverSprint;
    public static boolean lastInputSprint;
    public static boolean lastInputSneak;
    public static boolean lastInputMove;
    public static int selectedSlot;

    @EventHandler
    public void onTick(TickEvent e) {
        var core = AxelotolClient.getInstance().getCore();
        core.getAttackPerpetrator().tick();
        var hud = core.getHudManager();
        if (hud != null) hud.tick();
    }

    @EventHandler(Priority.LOWEST)
    public void onPacket(PacketEvent e) {
        AxelotolClient.getInstance().getCore().getAttackPerpetrator().onPacket(e);
        AxelotolClient.getInstance().getCore().getHudManager().onPacket(e);

        if (e.isCancelled()) return;
        if (e.getType() == PacketEvent.Type.RECEIVE) {
            if (e.getPacket() instanceof PlayerPositionLookS2CPacket) {
                CombatLock.noteServerTeleport();
            }
            return;
        }
        if (e.getType() != PacketEvent.Type.SEND) return;
        switch (e.getPacket()) {
            case ClientCommandC2SPacket command -> serverSprint = switch (command.getMode()) {
                case ClientCommandC2SPacket.Mode.START_SPRINTING -> true;
                case ClientCommandC2SPacket.Mode.STOP_SPRINTING -> false;
                default -> serverSprint;
            };
            case PlayerInputC2SPacket packet -> {
                PlayerInput in = packet.input();
                lastInputSprint = in.sprint();
                lastInputSneak = in.sneak();
                lastInputMove = in.forward() || in.backward() || in.left() || in.right() || in.jump();
            }
            case PlayerMoveC2SPacket move -> CombatLock.noteSentMove(move);
            case ClientTickEndC2SPacket ignored -> CombatLock.exitPostMoveWindow();
            case UpdateSelectedSlotC2SPacket slot -> selectedSlot = slot.getSelectedSlot();
            default -> {}
        }
    }

    @EventHandler
    public void onUsingItemEvent(UsingItemEvent e) {
        AxelotolClient.getInstance().getCore().getAttackPerpetrator().onUsingItem(e);
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        resetConnectionState();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        resetConnectionState();
    }

    private void resetConnectionState() {
        serverSprint = false;
        lastInputSprint = false;
        lastInputSneak = false;
        lastInputMove = false;
        selectedSlot = 0;
        CombatLock.reset();
        AxelotolClient client = AxelotolClient.getInstance();
        if (client != null && client.getCore() != null && client.getCore().getAttackPerpetrator() != null) {
            client.getCore().getAttackPerpetrator().getAttackHandler().discardSprintState();
        }
    }

}
