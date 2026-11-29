package axelotol.modules.impl.movement;

import lombok.Getter;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.util.Hand;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.UsingItemEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.impl.movement.noslow.ReallyWorldMode;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;

@FunctionRegister(name = "NoSlow", category = ModuleCategory.MOVEMENT, description = "Уменьшает замедление при использовании предметов")
public class NoSlow extends ModuleStructure {
    @Getter
    private final SelectSetting mode = new SelectSetting("Режим", "Способ уменьшения замедления")
            .value("Grim-V", "Grim-N", "ReallyWorld").onChange(this::reset);
    private final ReallyWorldMode rw = new ReallyWorldMode();
    private ClientPlayerEntity player;
    private Hand hand = Hand.MAIN_HAND;
    private volatile boolean setback;

    public static NoSlow getInstance() {
        return Instance.get(NoSlow.class);
    }

    public NoSlow() {
        settings(mode);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!mode.isSelected("ReallyWorld") || mc.player == null) {
            reset();
            return;
        }
        if (player != mc.player) {
            reset();
            player = mc.player;
        }
        boolean using = mc.player.isUsingItem();
        if (!using && !mc.options.useKey.isPressed()) {
            rw.reset();
            setback = false;
            return;
        }
        if (setback) {
            rw.setback();
            setback = false;
        }
        if (using) hand = mc.player.getActiveHand();
        int slot = hand == Hand.OFF_HAND ? 40 : mc.player.getInventory().getSelectedSlot();
        rw.update(slot, using ? mc.player.getItemUseTime() : -1, mc.player.getStackInHand(hand).getCount());
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() && mode.isSelected("ReallyWorld") && event.getPacket() instanceof PlayerPositionLookS2CPacket) setback = true;
    }

    @EventHandler
    public void onWorld(WorldChangeEvent event) {
        reset();
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        reset();
    }

    private void reset() {
        rw.reset();
        player = null;
        hand = Hand.MAIN_HAND;
        setback = false;
    }

    @EventHandler
    public void onUsingItem(UsingItemEvent event) {
        if (event.getType() != EventType.ON || mc.player == null || !mc.player.isUsingItem() || mc.player.hasVehicle()) return;
        int use = mc.player.getItemUseTime();
        if (mode.isSelected("ReallyWorld")) {
            if (setback || !mc.player.isOnGround() || mc.player.isGliding() || mc.player.getAbilities().flying
                    || mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.isClimbing()) return;
            if (rw.cancel(use)) event.cancel();
            return;
        }
        if (mode.isSelected("Grim-V")) {
            if (use >= 3 && mc.player.age % 3 == 0) event.cancel();
            return;
        }
        if (use >= 6 && (mc.player.age & 1) == 0) event.cancel();
    }
}
