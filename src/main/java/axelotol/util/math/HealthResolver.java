package axelotol.util.math;

import axelotol.util.IMinecraft;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.Formatting;

import java.util.Locale;

public final class HealthResolver implements IMinecraft {

    private HealthResolver() {}

    public static float getHealth(LivingEntity entity) {
        if (entity == null) return 0f;
        float raw = Math.max(0f, entity.getHealth());
        if (!(entity instanceof PlayerEntity player) || entity == mc.player || mc.world == null) {
            return raw;
        }
        Scoreboard sb = mc.world.getScoreboard();
        if (sb == null) return raw;

        Float below = readSlotHealth(sb, player, ScoreboardDisplaySlot.BELOW_NAME, raw);
        if (below != null) return below;

        Float list = readSlotHealth(sb, player, ScoreboardDisplaySlot.LIST, raw);
        if (list != null) return list;

        return raw;
    }

    private static Float readSlotHealth(Scoreboard sb, PlayerEntity player, ScoreboardDisplaySlot slot, float raw) {
        ScoreboardObjective obj = sb.getObjectiveForSlot(slot);
        if (obj == null) return null;
        ReadableScoreboardScore score = sb.getScore(player, obj);
        if (score == null) return null;
        int val = score.getScore();
        if (val <= 0 || val > 200) return null;

        String name = obj.getName() != null ? obj.getName().toLowerCase(Locale.ROOT) : "";
        String display = obj.getDisplayName() != null ? Formatting.strip(obj.getDisplayName().getString()) : "";
        String dispLower = display != null ? display.toLowerCase(Locale.ROOT) : "";

        boolean looksLikeHealth = name.contains("hp") || name.contains("health") || name.contains("heal")
                || dispLower.contains("hp") || dispLower.contains("хп") || dispLower.contains("health")
                || dispLower.contains("❤") || dispLower.contains("♥");

        if (looksLikeHealth || (slot == ScoreboardDisplaySlot.BELOW_NAME && val <= 40 && (raw == 20.0f || raw <= 1.0f))) {
            return (float) val;
        }
        return null;
    }
}
