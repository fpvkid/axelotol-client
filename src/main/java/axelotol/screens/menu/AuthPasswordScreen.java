package axelotol.screens.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import axelotol.modules.module.setting.implement.PasswordSetting;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.util.auth.AuthFlow;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import org.lwjgl.glfw.GLFW;

import java.util.function.BiConsumer;

public final class AuthPasswordScreen extends Screen {
    private final Screen parent;
    private final String server, player, reason;
    private final boolean persistent;
    private final BiConsumer<Boolean, String> save;
    private final GuiLayout layout = GuiLayout.preview();
    private final Zones zones = new Zones();
    private final Spring reveal = new Spring(0f, 15f);
    private final Spring scopeSlide = new Spring(0f, 20f);
    private String value = "", error = "";
    private boolean serverOnly = true, selected;
    private float x, y, w, h, scale, innerX, innerW, scopeX, scopeW, actionX, actionW, footerY;
    private long frame, typedAt;

    public AuthPasswordScreen(Screen parent, String server, String player, String reason, boolean persistent,
                              BiConsumer<Boolean, String> save) {
        super(Text.literal("AutoAuth"));
        this.parent = parent;
        this.server = server;
        this.player = player;
        this.reason = reason;
        this.persistent = persistent;
        this.save = save;
    }

    private float s(float value) { return value * scale; }

    @Override
    protected void init() {
        reveal.snap(Ui.motion() ? 0f : 1f).set(1f);
        frame = 0;
        typedAt = System.currentTimeMillis();
    }

    private void layout() {
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        layout.update(vw, vh);
        scale = layout.s;
        w = Math.min(vw - s(24f), s(272f));
        float hintExtra = Math.max(0f, Ui.textHeight(layout.microSize) * 2f - s(16f));
        h = s(180f) + hintExtra;
        x = (vw - w) * 0.5f;
        y = (vh - h) * 0.5f + (Ui.motion() ? (1f - reveal.get()) * s(4f) : 0f);
        innerX = x + s(12f);
        innerW = w - s(24f);
        scopeX = innerX + s(70f);
        scopeW = innerW - s(70f);
        actionW = Math.min(innerW - s(58f), Math.max(s(90f),
                Ui.titleWidth(actionLabel(), layout.metaSize) + layout.iconSm + s(16f)));
        actionX = innerX + innerW - actionW;
        footerY = y + s(152f) + hintExtra;

        zones.begin(y, y + h);
        zones.add("close", x + w - s(30f), y + s(3f), s(18f), s(18f));
        zones.add("scope", 0, scopeX, y + s(70f), scopeW * 0.5f, s(18f));
        zones.add("scope", 1, scopeX + scopeW * 0.5f, y + s(70f), scopeW * 0.5f, s(18f));
        zones.add("cancel", actionX - s(56f), footerY, s(50f), s(18f));
        zones.add("submit", actionX, footerY, actionW, s(18f));
    }

    private String actionLabel() {
        return client.getNetworkHandler() == null ? "Сохранить" : "Сохранить и войти";
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (parent != null) parent.render(context, mouseX, mouseY, delta);
        long now = System.nanoTime();
        float dt = frame == 0 ? 0.016f : Math.min(0.05f, (now - frame) / 1000000000f);
        frame = now;
        float show = Ui.motion() ? reveal.set(1f).update(dt) : reveal.snap(1f).get();
        layout();
        int alpha = (int) (255 * Ease.clamp01(show));
        float mx = (float) Render2D.toFixedX(mouseX), my = (float) Render2D.toFixedY(mouseY);
        var hot = zones.at(mx, my);
        Render2D.beginOverlay();
        try {
            Ui.fill(0, 0, Render2D.getFixedScaledWidth(), Render2D.getFixedScaledHeight(), 0, UiTheme.shade(alpha * 112 / 255));
            Ui.softShadow(x, y, w, h, layout.radiusWindow, alpha, 2f);
            Ui.glass(x, y, w, h, layout.radiusWindow, alpha);

            Icon.LOCK.drawInRow(innerX, y + s(4f), s(16f), layout.iconSm, UiTheme.accentLift(alpha));
            Ui.titleRow("AutoAuth", innerX + layout.iconSm + s(5f), y + s(4f), s(16f),
                    layout.headSize, UiTheme.text(alpha));
            float closeHover = zones.hover("close", zones.over(hot, "close", 0), dt);
            Ui.hover(x + w - s(30f), y + s(3f), s(18f), s(18f), layout.radiusControl, alpha, closeHover);
            Icon.CLOSE.drawInBox(x + w - s(30f), y + s(3f), s(18f), s(18f), layout.iconSm,
                    UiTheme.mix(UiTheme.textGhost(alpha), UiTheme.text(alpha), closeHover));
            Ui.divider(innerX, y + s(23f), innerW, alpha);
            Ui.textClipRow(reason, innerX, y + s(28f), s(11f), innerW,
                    layout.settingNameSize, UiTheme.textDim(alpha));
            detail(Icon.WIFI, server, y + s(42f), alpha);
            detail(Icon.PERSON, player, y + s(53f), alpha);

            Ui.textRow("Сохранить", innerX, y + s(70f), s(18f), layout.metaSize, UiTheme.textDim(alpha));
            scopes(hot, dt, alpha);

            Ui.textRow("Пароль", innerX, y + s(94f), s(8f), layout.metaSize, UiTheme.textDim(alpha));
            float fieldY = y + s(105f), fieldH = s(22f);
            Ui.field(innerX, fieldY, innerW, fieldH, layout.radiusControl, alpha, 0.35f,
                    Ui.hit(mx, my, innerX, fieldY, innerW, fieldH));
            String shown = value.isEmpty() ? "Введите пароль" : PasswordSetting.mask(value);
            shown = Ui.clip(shown, innerW - s(18f), layout.settingValueSize);
            if (selected && !value.isEmpty()) Ui.fill(innerX + s(7f), fieldY + s(5f), Ui.textWidth(shown, layout.settingValueSize),
                    fieldH - s(10f), layout.radiusChip, UiTheme.accentWash(alpha, 0.2f));
            Ui.textRow(shown, innerX + s(7f), fieldY, fieldH, layout.settingValueSize,
                    value.isEmpty() ? UiTheme.textGhost(alpha) : UiTheme.text(alpha));
            if ((System.currentTimeMillis() - typedAt) % 1000 < 500) {
                float caret = innerX + s(7f) + (value.isEmpty() ? 0 : Ui.textWidth(shown, layout.settingValueSize));
                Ui.caret(caret + s(1f), fieldY, fieldH, layout.settingValueSize, alpha);
            }
            String hint = !error.isEmpty() ? error : !persistent ? "Пароль сохранится только до закрытия клиента"
                    : serverOnly ? "Сохранится для этого сервера и аккаунта"
                    : "Общий пароль. Отдельные пароли серверов сохранятся";
            float hintY = y + s(132f), lineH = Math.max(s(8f), Ui.textHeight(layout.microSize));
            for (String line : Ui.wrap(hint, innerW, layout.microSize, 2)) {
                Ui.textRow(line, innerX, hintY, lineH, layout.microSize,
                        error.isEmpty() ? UiTheme.textFaint(alpha) : UiTheme.bad(alpha));
                hintY += lineH;
            }
            Ui.divider(innerX, footerY - s(4f), innerW, alpha);
            Ui.textClipRow("Esc — закрыть", innerX, footerY, s(18f), actionX - s(62f) - innerX,
                    layout.microSize, UiTheme.textGhost(alpha));
            button("cancel", "Отмена", null, actionX - s(56f), footerY, s(50f), false, hot, dt, alpha);
            button("submit", actionLabel(), Icon.CHECK, actionX, footerY, actionW, true, hot, dt, alpha);
        } finally {
            Render2D.endOverlay();
        }
    }

    private void detail(Icon icon, String text, float rowY, int alpha) {
        icon.drawInRow(innerX, rowY, s(10f), layout.iconSm, UiTheme.icon(alpha));
        Ui.textClipRow(text, innerX + layout.iconSm + s(5f), rowY, s(10f),
                innerW - layout.iconSm - s(5f), layout.metaSize, UiTheme.textFaint(alpha));
    }

    private void scopes(Zones.Zone hot, float dt, int alpha) {
        float inset = s(1.5f), tabW = (scopeW - inset * 2f) * 0.5f, rowY = y + s(70f);
        Ui.inset(scopeX, rowY, scopeW, s(18f), layout.radiusCard, alpha);
        float target = serverOnly ? 0f : 1f;
        float slide = Ui.motion() ? scopeSlide.set(target).update(dt) : scopeSlide.snap(target).get();
        float pickX = scopeX + inset + tabW * slide;
        Ui.fill(pickX, rowY + inset, tabW, s(18f) - inset * 2f, layout.radiusControl, UiTheme.raisedHi(alpha));
        Ui.fill(pickX, rowY + inset, tabW, s(18f) - inset * 2f, layout.radiusControl, UiTheme.accentWash(alpha, 0.1f));
        for (int i = 0; i < 2; i++) {
            float hover = zones.hover("scope" + i, zones.over(hot, "scope", i), dt);
            float chosen = i == 0 ? 1f - slide : slide;
            Ui.textCenteredRow(i == 0 ? "Этот сервер" : "Общий", scopeX + inset + tabW * i, rowY, tabW,
                    s(18f), layout.metaSize, UiTheme.mix(
                            UiTheme.mix(UiTheme.textFaint(alpha), UiTheme.text(alpha), hover), UiTheme.text(alpha), chosen));
        }
    }

    private void button(String id, String label, Icon icon, float bx, float by, float width, boolean primary,
                        Zones.Zone hot, float dt, int alpha) {
        float height = s(18f);
        float hover = zones.hover(id, zones.over(hot, id, 0), dt);
        if (primary) Ui.fill(bx, by, width, height, layout.radiusControl,
                UiTheme.mix(UiTheme.raisedHi(alpha), UiTheme.accent(alpha), 0.22f + 0.06f * hover));
        else Ui.hover(bx, by, width, height, layout.radiusControl, alpha, hover);
        int color = primary ? UiTheme.accentLift(alpha)
                : UiTheme.mix(UiTheme.textFaint(alpha), UiTheme.text(alpha), Math.max(0.3f, hover));
        String shown = Ui.clipTitle(label, width - s(10f) - (icon == null ? 0f : layout.iconSm + s(4f)), layout.metaSize);
        float total = Ui.titleWidth(shown, layout.metaSize) + (icon == null ? 0f : layout.iconSm + s(4f));
        float left = bx + (width - total) * 0.5f;
        if (icon != null) {
            icon.drawInRow(left, by, height, layout.iconSm, color);
            left += layout.iconSm + s(4f);
        }
        Ui.titleRow(shown, left, by, height, layout.metaSize, color);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return true;
        layout();
        float mx = (float) Render2D.toFixedX(click.x()), my = (float) Render2D.toFixedY(click.y());
        var hit = zones.at(mx, my);
        if (hit == null) return true;
        switch (hit.id()) {
            case "scope" -> serverOnly = hit.arg() == 0;
            case "close", "cancel" -> close();
            case "submit" -> submit();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        boolean control = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        if (key == GLFW.GLFW_KEY_ESCAPE) close();
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) submit();
        else if (key == GLFW.GLFW_KEY_TAB) serverOnly = !serverOnly;
        else if (control && key == GLFW.GLFW_KEY_A) selected = true;
        else if (control && key == GLFW.GLFW_KEY_V) append(client.keyboard.getClipboard().replace("\n", "").replace("\r", ""));
        else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (selected || control) value = "";
            else if (!value.isEmpty()) value = value.substring(0, value.offsetByCodePoints(value.length(), -1));
            selected = false;
            typedAt = System.currentTimeMillis();
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!Character.isISOControl(input.codepoint())) append(new String(Character.toChars(input.codepoint())));
        return true;
    }

    private void append(String text) {
        String next = (selected ? "" : value) + text;
        if (next.length() <= 128) value = next;
        selected = false;
        error = "";
        typedAt = System.currentTimeMillis();
    }

    private void submit() {
        if (!AuthFlow.validPassword(value)) { error = "Пароль: 1–128 символов без пробелов"; return; }
        try {
            save.accept(serverOnly, value);
            close();
        } catch (IllegalStateException e) {
            error = "Не удалось сохранить пароль. Попробуйте ещё раз";
        }
    }

    @Override
    public void close() { value = ""; client.setScreen(parent); }
    @Override
    public void removed() { value = ""; }
    @Override
    public boolean shouldPause() { return false; }
}
