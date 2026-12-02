package axelotol.screens.clickgui.impl.v2;

import axelotol.screens.hud.NotificationCenter;
import axelotol.screens.menu.WaypointCreateScreen;
import axelotol.util.render.icon.Icon;
import axelotol.util.repository.waypoint.Waypoint;
import axelotol.util.repository.waypoint.WaypointRepository;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import baritone.api.BaritoneAPI;
import baritone.api.pathing.goals.GoalBlock;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public final class WaypointsPage {
    private float hereX, hereY, hereW, hereH;
    private float createX, createY, createW, createH;
    private float clearX, clearY, clearW, clearH;
    private float stopX, stopY, stopW, stopH;
    private float listStartX, listStartY, listWidth;
    private float cardH, cardGap;

    public float render(float x, float y, float w, float h, float scroll, float mouseX, float mouseY,
                        float reveal, int alpha, GuiLayout g) {
        this.listStartX = x;
        this.listStartY = y - scroll;
        this.listWidth = w;
        this.cardH = g.scaled(26f);
        this.cardGap = g.scaled(4f);

        float headerH = g.scaled(16f);
        float gap = g.scaled(3.5f);
        this.hereW = Math.min(g.scaled(56f), w * 0.27f);
        this.createW = Math.min(g.scaled(52f), w * 0.25f);
        this.clearW = Math.min(g.scaled(56f), w * 0.27f);
        this.stopW = Math.min(g.scaled(38f), w * 0.18f);
        this.hereH = g.scaled(14f);
        this.createH = hereH;
        this.clearH = hereH;
        this.stopH = hereH;

        this.hereX = x;
        this.hereY = this.listStartY;
        this.createX = hereX + hereW + gap;
        this.createY = hereY;
        this.clearX = createX + createW + gap;
        this.clearY = hereY;
        this.stopX = clearX + clearW + gap;
        this.stopY = hereY;

        drawHeaderButton(hereX, hereY, hereW, hereH, "+ Здесь", mouseX, mouseY, alpha, true, g);
        drawHeaderButton(createX, createY, createW, createH, "+ Создать", mouseX, mouseY, alpha, false, g);
        drawHeaderButton(clearX, clearY, clearW, clearH, "Очистить", mouseX, mouseY, alpha, false, g);
        drawHeaderButton(stopX, stopY, stopW, stopH, "Стоп", mouseX, mouseY, alpha, false, g);

        List<Waypoint> waypoints = WaypointRepository.getInstance().forCurrentWorld();
        float curY = this.listStartY + headerH + g.scaled(4f);
        if (waypoints.isEmpty()) {
            float emptyY = curY + Math.min(h * 0.25f, g.scaled(42f));
            Icon.PIN.drawCentered(x + w * 0.5f, emptyY - g.scaled(10f), g.iconLg, UiTheme.icon(alpha));
            Ui.titleCentered("Вейпоинтов пока нет", x + w * 0.5f, emptyY, g.tabSize, UiTheme.text(alpha));
            Ui.textCentered("Нажми «+ Здесь» или «+ Создать» выше", x + w * 0.5f,
                    emptyY + g.scaled(12f), g.metaSize, UiTheme.textFaint(alpha));
            return headerH + g.scaled(60f);
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        float btnSz = g.scaled(11f);
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint wp = waypoints.get(i);
            boolean hovered = Ui.hit(mouseX, mouseY, x, curY, w, cardH);
            int bg = hovered ? UiTheme.raisedHi(alpha) : UiTheme.raised(alpha);
            Ui.fill(x, curY, w, cardH, g.radiusCard, bg);
            Ui.hairline(x, curY, w, cardH, g.radiusCard,
                    hovered ? UiTheme.accent((int) (alpha * 0.5f)) : UiTheme.line(alpha));

            float dotSz = g.scaled(4.5f);
            int col = wp.enabled() ? (wp.color() | (alpha << 24)) : UiTheme.textGhost(alpha);
            if (wp.name().startsWith("Смерть")) {
                axelotol.modules.impl.misc.Waypoints.drawSkullIcon(
                        x + g.scaled(8.2f), curY + cardH * 0.5f, g.scaled(7.5f),
                        wp.enabled() ? 0xFFF2F4FA : UiTheme.textGhost(alpha));
            } else {
                Ui.fill(x + g.scaled(6f), curY + (cardH - dotSz) * 0.5f, dotSz, dotSz, dotSz * 0.5f, col);
            }

            float padX = g.scaled(14f);
            float delX = x + w - g.scaled(6f) - btnSz;
            float editX = delX - g.scaled(3f) - btnSz;
            float togX = editX - g.scaled(3f) - btnSz;
            float goX = togX - g.scaled(3f) - btnSz;
            float btnY = curY + (cardH - btnSz) * 0.5f;

            boolean goHover = Ui.hit(mouseX, mouseY, goX, btnY, btnSz, btnSz);
            boolean togHover = Ui.hit(mouseX, mouseY, togX, btnY, btnSz, btnSz);
            boolean editHover = Ui.hit(mouseX, mouseY, editX, btnY, btnSz, btnSz);
            boolean delHover = Ui.hit(mouseX, mouseY, delX, btnY, btnSz, btnSz);

            Ui.fill(goX, btnY, btnSz, btnSz, g.scaled(3f),
                    goHover ? UiTheme.accent(alpha) : UiTheme.accentWash(alpha, 0.25f));
            Icon.RUN.drawCentered(goX + btnSz * 0.5f, btnY + btnSz * 0.5f, g.scaled(6.5f),
                    goHover ? UiTheme.onAccent(alpha) : UiTheme.accentLift(alpha));

            Ui.fill(togX, btnY, btnSz, btnSz, g.scaled(3f),
                    wp.enabled() ? UiTheme.accentWash(alpha, togHover ? 0.42f : 0.25f) : UiTheme.sink((int) (alpha * 0.45f)));
            (wp.enabled() ? Icon.VISIBILITY : Icon.VISIBILITY_OFF).drawCentered(
                    togX + btnSz * 0.5f, btnY + btnSz * 0.5f, g.scaled(6.5f),
                    wp.enabled() ? UiTheme.accentLift(alpha) : UiTheme.textFaint(alpha));

            Ui.fill(editX, btnY, btnSz, btnSz, g.scaled(3f),
                    editHover ? UiTheme.accentWash(alpha, 0.3f) : UiTheme.sink((int) (alpha * 0.45f)));
            Icon.EDIT.drawCentered(editX + btnSz * 0.5f, btnY + btnSz * 0.5f, g.scaled(6.5f),
                    editHover ? UiTheme.accentLift(alpha) : UiTheme.icon(alpha));

            Ui.fill(delX, btnY, btnSz, btnSz, g.scaled(3f),
                    delHover ? 0x66FF4D4D : UiTheme.sink((int) (alpha * 0.45f)));
            Icon.CLOSE.drawCentered(delX + btnSz * 0.5f, btnY + btnSz * 0.5f, g.scaled(6.5f),
                    delHover ? 0xFFFF6B6B : UiTheme.textFaint(alpha));

            String distTxt = "";
            if (mc != null && mc.player != null && WaypointRepository.currentDimension().equals(wp.dimension())) {
                double d = Math.hypot(mc.player.getX() - wp.x(), mc.player.getZ() - wp.z());
                distTxt = " · " + (int) Math.round(d) + "м";
            }
            String title = wp.name() + (wp.temporary() ? " [врем]" : "");
            String coords = (int) Math.round(wp.x()) + " " + (int) Math.round(wp.y()) + " " + (int) Math.round(wp.z())
                    + " · " + WaypointRepository.formatDimension(wp.dimension()) + distTxt;

            float textMaxW = Math.max(g.scaled(24f), goX - (x + padX) - g.scaled(6f));
            Ui.boldClipRow(title, x + padX, curY + g.scaled(2f), g.scaled(10f), textMaxW,
                    g.scaled(6.6f), wp.enabled() ? UiTheme.text(alpha) : UiTheme.textFaint(alpha));
            Ui.textClipRow(coords, x + padX, curY + g.scaled(12.5f), g.scaled(10f),
                    textMaxW, g.metaSize, UiTheme.textDim(alpha));

            curY += cardH + cardGap;
        }
        return headerH + g.scaled(4f) + waypoints.size() * (cardH + cardGap);
    }

    private void drawHeaderButton(float bx, float by, float bw, float bh, String label,
                                  float mouseX, float mouseY, int alpha, boolean primary, GuiLayout g) {
        boolean hover = Ui.hit(mouseX, mouseY, bx, by, bw, bh);
        int bg = primary
                ? (hover ? UiTheme.accent(alpha) : UiTheme.accentWash(alpha, 0.28f))
                : (hover ? UiTheme.raisedHi(alpha) : UiTheme.raised(alpha));
        int fg = primary
                ? (hover ? UiTheme.onAccent(alpha) : UiTheme.accentLift(alpha))
                : UiTheme.text(alpha);
        Ui.fill(bx, by, bw, bh, g.radiusCard, bg);
        Ui.hairline(bx, by, bw, bh, g.radiusCard,
                primary ? UiTheme.accent((int) (alpha * 0.65f)) : UiTheme.line(alpha));
        Ui.boldCenteredRow(label, bx, by, bw, bh, g.scaled(5.6f), fg);
    }

    public boolean click(float mouseX, float mouseY, int button, GuiLayout g) {
        if (button != 0) return false;
        MinecraftClient mc = MinecraftClient.getInstance();

        if (Ui.hit(mouseX, mouseY, hereX, hereY, hereW, hereH)) {
            if (mc != null && mc.player != null) {
                int idx = WaypointRepository.getInstance().forCurrentWorld().size() + 1;
                WaypointRepository.getInstance().addOrReplace(new Waypoint(
                        "Точка #" + idx,
                        Math.round(mc.player.getX() * 10.0) / 10.0,
                        Math.round(mc.player.getY() * 10.0) / 10.0,
                        Math.round(mc.player.getZ() * 10.0) / 10.0,
                        WaypointRepository.currentDimension(),
                        WaypointRepository.currentWorldKey(),
                        0xFF60CDFF, true, false, System.currentTimeMillis()
                ));
                axelotol.modules.impl.misc.Waypoints mod = axelotol.util.Instance.get(axelotol.modules.impl.misc.Waypoints.class);
                if (mod != null && !mod.isState()) mod.setState(true);
            }
            return true;
        }

        if (Ui.hit(mouseX, mouseY, createX, createY, createW, createH)) {
            if (mc != null) {
                mc.setScreen(new WaypointCreateScreen(mc.currentScreen, null));
            }
            return true;
        }

        if (Ui.hit(mouseX, mouseY, clearX, clearY, clearW, clearH)) {
            WaypointRepository.getInstance().clearTemporary();
            return true;
        }

        if (Ui.hit(mouseX, mouseY, stopX, stopY, stopW, stopH)) {
            try {
                BaritoneAPI.getProvider().getPrimaryBaritone().getPathingBehavior().cancelEverything();
                NotificationCenter.get().info("Baritone: маршрут остановлен", 2000L);
            } catch (Throwable ignored) {
            }
            return true;
        }

        List<Waypoint> waypoints = WaypointRepository.getInstance().forCurrentWorld();
        float curY = this.listStartY + g.scaled(16f) + g.scaled(4f);
        float btnSz = g.scaled(11f);
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint wp = waypoints.get(i);
            float delX = listStartX + listWidth - g.scaled(6f) - btnSz;
            float editX = delX - g.scaled(3f) - btnSz;
            float togX = editX - g.scaled(3f) - btnSz;
            float goX = togX - g.scaled(3f) - btnSz;
            float btnY = curY + (cardH - btnSz) * 0.5f;

            if (Ui.hit(mouseX, mouseY, goX, btnY, btnSz, btnSz)) {
                if (!WaypointRepository.currentDimension().equals(wp.dimension())) {
                    NotificationCenter.get().info("Точка в другом измерении (" + WaypointRepository.formatDimension(wp.dimension()) + ")", 2200L);
                    return true;
                }
                try {
                    int gx = (int) Math.round(wp.x());
                    int gy = (int) Math.round(wp.y());
                    int gz = (int) Math.round(wp.z());
                    BaritoneAPI.getProvider().getPrimaryBaritone().getCustomGoalProcess()
                            .setGoalAndPath(new GoalBlock(gx, gy, gz));
                    NotificationCenter.get().info("Baritone: иду к «" + wp.name() + "» (" + gx + " " + gy + " " + gz + ")", 2500L);
                } catch (Throwable t) {
                    NotificationCenter.get().info("Baritone недоступен: " + t.getMessage(), 2500L);
                }
                return true;
            }

            if (Ui.hit(mouseX, mouseY, delX, btnY, btnSz, btnSz)) {
                WaypointRepository.getInstance().remove(wp.name(), wp.worldKey());
                return true;
            }
            if (Ui.hit(mouseX, mouseY, togX, btnY, btnSz, btnSz)) {
                WaypointRepository.getInstance().toggle(wp.name(), wp.worldKey());
                return true;
            }
            if (Ui.hit(mouseX, mouseY, editX, btnY, btnSz, btnSz)
                    || Ui.hit(mouseX, mouseY, listStartX, curY, listWidth, cardH)) {
                if (mc != null) {
                    mc.setScreen(new WaypointCreateScreen(mc.currentScreen, wp));
                }
                return true;
            }
            curY += cardH + cardGap;
        }
        return false;
    }
}
