package axelotol.screens.menu;

import axelotol.modules.impl.misc.ReplayClip;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class ReplayPlaybackScreen extends Screen {
    private final Screen parent;
    private final ReplayClip replay;
    private final ReplayClip.ReplayClipData clip;
    private final GuiLayout layout = GuiLayout.preview();

    private float barX, barY, barW, barH;
    private float scrubX, scrubY, scrubW, scrubH;
    private float playX, playY, playW, playH;
    private float speedX, speedY, speedW, speedH;
    private float camX, camY, camW, camH;
    private float saveX, saveY, saveW, saveH;
    private float exitX, exitY, exitW, exitH;
    private boolean draggingScrub;

    public ReplayPlaybackScreen(Screen parent, ReplayClip replay, ReplayClip.ReplayClipData clip) {
        super(Text.literal("Просмотр реплея"));
        this.parent = parent;
        this.replay = replay;
        this.clip = clip;
    }

    private float s(float v) {
        return layout.scaled(v);
    }

    private void computeLayout() {
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        layout.update(sw, sh);

        barW = Math.min(s(360f), sw - s(24f));
        barH = s(44f);
        barX = (sw - barW) * 0.5f;
        barY = sh - barH - s(14f);

        scrubX = barX + s(10f);
        scrubY = barY + s(8f);
        scrubW = barW - s(20f);
        scrubH = s(8f);

        float btnY = barY + s(21f);
        float btnH = s(15f);
        float gap = s(4f);
        playW = s(48f);
        speedW = s(34f);
        camW = s(80f);
        saveW = s(60f);
        exitW = s(44f);

        playX = scrubX;
        speedX = playX + playW + gap;
        camX = speedX + speedW + gap;
        exitX = scrubX + scrubW - exitW;
        saveX = exitX - gap - saveW;

        playY = speedY = camY = saveY = exitY = btnY;
        playH = speedH = camH = saveH = btnH;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Прозрачный фон, чтобы видеть 3D-мир и игроков реплея
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        computeLayout();
        float mx = (float) Render2D.toFixedX(mouseX);
        float my = (float) Render2D.toFixedY(mouseY);

        long dur = Math.max(1L, clip.durationMs);
        long cur = replay.getPlayTimeMs();
        float prog = Math.max(0f, Math.min(1f, (float) cur / (float) dur));

        Render2D.beginOverlay();
        try {
            Ui.softShadow(barX, barY, barW, barH, layout.radiusWindow, 240, 1.5f);
            Ui.glass(barX, barY, barW, barH, layout.radiusWindow, 235);

            // Таймлайн-бар
            Ui.fill(scrubX, scrubY, scrubW, scrubH, s(4f), UiTheme.sink(220));
            Ui.fill(scrubX, scrubY, Math.max(s(4f), scrubW * prog), scrubH, s(4f), UiTheme.accent(255));
            float knobX = scrubX + scrubW * prog;
            Ui.fill(knobX - s(3f), scrubY - s(1.5f), s(6f), scrubH + s(3f), s(3f), 0xFFFFFFFF);

            drawBtn(playX, playY, playW, playH, replay.isPaused() ? "Пуск" : "Пауза",
                    Ui.hit(mx, my, playX, playY, playW, playH), true);
            drawBtn(speedX, speedY, speedW, speedH, replay.getPlaySpeed() + "x",
                    Ui.hit(mx, my, speedX, speedY, speedW, speedH), false);
            drawBtn(camX, camY, camW, camH, replay.isFollowSelf() ? "Камера: Я" : "Камера: Мир",
                    Ui.hit(mx, my, camX, camY, camW, camH), false);

            String timeTxt = formatDur(cur) + " / " + formatDur(dur);
            float timeX = camX + camW + s(6f);
            float timeW = Math.max(s(20f), saveX - timeX - s(4f));
            Ui.boldCenteredRow(timeTxt, timeX, playY, timeW, playH, s(5.6f), UiTheme.text(255));

            drawBtn(saveX, saveY, saveW, saveH, "Скачать",
                    Ui.hit(mx, my, saveX, saveY, saveW, saveH), false);
            drawBtn(exitX, exitY, exitW, exitH, "Выход",
                    Ui.hit(mx, my, exitX, exitY, exitW, exitH), false);
        } finally {
            Render2D.endOverlay();
        }
    }

    private void drawBtn(float bx, float by, float bw, float bh, String label, boolean hover, boolean primary) {
        int bg = primary
                ? (hover ? UiTheme.accent(255) : UiTheme.accentWash(255, 0.30f))
                : (hover ? UiTheme.raisedHi(255) : UiTheme.raised(255));
        int fg = primary
                ? (hover ? UiTheme.onAccent(255) : UiTheme.accentLift(255))
                : UiTheme.text(255);
        Ui.fill(bx, by, bw, bh, layout.radiusControl, bg);
        Ui.hairline(bx, by, bw, bh, layout.radiusControl, primary ? UiTheme.accent(255) : UiTheme.line(255));
        Ui.boldCenteredRow(label, bx, by, bw, bh, s(5.6f), fg);
    }

    private void scrubTo(float mx) {
        float t = Math.max(0f, Math.min(1f, (mx - scrubX) / Math.max(1f, scrubW)));
        replay.setPlayTimeMs((long) (t * clip.durationMs));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        float mx = (float) Render2D.toFixedX(click.x());
        float my = (float) Render2D.toFixedY(click.y());

        if (Ui.hit(mx, my, scrubX, scrubY - s(3f), scrubW, scrubH + s(6f))) {
            draggingScrub = true;
            scrubTo(mx);
            return true;
        }
        if (Ui.hit(mx, my, playX, playY, playW, playH)) {
            replay.togglePause();
            return true;
        }
        if (Ui.hit(mx, my, speedX, speedY, speedW, speedH)) {
            replay.cyclePlaySpeed();
            return true;
        }
        if (Ui.hit(mx, my, camX, camY, camW, camH)) {
            replay.toggleFollowSelf();
            return true;
        }
        if (Ui.hit(mx, my, saveX, saveY, saveW, saveH)) {
            replay.saveClipToFile(clip);
            return true;
        }
        if (Ui.hit(mx, my, exitX, exitY, exitW, exitH)) {
            close();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (draggingScrub && click.button() == 0) {
            scrubTo((float) Render2D.toFixedX(click.x()));
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        draggingScrub = false;
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_SPACE) {
            replay.togglePause();
            return true;
        }
        if (key == GLFW.GLFW_KEY_LEFT) {
            replay.setPlayTimeMs(replay.getPlayTimeMs() - 5000L);
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT) {
            replay.setPlayTimeMs(replay.getPlayTimeMs() + 5000L);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        replay.stopPlayback();
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    private static String formatDur(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        return String.format("%02d:%02d", sec / 60L, sec % 60L);
    }
}
