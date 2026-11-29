package axelotol.screens.clickgui.impl.v2;

import net.minecraft.client.MinecraftClient;
import axelotol.util.lang.Lang;
import axelotol.util.render.icon.Icon;
import axelotol.util.string.SearchQuery;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class SearchField {

    private static final int MAX_LENGTH = 64;

    private final Spring focusAnim = new Spring(0f, 19f);
    private final Spring clearAnim = new Spring(0f, 21f);

    private String value = "";
    private boolean focused;
    private boolean selecting;
    private int cursor;
    private int anchor;
    private float offset;
    private long caretOrigin = System.currentTimeMillis();
    private String matched = "";
    private SearchQuery matcher = new SearchQuery("");

    public String value() {
        return value;
    }

    public String query() {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    public int score(String title, String details) {
        String query = query();
        if (!query.equals(matched)) {
            matched = query;
            matcher = new SearchQuery(query);
        }
        return matcher.score(title, details);
    }

    public boolean isEmpty() {
        return value.isEmpty();
    }

    public boolean isFocused() {
        return focused;
    }

    public void setFocused(boolean focused) {
        if (this.focused != focused) {
            this.focused = focused;
            if (!focused) {
                anchor = cursor;
                selecting = false;
                offset = 0f;
            }
            caretOrigin = System.currentTimeMillis();
        }
    }

    public void selectAll() {
        setFocused(true);
        anchor = 0;
        cursor = value.length();
        caretOrigin = System.currentTimeMillis();
    }

    public boolean clear() {
        if (value.isEmpty()) return false;
        value = "";
        move(0, false);
        offset = 0f;
        return true;
    }

    public void reset() {
        value = "";
        focused = false;
        selecting = false;
        cursor = 0;
        anchor = 0;
        offset = 0f;
        focusAnim.snap(0f);
        clearAnim.snap(0f);
    }

    public void update(float delta) {
        if (Ui.motion()) {
            focusAnim.toward(focused).update(delta);
            clearAnim.toward(!value.isEmpty()).update(delta);
        } else {
            focusAnim.snap(focused ? 1f : 0f);
            clearAnim.snap(value.isEmpty() ? 0f : 1f);
        }
    }

    public void render(float x, float y, float w, float h, float mouseX, float mouseY, int alpha, GuiLayout g) {
        render(x, y, w, h, mouseX, mouseY, alpha, Lang.t("search.placeholder"), g);
    }

    public void render(float x, float y, float w, float h, float mouseX, float mouseY, int alpha,
                       String placeholder, GuiLayout g) {
        render(x, y, w, h, mouseX, mouseY, alpha, placeholder, g, true);
    }

    public void render(float x, float y, float w, float h, float mouseX, float mouseY, int alpha,
                       String placeholder, GuiLayout g, boolean showShortcut) {
        if (alpha <= 2) return;

        float focus = focusAnim.get();
        float radius = g.radiusChip;
        boolean hovered = Ui.hit(mouseX, mouseY, x, y, w, h);

        Ui.field(x, y, w, h, radius, alpha, focus, hovered);
        Ui.hairline(x, y, w, h, radius, UiTheme.accent((int) (alpha * focus * 0.45f)));

        float iconSize = g.iconSm;
        float iconX = x + g.scaled(5.4f);
        Icon.SEARCH.drawInRow(iconX, y, h, iconSize,
                UiTheme.mix(UiTheme.icon(alpha), UiTheme.iconOn(alpha), focus));

        float clearSlot = g.scaled(11f);
        float textX = iconX + iconSize + g.scaled(4f);
        float textRight = x + w - g.scaled(4f) - clearSlot * clearAnim.get();
        float textSize = g.settingValueSize;
        if (showShortcut && w > g.scaled(96f)) {
            float hintW = Ui.titleWidth("Ctrl+F", g.microSize) + g.scaled(7f);
            float hintH = Math.min(h - g.scaled(4f), g.scaled(12f));
            float hintX = textRight - hintW, hintY = y + (h - hintH) * 0.5f;
            Ui.keycap(hintX, hintY, hintW, hintH, g.radiusControl, 0f, alpha);
            Ui.titleCenteredRow("Ctrl+F", hintX, hintY, hintW, hintH, g.microSize, UiTheme.textDim(alpha));
            textRight = hintX - g.scaled(4f);
        }

        if (value.isEmpty()) {
            float placeholderX = textX + (focused ? g.scaled(3f) : 0f);
            Ui.textClipRow(placeholder, placeholderX, y, h, textRight - placeholderX,
                    textSize, UiTheme.textFaint(alpha));
            if (focused && caretVisible()) Ui.caret(textX, y, h, textSize, alpha);
        } else {
            float room = Math.max(0f, textRight - textX - g.scaled(2f));
            float caretX = textWidth(value.substring(0, cursor), textSize);
            offset = Math.min(offset, Math.max(0f, textWidth(value, textSize) - room));
            if (focused) offset = Math.max(0f, Math.max(caretX - room, Math.min(offset, caretX)));
            Ui.clipStart(textX - g.scaled(1f), y, room + g.scaled(3f), h);
            if (focused && cursor != anchor) {
                float start = textWidth(value.substring(0, Math.min(cursor, anchor)), textSize);
                float end = textWidth(value.substring(0, Math.max(cursor, anchor)), textSize);
                Ui.fill(textX + start - offset, y + g.scaled(3f), end - start,
                        h - g.scaled(6f), g.radiusControl, UiTheme.accentWash(alpha, 0.24f));
            }
            String shown = focused ? value : Ui.FONT.clip(value, room, Ui.size(textSize), "…");
            Ui.FONT.draw(shown, textX - offset, y + (h - Ui.textHeight(textSize)) * 0.5f,
                    Ui.size(textSize), UiTheme.text(alpha));
            if (focused && caretVisible()) {
                Ui.caret(textX + caretX - offset + g.scaled(0.9f), y, h, textSize, alpha);
            }
            Ui.clipEnd();
        }

        float clearAmount = clearAnim.get();
        if (clearAmount > 0.02f) {
            float cx = x + w - g.scaled(4f) - clearSlot * 0.5f;
            boolean overClear = Ui.hit(mouseX, mouseY, cx - clearSlot * 0.5f, y, clearSlot, h);
            Icon.CLOSE.drawCentered(cx, y + h * 0.5f, g.iconSm,
                    overClear ? UiTheme.text((int) (alpha * clearAmount))
                            : UiTheme.icon((int) (alpha * clearAmount)));
        }
    }

    private boolean caretVisible() {
        return ((System.currentTimeMillis() - caretOrigin) / 520L) % 2L == 0L;
    }

    public boolean mouseClicked(float mouseX, float mouseY, int button, float x, float y, float w, float h,
                               GuiLayout g) {
        if (button != 0 || !Ui.hit(mouseX, mouseY, x, y, w, h)) return false;

        float clearSlot = g.scaled(11f);
        if (!value.isEmpty() && Ui.hit(mouseX, mouseY, x + w - g.scaled(4f) - clearSlot, y, clearSlot, h)) {
            clear();
            setFocused(true);
            return true;
        }
        setFocused(true);
        move(indexAt(mouseX, x, g), false);
        selecting = true;
        return true;
    }

    public boolean mouseDragged(float mouseX, float x, GuiLayout g) {
        if (!selecting) return false;
        move(indexAt(mouseX, x, g), true);
        return true;
    }

    public void release() {
        selecting = false;
    }

    private int indexAt(float mouseX, float x, GuiLayout g) {
        float target = mouseX - x - g.scaled(9.4f) - g.iconSm + offset;
        int next = value.length();
        float left = 0f;
        for (int i = 0; i < value.length(); i++) {
            float right = textWidth(value.substring(0, i + 1), g.settingValueSize);
            if (target < (left + right) * 0.5f) {
                next = i;
                break;
            }
            left = right;
        }
        return next;
    }

    public boolean keyPressed(int key, int modifiers) {
        if (!focused) return false;
        boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;

        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            int direction = key == GLFW.GLFW_KEY_LEFT ? -1 : 1;
            int next = control ? word(direction) : cursor + direction;
            if (!shift && !control && cursor != anchor) next = direction < 0 ? Math.min(cursor, anchor) : Math.max(cursor, anchor);
            move(next, shift);
            return true;
        }
        if (key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
            move(key == GLFW.GLFW_KEY_HOME ? 0 : value.length(), shift);
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
            if (cursor != anchor) erase(Math.min(cursor, anchor), Math.max(cursor, anchor));
            else if (key == GLFW.GLFW_KEY_BACKSPACE) erase(control ? word(-1) : Math.max(0, cursor - 1), cursor);
            else erase(cursor, control ? word(1) : Math.min(value.length(), cursor + 1));
            return true;
        }
        if (control && key == GLFW.GLFW_KEY_V) {
            String clipboard = MinecraftClient.getInstance().keyboard.getClipboard();
            if (clipboard != null && !clipboard.isEmpty()) {
                append(clipboard.replaceAll("[\\p{Cntrl}]", ""));
            }
            return true;
        }
        if (control && key == GLFW.GLFW_KEY_A) {
            selectAll();
            return true;
        }
        if (control && (key == GLFW.GLFW_KEY_C || key == GLFW.GLFW_KEY_X)) {
            if (cursor != anchor) {
                int start = Math.min(cursor, anchor), end = Math.max(cursor, anchor);
                MinecraftClient.getInstance().keyboard.setClipboard(value.substring(start, end));
                if (key == GLFW.GLFW_KEY_X) erase(start, end);
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            setFocused(false);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            setFocused(false);
            return true;
        }
        return false;
    }

    public boolean charTyped(char character) {
        if (!focused) return false;
        if (character < ' ' || character == 127) return false;
        append(String.valueOf(character));
        return true;
    }

    private void append(String text) {
        int start = Math.min(cursor, anchor), end = Math.max(cursor, anchor);
        int room = MAX_LENGTH - value.length() + end - start;
        if (room <= 0) return;
        String insert = text.length() > room ? text.substring(0, room) : text;
        value = value.substring(0, start) + insert + value.substring(end);
        move(start + insert.length(), false);
    }

    private void move(int next, boolean selecting) {
        cursor = Math.max(0, Math.min(value.length(), next));
        if (!selecting) anchor = cursor;
        caretOrigin = System.currentTimeMillis();
    }

    private void erase(int start, int end) {
        value = value.substring(0, start) + value.substring(end);
        move(start, false);
    }

    private int word(int direction) {
        int next = cursor;
        if (direction < 0) {
            while (next > 0 && Character.isWhitespace(value.charAt(next - 1))) next--;
            while (next > 0 && !Character.isWhitespace(value.charAt(next - 1))) next--;
        } else {
            while (next < value.length() && !Character.isWhitespace(value.charAt(next))) next++;
            while (next < value.length() && Character.isWhitespace(value.charAt(next))) next++;
        }
        return next;
    }

    private static float textWidth(String text, float size) {
        return Ui.FONT.getWidth(text, Ui.size(size));
    }
}
