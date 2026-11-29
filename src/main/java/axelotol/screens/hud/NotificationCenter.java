package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import axelotol.cmd.Chat;
import axelotol.modules.impl.render.Hud;
import axelotol.screens.hud.AlertStack.Kind;
import axelotol.screens.hud.AlertStack.Role;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;

public final class NotificationCenter {

    private static final long SHOW_MS = 2400L;
    static final float ANCHOR_OFFSET = 26f;

    private static final NotificationCenter INSTANCE = new NotificationCenter();

    public static NotificationCenter get() {
        return INSTANCE;
    }

    private final AlertStack stack = new AlertStack(3f, 4, false, SHOW_MS, null);

    private NotificationCenter() {}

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

    public synchronized void moduleEnabled(String name) {
        stack.push(stack.make(Kind.OK).seg(name).seg("  включён", Role.TONE));
    }

    public synchronized void moduleDisabled(String name) {
        stack.push(stack.make(Kind.INFO).icon(Icon.POWER).seg(name).seg("  выключен", Role.DIM));
    }

    public synchronized void auraSwap(String itemName) {
        notifySwap("Aura", axelotol.util.lang.LangDict.tr("Переключил на") + " " + itemName);
    }

    public synchronized void accessGranted() {
        stack.push("access", stack.make(Kind.OK)
                .seg("Расширенный доступ")
                .seg("  активен", Role.TONE)
                .hold(3200L));
    }

    public static void notifySwap(String functionName, String message) {
        Hud hud = Hud.getInstance();
        if (hud == null || !hud.isState()) return;

        String mode = "Выкл";
        if ("AutoSwap".equals(functionName)) mode = hud.autoSwapAlert.getSelected();
        else if ("ElytraHelper".equals(functionName)) mode = hud.elytraHelperAlert.getSelected();
        else if ("ClickPearl".equals(functionName)) mode = hud.clickPearlAlert.getSelected();
        else if ("Aura".equals(functionName)) mode = hud.auraAlert.getSelected();
        else if ("AutoTotem".equals(functionName)) mode = hud.autoTotemAlert.getSelected();

        if ("Выкл".equals(mode)) return;

        if (hud.interfaceSettings.isSelected("Notifications")) {
            AlertStack stack = get().stack;
            stack.push(stack.make(Kind.INFO)
                    .seg(functionName)
                    .seg("  " + message, Role.TONE)
                    .hold(2200L));
        } else {
            Chat.ok(functionName + Chat.SEPARATOR + message);
        }
    }

    public synchronized void totemPopped(String victim, int count) {
        stack.push(stack.make(Kind.WARN)
                .seg(victim)
                .seg("  тотем ", Role.DIM)
                .seg("x" + count, Role.TONE)
                .hold(2500L));
    }

    public synchronized void ownTotemPopped(int left) {
        stack.push(stack.make(Kind.BAD)
                .seg("Тотем сработал")
                .seg("  осталось " + left, Role.TONE)
                .hold(3000L));
    }

    public synchronized void playerKilled(String victim) {
        stack.push(stack.make(Kind.OK)
                .seg(victim, Role.TONE)
                .seg("  убит", Role.DIM)
                .hold(3000L));
    }

    public synchronized void internetDown() {
        stack.push("net:down", stack.make(Kind.WARN)
                .seg("Соединение потеряно", Role.TONE)
                .hold(15000L));
    }

    public synchronized void internetUp() {
        stack.drop("net:down");
        stack.push("net:up", stack.make(Kind.OK)
                .seg("Соединение восстановлено", Role.TONE)
                .hold(3500L));
    }

    public synchronized void chatHint() {
        stack.hint(stack.make(Kind.HINT).seg("Здесь появляются уведомления"));
    }

    public synchronized void dismissChatHint() {
        stack.dismissHint();
    }

    public synchronized void info(String text) {
        info(text, SHOW_MS);
    }

    public synchronized void info(String text, long ttl) {
        stack.push(stack.make(Kind.INFO).seg(text).hold(ttl));
    }

    public synchronized void warn(String text) {
        warn(text, SHOW_MS);
    }

    public synchronized void warn(String text, long ttl) {
        stack.push(stack.make(Kind.WARN).seg(text).hold(ttl));
    }

    public synchronized void warnUnique(String id, String text, long ttl) {
        String body = text.startsWith("Внимание: ") ? text.substring("Внимание: ".length()) : text;
        stack.push(id, stack.make(Kind.WARN).seg(body).hold(ttl));
    }

    public synchronized void error(String text) {
        error(text, SHOW_MS);
    }

    public synchronized void error(String text, long ttl) {
        stack.push(stack.make(Kind.BAD).seg(text).hold(ttl));
    }

    public synchronized void success(String text) {
        success(text, SHOW_MS);
    }

    public synchronized void success(String text, long ttl) {
        stack.push(stack.make(Kind.OK).seg(text, Role.TONE).hold(ttl));
    }

    public synchronized void push(String text, Object type, long ttl) {
        info(text, ttl);
    }

    public synchronized void clear() {
        stack.clear();
    }

    public synchronized boolean mouseClicked(double mouseX, double mouseY) {
        return false;
    }

    public synchronized void render(DrawContext context, float mouseX, float mouseY) {
        stack.render(Render2D.getFixedScaledWidth() * 0.5f,
                Render2D.getFixedScaledHeight() * 0.5f + ANCHOR_OFFSET);
    }
}
