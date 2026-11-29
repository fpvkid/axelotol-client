package axelotol.modules.impl.player;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.PlayerTravelEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import axelotol.util.string.PlayerInteractionHelper;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "NoFall", category = ModuleCategory.PLAYER, description = "Снижает риск получения урона от падения")
public class NoFall extends ModuleStructure {

    SelectSetting mode = new SelectSetting("Режим", "Выберите тип")
            .value("Grim", "Matrix")
            .selected("Grim");

    @NonFinal
    int fallCounter = 0;
    @NonFinal
    boolean shouldJump = false;

    public NoFall() {
        super();
        settings(mode);
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (!state || mc.player == null || mc.world == null) return;
        if (!mode.isSelected("Grim")) return;

        if (shouldJump) {
            event.setJumping(true);
            shouldJump = false;
            fallCounter = 0;
            setState(false);
        }
    }

    @EventHandler
    public void onTravel(PlayerTravelEvent event) {
        if (!state || mc.player == null || mc.world == null) return;

        if (mode.isSelected("Grim")) {
            if (event.isPre()) {
                if (mc.player.isOnGround()) {
                    if (mc.player.verticalCollision && fallCounter > 0) {
                        Vec3d motion = mc.player.getVelocity();
                        if (motion.x == 0.0 && motion.z == 0.0) {
                            shouldJump = true;
                        } else {
                            PlayerInteractionHelper.sendPacketWithOutEvent(
                                new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING)
                            );
                        }
                    }
                    fallCounter = 0;
                } else {
                    if (mc.player.getVelocity().y < -0.08) {
                        fallCounter++;
                    }
                }
            }
        } else if (mode.isSelected("Matrix")) {
            if (event.isPre()) {
                if (mc.player.fallDistance > 2.0F) {
                    PlayerInteractionHelper.sendPacketWithOutEvent(
                        new PlayerMoveC2SPacket.OnGroundOnly(true, mc.player.horizontalCollision)
                    );
                    mc.player.fallDistance = 0.0F;
                }
            }
        }
    }

    @Override
    public void deactivate() {
        super.deactivate();
        fallCounter = 0;
        shouldJump = false;
    }
}
