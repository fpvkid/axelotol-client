package axelotol.screens.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.lang.LangFlag;
import axelotol.util.lang.Language;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class LangPickerScreen extends Screen {
    private static final Language[] CHOICES = {Language.RU, Language.UA, Language.EN, Language.PL};
    private static final String[] NATIVE = {"Русский", "Українська", "English", "Polski"};
    private static final String[] NAMES = {"Russian", "Ukrainian", "English", "Polish"};
    private static final String[] TITLE = {"Язык интерфейса", "Мова інтерфейсу", "Interface language", "Język interfejsu"};
    private static final String[] HINT = {"Можно изменить в настройках", "Можна змінити в налаштуваннях",
            "You can change it in settings", "Możesz go zmienić w ustawieniach"};
    private static final String[] CONFIRM = {"Продолжить", "Продовжити", "Continue", "Kontynuuj"};
    private static final String[] CANCEL = {"Назад", "Назад", "Back", "Wstecz"};
    private final Screen parent;
    private final MenuMotion motion = new MenuMotion();
    private final Spring press = new Spring(0f, 20f);
    private final Spring back = new Spring(0f, 20f);
    private final Spring caption = new Spring(1f, 26f);
    private final Spring[] hover = new Spring[4], chosen = new Spring[4];
    private long frame;
    private float unit, x, y, w, h, mx, my, rowY, rowH, btnY, btnX, btnW;
    private int selected, previous;

    public LangPickerScreen() {
        this(null);
    }

    public LangPickerScreen(Screen parent) {
        super(Text.literal("Language"));
        this.parent = parent;
        Language language = parent != null || ClientConfig.getInstance().isLanguageChosen() ? Language.active() : detect();
        selected = language.ordinal();
        for (int i = 0; i < 4; i++) {
            hover[i] = new Spring(0f, 20f);
            chosen[i] = new Spring(i == selected ? 1f : 0f, 22f);
        }
    }

    private static Language detect() {
        return switch (Locale.getDefault().getLanguage()) {
            case "uk" -> Language.UA;
            case "pl" -> Language.PL;
            case "ru" -> Language.RU;
            default -> Language.EN;
        };
    }

    @Override
    protected void init() {
        layout();
    }

    private float s(float value) {
        return value * unit;
    }

    private void layout() {
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        unit = Math.min(0.9f, Math.min((vw - 32f) / 280f, (vh - 32f) / 248f));
        w = s(280f);
        h = s(248f);
        x = Ui.snap((vw - w) * 0.5f);
        y = Ui.snap((vh - h) * 0.5f);
        rowY = y + s(62f);
        rowH = s(32f);
        btnY = y + h - s(40f);
        btnW = s(parent == null ? 248f : 154f);
        btnX = x + w - s(16f) - btnW;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = frame == 0L ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        layout();
        motion.update(dt, Ui.motion());
        mx = (float) Render2D.toFixedX(mouseX);
        my = (float) Render2D.toFixedY(mouseY);
        float px = motion.x(mx, x + w * 0.5f), py = motion.y(my, y + h * 0.5f, unit);
        int a = motion.alpha(0f);
        float text = Ui.motion() ? caption.update(dt) : caption.snap(1f).get();
        Render2D.beginOverlay();
        try {
            Backdrop.get().render(1f, mx, my, dt);
            Render2D.pushTransform(0f, motion.shift() * unit, x + w * 0.5f, y + h * 0.5f, motion.scale());
            try {
                Ui.softShadow(x, y, w, h, Ui.R_XL, a, 3f);
                Ui.glass(x, y, w, h, Ui.R_XL, a);
                Brand.mark(x + s(14f), y + s(10f), s(39.6f), a / 255f);
                if (text < 0.999f) captions(previous, Math.round(a * (1f - text)), -s(4f) * text);
                captions(selected, Math.round(a * text), s(4f) * (1f - text));
                Ui.divider(x + s(16f), y + s(52f), w - s(32f), a);
                for (int i = 0; i < 4; i++) {
                    a = motion.alpha(0.04f + i * 0.025f);
                    float rx = x + s(16f), ry = row(i), rw = w - s(32f);
                    hover[i].toward(motion.ready() && Ui.hit(px, py, rx, ry, rw, rowH));
                    chosen[i].toward(i == selected);
                    float over = Ui.motion() ? hover[i].update(dt) : hover[i].snap(hover[i].target()).get();
                    float on = Ui.motion() ? chosen[i].update(dt) : chosen[i].snap(chosen[i].target()).get();
                    Ui.fill(rx, ry, rw, rowH, s(6f), UiTheme.mix(UiTheme.inset(a), UiTheme.raisedHi(a), Math.max(on, over * 0.6f)));
                    Ui.fill(rx, ry, rw, rowH, s(6f), UiTheme.accentWash(a, on * 0.06f));
                    Ui.hairline(rx, ry, rw, rowH, s(6f), UiTheme.lineSoft(a));
                    LangFlag.draw(CHOICES[i], rx + s(10f), ry + s(7f), s(28f), s(18f), s(2f), a);
                    Ui.titleRow(NATIVE[i], rx + s(49f), ry + s(4f), s(12f), s(8.5f), UiTheme.text(a));
                    Ui.textRow(NAMES[i], rx + s(49f), ry + s(18f), s(9f), s(Ui.T_MICRO), UiTheme.textFaint(a));
                    float cx = rx + rw - s(21f), cy = ry + rowH * 0.5f;
                    if (on > 0.01f) {
                        Icon.CHECK.drawCentered(cx, cy, s(7f) * (0.7f + 0.3f * on), UiTheme.iconOn((int) (a * on)));
                    }
                }
                a = motion.alpha(0.15f);
                press.toward(motion.ready() && Ui.hit(px, py, btnX, btnY, btnW, s(24f)));
                float lift = Ui.motion() ? press.update(dt) : press.snap(press.target()).get();
                Btn.primary(btnX, btnY, btnW, s(24f), s(5f), a, lift);
                if (text < 0.999f) labels(previous, Math.round(a * (1f - text)));
                labels(selected, Math.round(a * text));
                if (parent != null) {
                    float bx = x + s(16f), bw = s(86f);
                    back.toward(motion.ready() && Ui.hit(px, py, bx, btnY, bw, s(24f)));
                    Btn.ghost(bx, btnY, bw, s(24f), s(5f), a, Ui.motion() ? back.update(dt) : back.snap(back.target()).get());
                    Ui.textCenteredRow(CANCEL[selected], bx, btnY, bw, s(24f), s(Ui.T), UiTheme.textDim(a));
                }
            } finally {
                Render2D.popTransform();
            }
        } finally {
            Render2D.endOverlay();
        }
        if (client.currentScreen == this) motion.finish();
    }

    private float row(int i) {
        return rowY + i * s(35f) + (Ui.motion() ? (1f - motion.part(0.04f + i * 0.025f)) * s(5f) : 0f);
    }

    private void captions(int index, int a, float dy) {
        Ui.boldRow(TITLE[index], x + s(48f), y + s(15f) + dy, s(14f), s(11f), UiTheme.text(a));
        Ui.textRow(HINT[index], x + s(48f), y + s(30f) + dy, s(10f), s(Ui.T_META), UiTheme.textFaint(a));
    }

    private void labels(int index, int a) {
        Ui.titleCenteredRow(CONFIRM[index], btnX, btnY, btnW, s(24f), s(Ui.T), UiTheme.onAccent(a));
    }

    private void select(int index) {
        if (selected == index) return;
        previous = selected;
        selected = index;
        caption.snap(0f).set(1f);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!motion.ready()) return true;
        if (click.button() != 0) return false;
        layout();
        float mx = motion.x((float) Render2D.toFixedX(click.x()), x + w * 0.5f);
        float my = motion.y((float) Render2D.toFixedY(click.y()), y + h * 0.5f, unit);
        for (int i = 0; i < 4; i++) {
            if (Ui.hit(mx, my, x + s(16f), row(i), w - s(32f), rowH)) {
                select(i);
                return true;
            }
        }
        if (Ui.hit(mx, my, btnX, btnY, btnW, s(24f))) confirm();
        else if (parent != null && Ui.hit(mx, my, x + s(16f), btnY, s(86f), s(24f))) close();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!motion.ready()) return true;
        int step = switch (input.key()) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_LEFT -> -1;
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_RIGHT -> 1;
            case GLFW.GLFW_KEY_TAB -> (input.modifiers() & GLFW.GLFW_MOD_SHIFT) == 0 ? 1 : -1;
            default -> 0;
        };
        if (step != 0) select(Math.floorMod(selected + step, 4));
        else if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER || input.key() == GLFW.GLFW_KEY_SPACE) confirm();
        else return super.keyPressed(input);
        return true;
    }

    private void confirm() {
        motion.leave(() -> {
            ClientConfig config = ClientConfig.getInstance();
            config.setLanguage(CHOICES[selected].label());
            config.setLanguageChosen(true);
            client.setScreen(parent != null ? parent : new TitleScreen());
        }, parent != null);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return parent != null;
    }

    @Override
    public void close() {
        if (parent != null) motion.leave(() -> client.setScreen(parent), true);
    }

    @Override
    public void onDisplayed() {
        motion.open();
        frame = 0L;
        press.snap(0f);
        back.snap(0f);
    }
}
