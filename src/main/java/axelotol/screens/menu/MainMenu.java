package axelotol.screens.menu;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.PressableTextWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.sound.MusicSound;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import axelotol.screens.menu.account.AccountsScreen;
import axelotol.screens.menu.account.Profiles;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class MainMenu extends Screen {
    private static final int TEXT = 0xFFE8E8ED, MUTED = 0xFF9999A3, SILVER = 0xFFC7C7CF, INK = 0xFF17171A;
    private final TitleScreen source;
    private float stageY, stageH, contentX, contentW;
    private final List<Entry> cards = new ArrayList<>();
    private final List<Entry> quick = new ArrayList<>();
    private final List<Entry> dock = new ArrayList<>();
    private final List<Entry> order = new ArrayList<>();
    private final MenuMotion motion = new MenuMotion();
    private final Spring hello = new Spring(0f, 8f);
    private final Spring helloGo = new Spring(0f, 20f);
    private static boolean greeted;
    private boolean welcome;
    private Entry account;
    private boolean keyboard;
    private long frame;
    private float unit = 1f, scale = 1f, vw, vh, mx = -1f, my = -1f;
    private float stageX, stageW, profileX, profileY, profileW, profileH;
    private float serverY, serverH;
    private float boxY, boxH, serverX, serverW;
    private boolean wide;

    public MainMenu(TitleScreen source) {
        super(Text.empty());
        this.source = source;
        List<Entry> found = new ArrayList<>();
        for (var child : source.children()) {
            if (!(child instanceof ClickableWidget widget) || !widget.visible) continue;
            if (widget.getMessage().getString().equals("In-Game Account Switcher")) continue;
            if (widget.getMessage().getContent() instanceof TranslatableTextContent text
                    && (text.getKey().equals("ias") || text.getKey().startsWith("ias."))) continue;
            Kind kind = classify(widget);
            if (kind == Kind.LANGUAGE) {
                widget = ButtonWidget.builder(Text.literal(Lang.t("options.language")),
                        button -> client.setScreen(new LangPickerScreen(this))).dimensions(0, 0, 1, 1).build();
            }
            if (kind != null) found.add(new Entry(widget, kind));
        }
        found.sort(Comparator.comparingInt(entry -> entry.kind.ordinal()));
        for (Entry entry : found) (entry.kind == Kind.MULTIPLAYER || entry.kind == Kind.SINGLEPLAYER ? cards : dock).add(entry);
        if (dock.stream().noneMatch(entry -> entry.kind == Kind.LANGUAGE)) {
            Entry langEntry = new Entry(ButtonWidget.builder(Text.literal(Lang.t("options.language")),
                    button -> client.setScreen(new LangPickerScreen(this))).dimensions(0, 0, 1, 1).build(), Kind.LANGUAGE);
            dock.add(dock.size() > 1 ? dock.size() - 1 : dock.size(), langEntry);
        }
        order.addAll(cards);
        Entry multiplayer = cards.stream().filter(entry -> entry.kind == Kind.MULTIPLAYER).findFirst().orElse(null);
        if (multiplayer != null) {
            for (String address : List.of("mc.funtime.su", "mc.reallyworld.me", "mc.holyworld.me")) {
                ServerInfo server = new ServerInfo(address, address, ServerInfo.ServerType.OTHER);
                Entry entry = new Entry(ButtonWidget.builder(Text.literal(address), button -> ConnectScreen.connect(this, client,
                        ServerAddress.parse(server.address), server, false, null)).dimensions(0, 0, 1, 1).build(), Kind.QUICK);
                entry.widget.active = multiplayer.widget.active;
                entry.image = Identifier.of("axelotol", "textures/servers/" + address.split("\\.")[1] + ".png");
                quick.add(entry);
            }
        }
        order.addAll(quick);
        order.addAll(dock);
        if (FabricLoader.getInstance().isModLoaded("ias")) {
            account = new Entry(ButtonWidget.builder(Text.literal(Lang.t("account.title")),
                    button -> client.setScreen(new AccountsScreen(this))).dimensions(0, 0, 1, 1).build(), Kind.ACCOUNTS);
            order.add(account);
        }
    }

    private static Kind classify(ClickableWidget widget) {
        String key = widget.getMessage().getContent() instanceof TranslatableTextContent text ? text.getKey() : "";
        return switch (key) {
            case "menu.singleplayer", "menu.playdemo" -> Kind.SINGLEPLAYER;
            case "menu.multiplayer" -> Kind.MULTIPLAYER;
            case "menu.options" -> Kind.OPTIONS;
            case "options.language" -> Kind.LANGUAGE;
            case "menu.quit" -> Kind.QUIT;
            case "menu.online", "options.accessibility", "title.credits" -> null;
            default -> widget instanceof PressableTextWidget ? null : Kind.EXTRA;
        };
    }

    @Override
    protected void init() {
        clearChildren();
        for (Entry entry : order) addSelectableChild(entry.widget);
        resetInput();
        ClientConfig config = ClientConfig.getInstance();
        if (!greeted && (config.isFirstLaunchSession() || config.isReturnAfterWeekSession())) {
            greeted = welcome = true;
            hello.snap(0f).set(1f);
        }
        layout();
    }

    @Override
    public void onDisplayed() {
        motion.open();
        frame = 0L;
        resetInput();
    }

    @Override
    protected void refreshWidgetPositions() {
        layout();
    }

    private float s(float value) {
        return value * unit;
    }

    private float t(float size) {
        return size * unit;
    }

    private void layout() {
        scale = Render2D.getScaleMultiplier();
        vw = Render2D.getFixedScaledWidth();
        vh = Render2D.getFixedScaledHeight();
        wide = vw >= 460f && !quick.isEmpty() && cards.size() == 2;
        float body = 120f;
        for (Entry entry : cards) body += (entry.kind == Kind.MULTIPLAYER ? 50f : 40f) + 8f;
        if (!quick.isEmpty()) body += 28f + quick.size() * 32f;
        if (wide) body = 264f;
        float width = wide ? 480f : 304f;
        unit = Math.min(1f, Math.min((vw - 32f) / (width + 24f), (vh - 36f) / body));
        stageW = s(width);
        stageH = s(body);
        stageX = Ui.snap((vw - stageW) * 0.5f);
        stageY = Ui.snap((vh - stageH) * 0.5f);
        boxY = stageY + s(48f);
        boxH = stageH - s(48f);
        contentX = stageX + s(wide ? 16f : 12f);
        contentW = wide ? s(208f) : stageW - s(24f);
        float y = boxY + s(wide ? 16f : 12f);
        for (int i = 0; i < cards.size(); i++) {
            Entry entry = cards.get(i);
            float h = s(entry.kind == Kind.MULTIPLAYER ? (wide ? 78f : 50f) : (wide ? 62f : 40f));
            place(entry, contentX, y, contentW, h);
            y += h + s(8f);
            entry.slide = Ui.motion() ? (1f - motion.part(0.025f + i * 0.035f)) * s(5f) : 0f;
        }
        serverX = wide ? stageX + s(256f) : contentX;
        serverW = contentW;
        serverY = wide ? boxY + s(36f) : y + s(28f);
        serverH = quick.size() * s(wide ? 42f : 32f);
        for (int i = 0; i < quick.size(); i++) place(quick.get(i), serverX, serverY + i * s(wide ? 42f : 32f), serverW, s(wide ? 42f : 32f));
        profileX = stageX + s(12f);
        profileY = boxY + boxH - s(40f);
        profileH = s(36f);
        float tools = dock.size() * s(27f);
        profileW = Math.max(s(64f), stageW - s(32f) - tools);
        if (account != null) place(account, profileX, profileY, profileW, profileH);
        for (int i = 0; i < dock.size(); i++) place(dock.get(i), stageX + stageW - s(12f) - tools + i * s(27f), profileY + s(5f), s(24f), s(26f));
    }

    private void place(Entry entry, float x, float y, float w, float h) {
        entry.x = Ui.snap(x);
        entry.y = Ui.snap(y);
        entry.w = Ui.snap(w);
        entry.h = Ui.snap(h);
        entry.widget.visible = true;
        entry.widget.setDimensionsAndPosition(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)),
                Math.round(x * scale), Math.round(y * scale));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float tickDelta) {
        long now = System.nanoTime();
        float dt = frame == 0L ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        float hi = Ui.motion() ? hello.update(dt) : hello.snap(welcome ? 1f : 0f).get();
        motion.update(dt, Ui.motion());
        if (welcome || hi > 0.2f) motion.open();
        float in = motion.part(0f);
        layout();
        scale = Render2D.getScaleMultiplier();
        mx = (float) Render2D.toFixedX(mouseX);
        my = (float) Render2D.toFixedY(mouseY);
        float px = motion.x(mx, vw * 0.5f), py = motion.y(my, vh * 0.5f, unit);
        for (Entry entry : order) {
            boolean over = Ui.hit(px, py - entry.slide, entry.x, entry.y, entry.w, entry.h);
            entry.hover.toward(!welcome && motion.ready() && (over || focused(entry)));
            entry.lift = Ui.motion() ? entry.hover.update(dt) : entry.hover.snap(entry.hover.target()).get();
        }
        Render2D.beginOverlay();
        try {
            scene(dt);
            Render2D.pushTransform(0f, motion.shift() * unit, vw * 0.5f, vh * 0.5f, motion.scale());
            try {
                int a = alpha(in);
                float markSize = s(43.2f);
                float titleW = markSize + s(10f) + Ui.boldWidth("axelotol", t(20f));
                float titleX = stageX + (stageW - titleW) * 0.5f;
                Brand.mark(titleX, stageY - (markSize - s(26f)) * 0.5f, markSize, in);
                Ui.boldRow("axelotol", titleX + markSize + s(10f), stageY, s(26f), t(20f), tone(TEXT, a));
                Backdrop.hudGlass(stageX, boxY, stageW, boxH, s(Ui.R_XL), a);
                if (!quick.isEmpty()) {
                    Ui.titleRow(Lang.t("menu.quick"), serverX + s(4f), serverY - s(20f), s(12f), t(7f), tone(MUTED, motion.alpha(0.07f)));
                }
                profile(motion.part(0.12f));
                for (int i = 0; i < cards.size(); i++) {
                    Entry entry = cards.get(i);
                    float reveal = motion.part(0.025f + i * 0.035f);
                    Render2D.pushTransform(0f, entry.slide, 0f, 0f, 1f);
                    try {
                        card(entry, reveal);
                    } finally {
                        Render2D.popTransform();
                    }
                }
                for (int i = 0; i < quick.size(); i++) quick(quick.get(i), motion.part(0.08f + i * 0.025f));
                dock(motion.part(0.14f));
            } finally {
                Render2D.popTransform();
            }
            if (hi > 0.01f) welcome(hi, dt);
        } finally {
            Render2D.endOverlay();
        }
        if (client.currentScreen == this) motion.finish();
    }

    private static int alpha(float t) {
        return Math.round(255f * Ease.clamp01(t));
    }

    private static int tone(int color, int a) {
        return UiTheme.alpha(color, a);
    }

    private void scene(float dt) {
        Backdrop.get().renderScene(1f, mx, my, dt);
    }

    private void panel(float x, float y, float w, float h, int a) {
        Backdrop.hudGlass(x, y, w, h, s(Ui.R_LG), a);
    }

    private void profile(float t) {
        int a = alpha(t);
        if (a <= 2) return;
        float y = profileY;
        Ui.divider(stageX + s(12f), y - s(4f), stageW - s(24f), a);
        if (account != null) {
            hover(account, a, s(Ui.R_LG));
        }
        float face = s(20f), tx = profileX + face + s(10f);
        Ui.head(Profiles.activeFace(), profileX + s(3f), y + s(8f), face, s(3f), a);
        Ui.titleClipRow(client.getSession().getUsername(), tx, y + s(7f), s(12f), profileW - face - s(18f), t(7f), UiTheme.text(a));
        if (account != null) Ui.textClipRow(Lang.t("account.title"), tx, y + s(20f), s(9f), profileW - face - s(18f), t(Ui.T_META), UiTheme.textFaint(a));
    }

    private void card(Entry entry, float t) {
        int a = Math.round(alpha(t) * (entry.widget.active ? 1f : 0.45f));
        if (a <= 2) return;
        boolean primary = entry.kind == Kind.MULTIPLAYER;
        float r = s(Ui.R_LG);
        float lift = Ease.clamp01(entry.lift);
        if (primary) {
            Ui.gradientV(entry.x, entry.y, entry.w, entry.h, r, tone(0xFFD5D5DD, a), tone(SILVER, a));
        } else {
            Ui.fill(entry.x, entry.y, entry.w, entry.h, r, UiTheme.lift((int) (a * 0.035f)));
            Ui.hairline(entry.x, entry.y, entry.w, entry.h, r, UiTheme.lineSoft(a));
        }
        hover(entry, a, r);
        int fg = primary ? tone(INK, a) : UiTheme.text(a), dim = primary ? tone(0xFF55555E, a) : UiTheme.textFaint(a);
        if (wide && primary) {
            entry.kind.icon.draw(entry.x + s(14f), entry.y + s(12f), s(18f), fg);
            Icon.CHEVRON_RIGHT.drawInRow(entry.x + entry.w - s(24f), entry.y + s(12f), s(20f), s(9f), fg);
            Ui.titleClipRow(entry.label(), entry.x + s(14f), entry.y + s(39f), s(15f), entry.w - s(28f), t(10.5f), fg);
            Ui.textClipRow(Lang.t(entry.kind.hint), entry.x + s(14f), entry.y + s(58f), s(10f), entry.w - s(28f), t(Ui.T_SM), dim);
            if (!entry.widget.active && entry.lift > 0.7f) tooltip(entry, alpha(t), false);
            return;
        }
        int iconCol = fg;
        entry.kind.icon.drawInRow(entry.x + s(16f), entry.y, entry.h, s(primary ? 17f : 14f), iconCol);
        float tx = entry.x + s(46f), room = entry.w - s(77f);
        float top = entry.y + (entry.h - s(27f)) * 0.5f;
        Ui.titleClipRow(entry.label(), tx, top, s(15f), room, t(primary ? 10.5f : 9f), fg);
        Ui.textClipRow(Lang.t(entry.kind.hint), tx, top + s(17f), s(10f), room, t(Ui.T_SM), dim);
        Icon.CHEVRON_RIGHT.drawInRow(entry.x + entry.w - s(24f), entry.y, entry.h, s(9f), primary ? iconCol : UiTheme.textFaint((int) (a * (0.55f + 0.45f * lift))));
        if (!entry.widget.active && entry.lift > 0.7f) tooltip(entry, alpha(t), false);
    }

    private void quick(Entry entry, float t) {
        int a = Math.round(alpha(t) * (entry.widget.active ? 1f : 0.45f));
        if (a <= 2) return;
        hover(entry, a, s(Ui.R));
        String address = entry.widget.getMessage().getString();
        String name = address.contains("funtime") ? "FunTime" : address.contains("reallyworld") ? "ReallyWorld" : "HolyWorld";
        float cy = entry.y + (entry.h - s(26f)) * 0.5f;
        Render2D.textureSmooth(entry.image, entry.x + s(5f), entry.y + (entry.h - s(20f)) * 0.5f, s(20f), s(20f), a << 24 | 0xFFFFFF, s(3f));
        float tx = entry.x + s(39f), room = entry.w - s(66f);
        Ui.titleClipRow(name, tx, cy + s(2f), s(12f), room, t(7f), UiTheme.text(a));
        Ui.textClipRow(address, tx, cy + s(15f), s(9f), room, t(Ui.T_META), UiTheme.textFaint(a));
        Icon.CHEVRON_RIGHT.drawInRow(entry.x + entry.w - s(20f), entry.y, entry.h, s(8f), tone(MUTED, (int) (a * (0.45f + 0.55f * entry.lift))));
        if (!entry.widget.active && entry.lift > 0.7f) tooltip(entry, alpha(t), false);
    }

    private void hover(Entry entry, int a, float r) {
        float lift = Ease.clamp01(entry.lift);
        Ui.fill(entry.x, entry.y, entry.w, entry.h, r, tone(0xFFFFFFFF, (int) (a * 0.06f * lift)));
        if (focused(entry)) ring(entry.x, entry.y, entry.w, entry.h, r, a);
    }

    private void dock(float t) {
        int a = alpha(t);
        if (a <= 2) return;
        for (Entry entry : dock) {
            int ea = Math.round(a * (entry.widget.active ? 1f : 0.42f));
            hover(entry, ea, s(Ui.R));
            entry.kind.icon.drawInBox(entry.x, entry.y, entry.w, entry.h, s(10f), entry.kind == Kind.QUIT && entry.lift > 0.5f ? UiTheme.bad(ea) : UiTheme.text(ea));
            if (entry.lift > 0.7f) tooltip(entry, ea, false);
        }
    }

    private void tooltip(Entry entry, int alpha, boolean below) {
        String label = entry.widget.active ? entry.label() : Lang.t("menu.unavailable");
        float size = t(Ui.T_SM), h = s(15f), w = Ui.textWidth(label, size) + s(12f);
        float x = Ui.snap(Math.clamp(entry.x + entry.w * 0.5f - w * 0.5f, s(6f), vw - w - s(6f)));
        float slide = (1f - entry.lift) * s(3f);
        float y = Ui.snap(below ? entry.y + entry.h + s(7f) - slide : entry.y - h - s(7f) + slide);
        int a = (int) (alpha * entry.lift);
        panel(x, y, w, h, a);
        Ui.textCenteredRow(label, x, y, w, h, size, tone(TEXT, a));
    }

    private void welcome(float t, float dt) {
        boolean back = !ClientConfig.getInstance().isFirstLaunchSession();
        int a = alpha(t);
        float cx = vw * 0.5f, face = s(44f), lift = Ui.motion() ? (1f - Ease.outCubic(t)) * s(14f) : 0f;
        float top = vh * 0.5f - s(70f) + lift;
        String name = client.getSession().getUsername();
        float head = Ease.ramp(t, 0f, 0.7f), hs = face * (0.85f + 0.15f * Ease.outCubic(head));
        Ui.softShadow(cx - hs * 0.5f, top + (face - hs) * 0.5f, hs, hs, Ui.R_XL, (int) (a * head), 2.4f);
        Ui.head(Profiles.activeFace(), cx - hs * 0.5f, top + (face - hs) * 0.5f, hs, Ui.R_XL, (int) (a * head));
        float ty = top + face + s(14f);
        int ca = alpha(Ease.ramp(t, 0.2f, 0.8f)), ta = alpha(Ease.ramp(t, 0.3f, 0.9f)), ba = alpha(Ease.ramp(t, 0.45f, 1f));
        String caps = Lang.t(back ? "menu.greet.return" : "menu.greet.first");
        Ui.caps(caps, cx - Ui.capsWidth(caps, t(Ui.T_MICRO)) * 0.5f, ty, s(10f), t(Ui.T_MICRO), UiTheme.accentLift(ca));
        Ui.boldCenteredRow(String.format(Lang.t(back ? "menu.welcome.back" : "menu.welcome.first"), name), 0f, ty + s(12f), vw, s(20f), t(16f), UiTheme.text(ta));
        Ui.textCenteredRow(Lang.t(back ? "menu.welcome.back.text" : "menu.welcome.first.text"), 0f, ty + s(34f), vw, s(10f), t(Ui.T_META), UiTheme.textFaint(ta));
        String label = Lang.t("menu.welcome.go");
        float bw = Ui.titleWidth(label, t(Ui.T)) + s(40f), bh = s(26f), bx = cx - bw * 0.5f, by = ty + s(56f) + (1f - ba / 255f) * s(6f);
        float go = helloGo.toward(Ui.hit(mx, my, bx, by, bw, bh)).update(dt);
        Ui.softShadow(bx, by, bw, bh, Ui.R, (int) (ba * (0.5f + 0.4f * go)), 2f);
        Btn.primary(bx, by, bw, bh, Ui.R, ba, go);
        float lw = Ui.titleWidth(label, t(Ui.T)), left = cx - (lw + s(12f)) * 0.5f;
        Ui.titleRow(label, left, by, bh, t(Ui.T), UiTheme.onAccent(ba));
        Icon.CHEVRON_RIGHT.drawInRow(left + lw + s(5f), by, bh, s(7f), UiTheme.onAccent(ba));
    }

    private void dismiss() {
        welcome = false;
        hello.set(0f);
    }

    private void ring(float x, float y, float w, float h, float r, int a) {
        Ui.outline(x - s(1.5f), y - s(1.5f), w + s(3f), h + s(3f), r + s(1.5f), 1f, tone(SILVER, (int) (a * 0.7f)));
    }

    private boolean focused(Entry entry) {
        return keyboard && entry.widget.isFocused();
    }

    private void resetInput() {
        keyboard = false;
        setFocused(null);
        setDragging(false);
        for (Entry entry : order) {
            entry.widget.setFocused(false);
            entry.hover.snap(0f);
            entry.lift = 0f;
        }
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        keyboard = false;
        setFocused(null);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public void removed() {
        resetInput();
        frame = 0L;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (welcome) {
            float cx = vw * 0.5f, top = vh * 0.5f - s(70f);
            float bw = Ui.titleWidth(Lang.t("menu.welcome.go"), t(Ui.T)) + s(40f);
            float by = top + s(44f) + s(14f) + s(56f);
            if (click.button() == 0 && Ui.hit((float) Render2D.toFixedX(click.x()), (float) Render2D.toFixedY(click.y()), cx - bw * 0.5f, by, bw, s(26f))) dismiss();
            return true;
        }
        if (!motion.ready()) return true;
        layout();
        keyboard = false;
        float px = motion.x((float) Render2D.toFixedX(click.x()), vw * 0.5f);
        float py = motion.y((float) Render2D.toFixedY(click.y()), vh * 0.5f, unit);
        if (click.button() == 0) {
            for (Entry entry : order) {
                if (entry.widget.active && Ui.hit(px, py - entry.slide, entry.x, entry.y, entry.w, entry.h)) {
                    activate(entry, doubled);
                    break;
                }
            }
        }
        setFocused(null);
        setDragging(false);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (welcome) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) dismiss();
            return true;
        }
        if (!motion.ready()) return true;
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            for (Entry entry : order) if (focused(entry) && entry.widget.active) activate(entry, false);
            return true;
        }
        int step = switch (key) {
            case GLFW.GLFW_KEY_TAB -> (input.modifiers() & GLFW.GLFW_MOD_SHIFT) == 0 ? 1 : -1;
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN -> 1;
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_UP -> -1;
            default -> 0;
        };
        if (step == 0 || order.isEmpty()) return super.keyPressed(input);
        int current = step > 0 ? -1 : 0;
        for (int i = 0; i < order.size(); i++) if (order.get(i).widget == getFocused()) current = i;
        return focus(order, current + step, step);
    }

    private void activate(Entry entry, boolean doubled) {
        entry.widget.playDownSound(client.getSoundManager());
        motion.leave(() -> {
            entry.widget.onClick(new Click((entry.x + entry.w * 0.5f) * scale,
                    (entry.y + entry.h * 0.5f) * scale, new MouseInput(0, 0)), doubled);
            if (client.currentScreen == this && entry.kind != Kind.QUIT) motion.open();
        }, false);
    }

    private boolean focus(List<Entry> list, int start, int step) {
        for (int i = 0; i < list.size(); i++) {
            Entry entry = list.get(Math.floorMod(start + i * step, list.size()));
            if (!entry.widget.active) continue;
            keyboard = true;
            setInitialFocus(entry.widget);
            return true;
        }
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public MusicSound getMusic() {
        return null;
    }

    private enum Kind {
        MULTIPLAYER(Icon.GROUPS, "menu.multiplayer", "menu.multiplayer.hint"),
        SINGLEPLAYER(Icon.PERSON, "menu.singleplayer", "menu.singleplayer.hint"),
        EXTRA(Icon.EXTENSION, "", ""),
        OPTIONS(Icon.SETTINGS, "menu.options", ""), LANGUAGE(Icon.LANGUAGE, "options.language", ""),
        QUIT(Icon.POWER, "menu.quit", ""),
        QUICK(Icon.PLAY, "menu.quick", ""), ACCOUNTS(Icon.PERSON, "account.title", "");
        final Icon icon;
        final String key, hint;

        Kind(Icon icon, String key, String hint) {
            this.icon = icon;
            this.key = key;
            this.hint = hint;
        }
    }

    private static final class Entry {
        final ClickableWidget widget;
        final Kind kind;
        final Spring hover = new Spring(0f, 24f);
        Identifier image;
        float lift, x, y, w, h, slide;

        Entry(ClickableWidget widget, Kind kind) {
            this.widget = widget;
            this.kind = kind;
        }

        String label() {
            return kind == Kind.EXTRA ? widget.getMessage().getString() : Lang.t(kind.key);
        }
    }
}
