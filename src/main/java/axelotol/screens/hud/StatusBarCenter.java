package axelotol.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.render.Hud;
import axelotol.screens.hud.AlertStack.Kind;
import axelotol.screens.hud.AlertStack.Role;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.sounds.SoundManager;
import axelotol.util.ui.Ease;
import axelotol.util.desktop.MessageFeed;

public final class StatusBarCenter {

    private static final float BASE_Y = 5f;
    private static final float BOSS_START_Y = 12f;
    private static final float BOSS_STEP_Y = 19f;
    private static final float BOSS_GAP = 3f;

    private static final StatusBarCenter INSTANCE = new StatusBarCenter();

    public static StatusBarCenter get() {
        return INSTANCE;
    }

    private final AlertStack stack = new AlertStack(2.4f, 6, false, 3200L, StatusBarCenter::chime);

    private float smoothY = BASE_Y;
    private long lastFrame = System.currentTimeMillis();
    private static long lastChime;

    private StatusBarCenter() {}

    public synchronized void internetDown() {
        stack.push("net:down", stack.make(Kind.WARN)
                .icon(Icon.WIFI)
                .seg("Нет соединения", Role.TONE)
                .hold(12000L));
    }

    public synchronized void internetUp() {
        stack.drop("net:down");
        stack.push("net:up", stack.make(Kind.OK)
                .icon(Icon.WIFI)
                .seg("Соединение восстановлено", Role.TONE));
    }

    public synchronized void effectExpiring(String name) {
        stack.push("fx:" + name, stack.make(Kind.WARN)
                .icon(Icon.SCIENCE)
                .seg(name, Role.TONE)
                .seg("  скоро слетит", Role.DIM)
                .hold(3500L));
    }

    public synchronized void armorLow(String piece) {
        stack.push("armor:" + piece, stack.make(Kind.BAD)
                .icon(Icon.SHIELD)
                .seg(piece, Role.TONE)
                .seg("  почти сломана", Role.DIM)
                .hold(4200L));
    }

    public synchronized void crashAttemptBlocked(String reason) {
        stack.push("crash", stack.make(Kind.BAD)
                .icon(Icon.SHIELD)
                .seg("Краш заблокирован", Role.TONE)
                .seg("  " + reason, Role.DIM)
                .hold(8000L));
    }

    public synchronized void sensitivityMismatch() {
        stack.push("sens", stack.make(Kind.WARN)
                .seg("Чувствительность изменена")
                .hold(3500L));
    }

    public synchronized void clearSensitivityMismatch() {
        stack.drop("sens");
    }

    public synchronized void sensitivityRestored() {
        stack.push("sens:ok", stack.make(Kind.OK)
                .seg("Сенса совпадает", Role.TONE)
                .seg("  модель валидна", Role.DIM)
                .hold(4000L));
    }

    public synchronized void chatHint() {
        stack.hint(stack.make(Kind.HINT).seg("Здесь появляются системные оповещения"));
    }

    public synchronized void dismissChatHint() {
        stack.dismissHint();
    }

    public synchronized void message(MessageFeed.Notice notice, boolean preview) {
        stack.push("app:" + notice.key(), stack.make(Kind.INFO).message(notice.message(), notice.count(), preview).hold(6200L));
        stack.limitMessages(3);
    }

    public synchronized void clearMessages() {
        stack.limitMessages(0);
    }

    public synchronized void desktopStatus(String status) {
        stack.push("desktop:status", stack.make(Kind.INFO).icon(Icon.NOTIFICATIONS).seg(status).hold(8000L));
        stack.push("desktop:help", stack.make(Kind.HINT)
                .seg("Включите уведомления Windows в Discord и Telegram. Автор и текст берутся из превью уведомления.").hold(10000L));
    }

    public synchronized void clear() {
        stack.clear();
    }

    public float hitX() {
        return stack.hitX();
    }

    public float hitY() {
        return stack.hitY();
    }

    public float hitW() {
        return stack.hitW();
    }

    public float hitH() {
        return stack.hitH();
    }

    public synchronized void render(DrawContext context) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        smoothY = Ease.damp(smoothY, anchorY(), dt, 12f);

        stack.render(Render2D.getFixedScaledWidth() * 0.5f, smoothY);
    }

    private static float anchorY() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.inGameHud == null) return BASE_Y;
        int bars = client.inGameHud.getBossBarHud().bossBars.size();
        return bars <= 0 ? BASE_Y : BOSS_START_Y + bars * BOSS_STEP_Y + BOSS_GAP;
    }

    private static void chime() {
        try {
            Hud hud = Hud.getInstance();
            if (hud == null || !hud.statusSoundAlerts.isValue()) return;
            long now = System.currentTimeMillis();
            if (now - lastChime < 1800L) return;
            lastChime = now;
            SoundManager.playSoundDirect(SoundManager.NOTICE, 0.42f, 1f);
        } catch (Throwable ignored) {
        }
    }
}
