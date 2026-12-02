package axelotol.screens.menu;

import axelotol.modules.impl.misc.ReplayClip;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class ReplayViewerScreen extends Screen {
    private final Screen parent;
    private final GuiLayout layout = GuiLayout.preview();
    private final Zones zones = new Zones();
    private final Spring reveal = new Spring(0f, 18f);

    private List<File> files = List.of();
    private float scroll;
    private long frame;
    private float x, y, w, h, innerX, innerW;

    public ReplayViewerScreen(Screen parent) {
        super(Text.literal("Реплеи (ласт 5 минут)"));
        this.parent = parent;
        refreshFiles();
    }

    private void refreshFiles() {
        ReplayClip rc = ReplayClip.getInstance();
        files = rc != null ? rc.listSavedReplays() : List.of();
    }

    @Override
    protected void init() {
        reveal.snap(0f);
        frame = 0;
        refreshFiles();
    }

    private float s(float v) {
        return layout.scaled(v);
    }

    private void doLayout() {
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        layout.update(sw, sh);
        w = Math.min(s(300f), sw - s(16f));
        h = Math.min(s(240f), sh - s(16f));
        x = (sw - w) * 0.5f;
        y = (sh - h) * 0.5f;
        innerX = x + s(12f);
        innerW = w - s(24f);

        zones.begin(y, y + h);
        zones.add("close", 0, x + w - s(24f), y + s(4f), s(16f), s(16f));

        float btnGap = s(5f);
        float topY = y + s(29f);
        float topH = s(17f);
        float b1W = (innerW - btnGap * 2f) * 0.36f;
        float b2W = (innerW - btnGap * 2f) * 0.36f;
        float b3W = innerW - b1W - b2W - btnGap * 2f;
        zones.add("watch_buf", 0, innerX, topY, b1W, topH);
        zones.add("save_buf", 0, innerX + b1W + btnGap, topY, b2W, topH);
        zones.add("open_dir", 0, innerX + b1W + b2W + btnGap * 2f, topY, b3W, topH);

        float listTop = y + s(54f);
        float rowH = s(26f);
        float rowGap = s(4f);
        for (int i = 0; i < files.size(); i++) {
            float ry = listTop - scroll + i * (rowH + rowGap);
            if (ry + rowH < listTop || ry > y + h - s(10f)) continue;
            float actH = s(14f);
            float actY = ry + (rowH - actH) * 0.5f;
            float delW = s(42f);
            float watchW = s(50f);
            float delX = innerX + innerW - s(5f) - delW;
            float watchX = delX - s(4f) - watchW;
            zones.add("watch_file", i, watchX, actY, watchW, actH);
            zones.add("del_file", i, delX, actY, delW, actH);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = frame == 0 ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        float show = Ui.motion() ? reveal.set(1f).update(dt) : reveal.snap(1f).get();
        doLayout();
        int alpha = (int) (255 * Ease.clamp01(show));
        float mx = (float) Render2D.toFixedX(mouseX);
        float my = (float) Render2D.toFixedY(mouseY);
        var hot = zones.at(mx, my);

        ReplayClip rc = ReplayClip.getInstance();
        int bufFrames = rc != null ? rc.getBufferFrameCount() : 0;
        long bufMs = rc != null ? rc.getBufferDurationMs() : 0L;

        Render2D.beginOverlay();
        try {
            Ui.fill(0, 0, Render2D.getFixedScaledWidth(), Render2D.getFixedScaledHeight(), 0, UiTheme.shade(alpha * 112 / 255));
            Ui.softShadow(x, y, w, h, layout.radiusWindow, alpha, 2f);
            Ui.glass(x, y, w, h, layout.radiusWindow, alpha);

            Icon.PLAY.drawInRow(innerX, y + s(4f), s(16f), layout.iconSm, UiTheme.accentLift(alpha));
            Ui.titleRow("Реплеи · буфер " + formatDur(bufMs) + " (" + bufFrames + " кадр.)",
                    innerX + layout.iconSm + s(5f), y + s(4f), s(16f), layout.headSize, UiTheme.text(alpha));

            float closeHover = zones.hover("close", zones.over(hot, "close", 0), dt);
            Ui.hover(x + w - s(24f), y + s(4f), s(16f), s(16f), layout.radiusControl, alpha, closeHover);
            Icon.CLOSE.drawInBox(x + w - s(24f), y + s(4f), s(16f), s(16f), layout.iconSm,
                    UiTheme.mix(UiTheme.textGhost(alpha), UiTheme.text(alpha), closeHover));
            Ui.divider(innerX, y + s(23f), innerW, alpha);

            float btnGap = s(5f);
            float topY = y + s(29f);
            float topH = s(17f);
            float b1W = (innerW - btnGap * 2f) * 0.36f;
            float b2W = (innerW - btnGap * 2f) * 0.36f;
            float b3W = innerW - b1W - b2W - btnGap * 2f;

            drawBtn(innerX, topY, b1W, topH, "Смотреть буфер", zones.over(hot, "watch_buf", 0), true, alpha);
            drawBtn(innerX + b1W + btnGap, topY, b2W, topH, "Скачать / Сохранить", zones.over(hot, "save_buf", 0), false, alpha);
            drawBtn(innerX + b1W + b2W + btnGap * 2f, topY, b3W, topH, "Папка", zones.over(hot, "open_dir", 0), false, alpha);

            float listTop = y + s(54f);
            float listH = h - s(62f);
            if (files.isEmpty()) {
                Ui.titleCentered("Сохранённых реплеев пока нет", x + w * 0.5f, listTop + listH * 0.42f,
                        layout.tabSize, UiTheme.text(alpha));
                Ui.textCentered("Включи ReplayClip и нажми «Скачать / Сохранить» выше",
                        x + w * 0.5f, listTop + listH * 0.42f + s(13f), layout.metaSize, UiTheme.textFaint(alpha));
            } else {
                float rowH = s(26f);
                float rowGap = s(4f);
                SimpleDateFormat df = new SimpleDateFormat("dd.MM HH:mm:ss");
                for (int i = 0; i < files.size(); i++) {
                    File f = files.get(i);
                    float ry = listTop - scroll + i * (rowH + rowGap);
                    if (ry + rowH < listTop || ry > listTop + listH) continue;

                    Ui.fill(innerX, ry, innerW, rowH, layout.radiusCard, UiTheme.raised(alpha));
                    Ui.hairline(innerX, ry, innerW, rowH, layout.radiusCard, UiTheme.line(alpha));

                    String sizeTxt = f.length() >= 1024 * 1024
                            ? String.format("%.1f MB", f.length() / (1024.0 * 1024.0))
                            : Math.max(1, f.length() / 1024) + " KB";
                    String meta = df.format(new Date(f.lastModified())) + " · " + sizeTxt;

                    float actH = s(14f);
                    float actY = ry + (rowH - actH) * 0.5f;
                    float delW = s(42f);
                    float watchW = s(50f);
                    float delX = innerX + innerW - s(5f) - delW;
                    float watchX = delX - s(4f) - watchW;
                    float textMaxW = Math.max(s(40f), watchX - innerX - s(12f));

                    Ui.boldClipRow(f.getName(), innerX + s(6f), ry + s(2.5f), s(10f), textMaxW,
                            s(6.2f), UiTheme.text(alpha));
                    Ui.textClipRow(meta, innerX + s(6f), ry + s(12.5f), s(10f), textMaxW,
                            layout.metaSize, UiTheme.textDim(alpha));

                    drawBtn(watchX, actY, watchW, actH, "Смотреть", zones.over(hot, "watch_file", i), true, alpha);
                    drawBtn(delX, actY, delW, actH, "Удалить", zones.over(hot, "del_file", i), false, alpha);
                }
            }
        } finally {
            Render2D.endOverlay();
        }
    }

    private void drawBtn(float bx, float by, float bw, float bh, String label, boolean hover, boolean primary, int alpha) {
        int bg = primary
                ? (hover ? UiTheme.accent(alpha) : UiTheme.accentWash(alpha, 0.28f))
                : (hover ? UiTheme.raisedHi(alpha) : UiTheme.raised(alpha));
        int fg = primary
                ? (hover ? UiTheme.onAccent(alpha) : UiTheme.accentLift(alpha))
                : UiTheme.text(alpha);
        Ui.fill(bx, by, bw, bh, layout.radiusControl, bg);
        Ui.hairline(bx, by, bw, bh, layout.radiusControl, primary ? UiTheme.accent(alpha) : UiTheme.line(alpha));
        Ui.boldCenteredRow(label, bx, by, bw, bh, s(5.6f), fg);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        float mx = (float) Render2D.toFixedX(click.x());
        float my = (float) Render2D.toFixedY(click.y());
        var hit = zones.at(mx, my);
        if (hit == null) return super.mouseClicked(click, doubled);

        ReplayClip rc = ReplayClip.getInstance();
        switch (hit.id()) {
            case "close" -> {
                close();
                return true;
            }
            case "watch_buf" -> {
                if (rc != null) {
                    ReplayClip.ReplayClipData data = rc.snapshotBuffer();
                    if (data == null) {
                        NotificationCenter.get().info("Буфер реплея пока пуст", 2200L);
                    } else {
                        rc.startPlayback(data);
                    }
                }
                return true;
            }
            case "save_buf" -> {
                if (rc != null) {
                    rc.saveBufferToFile();
                    refreshFiles();
                }
                return true;
            }
            case "open_dir" -> {
                if (rc != null) {
                    Util.getOperatingSystem().open(rc.getReplayDir());
                }
                return true;
            }
            case "watch_file" -> {
                int idx = hit.arg();
                if (rc != null && idx >= 0 && idx < files.size()) {
                    ReplayClip.ReplayClipData data = rc.loadReplay(files.get(idx));
                    rc.startPlayback(data);
                }
                return true;
            }
            case "del_file" -> {
                int idx = hit.arg();
                if (idx >= 0 && idx < files.size()) {
                    File f = files.get(idx);
                    if (f.delete()) {
                        NotificationCenter.get().info("Удалён: " + f.getName(), 2000L);
                    }
                    refreshFiles();
                }
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float rowStep = s(30f);
        float maxScroll = Math.max(0f, files.size() * rowStep - (h - s(66f)));
        scroll = Math.max(0f, Math.min(maxScroll, scroll - (float) verticalAmount * s(18f)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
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
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    private static String formatDur(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        return String.format("%02d:%02d", sec / 60L, sec % 60L);
    }
}
