package axelotol.screens.menu.account;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.session.Session;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.clickgui.impl.v2.SearchField;
import axelotol.screens.clickgui.impl.v2.Zones;
import axelotol.screens.menu.Backdrop;
import axelotol.screens.menu.Brand;
import axelotol.screens.menu.MenuMotion;
import axelotol.screens.menu.Notice;
import axelotol.util.lang.Lang;
import axelotol.util.session.SessionChanger;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;
import ru.vidtu.ias.IAS;
import ru.vidtu.ias.account.Account;
import ru.vidtu.ias.account.MicrosoftAccount;
import ru.vidtu.ias.account.OfflineAccount;
import ru.vidtu.ias.auth.LoginData;
import ru.vidtu.ias.auth.handlers.CreateHandler;
import ru.vidtu.ias.auth.handlers.LoginHandler;
import ru.vidtu.ias.auth.microsoft.MSAuthServer;
import ru.vidtu.ias.crypt.HardwareCrypt;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static ru.vidtu.ias.config.IASStorage.ACCOUNTS;

public final class AccountsScreen extends Screen {
    private static final String NICK = "[A-Za-z0-9_]{1,16}";
    private static final String[] STEPS = {"account.step.open", "account.step.browser", "account.step.profile"};
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.systemDefault());

    private final Screen parent;
    private final Meta meta = Meta.get();
    private final Comparator<Account> order = Comparator.comparing(account -> !meta.pinned(account.uuid()));
    private final Zones zones = new Zones();
    private final SearchField search = new SearchField();
    private final GuiLayout layout = GuiLayout.preview();
    private final MenuMotion motion = new MenuMotion();
    private final Spring height = new Spring(0f, 22f);
    private final Spring detail = new Spring(1f, 24f);
    private final Spring scroll = new Spring(0f, 24f);
    private final Spring tab = new Spring(0f, 22f);
    private final Spring modal = new Spring(0f, 22f);
    private final Spring toast = new Spring(0f, 18f);
    private final Spring stepper = new Spring(0f, 18f);
    private final List<Account> ms = new ArrayList<>(), offline = new ArrayList<>(), visible = new ArrayList<>();
    private float[] tops = new float[0], lefts = new float[0];
    private Filter filter = Filter.ALL;
    private Sheet sheet = Sheet.NONE;
    private Account target, pending;
    private Account initial;
    private boolean restore;
    private volatile int loginId;
    private UUID jump, clicked, popped, shown;
    private Nicks nicks;
    private SkinPreview preview;
    private String nick = "", secret = "", status = "", url, query = "";
    private int tone, selected, attempt, stages, cols = 1;
    private long frame, caret, said, wave, poppedAt, rolledAt;
    private float dt, x, y, w, h, listX, listY, listW, listH, rowH, aim, pointerX, pointerY, cardW;
    private String tip;
    private float tipX, tipY;
    private boolean live, follow, fresh, sheetClosing;
    private volatile boolean closed;
    private CompletableFuture<String> password;
    private MSAuthServer auth;

    public AccountsScreen(Screen parent) {
        super(Text.literal(Lang.t("account.title")));
        this.parent = parent;
    }

    AccountsScreen(Screen parent, Account account) {
        this(parent);
        initial = account;
        restore = true;
    }

    AccountsScreen(Screen parent, String name) {
        this(parent);
        say(String.format(Lang.t("account.restore.failed"), name), -1);
    }

    @Override
    protected void init() {
        for (Account account : ACCOUNTS) Profiles.load(account.skin(), account.name());
        if (initial != null) {
            Account account = initial;
            initial = null;
            jump = account.uuid();
            login(account);
        }
    }

    @Override
    public void onDisplayed() {
        closed = false;
        if (preview == null) preview = new SkinPreview();
        motion.open();
        frame = 0L;
        sheet = Sheet.NONE;
        sheetClosing = false;
        modal.snap(0f);
        target = null;
        nick = "";
        wave = System.currentTimeMillis();
        jump = client.getSession().getUuidOrNull();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float tickDelta) {
        long now = System.nanoTime();
        dt = frame == 0L ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        GuiLayout g = layout;
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        g.update(vw, vh);
        motion.update(dt, Ui.motion());
        pointerX = motion.x((float) Render2D.toFixedX(mouseX), vw * 0.5f);
        pointerY = motion.y((float) Render2D.toFixedY(mouseY), vh * 0.5f, g.s);
        modal.toward(sheet != Sheet.NONE && !sheetClosing);
        float k = Ui.motion() ? modal.update(dt * (sheetClosing ? 1.65f : 1f)) : modal.snap(modal.target()).get();
        if (sheetClosing && k < 0.005f) {
            sheet = Sheet.NONE;
            sheetClosing = false;
            target = null;
            nick = "";
            modal.snap(0f);
        }
        int a = motion.alpha(0f);
        search.update(dt);
        collect();
        tip = null;
        w = Math.min(g.scaled(584f), vw - 24f);
        float targetH = Math.min(g.scaled(338f), vh - 28f);
        if (height.get() == 0f || !Ui.motion()) height.snap(targetH);
        h = Math.min(vh - 28f, height.set(targetH).update(dt));
        x = Ui.snap((vw - w) * 0.5f);
        y = Ui.snap((vh - h) * 0.5f);
        UUID next = chosen() == null ? null : chosen().uuid();
        if (!java.util.Objects.equals(shown, next)) {
            shown = next;
            detail.snap(0f).set(1f);
        }
        float reveal = Ui.motion() ? detail.update(dt) : detail.snap(1f).get();
        Render2D.beginOverlay();
        try {
            Backdrop.get().renderScene(1f, (float) Render2D.toFixedX(mouseX), (float) Render2D.toFixedY(mouseY), dt);
            Render2D.pushTransform(0f, motion.shift() * g.s, vw * 0.5f, vh * 0.5f, motion.scale());
            try {
                zones.begin(0f, vh);
                live = sheet == Sheet.NONE && motion.ready();
                Backdrop.hudGlass(x, y, w, h, g.radiusWindow, a);
                float pad = g.scaled(14f), paneW = Math.min(g.scaled(206f), w * 0.39f);
                float paneX = x + w - pad - paneW;
                header(pad, motion.alpha(0.025f), g);
                float ty = y + g.scaled(48f), top = ty + g.scaled(48f), bottom = y + h - g.scaled(32f);
                listX = x + pad;
                listW = paneX - listX - g.scaled(24f);
                toolbar(pad, ty, motion.alpha(0.05f), g);
                listY = top;
                listH = bottom - top;
                list(motion.alpha(0.07f), g);
                int da = Math.round(motion.alpha(0.1f) * reveal);
                float dy = (1f - reveal) * g.scaled(6f);
                Ui.fill(paneX - g.scaled(8f), ty - g.scaled(4f), paneW + g.scaled(16f), h - g.scaled(56f), g.radiusCard, UiTheme.sink((int) (a * 0.16f)));
                detail(context, paneX, ty + dy, paneW, h - g.scaled(60f) - dy, da, g);
                a = motion.alpha(0.12f);
                float fy = y + h - g.scaled(28f), face = g.scaled(13f);
                Ui.divider(listX, fy - g.scaled(3f), listW, a);
                Ui.head(Profiles.activeFace(), listX, fy + g.scaled(5f), face, g.radiusControl, a);
                Ui.textClipRow(client.getSession().getUsername(), listX + face + g.scaled(6f), fy, g.scaled(23f),
                        listW - face - g.scaled(10f), g.metaSize, UiTheme.textFaint(a));
                if (k > 0.01f) Ui.fill(x, y, w, h, g.radiusWindow, UiTheme.shade((int) (a * 0.55f * k)));
                if (sheet != Sheet.NONE) {
                    zones.begin(0f, vh);
                    zones.add("outside", x, y, w, h);
                    live = !sheetClosing && motion.ready();
                    sheet(Math.round(a * k), k, g);
                }
                toast(a, g);
                if (tip != null) tooltip(a, g);
            } finally {
                Render2D.popTransform();
            }
        } finally {
            Render2D.endOverlay();
        }
        if (client.currentScreen == this) motion.finish();
    }

    private void collect() {
        UUID keep = chosen() == null ? null : chosen().uuid();
        ms.clear();
        offline.clear();
        visible.clear();
        String next = search.query();
        if (!next.equals(query)) {
            query = next;
            selected = 0;
            aim = 0f;
            keep = null;
            wave = System.currentTimeMillis();
        }
        for (Account account : ACCOUNTS) {
            if (!query.isEmpty() && !account.name().toLowerCase(Locale.ROOT).contains(query)) continue;
            (account instanceof MicrosoftAccount ? ms : offline).add(account);
        }
        ms.sort(order);
        offline.sort(order);
        if (filter != Filter.OFFLINE) visible.addAll(ms);
        if (filter != Filter.MICROSOFT) visible.addAll(offline);
        if (jump == null && keep != null) {
            for (int i = 0; i < visible.size(); i++) if (visible.get(i).uuid().equals(keep)) selected = i;
        }
        if (jump != null) {
            for (int i = 0; i < visible.size(); i++) {
                if (!visible.get(i).uuid().equals(jump)) continue;
                selected = i;
                follow = true;
            }
            jump = null;
        }
        selected = Math.clamp(selected, 0, Math.max(0, visible.size() - 1));
    }

    private void header(float pad, int a, GuiLayout g) {
        float hh = g.scaled(20f), top = y + pad;
        button("back", 0, Icon.BACK::draw, "", x + pad, top, hh, hh, Style.PLAIN, true, a, g);
        boolean compact = w < g.scaled(430f);
        String add = compact ? "" : Lang.t("account.add.offline"), ms = compact ? "" : "Microsoft";
        float msW = compact ? hh : width(ms, g), addW = compact ? hh : width(add, g), right = x + w - pad;
        float titleX = x + pad + hh + g.scaled(8f);
        Ui.titleClipRow(Lang.t("account.title"), titleX, top, hh, right - msW - addW - g.scaled(14f) - titleX,
                g.scaled(11f), UiTheme.text(a));
        button("microsoft", 0, AccountsScreen::logo, ms, right - msW, top, msW, hh, Style.PLAIN, !busy(), a, g);
        button("add", 0, AccountsScreen::plus, add, right - msW - g.scaled(5f) - addW, top, addW, hh, Style.PLAIN, true, a, g);
    }

    private void toolbar(float pad, float ty, int a, GuiLayout g) {
        float th = g.scaled(20f), sy = ty + g.scaled(25f);
        search.render(listX, ty, listW, th, live ? pointerX : -1f, pointerY, a, Lang.t("account.search"), g);
        if (live) zones.add("search", listX, ty, listW, th);
        float sx = listX, seg = listW / 3f, inset = g.scaled(2f);
        tab.set(filter.ordinal());
        float slot = Ui.motion() ? tab.update(dt) : tab.snap(tab.target()).get();
        float px = sx + inset + slot * seg, pw = seg - inset * 2f, ph = th - inset * 2f;
        Ui.fill(px, sy + inset, pw, ph, g.radiusControl, UiTheme.lift((int) (a * 0.07f)));
        Ui.hairline(px, sy + inset, pw, ph, g.radiusControl, UiTheme.lineSoft(a));
        for (Filter f : Filter.values()) {
            float fx = sx + f.ordinal() * seg;
            boolean on = f == filter, over = live && Ui.hit(pointerX, pointerY, fx, sy, seg, th);
            if (live) zones.add("filter", f.ordinal(), fx, sy, seg, th);
            int count = switch (f) {
                case ALL -> ms.size() + offline.size();
                case MICROSOFT -> ms.size();
                case OFFLINE -> offline.size();
            };
            String label = (f == Filter.MICROSOFT ? "Microsoft" : Lang.t(f.key)) + " " + count;
            Ui.textCenteredRow(Ui.clip(label, seg - g.scaled(6f), g.metaSize), fx, sy, seg, th, g.metaSize,
                    on ? UiTheme.text(a) : over ? UiTheme.textDim(a) : UiTheme.textFaint(a));
        }
    }

    private void list(int a, GuiLayout g) {
        float gap = g.scaled(4f), head = g.scaled(16f);
        rowH = g.scaled(42f);
        boolean sections = filter == Filter.ALL && !ms.isEmpty() && !offline.isEmpty();
        cols = 1;
        cardW = (listW - gap * (cols - 1)) / cols;
        if (tops.length != visible.size()) {
            tops = new float[visible.size()];
            lefts = new float[visible.size()];
        }
        float cursorY = 0f;
        int col = 0;
        for (int i = 0; i < visible.size(); i++) {
            if (i == 0 || sections && i == ms.size()) {
                if (col > 0) cursorY += rowH + gap;
                col = 0;
                if (sections) cursorY += head;
            }
            tops[i] = cursorY;
            lefts[i] = col * (cardW + gap);
            if (++col == cols) {
                col = 0;
                cursorY += rowH + gap;
            }
        }
        float content = Math.max(0f, col > 0 ? cursorY + rowH : cursorY - gap);
        if (follow) {
            ensure();
            follow = false;
        }
        aim = Math.clamp(aim, 0f, Math.max(0f, content - listH));
        scroll.set(aim);
        float offset = Ui.motion() ? scroll.update(dt) : scroll.snap(aim).get();
        if (visible.isEmpty()) {
            empty(a, g);
            return;
        }
        zones.clip(listY, listY + listH);
        Ui.clipStart(listX - g.scaled(2f), listY, listW + g.scaled(4f), listH);
        if (sections) {
            section(true, listY + tops[0] - head - offset, head, a, g);
            section(false, listY + tops[ms.size()] - head - offset, head, a, g);
        }
        float clock = (System.currentTimeMillis() - wave) / 1000f;
        for (int i = 0; i < visible.size(); i++) {
            float ry = listY + tops[i] - offset;
            if (ry + rowH < listY || ry > listY + listH) continue;
            float t = Ui.motion() ? Ease.outCubic(Ease.clamp01((clock - Math.min(0.3f, i * 0.035f)) / 0.28f)) : 1f;
            row(i, visible.get(i), ry + (1f - t) * g.scaled(7f), Math.round(a * t), g);
        }
        Ui.clipEnd();
        zones.clip(0f, Float.MAX_VALUE);
        Ui.scrollbar(listX + listW + g.scaled(3f), listY, listH, content, offset, g.scaled(1.5f), a);
    }

    private void section(boolean microsoft, float sy, float sh, int a, GuiLayout g) {
        float cx = listX + g.scaled(2f);
        if (microsoft) {
            Brand.microsoftLogoInRow(cx, sy, sh, g.scaled(5.5f), (int) (a * 0.8f));
            cx += g.scaled(9f);
        }
        String label = microsoft ? "Microsoft" : Lang.t("account.section.offline");
        Ui.caps(label, cx, sy, sh, g.microSize, UiTheme.textGhost(a));
        float line = cx + Ui.capsWidth(label, g.microSize) + g.scaled(6f);
        Ui.divider(line, sy + sh * 0.5f, listX + listW - line, a);
    }

    private void row(int i, Account account, float ry, int a, GuiLayout g) {
        if (a <= 2) return;
        boolean current = current(account), pinned = meta.pinned(account.uuid());
        float rx = listX, top = Math.max(ry, listY);
        boolean over = live && Ui.hit(pointerX, pointerY, rx, top, cardW, Math.min(ry + rowH, listY + listH) - top);
        float hover = zones.hover("row:" + account.uuid(), over, dt);
        if (live) zones.add("row", i, rx, ry, cardW, rowH);
        float chosen = zones.hover("selected:" + account.uuid(), i == selected, dt);
        Ui.row(rx, ry, cardW, rowH, g.radiusRow, a, hover, chosen);
        if (pending == account) shimmer(rx, ry, cardW, rowH, a);
        float face = g.scaled(26f), fx = rx + g.scaled(7f), fy = ry + (rowH - face) * 0.5f;
        Ui.head(Profiles.face(account.skin(), account.name()), fx, fy, face, g.radiusControl, a);
        float tx = fx + face + g.scaled(8f), room = rx + cardW - g.scaled(25f) - tx;
        Ui.titleClipRow(account.name(), tx, ry + g.scaled(8f), g.scaled(13f), room, g.scaled(8f), UiTheme.text(a));
        String hint = current ? Lang.t("account.active.badge") : account instanceof MicrosoftAccount ? "Microsoft" : Lang.t("account.offline");
        Ui.textClipRow(hint, tx, ry + g.scaled(23f), g.scaled(10f), room, g.metaSize, UiTheme.textFaint(a));
        float star = g.scaled(18f), sx = rx + cardW - star - g.scaled(3f), sy = ry + (rowH - star) * 0.5f;
        float reveal = zones.hover("star:" + account.uuid(), over || pinned, dt);
        if (reveal > 0.02f) {
            if (live) zones.add("pin", i, sx, sy, star, star);
            (pinned ? Icon.STAR_FILL : Icon.STAR).drawInBox(sx, sy, star, star, g.iconSm,
                    pinned ? UiTheme.text(a) : UiTheme.textFaint((int) (a * reveal)));
        }
    }

    private void shimmer(float rx, float ry, float rw, float rh, int a) {
        float band = rw * 0.35f, at = Ease.sweep(1100L, 0L) * (rw + band) - band;
        float left = Math.max(rx, rx + at), right = Math.min(rx + rw, rx + at + band);
        if (right <= left) return;
        int clear = UiTheme.lift(0), hot = UiTheme.lift((int) (a * 0.12f));
        float mid = rx + at + band * 0.5f;
        if (mid > left) Render2D.gradientRect(left, ry, Math.min(mid, right) - left, rh, clear, hot, hot, clear, 0f);
        if (right > mid) Render2D.gradientRect(Math.max(mid, left), ry, right - Math.max(mid, left), rh, hot, clear, clear, hot, 0f);
    }

    private void detail(DrawContext context, float dx, float dy, float dw, float dh, int a, GuiLayout g) {
        Account account = chosen();
        boolean licensed = account instanceof MicrosoftAccount;
        String name = account == null ? client.getSession().getUsername() : account.name();
        float p = g.scaled(8f), iw = dw - p * 2f;
        Ui.boldClipRow(name, dx + p, dy + g.scaled(4f), g.scaled(19f), iw, g.scaled(12f), UiTheme.text(a));
        Ui.textClipRow(Lang.t(account == null ? "account.skin.title" : licensed ? "account.type.microsoft" : "account.offline"),
                dx + p, dy + g.scaled(25f), g.scaled(10f), iw, g.metaSize, UiTheme.textFaint(a));
        float bh = g.scaled(26f), by = dy + dh - bh, sy = by - g.scaled(26f);
        int count = account == null ? 0 : meta.logins(account.uuid());
        long since = account == null ? 0L : meta.added(account.uuid());
        boolean roomy = dh >= g.scaled(246f);
        int extra = roomy ? (count > 0 ? 1 : 0) + (since > 0L ? 1 : 0) : 0;
        float infoY = sy - g.scaled(32f + extra * 14f), previewY = dy + g.scaled(40f);
        boolean editing = sheet == Sheet.NAME;
        preview.select(editing ? null : account == null ? client.getSession().getUuidOrNull() : account.skin(), editing ? nick : name);
        preview.render(context, dx + p, previewY, iw, Math.max(g.scaled(40f), infoY - previewY - g.scaled(6f)), pointerX, pointerY, a, g, dt);
        if (account == null) return;
        String uuid = account.uuid().toString();
        float ih = g.scaled(14f);
        info(Lang.t("account.info.id"), uuid.substring(0, 8) + "…" + uuid.substring(uuid.length() - 4), dx + p, infoY, iw, ih, a, g);
        action("uuid", Icon.COPY, dx + dw - p - g.scaled(12f), infoY + g.scaled(1f), g.scaled(12f), false, true, a, g);
        info(Lang.t("account.info.seen"), seen(account), dx + p, infoY + ih, iw, ih, a, g);
        float ny = infoY + ih * 2f;
        if (roomy && count > 0) {
            info(Lang.t("account.info.logins"), String.valueOf(count), dx + p, ny, iw, ih, a, g);
            ny += ih;
        }
        if (roomy && since > 0L) info(Lang.t("account.info.added"), DATE.format(Instant.ofEpochMilli(since)), dx + p, ny, iw, ih, a, g);
        boolean pinned = meta.pinned(account.uuid());
        float size = g.scaled(20f), gap = g.scaled(8f), total = (licensed ? 3f : 4f) * (size + gap) - gap;
        float ax = dx + (dw - total) * 0.5f;
        action("pin", pinned ? Icon.STAR_FILL : Icon.STAR, ax, sy, size, false, true, a, g);
        ax += size + gap;
        if (!licensed) {
            action("rename", Icon.EDIT, ax, sy, size, false, !busy(), a, g);
            ax += size + gap;
        }
        action("copy", Icon.COPY, ax, sy, size, false, true, a, g);
        action("delete", AccountsScreen::trash, ax + size + gap, sy, size, true, !busy(), a, g);
        boolean active = current(account) && !licensed, loading = pending == account;
        button("login", -1, active ? Icon.CHECK::draw : loading ? this::spinner : Icon.PLAY::draw,
                Lang.t(active ? "account.active.badge" : loading ? "account.signing" : current(account) ? "account.refresh" : "account.login"),
                dx + p, by, iw, bh, active ? Style.PLAIN : Style.PRIMARY, !active && !busy(), a, g);
    }

    private void info(String label, String value, float ix, float iy, float iw, float ih, int a, GuiLayout g) {
        Ui.caps(label, ix, iy, ih, g.microSize, UiTheme.textGhost(a));
        float vx = ix + Ui.capsWidth(label, g.microSize) + g.scaled(8f);
        Ui.textClipRow(value, vx, iy, ih, ix + iw - g.scaled(16f) - vx, g.metaSize, UiTheme.textDim(a));
    }

    private void empty(int a, GuiLayout g) {
        boolean none = ACCOUNTS.isEmpty();
        float cx = listX + listW * 0.5f, ty = listY + listH * 0.5f - g.scaled(22f);
        Ui.titleCentered(Lang.t(none ? "account.empty.title" : "account.none"), cx, ty, g.moduleNameSize, UiTheme.text(a));
        Ui.textCentered(Lang.t(none ? "account.empty" : "account.none.hint"), cx, ty + g.scaled(14f), g.metaSize, UiTheme.textFaint(a));
        float by = ty + g.scaled(34f), bh = g.scaled(20f);
        if (none) {
            String add = Lang.t("account.add.offline");
            float aw = width(add, g), mw = width("Microsoft", g), left = cx - (aw + mw + g.scaled(6f)) * 0.5f;
            button("add", 1, AccountsScreen::plus, add, left, by, aw, bh, Style.PLAIN, true, a, g);
            button("microsoft", 1, AccountsScreen::logo, "Microsoft", left + aw + g.scaled(6f), by, mw, bh, Style.PRIMARY, !busy(), a, g);
        } else {
            String reset = Lang.t("account.reset");
            float rw = width(reset, g);
            button("reset", 0, Icon.CLOSE::draw, reset, cx - rw * 0.5f, by, rw, bh, Style.PLAIN, true, a, g);
        }
    }

    private void toast(int a, GuiLayout g) {
        boolean on = !status.isEmpty() && (busy() || tone < 0 || System.currentTimeMillis() - said < 5000L);
        toast.toward(on);
        float k = Ui.motion() ? toast.update(dt) : toast.snap(toast.target()).get();
        if (k <= 0.01f || status.isEmpty()) return;
        int ta = (int) (a * k);
        float tw = Math.min(w, g.scaled(340f));
        float th = Notice.height(status, tw, g.metaSize, g.s);
        float tx = Ui.snap(x + (w - tw) * 0.5f), ty = Math.max(6f, y - th - g.scaled(8f)) + (1f - k) * g.scaled(5f);
        Ui.softShadow(tx, ty, tw, th, g.radiusCard, ta, 1.8f);
        Notice.draw(status, tone, busy(), tx, ty, tw, th, g.metaSize, g.s, ta);
        if (!busy()) {
            float size = g.scaled(14f), cx = tx + tw - size - g.scaled(3f);
            zones.add("dismiss", cx, ty + (th - size) * 0.5f, size, size);
            Icon.CLOSE.drawInBox(cx, ty, size, th, g.scaled(6f), UiTheme.icon(ta));
        }
    }

    private void sheet(int a, float k, GuiLayout g) {
        float sw = Math.min(g.scaled(sheet == Sheet.BROWSER ? 270f : 250f), w - g.scaled(30f));
        float sh = g.scaled(switch (sheet) {
            case DELETE -> 114f;
            case BROWSER -> 150f;
            default -> 108f;
        });
        float sx = Ui.snap(x + (w - sw) * 0.5f);
        float sy = Ui.snap(y + (h - sh) * 0.5f + (Ui.motion() ? (1f - k) * g.scaled(8f) : 0f));
        zones.add("card", sx, sy, sw, sh);
        Backdrop.hudGlass(sx, sy, sw, sh, g.radiusWindow, a);
        float p = g.scaled(11f), iw = sw - p * 2f, top = sy + p, tx = sx + p;
        String title = Lang.t(switch (sheet) {
            case NAME -> target == null ? "account.add" : "account.edit";
            case DELETE -> "account.delete.title";
            case PASSWORD -> "account.password";
            default -> "account.ms.title";
        });
        if (sheet == Sheet.BROWSER) {
            Brand.microsoftLogoInRow(tx, top, g.scaled(12f), g.scaled(8f), a);
            tx += g.scaled(13f);
        }
        Ui.titleRow(title, tx, top, g.scaled(12f), g.headSize, UiTheme.text(a));
        float fy = top + g.scaled(20f);
        switch (sheet) {
            case NAME -> nameField(sx + p, fy, iw, a, g);
            case PASSWORD -> secretField(sx + p, fy, iw, a, g);
            case DELETE -> victim(sx + p, fy, iw, a, g);
            default -> steps(sx + p, fy, iw, a, g);
        }
        float bh = g.scaled(19f), by = sy + sh - p - bh, gap = g.scaled(6f);
        if (sheet == Sheet.BROWSER) {
            float bw = (iw - gap * 2f) / 3f;
            button("cancel", 0, Icon.CLOSE::draw, Lang.t("account.cancel"), sx + p, by, bw, bh, Style.PLAIN, true, a, g);
            button("link", 0, Icon.COPY::draw, Lang.t("account.link"), sx + p + bw + gap, by, bw, bh, Style.PLAIN, url != null, a, g);
            button("reopen", 0, Icon.FULLSCREEN::draw, Lang.t("account.reopen"), sx + p + (bw + gap) * 2f, by, bw, bh, Style.PRIMARY, url != null, a, g);
            return;
        }
        float bw = (iw - gap) * 0.5f, bx = sx + p + bw + gap;
        button("cancel", 0, Icon.CLOSE::draw, Lang.t("account.cancel"), sx + p, by, bw, bh, Style.PLAIN, true, a, g);
        switch (sheet) {
            case NAME -> button("confirm", 0, Icon.CHECK::draw, Lang.t("editor.save"), bx, by, bw, bh, Style.PRIMARY, problem() == null, a, g);
            case PASSWORD -> button("confirm", 0, Icon.CHECK::draw, Lang.t("account.login"), bx, by, bw, bh, Style.PRIMARY, !secret.isEmpty(), a, g);
            default -> button("confirm", 0, Icon.CLOSE::draw, Lang.t("account.delete"), bx, by, bw, bh, Style.DANGER, true, a, g);
        }
    }

    private void nameField(float fx, float fy, float fw, int a, GuiLayout g) {
        String problem = problem();
        boolean wrong = problem != null && !nick.isEmpty();
        float fh = g.scaled(22f), die = fh - g.scaled(4f), dx = fx + fw - die - g.scaled(2f), dy = fy + g.scaled(2f);
        Ui.field(fx, fy, fw, fh, g.radiusControl, a, 1f, false);
        Ui.hairline(fx, fy, fw, fh, g.radiusControl, wrong ? UiTheme.bad((int) (a * 0.5f)) : UiTheme.accent((int) (a * 0.4f)));
        Icon.PERSON.drawInRow(fx + g.scaled(6f), fy, fh, g.iconSm, UiTheme.iconOn(a));
        float tx = fx + g.scaled(11f) + g.iconSm;
        float rolled = Ui.motion() ? Ease.outCubic(Ease.clamp01((System.currentTimeMillis() - rolledAt) / 280f)) : 1f;
        if (fresh && !nick.isEmpty()) {
            Ui.fill(tx - g.scaled(1.5f), fy + fh * 0.2f, Ui.textWidth(nick, g.settingValueSize) + g.scaled(3f), fh * 0.6f, g.scaled(2f),
                    UiTheme.accentWash((int) (a * rolled), 0.2f));
        }
        if (nick.isEmpty()) Ui.textRow(Lang.t("account.nick"), tx, fy, fh, g.settingValueSize, UiTheme.textGhost(a));
        else Ui.textRow(nick, tx, fy + (1f - rolled) * g.scaled(5f), fh, g.settingValueSize,
                UiTheme.mix(UiTheme.accentLift(a), UiTheme.text(a), rolled));
        if ((System.currentTimeMillis() - caret) / 520L % 2L == 0L) {
            Ui.caret(tx + Ui.textWidth(nick, g.settingValueSize) + g.scaled(0.8f), fy, fh, g.settingValueSize, a);
        }
        float hover = zones.hover("dice", Ui.hit(pointerX, pointerY, dx, dy, die, die), dt);
        zones.add("dice", dx, dy, die, die);
        Ui.fill(dx, dy, die, die, g.radiusControl, UiTheme.mix(UiTheme.raised(a), UiTheme.accent(a), 0.35f * bump(rolledAt, 0.35f)));
        Ui.hover(dx, dy, die, die, g.radiusControl, a, hover);
        float ds = g.iconSm * (1f + 0.25f * bump(rolledAt, 0.3f));
        dice(dx + (die - ds) * 0.5f, dy + (die - ds) * 0.5f, ds, UiTheme.mix(UiTheme.icon(a), UiTheme.iconOn(a), hover));
        float hy = fy + fh + g.scaled(4f), hh = g.scaled(10f);
        Ui.textClipRow(Lang.t(wrong ? problem : "account.random"), fx, hy, hh, fw, g.microSize,
                wrong ? UiTheme.bad(a) : UiTheme.textFaint(a));
    }

    private void secretField(float fx, float fy, float fw, int a, GuiLayout g) {
        float fh = g.scaled(22f), tx = fx + g.scaled(11f) + g.iconSm;
        Ui.field(fx, fy, fw, fh, g.radiusControl, a, 1f, false);
        Ui.hairline(fx, fy, fw, fh, g.radiusControl, UiTheme.accent((int) (a * 0.4f)));
        Icon.LOCK.drawInRow(fx + g.scaled(6f), fy, fh, g.iconSm, UiTheme.iconOn(a));
        String shown = Ui.clip("*".repeat(secret.length()), fw - g.scaled(24f), g.settingValueSize);
        Ui.textRow(shown, tx, fy, fh, g.settingValueSize, UiTheme.text(a));
        if ((System.currentTimeMillis() - caret) / 520L % 2L == 0L) {
            Ui.caret(tx + Ui.textWidth(shown, g.settingValueSize) + g.scaled(0.8f), fy, fh, g.settingValueSize, a);
        }
    }

    private void victim(float fx, float fy, float fw, int a, GuiLayout g) {
        float face = g.scaled(22f), ch = face + g.scaled(8f), tx = fx + face + g.scaled(12f);
        boolean licensed = target instanceof MicrosoftAccount;
        Ui.card(fx, fy, fw, ch, g.radiusCard, a);
        Ui.head(Profiles.face(target.skin(), target.name()), fx + g.scaled(4f), fy + g.scaled(4f), face, g.radiusControl, a);
        if (licensed) badge(fx + g.scaled(4f) + face - g.scaled(6f), fy + g.scaled(4f) + face - g.scaled(6f), g.scaled(8f), a, g);
        Ui.titleClipRow(target.name(), tx, fy, ch, fw - tx + fx - g.scaled(6f), g.moduleNameSize, UiTheme.text(a));
        Ui.textClipRow(Lang.t(licensed ? "account.delete.ms" : "account.delete.offline"), fx, fy + ch + g.scaled(4f),
                g.scaled(10f), fw, g.microSize, UiTheme.textFaint(a));
    }

    private void steps(float fx, float fy, float fw, int a, GuiLayout g) {
        int step = url == null ? 0 : stages == 0 ? 1 : 2;
        float rh = g.scaled(18f), dot = g.scaled(11f), pill = fy + stepper.set(step).update(dt) * rh;
        Ui.fill(fx - g.scaled(3f), pill, fw + g.scaled(6f), rh, g.radiusControl, UiTheme.accentWash(a, 0.08f));
        shimmer(fx - g.scaled(3f), pill, fw + g.scaled(6f), rh, (int) (a * 0.7f));
        for (int i = 0; i < STEPS.length; i++) {
            float ry = fy + i * rh, dy = ry + (rh - dot) * 0.5f;
            boolean done = i < step, now = i == step;
            if (done) {
                Ui.fill(fx, dy, dot, dot, dot * 0.5f, UiTheme.good((int) (a * 0.18f)));
                Icon.CHECK.drawInBox(fx, dy, dot, dot, dot * 0.62f, UiTheme.good(a));
            } else if (now) spinner(fx, dy, dot, UiTheme.accent(a));
            else Ui.dot(fx + dot * 0.5f, dy + dot * 0.5f, g.scaled(3f), UiTheme.textGhost(a));
            Ui.textClipRow(Lang.t(STEPS[i]), fx + dot + g.scaled(7f), ry, rh, fw - dot - g.scaled(7f), g.metaSize,
                    done ? UiTheme.textFaint(a) : now ? UiTheme.text(a) : UiTheme.textGhost(a));
        }
        String caption = step == 2 && !status.isEmpty() ? status : Lang.t("account.browser.hint");
        Ui.textClipRow(caption, fx, fy + rh * STEPS.length + g.scaled(4f), g.scaled(10f), fw, g.microSize, UiTheme.textFaint(a));
    }

    private void badge(float bx, float by, float size, int a, GuiLayout g) {
        Ui.fill(bx, by, size, size, size * 0.3f, UiTheme.bg(a));
        Brand.microsoftLogoInBox(bx, by, size, size, size * 0.62f, a);
    }

    private void button(String id, int arg, Mark mark, String label, float bx, float by, float bw, float bh,
                        Style style, boolean enabled, int a, GuiLayout g) {
        boolean over = live && enabled && Ui.hit(pointerX, pointerY, bx, by, bw, bh);
        if (live && enabled) zones.add(id, arg, bx, by, bw, bh);
        float hover = zones.hover(id + ':' + arg, over, dt);
        int fa = enabled ? a : a / 2;
        int fill = switch (style) {
            case PRIMARY -> UiTheme.alpha(UiTheme.mix(0xFFC7C7CF, 0xFFE0E0E6, hover), fa);
            case DANGER -> UiTheme.alpha(UiTheme.bad(255), (int) (fa * (0.18f + 0.10f * hover)));
            case PLAIN -> UiTheme.lift((int) (fa * (0.055f + 0.05f * hover)));
        };
        int border = switch (style) {
            case PRIMARY -> UiTheme.sheen((int) (fa * (0.48f + 0.28f * hover)));
            case DANGER -> UiTheme.bad((int) (fa * (0.48f + 0.28f * hover)));
            case PLAIN -> UiTheme.lineSoft((int) (fa * (0.70f + 0.30f * hover)));
        };
        Ui.fill(bx, by, bw, bh, g.radiusControl, fill);
        Ui.hairline(bx, by, bw, bh, g.radiusControl, border);
        float icon = id.equals("microsoft") ? g.scaled(9f) : g.iconSm, gap = g.scaled(4f);
        String text = label.isEmpty() ? "" : Ui.clip(label, bw - icon - gap - g.scaled(8f), g.metaSize);
        float total = text.isEmpty() ? icon : icon + gap + Ui.textWidth(text, g.metaSize), left = bx + (bw - total) * 0.5f;
        int ink = switch (style) {
            case PRIMARY -> UiTheme.alpha(0xFF17171A, fa);
            case DANGER -> UiTheme.bad(fa);
            case PLAIN -> UiTheme.mix(UiTheme.textDim(fa), UiTheme.text(fa), 0.4f + 0.6f * hover);
        };
        mark.draw(left, by + (bh - icon) * 0.5f, icon, ink);
        if (!text.isEmpty()) Ui.textRow(text, left + icon + gap, by, bh, g.metaSize, ink);
    }

    private void action(String id, Icon icon, float ax, float ay, float size, boolean danger, boolean enabled, int a, GuiLayout g) {
        action(id, icon::draw, ax, ay, size, danger, enabled, a, g);
    }

    private void action(String id, Mark mark, float ax, float ay, float size, boolean danger, boolean enabled, int a, GuiLayout g) {
        boolean over = live && enabled && Ui.hit(pointerX, pointerY, ax, ay, size, size);
        if (live && enabled) zones.add(id, -1, ax, ay, size, size);
        float hover = zones.hover(id, over, dt);
        Ui.hover(ax, ay, size, size, g.radiusControl, a, hover);
        int fa = enabled ? a : a / 2;
        float icon = g.iconSm * 0.9f;
        mark.draw(ax + (size - icon) * 0.5f, ay + (size - icon) * 0.5f, icon,
                UiTheme.mix(UiTheme.icon(fa), danger ? UiTheme.bad(fa) : UiTheme.iconOn(fa), hover));
        if (over) {
            tip = Lang.t(switch (id) {
                case "pin" -> meta.pinned(chosen().uuid()) ? "account.unpin" : "account.pin";
                case "rename" -> "account.edit";
                case "copy" -> "chat.copy.name";
                case "uuid" -> "account.info.id";
                case "delete" -> "account.delete";
                default -> "account.cancel";
            });
            tipX = ax + size * 0.5f;
            tipY = ay;
        }
    }

    private void tooltip(int a, GuiLayout g) {
        float tw = Ui.textWidth(tip, g.metaSize) + g.scaled(12f), th = g.scaled(16f);
        float tx = Math.clamp(tipX - tw * 0.5f, x + g.scaled(4f), x + w - tw - g.scaled(4f));
        float ty = tipY - th - g.scaled(5f);
        Backdrop.hudGlass(tx, ty, tw, th, g.radiusControl, a);
        Ui.textCenteredRow(tip, tx, ty, tw, th, g.metaSize, UiTheme.text(a));
    }

    private float width(String label, GuiLayout g) {
        return g.iconSm + g.scaled(4f) + Ui.textWidth(label, g.metaSize) + g.scaled(16f);
    }

    private static void logo(float x, float y, float size, int color) {
        Brand.microsoftLogo(x + size * 0.08f, y + size * 0.08f, size * 0.84f, color >>> 24);
    }

    private static void plus(float x, float y, float size, int color) {
        float t = Math.max(1f, size * 0.14f), c = size * 0.5f;
        Ui.fill(x + size * 0.15f, y + c - t * 0.5f, size * 0.7f, t, t * 0.5f, color);
        Ui.fill(x + c - t * 0.5f, y + size * 0.15f, t, size * 0.7f, t * 0.5f, color);
    }

    private static void trash(float x, float y, float size, int color) {
        float stroke = Math.max(0.55f, size * 0.1f);
        Ui.outline(x + size * 0.23f, y + size * 0.27f, size * 0.54f, size * 0.62f, size * 0.08f, stroke, color);
        Ui.outline(x + size * 0.38f, y + size * 0.08f, size * 0.24f, size * 0.17f, size * 0.05f, stroke, color);
        Ui.fill(x + size * 0.1f, y + size * 0.23f, size * 0.8f, stroke, stroke * 0.5f, color);
        Ui.fill(x + size * 0.4f, y + size * 0.42f, stroke, size * 0.3f, stroke * 0.5f, color);
        Ui.fill(x + size * 0.59f, y + size * 0.42f, stroke, size * 0.3f, stroke * 0.5f, color);
    }

    private static void dice(float x, float y, float size, int color) {
        Ui.outline(x + size * 0.06f, y + size * 0.06f, size * 0.88f, size * 0.88f, size * 0.22f, Math.max(0.8f, size * 0.1f), color);
        float d = size * 0.15f;
        Ui.dot(x + size * 0.32f, y + size * 0.32f, d, color);
        Ui.dot(x + size * 0.5f, y + size * 0.5f, d, color);
        Ui.dot(x + size * 0.68f, y + size * 0.68f, d, color);
    }

    private void spinner(float x, float y, float size, int color) {
        float spin = Ui.motion() ? (System.nanoTime() / 2_500_000L) % 360L : 0f;
        Icon.LOADER.drawSpinning(x + size * 0.5f, y + size * 0.5f, size, color, spin);
    }

    private static float bump(long at, float seconds) {
        float t = (System.currentTimeMillis() - at) / (seconds * 1000f);
        return t < 0f || t > 1f || !Ui.motion() ? 0f : (float) Math.sin(Math.PI * t) * (1f - t * 0.3f);
    }

    private String seen(Account account) {
        long used = meta.used(account.uuid());
        if (used == 0L) return Lang.t("account.ago.never");
        long minutes = (System.currentTimeMillis() - used) / 60_000L;
        if (minutes < 1L) return Lang.t("account.ago.now");
        if (minutes < 60L) return String.format(Lang.t("account.ago.min"), minutes);
        if (minutes < 1440L) return String.format(Lang.t("account.ago.hour"), minutes / 60L);
        return String.format(Lang.t("account.ago.day"), minutes / 1440L);
    }

    private boolean current(Account account) {
        return account.uuid().equals(client.getSession().getUuidOrNull())
                && (account instanceof MicrosoftAccount) == Profiles.licensed(client.getSession());
    }

    private boolean busy() {
        return pending != null || auth != null;
    }

    private void say(String text, int tone) {
        status = text;
        this.tone = tone;
        said = System.currentTimeMillis();
    }

    private void ensure() {
        if (selected >= tops.length) return;
        float top = tops[selected];
        if (top < aim) aim = top;
        if (top + rowH > aim + listH) aim = top + rowH - listH;
    }

    private String problem() {
        if (!nick.matches(NICK)) return "account.name";
        for (Account account : ACCOUNTS) if (account != target && account.name().equalsIgnoreCase(nick)) return "account.exists";
        return null;
    }

    private Account chosen() {
        return visible.isEmpty() ? null : visible.get(selected);
    }

    private void pick(Filter next) {
        if (filter == next) return;
        filter = next;
        visible.clear();
        selected = 0;
        aim = 0f;
        wave = System.currentTimeMillis();
    }

    private void openName(Account account) {
        if (account != null && (busy() || !(account instanceof OfflineAccount))) return;
        target = account;
        nick = account == null ? "" : account.name();
        caret = System.currentTimeMillis();
        openSheet(Sheet.NAME);
        if (account == null) roll();
    }

    private void openDelete(Account account) {
        if (busy()) return;
        target = account;
        openSheet(Sheet.DELETE);
    }

    private void closeSheet() {
        sheetClosing = true;
    }

    private void openSheet(Sheet next) {
        if (sheet != next || sheetClosing) modal.snap(0f);
        sheet = next;
        sheetClosing = false;
        search.setFocused(false);
    }

    private void roll() {
        try {
            if (nicks == null) nicks = new Nicks();
            nick = nicks.random(name -> ACCOUNTS.stream().anyMatch(account -> account != target && account.name().equalsIgnoreCase(name)));
        } catch (IllegalStateException e) {
            say(Lang.t("account.random.failed"), -1);
            return;
        }
        caret = rolledAt = System.currentTimeMillis();
        fresh = true;
    }

    private void type(String text) {
        if (fresh) nick = "";
        fresh = false;
        for (char chr : text.toCharArray()) {
            if (nick.length() < 16 && (chr < 128 && Character.isLetterOrDigit(chr) || chr == '_')) nick += chr;
        }
        caret = System.currentTimeMillis();
    }

    private void copy(String value, String message) {
        client.keyboard.setClipboard(value);
        say(Lang.t(message), 0);
    }

    private void pin(Account account) {
        meta.pin(account.uuid());
        jump = account.uuid();
        popped = account.uuid();
        poppedAt = System.currentTimeMillis();
    }

    private void confirm() {
        switch (sheet) {
            case NAME -> save();
            case DELETE -> {
                ACCOUNTS.remove(target);
                IAS.saveStorage();
                meta.forget(target.uuid());
                say(Lang.t("account.deleted"), 0);
                closeSheet();
            }
            case PASSWORD -> {
                if (secret.isEmpty()) return;
                password.complete(secret);
                password = null;
                secret = "";
                closeSheet();
            }
            default -> { }
        }
    }

    private void cancel() {
        if (sheet == Sheet.PASSWORD) {
            ++loginId;
            pending = null;
            restore = false;
            if (password != null) password.cancel(false);
            password = null;
            secret = "";
            say(Lang.t("account.cancelled"), 0);
        } else if (sheet == Sheet.BROWSER) {
            stopAuth();
            say(Lang.t("account.cancelled"), 0);
        }
        closeSheet();
    }

    private void save() {
        if (problem() != null) return;
        Account account = new OfflineAccount(nick, target == null ? null : target.skin());
        meta.add(account.uuid());
        if (target == null) ACCOUNTS.add(account);
        else {
            ACCOUNTS.set(ACCOUNTS.indexOf(target), account);
            if (meta.pinned(target.uuid())) {
                meta.pin(target.uuid());
                meta.pin(account.uuid());
            }
        }
        IAS.saveStorage();
        if (filter == Filter.MICROSOFT) pick(Filter.ALL);
        search.reset();
        jump = account.uuid();
        say(Lang.t("account.saved"), 1);
        closeSheet();
    }

    private void login(Account account) {
        if (busy() || !SessionChanger.available(client) || current(account) && !(account instanceof MicrosoftAccount)) return;
        int id = ++loginId;
        Session source = client.getSession();
        pending = account;
        say(Lang.t("account.signing"), 0);
        if (account instanceof OfflineAccount) {
            apply(new LoginData(account.name(), account.uuid(), "", false), id, source);
            return;
        }
        account.login(new LoginHandler() {
            public boolean cancelled() { return closed || loginId != id; }
            public void stage(String key, Object... args) {
                client.execute(() -> { if (!cancelled()) say(Text.translatable(key, args).getString(), 0); });
            }
            public CompletableFuture<String> password() {
                CompletableFuture<String> future = new CompletableFuture<>();
                client.execute(() -> {
                    if (cancelled()) future.cancel(false);
                    else {
                        password = future;
                        secret = "";
                        caret = System.currentTimeMillis();
                        openSheet(Sheet.PASSWORD);
                    }
                });
                return future;
            }
            public void success(LoginData data, boolean insecure) { client.execute(() -> apply(data, id, source)); }
            public void error(Throwable error) { client.execute(() -> { if (!cancelled()) fail(); }); }
        }, IAS::saveStorage);
    }

    private void apply(LoginData data, int id, Session source) {
        if (closed || id != loginId) return;
        if (client.getSession() != source || client.currentScreen != this) {
            fail();
            return;
        }
        Session next = new Session(data.name(), data.uuid(), data.token(), Optional.empty(), Optional.empty());
        SessionChanger.change(next, data.online(), () -> !closed && loginId == id)
                .whenComplete((result, error) -> client.execute(() -> {
                if (closed || loginId != id) return;
                if (error != null) {
                    fail();
                    return;
                }
                if (pending != null) {
                    meta.touch(data.uuid());
                }
                Accounts.remember(next);
                pending = null;
                say(Lang.t("account.active") + " · " + data.name(), 1);
                if (restore) close();
            }));
    }

    private void fail() {
        ++loginId;
        restore = false;
        pending = null;
        if (sheet == Sheet.PASSWORD) {
            password = null;
            secret = "";
            closeSheet();
        }
        say(Lang.t("account.failed"), -1);
    }

    private void microsoft() {
        if (busy()) return;
        int id = ++attempt;
        url = null;
        stages = 0;
        stepper.snap(0f);
        openSheet(Sheet.BROWSER);
        say(Lang.t("account.browser"), 0);
        auth = new MSAuthServer(Lang.t("account.saved"), HardwareCrypt.INSTANCE_V2, new CreateHandler() {
            public boolean cancelled() { return closed || attempt != id; }
            public void stage(String key, Object... args) {
                client.execute(() -> {
                    if (closed || attempt != id) return;
                    if (url != null) stages++;
                    say(Text.translatable(key, args).getString(), 0);
                });
            }
            public void error(Throwable error) { client.execute(() -> { if (attempt == id) authFailed(); }); }
            public void success(MicrosoftAccount account) {
                client.execute(() -> {
                    if (closed || attempt != id) return;
                    ACCOUNTS.removeIf(existing -> existing.uuid().equals(account.uuid()));
                    ACCOUNTS.add(account);
                    IAS.saveStorage();
                    meta.add(account.uuid());
                    stopAuth();
                    if (sheet == Sheet.BROWSER) closeSheet();
                    if (filter == Filter.OFFLINE) pick(Filter.ALL);
                    search.reset();
                    jump = account.uuid();
                    say(Lang.t("account.saved") + " · " + account.name(), 1);
                });
            }
        });
        MSAuthServer server = auth;
        CompletableFuture.runAsync(server, IAS.executor()).whenComplete((result, error) -> client.execute(() -> {
            if (closed || attempt != id) return;
            if (error != null) authFailed();
            else Util.getOperatingSystem().open(url = server.authUrl());
        }));
    }

    private void authFailed() {
        stopAuth();
        if (sheet == Sheet.BROWSER) closeSheet();
        say(Lang.t("account.failed"), -1);
    }

    private void stopAuth() {
        attempt++;
        if (auth != null) auth.close();
        auth = null;
        url = null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!motion.ready() || sheetClosing) return true;
        float mx = motion.x((float) Render2D.toFixedX(click.x()), Render2D.getFixedScaledWidth() * 0.5f);
        float my = motion.y((float) Render2D.toFixedY(click.y()), Render2D.getFixedScaledHeight() * 0.5f, layout.s);
        if (preview != null && (sheet == Sheet.NONE || sheet == Sheet.NAME)
                && preview.click(mx, my, click.button(), layout.s)) return true;
        if (click.button() != 0) return false;
        Zones.Zone zone = zones.at(mx, my);
        if (zone == null || !zone.id().equals("search")) search.setFocused(false);
        if (zone == null) return true;
        int i = zone.arg();
        Account chosen = chosen();
        switch (zone.id()) {
            case "search" -> search.mouseClicked(mx, my, 0, zone.x(), zone.y(), zone.w(), zone.h(), layout);
            case "back" -> close();
            case "dismiss" -> status = "";
            case "add" -> openName(null);
            case "microsoft" -> microsoft();
            case "filter" -> pick(Filter.values()[i]);
            case "reset" -> {
                search.reset();
                pick(Filter.ALL);
            }
            case "row" -> {
                Account account = visible.get(i);
                selected = i;
                if (doubled && account.uuid().equals(clicked)) login(account);
                clicked = account.uuid();
            }
            case "go" -> {
                selected = i;
                login(visible.get(i));
            }
            case "link" -> copy(url, "account.link.copied");
            case "pin" -> pin(i < 0 ? chosen : visible.get(i));
            case "login" -> login(chosen);
            case "copy" -> copy(chosen.name(), "account.copied");
            case "uuid" -> copy(chosen.uuid().toString(), "account.copied.id");
            case "rename" -> openName(chosen);
            case "delete" -> openDelete(chosen);
            case "outside" -> { if (sheet == Sheet.NAME || sheet == Sheet.DELETE) closeSheet(); }
            case "cancel" -> cancel();
            case "confirm" -> confirm();
            case "dice" -> roll();
            case "reopen" -> Util.getOperatingSystem().open(url);
            default -> { }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double deltaX, double deltaY) {
        if (!motion.ready() || sheetClosing) return true;
        float mul = Render2D.getScaleMultiplier() * motion.scale();
        if (preview != null && (sheet == Sheet.NONE || sheet == Sheet.NAME)
                && preview.drag((float) deltaX / mul, (float) deltaY / mul)) return true;
        if (sheet != Sheet.NONE) return true;
        return search.mouseDragged(motion.x((float) Render2D.toFixedX(click.x()), Render2D.getFixedScaledWidth() * 0.5f), listX, layout)
                || super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        search.release();
        if (preview != null) preview.release();
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (!motion.ready() || sheet != Sheet.NONE) return true;
        float px = motion.x((float) Render2D.toFixedX(mx), Render2D.getFixedScaledWidth() * 0.5f);
        float py = motion.y((float) Render2D.toFixedY(my), Render2D.getFixedScaledHeight() * 0.5f, layout.s);
        if (!Ui.hit(px, py, listX, listY, listW, listH)) return false;
        aim -= (float) vertical * layout.scaled(30f);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!motion.ready() || sheetClosing) return true;
        int key = input.key(), mods = input.modifiers();
        boolean ctrl = (mods & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (sheet != Sheet.NONE) {
            if (key == GLFW.GLFW_KEY_ESCAPE) cancel();
            else if (enter) confirm();
            else if (sheet == Sheet.NAME) {
                if (key == GLFW.GLFW_KEY_BACKSPACE && !nick.isEmpty()) {
                    nick = ctrl || fresh ? "" : nick.substring(0, nick.length() - 1);
                    fresh = false;
                } else if (key == GLFW.GLFW_KEY_TAB) roll();
                else if (ctrl && key == GLFW.GLFW_KEY_V) type(client.keyboard.getClipboard());
                caret = System.currentTimeMillis();
            } else if (sheet == Sheet.PASSWORD) {
                if (key == GLFW.GLFW_KEY_BACKSPACE && !secret.isEmpty()) secret = ctrl ? "" : secret.substring(0, secret.length() - 1);
                else if (ctrl && key == GLFW.GLFW_KEY_V) {
                    String clip = client.keyboard.getClipboard();
                    secret = clip.substring(0, Math.min(256, clip.length()));
                }
                caret = System.currentTimeMillis();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (search.isFocused()) search.setFocused(false);
            else if (!search.isEmpty()) search.reset();
            else close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN || !search.isFocused() && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
            if (!visible.isEmpty()) {
                int step = key == GLFW.GLFW_KEY_DOWN ? cols : key == GLFW.GLFW_KEY_UP ? -cols : key == GLFW.GLFW_KEY_RIGHT ? 1 : -1;
                selected = Math.clamp(selected + step, 0, visible.size() - 1);
                ensure();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            pick(Filter.values()[Math.floorMod(filter.ordinal() + ((mods & GLFW.GLFW_MOD_SHIFT) == 0 ? 1 : -1), 3)]);
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_F) {
            search.selectAll();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_N) {
            openName(null);
            return true;
        }
        Account account = chosen();
        if (account != null) {
            if (enter) {
                search.setFocused(false);
                login(account);
                return true;
            }
            if (!search.isFocused()) {
                if (key == GLFW.GLFW_KEY_DELETE) openDelete(account);
                else if (key == GLFW.GLFW_KEY_F2) openName(account);
                else if (ctrl && key == GLFW.GLFW_KEY_C) copy(account.name(), "account.copied");
                else if (ctrl && key == GLFW.GLFW_KEY_P) pin(account);
                else return super.keyPressed(input);
                return true;
            }
        }
        return search.keyPressed(key, mods) || super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!motion.ready() || sheetClosing) return true;
        int cp = input.codepoint();
        if (sheet == Sheet.NAME) type(Character.toString(cp));
        else if (sheet == Sheet.PASSWORD) {
            if (!Character.isISOControl(cp) && secret.length() < 256) secret += Character.toString(cp);
        } else if (sheet == Sheet.NONE) {
            if (!search.isFocused() && !Character.isWhitespace(cp)) search.setFocused(true);
            return search.charTyped((char) cp);
        }
        return true;
    }

    @Override
    public void close() {
        if (motion.closing()) return;
        stop();
        motion.leave(() -> client.setScreen(parent), true);
    }

    @Override
    public void removed() {
        stop();
        if (preview != null) preview.close();
        preview = null;
        frame = 0L;
    }

    private void stop() {
        closed = true;
        if (preview != null) preview.release();
        ++loginId;
        pending = null;
        secret = "";
        if (password != null) password.cancel(false);
        password = null;
        stopAuth();
        nicks = null;
    }

    private interface Mark {
        void draw(float x, float y, float size, int color);
    }

    private enum Style { PLAIN, PRIMARY, DANGER }

    private enum Sheet { NONE, NAME, DELETE, PASSWORD, BROWSER }

    private enum Filter {
        ALL("account.filter.all"), MICROSOFT(""), OFFLINE("account.filter.offline");
        final String key;

        Filter(String key) {
            this.key = key;
        }
    }
}
