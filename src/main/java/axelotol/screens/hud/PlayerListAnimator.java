package axelotol.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import axelotol.modules.impl.render.BetterTab;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;

public final class PlayerListAnimator {
    private static final Spring open = new Spring(0f, 32f);
    private static ClientWorld world;
    private static long lastFrame;
    private static boolean rendering;
    private static boolean motion;

    private PlayerListAnimator() {}

    public static boolean isRendering() {
        return rendering;
    }

    public static float alpha() {
        return Ease.clamp01(open.get());
    }

    public static void reset() {
        open.snap(0f);
        world = null;
        lastFrame = 0L;
        rendering = false;
    }

    public static float beginRow(DrawContext context, int index, int count) {
        context.getMatrices().pushMatrix();
        if (!motion) return alpha();
        int columns = Math.max(1, (count + 19) / 20);
        int rows = (count + columns - 1) / columns;
        int order = index % rows + index / rows * 2;
        float reveal = HudKit.stagger(order, alpha());
        context.getMatrices().translate(0f, (1f - Ease.outBackSoft(reveal)) * 3f);
        return alpha() * reveal;
    }

    public static void render(DrawContext context, PlayerListHud playerListHud, BetterTab settings) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.getNetworkHandler() == null) {
            reset();
            playerListHud.setVisible(false);
            return;
        }
        if (world != client.world) {
            reset();
            world = client.world;
        }
        Scoreboard scoreboard = client.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.LIST);
        boolean allowed = !client.isInSingleplayer()
                || client.getNetworkHandler().getPlayerList().size() > 1
                || objective != null;
        boolean requested = client.options.playerListKey.isPressed() && allowed;
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 1f / 60f : (now - lastFrame) / 1_000_000_000f;
        if (dt > 1f) open.snap(requested ? 1f : 0f);
        lastFrame = now;
        motion = Ui.motion();
        open.toward(requested).update(Math.min(0.2f, dt) * settings.getAnimationSpeed().getValue() / 17f);
        if (!requested && alpha() < 0.002f) {
            open.snap(0f);
            playerListHud.setVisible(false);
            return;
        }
        playerListHud.setVisible(true);
        float windowW = context.getScaledWindowWidth();
        float eased = motion ? Ease.outBackSoft(alpha()) : 1f;
        float scale = 0.97f + eased * 0.03f;
        context.createNewRootLayer();
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(windowW * 0.5f, 10f - (1f - eased) * 8f);
        context.getMatrices().scale(scale, scale);
        context.getMatrices().translate(-windowW * 0.5f, -10f);
        rendering = true;
        try {
            playerListHud.render(context, (int) windowW, scoreboard, objective);
        } finally {
            rendering = false;
            context.getMatrices().popMatrix();
        }
    }
}
