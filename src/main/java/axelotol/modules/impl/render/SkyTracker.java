package axelotol.modules.impl.render;

import net.minecraft.client.gui.screen.ChatScreen;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.render.skytracker.Contacts;
import axelotol.modules.impl.render.skytracker.SkyView;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;

@FunctionRegister(name = "SkyTracker", category = ModuleCategory.RENDER, description = "Направление, высота и метки игроков над тобой")
public class SkyTracker extends ModuleStructure {
    private final SelectSetting display = new SelectSetting("Отображение", "Радар вокруг прицела, метки под игроками или оба варианта")
            .value("Вместе", "Радар", "Метки");
    private final SliderSettings distance = new SliderSettings("Дистанция", "Расстояние от тебя до игрока в блоках")
            .range(16, 200).setValue(96);
    private final BooleanSetting friends = new BooleanSetting("Друзья", "Показывать друзей отдельным цветом").setValue(false);
    private final SliderSettings height = new SliderSettings("Мин. высота", "Минимальное превышение над тобой в блоках")
            .range(2, 40).setValue(3);
    private final SliderSettings size = new SliderSettings("Размер", "Размер радара и подписей в процентах")
            .range(80, 130).setValue(100);
    private final ColorSetting color = new ColorSetting("Цвет", "Цвет стрелок и меток; по умолчанию из темы клиента")
            .value(0xFF9664FF).setColorMode(ColorSetting.CLIENT_MODE);
    private final Contacts contacts = new Contacts();
    private final SkyView view = new SkyView(contacts);

    public SkyTracker() {
        settings(display, distance, friends, new GroupSetting("Подробнее", "Высота, размер и цвет")
                .settings(height, size, color));
    }

    @Override
    public void activate() {
        contacts.clear();
    }

    @Override
    public void deactivate() {
        contacts.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        contacts.clear();
    }

    @EventHandler
    public void onGameLeft(GameLeftEvent event) {
        contacts.clear();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null || !mc.player.isAlive()) {
            contacts.clear();
            return;
        }
        contacts.tick(mc.world, mc.player, distance.getValue(), height.getValue(), friends.isValue(), world());
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (!ready()) return;
        contacts.frame(mc.world, mc.player, event.getPartialTicks(), mc.gameRenderer.getCamera().getYaw());
        if (visible() && world()) view.world(color.getColor());
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (!ready()) return;
        contacts.frame(mc.world, mc.player, event.getPartialTicks(), mc.gameRenderer.getCamera().getYaw());
        if (visible()) view.draw(size.getValue() / 100f, color.getColor(), radar(), world());
    }

    public void preview(float x, float y, float width, float height, float scale, int state, int alpha) {
        view.preview(x, y, width, height, scale, size.getValue() / 100f, state, alpha,
                color.getColor(), radar(), world(), friends.isValue(), this.height.getValue(), distance.getValue());
    }

    private boolean ready() {
        if (mc.world != null && mc.player != null && mc.player.isAlive()) return true;
        contacts.clear();
        return false;
    }

    private boolean visible() {
        return !mc.options.hudHidden && !mc.player.isSpectator() && !mc.player.isUsingSpyglass()
                && mc.getOverlay() == null && (mc.currentScreen == null || mc.currentScreen instanceof ChatScreen);
    }

    private boolean radar() {
        return !display.isSelected("Метки");
    }

    private boolean world() {
        return !display.isSelected("Радар");
    }
}
