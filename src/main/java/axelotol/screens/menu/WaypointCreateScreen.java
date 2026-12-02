package axelotol.screens.menu;

import axelotol.modules.impl.misc.Waypoints;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.util.Instance;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.repository.waypoint.Waypoint;
import axelotol.util.repository.waypoint.WaypointRepository;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class WaypointCreateScreen extends Screen {
    private static final int[] PALETTE = {
            0xFF60CDFF, 0xFFFF5252, 0xFF69F0AE, 0xFFFFD740, 0xFFCE93D8, 0xFFFF8A65
    };
    private static final int F_NAME = 0;
    private static final int F_X = 1;
    private static final int F_Y = 2;
    private static final int F_Z = 3;

    private final Screen parent;
    private final Waypoint editing;
    private final GuiLayout layout = GuiLayout.preview();
    private final Zones zones = new Zones();
    private final Spring reveal = new Spring(0f, 18f);

    private String nameText;
    private String xText;
    private String yText;
    private String zText;
    private int focused = F_NAME;
    private int colorIndex;
    private boolean temporary;
    private long frame;

    private float x, y, w, h, innerX, innerW;

    public WaypointCreateScreen(Screen parent, Waypoint editing) {
        super(Text.literal(editing == null ? "Создать вейпоинт" : "Редактировать вейпоинт"));
        this.parent = parent;
        this.editing = editing;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (editing != null) {
            this.nameText = editing.name();
            this.xText = String.valueOf((int) Math.round(editing.x()));
            this.yText = String.valueOf((int) Math.round(editing.y()));
            this.zText = String.valueOf((int) Math.round(editing.z()));
            this.temporary = editing.temporary();
            for (int i = 0; i < PALETTE.length; i++) {
                if ((PALETTE[i] & 0xFFFFFF) == (editing.color() & 0xFFFFFF)) {
                    this.colorIndex = i;
                    break;
                }
            }
        } else {
            int nextIdx = WaypointRepository.getInstance().forCurrentWorld().size() + 1;
            this.nameText = "Точка #" + nextIdx;
            this.xText = mc.player != null ? String.valueOf((int) Math.round(mc.player.getX())) : "0";
            this.yText = mc.player != null ? String.valueOf((int) Math.round(mc.player.getY())) : "64";
            this.zText = mc.player != null ? String.valueOf((int) Math.round(mc.player.getZ())) : "0";
        }
    }

    @Override
    protected void init() {
        reveal.snap(0f);
        frame = 0;
    }

    private float s(float v) {
        return layout.scaled(v);
    }

    private void doLayout() {
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        layout.update(sw, sh);
        w = Math.min(s(220f), sw - s(16f));
        h = s(192f);
        x = (sw - w) * 0.5f;
        y = (sh - h) * 0.5f;
        innerX = x + s(12f);
        innerW = w - s(24f);

        zones.begin(y, y + h);
        zones.add("close", 0, x + w - s(24f), y + s(4f), s(16f), s(16f));
        zones.add("field", F_NAME, innerX, y + s(38f), innerW, s(18f));
        float third = (innerW - s(8f)) / 3f;
        zones.add("field", F_X, innerX, y + s(74f), third, s(18f));
        zones.add("field", F_Y, innerX + third + s(4f), y + s(74f), third, s(18f));
        zones.add("field", F_Z, innerX + (third + s(4f)) * 2f, y + s(74f), third, s(18f));

        zones.add("here", 0, innerX, y + s(98f), s(90f), s(15f));
        zones.add("temp", 0, innerX + innerW - s(90f), y + s(98f), s(90f), s(15f));

        float dot = s(14f);
        float gap = s(5f);
        for (int i = 0; i < PALETTE.length; i++) {
            zones.add("color", i, innerX + i * (dot + gap), y + s(132f), dot, dot);
        }

        float btnW = (innerW - s(8f)) * 0.5f;
        zones.add("cancel", 0, innerX, y + h - s(28f), btnW, s(18f));
        zones.add("save", 0, innerX + btnW + s(8f), y + h - s(28f), btnW, s(18f));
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

        Render2D.beginOverlay();
        try {
            Ui.fill(0, 0, Render2D.getFixedScaledWidth(), Render2D.getFixedScaledHeight(), 0, UiTheme.shade(alpha * 112 / 255));
            Ui.softShadow(x, y, w, h, layout.radiusWindow, alpha, 2f);
            Ui.glass(x, y, w, h, layout.radiusWindow, alpha);

            Icon.PIN.drawInRow(innerX, y + s(4f), s(16f), layout.iconSm, UiTheme.accentLift(alpha));
            Ui.titleRow(editing == null ? "Создать вейпоинт" : "Редактировать вейпоинт",
                    innerX + layout.iconSm + s(5f), y + s(4f), s(16f), layout.headSize, UiTheme.text(alpha));

            float closeHover = zones.hover("close", zones.over(hot, "close", 0), dt);
            Ui.hover(x + w - s(24f), y + s(4f), s(16f), s(16f), layout.radiusControl, alpha, closeHover);
            Icon.CLOSE.drawInBox(x + w - s(24f), y + s(4f), s(16f), s(16f), layout.iconSm,
                    UiTheme.mix(UiTheme.textGhost(alpha), UiTheme.text(alpha), closeHover));
            Ui.divider(innerX, y + s(23f), innerW, alpha);

            drawInput("Название", nameText, F_NAME, innerX, y + s(27f), y + s(38f), innerW, alpha, mx, my);

            float third = (innerW - s(8f)) / 3f;
            drawInput("X", xText, F_X, innerX, y + s(63f), y + s(74f), third, alpha, mx, my);
            drawInput("Y", yText, F_Y, innerX + third + s(4f), y + s(63f), y + s(74f), third, alpha, mx, my);
            drawInput("Z", zText, F_Z, innerX + (third + s(4f)) * 2f, y + s(63f), y + s(74f), third, alpha, mx, my);

            float hereHov = zones.hover("here", zones.over(hot, "here", 0), dt);
            Ui.fill(innerX, y + s(98f), s(90f), s(15f), layout.radiusControl,
                    hereHov > 0.1f ? UiTheme.raisedHi(alpha) : UiTheme.raised(alpha));
            Ui.hairline(innerX, y + s(98f), s(90f), s(15f), layout.radiusControl, UiTheme.line(alpha));
            Ui.textCenteredRow("Мои координаты", innerX, y + s(98f), s(90f), s(15f), layout.metaSize, UiTheme.text(alpha));

            float tempHov = zones.hover("temp", zones.over(hot, "temp", 0), dt);
            Ui.fill(innerX + innerW - s(90f), y + s(98f), s(90f), s(15f), layout.radiusControl,
                    temporary ? UiTheme.accentWash(alpha, 0.25f) : (tempHov > 0.1f ? UiTheme.raisedHi(alpha) : UiTheme.raised(alpha)));
            Ui.hairline(innerX + innerW - s(90f), y + s(98f), s(90f), s(15f), layout.radiusControl,
                    temporary ? UiTheme.accent(alpha) : UiTheme.line(alpha));
            Ui.textCenteredRow(temporary ? "Временная: ДА" : "Временная: НЕТ",
                    innerX + innerW - s(90f), y + s(98f), s(90f), s(15f), layout.metaSize,
                    temporary ? UiTheme.accentLift(alpha) : UiTheme.textDim(alpha));

            Ui.textRow("Цвет метки", innerX, y + s(120f), s(8f), layout.metaSize, UiTheme.textDim(alpha));
            float dot = s(14f);
            float gap = s(5f);
            for (int i = 0; i < PALETTE.length; i++) {
                float dx = innerX + i * (dot + gap);
                float dy = y + s(132f);
                boolean picked = i == colorIndex;
                Ui.fill(dx, dy, dot, dot, dot * 0.5f, (PALETTE[i] & 0x00FFFFFF) | (alpha << 24));
                if (picked) {
                    Ui.hairline(dx - s(1.5f), dy - s(1.5f), dot + s(3f), dot + s(3f), (dot + s(3f)) * 0.5f, UiTheme.text(alpha));
                }
            }

            float btnW = (innerW - s(8f)) * 0.5f;
            float btnY = y + h - s(28f);
            float cancelHov = zones.hover("cancel", zones.over(hot, "cancel", 0), dt);
            Ui.fill(innerX, btnY, btnW, s(18f), layout.radiusControl,
                    cancelHov > 0.1f ? UiTheme.raisedHi(alpha) : UiTheme.raised(alpha));
            Ui.hairline(innerX, btnY, btnW, s(18f), layout.radiusControl, UiTheme.line(alpha));
            Ui.boldCenteredRow("Отмена", innerX, btnY, btnW, s(18f), layout.metaSize, UiTheme.textDim(alpha));

            float saveHov = zones.hover("save", zones.over(hot, "save", 0), dt);
            Ui.fill(innerX + btnW + s(8f), btnY, btnW, s(18f), layout.radiusControl,
                    saveHov > 0.1f ? UiTheme.accent(alpha) : UiTheme.accentWash(alpha, 0.35f));
            Ui.hairline(innerX + btnW + s(8f), btnY, btnW, s(18f), layout.radiusControl, UiTheme.accent(alpha));
            Ui.boldCenteredRow("Сохранить", innerX + btnW + s(8f), btnY, btnW, s(18f), layout.metaSize,
                    saveHov > 0.1f ? UiTheme.onAccent(alpha) : UiTheme.accentLift(alpha));
        } finally {
            Render2D.endOverlay();
        }
    }

    private void drawInput(String label, String value, int id, float fx, float labelY, float boxY, float fw,
                           int alpha, float mx, float my) {
        Ui.textRow(label, fx, labelY, s(8f), layout.metaSize, UiTheme.textDim(alpha));
        boolean isFocused = focused == id;
        boolean hovered = Ui.hit(mx, my, fx, boxY, fw, s(18f));
        Ui.field(fx, boxY, fw, s(18f), layout.radiusControl, alpha, isFocused ? 0.55f : 0.35f, hovered || isFocused);
        String shown = isFocused && (System.currentTimeMillis() / 500L) % 2L == 0L ? value + "|" : value;
        Ui.textClipRow(shown, fx + s(5f), boxY, s(18f), fw - s(10f), layout.metaSize, UiTheme.text(alpha));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        if (click.button() != 0) return super.mouseClicked(click, doubleClick);
        float mx = (float) Render2D.toFixedX(click.x());
        float my = (float) Render2D.toFixedY(click.y());
        var hit = zones.at(mx, my);
        if (hit == null) return true;
        switch (hit.id()) {
            case "close", "cancel" -> close();
            case "field" -> focused = hit.arg();
            case "here" -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc != null && mc.player != null) {
                    xText = String.valueOf((int) Math.round(mc.player.getX()));
                    yText = String.valueOf((int) Math.round(mc.player.getY()));
                    zText = String.valueOf((int) Math.round(mc.player.getZ()));
                }
            }
            case "temp" -> temporary = !temporary;
            case "color" -> colorIndex = Math.max(0, Math.min(PALETTE.length - 1, hit.arg()));
            case "save" -> saveAndClose();
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        char ch = (char) input.codepoint();
        if (ch < 32) return false;
        if (focused == F_NAME) {
            if (nameText.length() < 28) nameText += ch;
        } else if ((ch >= '0' && ch <= '9') || ch == '-' || ch == '.') {
            if (focused == F_X && xText.length() < 10) xText += ch;
            else if (focused == F_Y && yText.length() < 8) yText += ch;
            else if (focused == F_Z && zText.length() < 10) zText += ch;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            saveAndClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            focused = (focused + 1) % 4;
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (focused == F_NAME && !nameText.isEmpty()) nameText = nameText.substring(0, nameText.length() - 1);
            else if (focused == F_X && !xText.isEmpty()) xText = xText.substring(0, xText.length() - 1);
            else if (focused == F_Y && !yText.isEmpty()) yText = yText.substring(0, yText.length() - 1);
            else if (focused == F_Z && !zText.isEmpty()) zText = zText.substring(0, zText.length() - 1);
            return true;
        }
        return super.keyPressed(input);
    }

    private void saveAndClose() {
        String name = nameText.trim();
        if (name.isEmpty()) name = "Точка";
        double px = parseDouble(xText, 0);
        double py = parseDouble(yText, 64);
        double pz = parseDouble(zText, 0);
        String worldKey = (editing != null && editing.worldKey() != null && !editing.worldKey().isBlank())
                ? editing.worldKey()
                : WaypointRepository.currentWorldKey();
        if (editing != null && !editing.name().equalsIgnoreCase(name)) {
            WaypointRepository.getInstance().remove(editing.name(), worldKey);
        }
        String dim = editing != null ? editing.dimension() : WaypointRepository.currentDimension();
        WaypointRepository.getInstance().addOrReplace(new Waypoint(
                name, px, py, pz, dim, worldKey, PALETTE[colorIndex], true, temporary, System.currentTimeMillis()
        ));
        Waypoints mod = Instance.get(Waypoints.class);
        if (mod != null && !mod.isState()) mod.setState(true);
        close();
    }

    private static double parseDouble(String raw, double fallback) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (Exception e) {
            return fallback;
        }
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
}
