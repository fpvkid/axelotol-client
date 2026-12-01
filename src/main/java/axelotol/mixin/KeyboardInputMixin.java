package axelotol.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import axelotol.events.api.EventManager;
import axelotol.events.impl.InputEvent;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MoveInput;
import axelotol.modules.impl.movement.GuiMove;

import static axelotol.util.IMinecraft.mc;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin {

    @ModifyExpressionValue(method = "tick", at = @At(value = "NEW", target = "(ZZZZZZZ)Lnet/minecraft/util/PlayerInput;"))
    private PlayerInput tickHook(PlayerInput original) {
        InputEvent event = new InputEvent(original);
        EventManager.callEvent(event);
        GuiMove guiMove = GuiMove.getInstance();
        PlayerInput input = transformInput(event);
        return guiMove == null ? input : guiMove.applyInput(input);
    }

    @Unique
    private PlayerInput transformInput(InputEvent event) {
        PlayerInput input = event.getInput();
        if (input == null || event.isMoveHandled()) return input;
        AngleConnection rotationController = AngleConnection.INSTANCE;
        Angle angle = rotationController.getCurrentAngle();
        if (mc.player == null || angle == null || !rotationController.isLastMoveCorrection()) return input;
        boolean freeOrReturning = rotationController.isLastFreeCorrection()
                || rotationController.isReturning()
                || rotationController.getActiveProvider() == null;
        if (!freeOrReturning) return input;
        int forward = (int) KeyboardInput.getMovementMultiplier(input.forward(), input.backward());
        int sideways = (int) KeyboardInput.getMovementMultiplier(input.left(), input.right());
        MoveInput corrected = MoveInput.rotate(forward, sideways, mc.player.getYaw(), angle.getYaw());
        boolean allowSprint = input.sprint() && corrected.forward() > 0;
        return new PlayerInput(
                corrected.forward() > 0,
                corrected.forward() < 0,
                corrected.sideways() > 0,
                corrected.sideways() < 0,
                input.jump(),
                input.sneak(),
                allowSprint);
    }
}
