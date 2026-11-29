package axelotol.screens.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.string.KeyHelper;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

public class TutorialScreen extends Screen {
    private static final int PAGES = 7;
    private static final Icon[][] ICONS = {
            {Icon.SEARCH, Icon.PALETTE, Icon.DASHBOARD},
            {Icon.PLAY, Icon.SLIDERS, Icon.KEYBOARD},
            {Icon.DRAG, Icon.SLIDERS, Icon.SETTINGS},
            {Icon.SAVE, Icon.FOLDER, Icon.SETTINGS},
            {Icon.SHIELD, Icon.FOLDER, Icon.GROUPS},
            {Icon.EDIT, Icon.CODE, Icon.FOLDER},
            {Icon.KEYBOARD, Icon.CHAT, Icon.GROUPS}};
    private final Screen parent;
    private final Zones zones = new Zones();
    private final ClickGui preview = new ClickGui(true);
    private final MenuMotion motion = new MenuMotion();
    private final Spring swap = new Spring(1f, 18f);
    private boolean expanded, overview;
    private int page, tip;
    private long frame;
    private float scale = 1f, unit = 1f, x, y, w, h, mx, my;

    public TutorialScreen(Screen parent) {
        super(Text.of("Tutorial"));
        this.parent = parent;
    }

    @Override
    public void onDisplayed() {
        motion.open();
        frame = 0L;
    }

    private float s(float value) {
        return value * unit;
    }

    private float t(float value) {
        return value * Math.min(unit, 1.1f);
    }

    private Object[] args() {
        String prefix = ClientConfig.getInstance().getPrefix();
        return page == 0 ? new Object[]{KeyHelper.getKeyName(ClientConfig.getInstance().getGuiKey())}
                : page == 6 ? new Object[]{KeyHelper.getKeyName(ClientConfig.getInstance().getGuiKey()), prefix}
                : new Object[]{prefix, prefix};
    }

    private void layout() {
        scale = Render2D.getScaleMultiplier();
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        unit = Math.clamp(Math.min(vw / 600f, vh / 380f), 0.8f, 1.15f);
        w = Math.min(s(740f), vw - 24f);
        h = Math.min(s(420f), vh - 20f);
        x = Ui.snap((vw - w) * 0.5f);
        y = Ui.snap((vh - h) * 0.5f);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = frame == 0L ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        layout();
        motion.update(dt, Ui.motion());
        mx = motion.x(mouseX / scale, x + w * 0.5f);
        my = motion.y(mouseY / scale, y + h * 0.5f, unit);
        int a = motion.alpha(0f);
        float reveal = Ui.motion() ? Ease.clamp01(swap.set(1f).update(dt)) : swap.snap(1f).get();
        boolean own = !Render2D.isInOverlayMode();
        if (own) Render2D.beginOverlay();
        try {
            Backdrop.get().render(1f, mouseX / scale, mouseY / scale, dt);
            Render2D.pushTransform(0f, motion.shift() * unit, x + w * 0.5f, y + h * 0.5f, motion.scale());
            try {
                zones.begin(0f, Render2D.getFixedScaledHeight());
                float pad = s(16f);
                if (expanded) {
                    float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
                    Ui.titleRow(Lang.t("tut." + page + ".title"), 16f, 10f, 20f, t(12f), UiTheme.text(a));
                    action("collapse", Icon.CLOSE, null, vw - 36f, 8f, 24f, 24f, a, dt);
                    scene(context, 12f, 38f, vw - 24f, vh - s(109f), a, dt);
                    tips(18f, vh - s(64f), vw - 36f, a, reveal, dt);
                    return;
                }
                Ui.softShadow(x, y, w, h, Ui.R_XL, a, 2.8f);
                Ui.glass(x, y, w, h, Ui.R_XL, a);
                Ui.hairline(x, y, w, h, Ui.R_XL, UiTheme.lineSoft(a / 2));
                Ui.caps(Lang.t("tut.guide") + "  /  " + String.format("%02d", page + 1), x + pad, y + s(10f), s(10f), t(Ui.T_MICRO), UiTheme.textFaint(a));
                action("skip", null, Lang.t("tut.skip"), x + w - pad - s(68f), y + s(5f), s(68f), s(20f), a, dt);
                int ca = Math.round(motion.alpha(0.035f) * reveal);
                float rise = (1f - reveal) * s(6f);
                Ui.boldClipRow(Lang.t("tut." + page + ".title"), x + pad, y + s(26f) + rise, s(20f), w - pad * 2f, t(16f), UiTheme.text(ca));
                float by = y + s(49f) + rise;
                for (String line : Ui.wrap(Lang.t("tut." + page + ".body").formatted(args()), w - pad * 2f, t(Ui.T), 2)) {
                    Ui.textRow(line, x + pad, by, s(11f), t(Ui.T), UiTheme.textDim(ca));
                    by += s(11f);
                }
                float sceneY = y + s(76f), footY = y + h - pad - s(25f);
                float tipsY = footY - s(55f);
                scene(context, x + pad, sceneY, w - pad * 2f, tipsY - s(7f) - sceneY, motion.alpha(0.06f), dt);
                tips(x + pad, tipsY, w - pad * 2f, motion.alpha(0.1f), reveal, dt);
                footer(footY, pad, motion.alpha(0.13f), dt);
            } finally {
                Render2D.popTransform();
            }
        } finally {
            if (own) Render2D.endOverlay();
            if (client.currentScreen == this) motion.finish();
        }
    }

    private void scene(DrawContext context, float sx, float sy, float sw, float sh, int a, float dt) {
        Ui.inset(sx, sy, sw, sh, Ui.R_LG, a);
        Ui.hairline(sx, sy, sw, sh, Ui.R_LG, UiTheme.lineSoft(a / 2));
        Ui.caps(Lang.t("tut.preview") + "  ·  " + (tip + 1) + "/3", sx + s(10f), sy + s(5f), s(15f), t(Ui.T_MICRO), UiTheme.textFaint(a));
        float buttonW = Ui.textWidth(Lang.t(overview ? "tut.detail" : "tut.overview"), t(Ui.T_META)) + s(14f);
        action("overview", null, Lang.t(overview ? "tut.detail" : "tut.overview"), sx + sw - buttonW - s(30f), sy + s(3f), buttonW, s(20f), a, dt);
        action(expanded ? "collapse" : "expand", expanded ? Icon.CLOSE : Icon.FULLSCREEN, null,
                sx + sw - s(27f), sy + s(3f), s(21f), s(20f), a, dt);
        float inset = s(8f), top = sy + s(26f);
        Ui.clipStart(sx + inset, top, sw - inset * 2f, sh - s(33f));
        preview.renderPreview(context, page, tip, overview, sx + inset, top, sw - inset * 2f, sh - s(33f), a, dt);
        Ui.clipEnd();
    }

    private void tips(float tx, float ty, float tw, int a, float reveal, float dt) {
        float gap = s(5f), cw = (tw - gap * 2f) / 3f, ch = s(25f);
        for (int i = 0; i < 3; i++) {
            float cx = tx + i * (cw + gap);
            boolean selected = tip == i;
            float hover = zones.hover("tip:" + i, Ui.hit(mx, my, cx, ty, cw, ch), dt);
            zones.add("tip", i, cx, ty, cw, ch);
            Ui.fill(cx, ty, cw, ch, Ui.R, UiTheme.raised((int) (a * (selected ? 0.75f : 0.3f))));
            Ui.hover(cx, ty, cw, ch, Ui.R, a, hover * 0.3f);
            ICONS[page][i].drawInBox(cx + s(6f), ty, s(15f), ch, s(8f), selected ? UiTheme.iconOn(a) : UiTheme.icon(a));
            Ui.textClipRow(Lang.t("tut." + page + ".a" + i), cx + s(25f), ty, ch, cw - s(31f),
                    t(Ui.T), selected ? UiTheme.text(a) : UiTheme.textFaint(a));
        }
        float cy = ty + ch + s(6f);
        for (String line : Ui.wrap(Lang.t("tut." + page + "." + (tip + 1)).formatted(args()), tw - s(8f), t(Ui.T), 2)) {
            Ui.textRow(line, tx + s(4f), cy, s(11f), t(Ui.T), UiTheme.textDim(Math.round(a * reveal)));
            cy += s(11f);
        }
    }

    private void footer(float fy, float pad, int a, float dt) {
        if (page > 0) action("back", Icon.BACK, Lang.t("tut.back"), x + pad, fy, s(66f), s(25f), a, dt);
        float nextW = s(112f), nx = x + w - pad - nextW, nh = s(25f);
        boolean over = Ui.hit(mx, my, nx, fy, nextW, nh);
        float hover = zones.hover("next", over, dt);
        zones.add("next", nx, fy, nextW, nh);
        Btn.primary(nx, fy, nextW, nh, Ui.R_LG, a, hover * 0.5f);
        Ui.titleCenteredRow(Lang.t(page == PAGES - 1 ? "tut.start" : "tut.next"), nx, fy, nextW, nh, t(Ui.T), UiTheme.onAccent(a));
        float dw = s(15f), left = x + w * 0.5f - PAGES * dw * 0.5f;
        for (int i = 0; i < PAGES; i++) {
            float dx = left + i * dw;
            zones.add("page", i, dx, fy, dw, nh);
            float hoverPage = zones.hover("page:" + i, Ui.hit(mx, my, dx, fy, dw, nh), dt);
            Ui.fill(dx + s(4f), fy + s(10f), s(i == page ? 8f : 4f), s(4f), s(2f),
                    i == page ? UiTheme.textDim(a) : UiTheme.line((int) (a * (0.4f + hoverPage * 0.4f))));
        }
    }

    private void action(String id, Icon icon, String label, float ax, float ay, float aw, float ah, int a, float dt) {
        zones.add(id, ax, ay, aw, ah);
        float hover = zones.hover(id, Ui.hit(mx, my, ax, ay, aw, ah), dt);
        Ui.hover(ax, ay, aw, ah, Ui.R, a, hover * 0.4f);
        int color = UiTheme.mix(UiTheme.textFaint(a), UiTheme.text(a), hover);
        if (icon == null) Ui.textCenteredRow(label, ax, ay, aw, ah, t(Ui.T_META), color);
        else if (label == null) icon.drawInBox(ax, ay, aw, ah, s(8f), color);
        else {
            icon.drawInRow(ax + s(6f), ay, ah, s(8f), color);
            Ui.textRow(label, ax + s(19f), ay, ah, t(Ui.T), color);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!motion.ready()) return true;
        if (click.button() != 0) return false;
        Zones.Zone zone = zones.at(motion.x((float) (click.x() / scale), x + w * 0.5f),
                motion.y((float) (click.y() / scale), y + h * 0.5f, unit));
        if (zone == null) return false;
        switch (zone.id()) {
            case "expand" -> expanded = true;
            case "collapse" -> expanded = false;
            case "overview" -> overview = !overview;
            case "tip" -> {
                tip = zone.arg();
                overview = false;
                swap.snap(0.3f);
            }
            case "page" -> go(zone.arg());
            case "next" -> {
                if (page == PAGES - 1) finish();
                else go(page + 1);
            }
            case "back" -> go(page - 1);
            case "skip" -> finish();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!motion.ready()) return true;
        switch (input.key()) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (expanded) expanded = false;
                else finish();
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (page == PAGES - 1) finish();
                else go(page + 1);
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                go(page - 1);
                return true;
            }
            case GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3 -> {
                tip = input.key() - GLFW.GLFW_KEY_1;
                overview = false;
                swap.snap(0.3f);
                return true;
            }
            default -> { return super.keyPressed(input); }
        }
    }

    private void go(int target) {
        target = Math.clamp(target, 0, PAGES - 1);
        if (page == target) return;
        page = target;
        tip = 0;
        overview = false;
        swap.snap(0.3f);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private void finish() {
        motion.leave(() -> {
            ClientConfig.getInstance().setTutorialSeen(true);
            if (client != null) client.setScreen(parent != null ? parent : new TitleScreen());
        }, false);
    }

}
