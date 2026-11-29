package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.Render2D;

import java.util.List;

public class Notifications extends AbstractHudElement {

    private static Notifications instance;

    public static Notifications getInstance() {
        return instance;
    }

    public Notifications() {
        super("Notifications", 0, 0, 180, (int) AlertStack.HEIGHT, false);
        instance = this;
        startAnimation();
    }

    @Override
    public boolean visible() {
        return true;
    }

    @Override
    public void tick() {
        NotificationCenter center = NotificationCenter.get();
        if (center.hitW() > 0f) {
            setX((int) Math.floor(center.hitX()));
            setY((int) Math.floor(center.hitY()));
            setWidth((int) Math.ceil(center.hitW()));
            setHeight((int) Math.ceil(center.hitH()));
            return;
        }
        int sw = Render2D.getFixedScaledWidth();
        int sh = Render2D.getFixedScaledHeight();
        setWidth(160);
        setHeight((int) AlertStack.HEIGHT);
        setX(sw / 2 - getWidth() / 2);
        setY(sh / 2 + (int) NotificationCenter.ANCHOR_OFFSET);
    }

    @Override
    public void render(DrawContext context, float tickDelta) {
        float scale = Render2D.getScaleMultiplier();
        int mouseX = (int) (mc.mouse.getScaledX(mc.getWindow()) / scale);
        int mouseY = (int) (mc.mouse.getScaledY(mc.getWindow()) / scale);
        NotificationCenter.get().render(context, mouseX, mouseY);
        tick();
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = Hud.getInstance();
        if (hud == null) return List.of();
        List<String> options = List.of("Вкл", "Выкл");
        return List.of(
                new HudSetting("Уведомления о свапах", "AutoSwap",     hud.autoSwapAlert::getSelected,     hud.autoSwapAlert::setSelected, () -> options),
                new HudSetting("Уведомления о свапах", "ElytraHelper", hud.elytraHelperAlert::getSelected, hud.elytraHelperAlert::setSelected, () -> options),
                new HudSetting("Уведомления о свапах", "ClickPearl",   hud.clickPearlAlert::getSelected,   hud.clickPearlAlert::setSelected, () -> options),
                new HudSetting("Уведомления о свапах", "Aura",         hud.auraAlert::getSelected,         hud.auraAlert::setSelected, () -> options),
                new HudSetting("Уведомления о свапах", "AutoTotem",    hud.autoTotemAlert::getSelected,    hud.autoTotemAlert::setSelected, () -> options)
        );
    }

    @Override
    public String getDisplayName() { return "Notifications"; }

    public void addNotification(String text, long duration) {
        if (text == null) return;
        if (duration <= 0) duration = 4500;

        String low = text.toLowerCase();
        if (low.contains("ошибк") || low.contains("error") || low.contains("крит")) {
            NotificationCenter.get().error(text, duration);
        } else if (low.contains("включен")) {
            NotificationCenter.get().success(text, duration);
        } else if (low.contains("выключен")) {
            NotificationCenter.get().info(text, duration);
        } else if (low.contains("внимани") || low.contains("warn")) {
            NotificationCenter.get().warn(text, duration);
        } else {
            NotificationCenter.get().info(text, duration);
        }
    }

    public void addNotificationUnique(String id, String text, long duration) {
        if (text == null) return;
        if (duration <= 0) duration = 4500;
        NotificationCenter.get().warnUnique(id, text, duration);
    }
}
