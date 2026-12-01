package axelotol.screens.menu;

import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.repository.macro.Macro;
import axelotol.util.repository.macro.MacroRepository;
import axelotol.util.string.KeyHelper;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class MacroCreateScreen extends Screen {
    private static final int FIELD_NAME = 0;
    private static final int FIELD_TEXT = 1;
    private static final String[] SPEEDS = {"Медленно", "Средне", "Быстро"};

    private final Screen parent;
    private final Macro editingMacro;
    private final Runnable onSaved;
    private final GuiLayout layout = GuiLayout.preview();
    private final Zones zones = new Zones();
    private final Spring reveal = new Spring(0f, 15f);

    private String macroName = "";
    private String macroText = "";
    private String error = "";
    private int activeField = FIELD_TEXT;
    private boolean selectAll;
    private boolean bindingKey;
    private int boundKey = GLFW.GLFW_KEY_UNKNOWN;
    private boolean letterByLetter = true;
    private int speedIndex = 1; // Средне

    private float x, y, w, h, scale, innerX, innerW, footerY, actionX, actionW;
    private long frame, typedAt;

    public MacroCreateScreen(Screen parent, Runnable onSaved) {
        this(parent, null, onSaved);
    }

    public MacroCreateScreen(Screen parent, Macro editingMacro, Runnable onSaved) {
        super(Text.literal(editingMacro == null ? "Создание макроса" : "Редактирование макроса"));
        this.parent = parent;
        this.editingMacro = editingMacro;
        this.onSaved = onSaved;
        if (editingMacro != null) {
            this.macroName = editingMacro.name() == null ? "" : editingMacro.name();
            this.macroText = editingMacro.message() == null ? "" : editingMacro.message();
            this.boundKey = editingMacro.key();
            this.letterByLetter = editingMacro.letterByLetter();
            for (int i = 0; i < SPEEDS.length; i++) {
                if (SPEEDS[i].equalsIgnoreCase(editingMacro.speed())) {
                    this.speedIndex = i;
                    break;
                }
            }
        }
    }

    private float s(float value) {
        return value * scale;
    }

    @Override
    protected void init() {
        reveal.snap(Ui.motion() ? 0f : 1f).set(1f);
        frame = 0;
        typedAt = System.currentTimeMillis();
    }

    private void layout() {
        float vw = Render2D.getFixedScaledWidth();
        float vh = Render2D.getFixedScaledHeight();
        layout.update(vw, vh);
        scale = layout.s;
        w = Math.min(vw - s(24f), s(300f));
        h = s(258f);
        x = (vw - w) * 0.5f;
        y = (vh - h) * 0.5f + (Ui.motion() ? (1f - reveal.get()) * s(4f) : 0f);
        innerX = x + s(12f);
        innerW = w - s(24f);
        actionW = s(88f);
        actionX = innerX + innerW - actionW;
        footerY = y + h - s(26f);

        zones.begin(y, y + h);
        zones.add("close", x + w - s(30f), y + s(3f), s(18f), s(18f));
        zones.add("field_name", innerX, y + s(40f), innerW, s(22f));
        zones.add("field_text", innerX, y + s(82f), innerW, s(22f));
        zones.add("bind_key", innerX, y + s(124f), innerW, s(22f));
        zones.add("toggle_typing", innerX, y + s(154f), innerW, s(18f));

        float speedTabW = innerW / 3f;
        for (int i = 0; i < 3; i++) {
            zones.add("speed", i, innerX + speedTabW * i, y + s(186f), speedTabW, s(18f));
        }

        if (editingMacro != null) {
            zones.add("delete", innerX, footerY, s(56f), s(18f));
        }
        zones.add("cancel", actionX - s(56f), footerY, s(50f), s(18f));
        zones.add("submit", actionX, footerY, actionW, s(18f));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (parent != null) {
            parent.render(context, mouseX, mouseY, delta);
        }
        long now = System.nanoTime();
        float dt = frame == 0 ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        float show = Ui.motion() ? reveal.set(1f).update(dt) : reveal.snap(1f).get();
        layout();
        int alpha = (int) (255 * Ease.clamp01(show));
        float mx = (float) Render2D.toFixedX(mouseX);
        float my = (float) Render2D.toFixedY(mouseY);
        var hot = zones.at(mx, my);

        Render2D.beginOverlay();
        try {
            Ui.fill(0, 0, Render2D.getFixedScaledWidth(), Render2D.getFixedScaledHeight(), 0, UiTheme.shade(alpha * 112 / 255));
            Ui.softShadow(x, y, w, h, layout.radiusWindow, alpha, 2f);
            Ui.glass(x, y, w, h, layout.radiusWindow, alpha);

            Icon.KEYBOARD.drawInRow(innerX, y + s(4f), s(16f), layout.iconSm, UiTheme.accentLift(alpha));
            Ui.titleRow(editingMacro == null ? "Создать макрос" : "Редактировать макрос",
                    innerX + layout.iconSm + s(5f), y + s(4f), s(16f),
                    layout.headSize, UiTheme.text(alpha));

            float closeHover = zones.hover("close", zones.over(hot, "close", 0), dt);
            Ui.hover(x + w - s(30f), y + s(3f), s(18f), s(18f), layout.radiusControl, alpha, closeHover);
            Icon.CLOSE.drawInBox(x + w - s(30f), y + s(3f), s(18f), s(18f), layout.iconSm,
                    UiTheme.mix(UiTheme.textGhost(alpha), UiTheme.text(alpha), closeHover));
            Ui.divider(innerX, y + s(23f), innerW, alpha);

            renderTextField("Название (необязательно)", "Например: pvp или spawn", macroName,
                    FIELD_NAME, y + s(29f), y + s(40f), mx, my, alpha);

            renderTextField("Текст или команда в чат", "Например: /warp pvp или Привет!", macroText,
                    FIELD_TEXT, y + s(71f), y + s(82f), mx, my, alpha);

            Ui.textRow("Клавиша срабатывания", innerX, y + s(113f), s(8f), layout.metaSize, UiTheme.textDim(alpha));
            float bindY = y + s(124f);
            float bindH = s(22f);
            float bindHover = zones.hover("bind_key", zones.over(hot, "bind_key", 0), dt);
            Ui.field(innerX, bindY, innerW, bindH, layout.radiusControl, alpha,
                    bindingKey ? 0.55f : 0.35f, bindHover > 0.1f || bindingKey);
            String keyText = bindingKey
                    ? "Нажмите любую клавишу... (Esc — отмена)"
                    : (boundKey == GLFW.GLFW_KEY_UNKNOWN ? "Не назначена (нажмите чтобы выбрать)" : KeyHelper.getKeyName(boundKey));
            int keyColor = bindingKey
                    ? UiTheme.accentLift(alpha)
                    : (boundKey == GLFW.GLFW_KEY_UNKNOWN ? UiTheme.textGhost(alpha) : UiTheme.text(alpha));
            Ui.textClipRow(keyText, innerX + s(7f), bindY, bindH, innerW - s(14f), layout.settingValueSize, keyColor);

            float toggleY = y + s(154f);
            float toggleH = s(18f);
            float toggleHover = zones.hover("toggle_typing", zones.over(hot, "toggle_typing", 0), dt);
            Ui.hover(innerX, toggleY, innerW, toggleH, layout.radiusControl, alpha, toggleHover * 0.5f);
            Ui.textRow("Открывать чат (T) и печатать по буквам", innerX + s(4f), toggleY, toggleH,
                    layout.metaSize, UiTheme.text(alpha));
            String stateLabel = letterByLetter ? "ВКЛ" : "ВЫКЛ";
            int stateColor = letterByLetter ? UiTheme.accentLift(alpha) : UiTheme.textGhost(alpha);
            float stateW = Ui.titleWidth(stateLabel, layout.metaSize) + s(10f);
            Ui.fill(innerX + innerW - stateW - s(2f), toggleY + s(2f), stateW, toggleH - s(4f), layout.radiusChip,
                    letterByLetter ? UiTheme.accentWash(alpha, 0.25f) : UiTheme.raisedHi(alpha));
            Ui.textCenteredRow(stateLabel, innerX + innerW - stateW - s(2f), toggleY, stateW, toggleH,
                    layout.metaSize, stateColor);

            Ui.textRow("Скорость печати", innerX, y + s(175f), s(8f), layout.metaSize,
                    letterByLetter ? UiTheme.textDim(alpha) : UiTheme.textGhost(alpha));
            renderSpeedTabs(hot, dt, alpha);

            String hint = !error.isEmpty() ? error : "Нажмите заданную клавишу в игре — откроется чат и команда напечатается";
            Ui.textClipRow(hint, innerX, y + s(210f), s(11f), innerW, layout.microSize,
                    error.isEmpty() ? UiTheme.textFaint(alpha) : UiTheme.bad(alpha));

            Ui.divider(innerX, footerY - s(5f), innerW, alpha);
            if (editingMacro != null) {
                button("delete", "Удалить", null, innerX, footerY, s(56f), false, hot, dt, alpha);
            } else {
                Ui.textClipRow("Tab — поле • Esc — закрыть", innerX, footerY, s(18f),
                        actionX - s(62f) - innerX, layout.microSize, UiTheme.textGhost(alpha));
            }

            button("cancel", "Отмена", null, actionX - s(56f), footerY, s(50f), false, hot, dt, alpha);
            button("submit", editingMacro == null ? "Создать" : "Сохранить", Icon.CHECK, actionX, footerY, actionW, true, hot, dt, alpha);
        } finally {
            Render2D.endOverlay();
        }
    }

    private void renderSpeedTabs(Zones.Zone hot, float dt, int alpha) {
        float rowY = y + s(186f);
        float rowH = s(18f);
        float inset = s(1.5f);
        float tabW = (innerW - inset * 2f) / 3f;
        Ui.inset(innerX, rowY, innerW, rowH, layout.radiusCard, alpha);
        float pickX = innerX + inset + tabW * speedIndex;
        if (letterByLetter) {
            Ui.fill(pickX, rowY + inset, tabW, rowH - inset * 2f, layout.radiusControl, UiTheme.raisedHi(alpha));
            Ui.fill(pickX, rowY + inset, tabW, rowH - inset * 2f, layout.radiusControl, UiTheme.accentWash(alpha, 0.14f));
        }
        for (int i = 0; i < SPEEDS.length; i++) {
            float hover = zones.hover("speed" + i, zones.over(hot, "speed", i), dt);
            boolean chosen = letterByLetter && i == speedIndex;
            int color = !letterByLetter
                    ? UiTheme.textGhost(alpha)
                    : (chosen ? UiTheme.text(alpha) : UiTheme.mix(UiTheme.textFaint(alpha), UiTheme.text(alpha), hover));
            Ui.textCenteredRow(SPEEDS[i], innerX + inset + tabW * i, rowY, tabW, rowH, layout.metaSize, color);
        }
    }

    private void renderTextField(String label, String placeholder, String value, int fieldId,
                                 float labelY, float fieldY, float mx, float my, int alpha) {
        Ui.textRow(label, innerX, labelY, s(8f), layout.metaSize, UiTheme.textDim(alpha));
        float fieldH = s(22f);
        boolean focused = !bindingKey && activeField == fieldId;
        boolean hovered = Ui.hit(mx, my, innerX, fieldY, innerW, fieldH);
        Ui.field(innerX, fieldY, innerW, fieldH, layout.radiusControl, alpha, focused ? 0.45f : 0.30f, hovered || focused);

        String shown = value.isEmpty() ? placeholder : value;
        shown = Ui.clip(shown, innerW - s(18f), layout.settingValueSize);
        if (focused && selectAll && !value.isEmpty()) {
            Ui.fill(innerX + s(7f), fieldY + s(5f), Ui.textWidth(shown, layout.settingValueSize),
                    fieldH - s(10f), layout.radiusChip, UiTheme.accentWash(alpha, 0.2f));
        }
        Ui.textRow(shown, innerX + s(7f), fieldY, fieldH, layout.settingValueSize,
                value.isEmpty() ? UiTheme.textGhost(alpha) : UiTheme.text(alpha));

        if (focused && (System.currentTimeMillis() - typedAt) % 1000 < 500) {
            float caret = innerX + s(7f) + (value.isEmpty() ? 0f : Ui.textWidth(shown, layout.settingValueSize));
            Ui.caret(caret + s(1f), fieldY, fieldH, layout.settingValueSize, alpha);
        }
    }

    private void button(String id, String label, Icon icon, float bx, float by, float width, boolean primary,
                        Zones.Zone hot, float dt, int alpha) {
        float height = s(18f);
        float hover = zones.hover(id, zones.over(hot, id, 0), dt);
        if (primary) {
            Ui.fill(bx, by, width, height, layout.radiusControl,
                    UiTheme.mix(UiTheme.raisedHi(alpha), UiTheme.accent(alpha), 0.22f + 0.06f * hover));
        } else {
            Ui.hover(bx, by, width, height, layout.radiusControl, alpha, hover);
        }
        int color = primary ? UiTheme.accentLift(alpha)
                : ("delete".equals(id) ? UiTheme.bad(alpha)
                : UiTheme.mix(UiTheme.textFaint(alpha), UiTheme.text(alpha), Math.max(0.3f, hover)));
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
        float mx = (float) Render2D.toFixedX(click.x());
        float my = (float) Render2D.toFixedY(click.y());
        var hit = zones.at(mx, my);
        if (hit == null) return true;
        switch (hit.id()) {
            case "close", "cancel" -> close();
            case "field_name" -> {
                bindingKey = false;
                activeField = FIELD_NAME;
                selectAll = false;
                typedAt = System.currentTimeMillis();
            }
            case "field_text" -> {
                bindingKey = false;
                activeField = FIELD_TEXT;
                selectAll = false;
                typedAt = System.currentTimeMillis();
            }
            case "bind_key" -> {
                bindingKey = !bindingKey;
                error = "";
            }
            case "toggle_typing" -> letterByLetter = !letterByLetter;
            case "speed" -> {
                if (letterByLetter && hit.arg() >= 0 && hit.arg() < SPEEDS.length) {
                    speedIndex = hit.arg();
                }
            }
            case "delete" -> {
                if (editingMacro != null) {
                    MacroRepository.getInstance().deleteMacroAndSave(editingMacro.name());
                    NotificationCenter.get().info("Macros: удалён \"" + editingMacro.name() + "\"", 2500L);
                    if (onSaved != null) onSaved.run();
                    close();
                }
            }
            case "submit" -> submit();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (bindingKey) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                bindingKey = false;
            } else if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) {
                boundKey = GLFW.GLFW_KEY_UNKNOWN;
                bindingKey = false;
            } else {
                boundKey = key;
                bindingKey = false;
            }
            return true;
        }

        boolean control = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            close();
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
        } else if (key == GLFW.GLFW_KEY_TAB) {
            activeField = activeField == FIELD_NAME ? FIELD_TEXT : FIELD_NAME;
            selectAll = false;
            typedAt = System.currentTimeMillis();
        } else if (control && key == GLFW.GLFW_KEY_A) {
            selectAll = true;
        } else if (control && key == GLFW.GLFW_KEY_V && client != null) {
            append(client.keyboard.getClipboard().replace("\n", "").replace("\r", ""));
        } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            String cur = getActiveValue();
            if (selectAll || control) {
                setActiveValue("");
            } else if (!cur.isEmpty()) {
                setActiveValue(cur.substring(0, cur.offsetByCodePoints(cur.length(), -1)));
            }
            selectAll = false;
            typedAt = System.currentTimeMillis();
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (bindingKey) return true;
        if (!Character.isISOControl(input.codepoint())) {
            append(new String(Character.toChars(input.codepoint())));
        }
        return true;
    }

    private String getActiveValue() {
        return activeField == FIELD_NAME ? macroName : macroText;
    }

    private void setActiveValue(String value) {
        if (activeField == FIELD_NAME) {
            macroName = value;
        } else {
            macroText = value;
        }
    }

    private void append(String text) {
        String cur = selectAll ? "" : getActiveValue();
        String next = cur + text;
        int maxLen = activeField == FIELD_NAME ? 32 : 256;
        if (next.length() <= maxLen) {
            setActiveValue(next);
        }
        selectAll = false;
        error = "";
        typedAt = System.currentTimeMillis();
    }

    private void submit() {
        String text = macroText.trim();
        if (text.isEmpty()) {
            error = "Введите текст или команду для макроса";
            activeField = FIELD_TEXT;
            return;
        }

        MacroRepository repo = MacroRepository.getInstance();
        String name = macroName.trim();
        if (name.isEmpty()) {
            int idx = repo.size() + 1;
            while (repo.hasMacro("macro_" + idx)) {
                idx++;
            }
            name = "macro_" + idx;
        }

        if (editingMacro != null) {
            repo.deleteMacro(editingMacro.name());
        }
        if (repo.hasMacro(name)) {
            repo.deleteMacro(name);
        }

        String speed = SPEEDS[speedIndex];
        repo.addMacroAndSave(name, text, boundKey, letterByLetter, speed);
        String keyLabel = boundKey == GLFW.GLFW_KEY_UNKNOWN ? "без клавиши" : KeyHelper.getKeyName(boundKey).toLowerCase();
        NotificationCenter.get().success(
                (editingMacro == null ? "Macros: создан \"" : "Macros: обновлён \"") + name + "\" [" + keyLabel + "]",
                3000L
        );
        if (onSaved != null) {
            onSaved.run();
        }
        close();
    }

    @Override
    public void close() {
        if (client != null) {
            client.setScreen(parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
