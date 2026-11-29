package axelotol.mixin;

import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Scoreboard.class)
public abstract class ScoreboardMixin {
    @Shadow public abstract @Nullable Team getScoreHolderTeam(String scoreHolderName);

    @Inject(method = "removeScoreHolderFromTeam", at = @At("HEAD"), cancellable = true)
    private void onRemoveScoreHolderFromTeam(String scoreHolderName, Team team, CallbackInfo ci) {
        if (team == null || this.getScoreHolderTeam(scoreHolderName) != team) {
            if (team != null) {
                team.getPlayerList().remove(scoreHolderName);
            }
            ci.cancel();
        }
    }
}
