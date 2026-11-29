package axelotol.screens.hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import axelotol.AxelotolClient;
import axelotol.modules.impl.render.Hud;
import axelotol.screens.menu.Brand;
import axelotol.util.tps.TPSCalculate;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public class Watermark extends AbstractHudElement {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final float HEIGHT = 24f;
    private static final float MARK = 19.8f;
    private final Spring width = new Spring(132f, HudKit.MOVE);
    private final HudKit.Flow flow = new HudKit.Flow();
    private String time = "00:00", fps = "0", ping = "0", tps = "20.0", speed = "0.0";
    private int fpsValue, pingValue;
    private float tpsValue = 20f, smoothSpeed;
    private long metricsAt, clockAt, frame;

    public Watermark() {
        super("Watermark", Anchor.TOP_LEFT, 16, 16, 132, (int) HEIGHT, true);
        startAnimation();
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = Hud.getInstance();
        if (hud == null) return List.of();
        return List.of(
                new HudSetting("Название", hud.wmShowName::isValue, hud.wmShowName::setValue),
                new HudSetting("FPS", hud.wmShowFps::isValue, hud.wmShowFps::setValue),
                new HudSetting("TPS", hud.showTps::isValue, hud.showTps::setValue),
                new HudSetting("Пинг", hud.wmShowPing::isValue, hud.wmShowPing::setValue),
                new HudSetting("Скорость", hud.wmShowBps::isValue, hud.wmShowBps::setValue),
                new HudSetting("Время", hud.wmShowTime::isValue, hud.wmShowTime::setValue));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;
        long now = System.currentTimeMillis();
        float delta = frame == 0 ? 0.016f : Math.clamp((now - frame) / 1000f, 0f, 0.1f);
        frame = now;
        refresh(now, delta);
        Hud hud = Hud.getInstance();
        boolean name = hud == null || hud.wmShowName.isValue();
        flow.begin(0f, 0f, HudKit.ROW, false, alpha);
        if (name) flow.gap(MARK + HudKit.GAP).text(AxelotolClient.CHAT_NAME, HudKit.TEXT, UiTheme.text(alpha));
        if (hud == null || hud.wmShowFps.isValue()) metric(fps, "fps", fpsValue < 30 ? UiTheme.bad(alpha) : UiTheme.text(alpha), alpha);
        if (hud == null || hud.showTps.isValue()) metric(tps, "tps", tpsValue < 17f ? UiTheme.warn(alpha) : UiTheme.text(alpha), alpha);
        if (hud != null && hud.wmShowPing.isValue()) metric(ping, "ms", pingValue > 150 ? UiTheme.warn(alpha) : UiTheme.text(alpha), alpha);
        if (hud == null || hud.wmShowBps.isValue()) metric(speed, "b/s", UiTheme.text(alpha), alpha);
        if (hud == null || hud.wmShowTime.isValue()) metric(time, null, UiTheme.textDim(alpha), alpha);
        boolean mark = name || flow.width() == 0f;
        if (flow.width() == 0f) flow.gap(MARK);
        float target = flow.width() + HudKit.PAD * 2f;
        float panelWidth = Ui.motion() ? width.set(target).update(delta) : width.snap(target).get();
        size(panelWidth, HEIGHT);
        float left = getX(), top = getY();
        HudKit.plate(left, top, panelWidth, HEIGHT, alpha);
        HudKit.clipStart(left + 1f, top + 1f, panelWidth - 2f, HEIGHT - 2f);
        if (mark) Brand.mark(left + HudKit.PAD, top + (HEIGHT - MARK) * 0.5f, MARK, alpha / 255f);
        flow.at(left + HudKit.PAD, top + (HEIGHT - HudKit.ROW) * 0.5f).end();
        HudKit.clipEnd();
    }

    private void metric(String value, String unit, int color, int alpha) {
        if (flow.width() > 0f) flow.gap(6f);
        flow.text(value, HudKit.TEXT, color);
        if (unit != null) flow.gap(1.5f).text(unit, HudKit.LABEL, UiTheme.textFaint(alpha));
    }

    private void refresh(long now, float delta) {
        if (now - metricsAt >= 250L) {
            fpsValue = mc.getCurrentFps();
            fps = Integer.toString(fpsValue);
            var entry = mc.player == null ? null : mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid());
            pingValue = entry == null ? 0 : entry.getLatency();
            ping = Integer.toString(pingValue);
            var counter = TPSCalculate.getInstance();
            tpsValue = counter == null ? 20f : counter.getTpsRounded();
            tps = decimal(tpsValue);
            metricsAt = now;
        }
        float raw = 0f;
        if (mc.player != null) {
            var velocity = mc.player.getVelocity();
            raw = (float) Math.hypot(velocity.x, velocity.z) * 20f;
        }
        smoothSpeed = Ease.damp(smoothSpeed, raw, delta, 9f);
        speed = decimal(smoothSpeed);
        if (now - clockAt >= 500L) {
            time = LocalTime.now().format(CLOCK);
            clockAt = now;
        }
    }

    private static String decimal(float value) {
        int scaled = Math.round(value * 10f);
        return scaled / 10 + "." + Math.abs(scaled % 10);
    }
}
