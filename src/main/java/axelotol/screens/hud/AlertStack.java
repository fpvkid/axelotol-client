package axelotol.screens.hud;

import axelotol.util.render.icon.Icon;
import axelotol.util.animations.Easings;
import axelotol.util.animations.FadeAnimation;
import axelotol.util.lang.LangDict;
import axelotol.util.lang.Language;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import axelotol.util.desktop.AppMessage;
import axelotol.util.render.font.Fonts;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class AlertStack {

    public static final float HEIGHT = 14f;

    private static final float PAD = 6f;
    private static final float MAX_WIDTH = 244f;
    private static final float ICON = 6f;
    private static final float TEXT = 6f;
    private static final long FADE_MS = 180L;

    public enum Kind {
        OK, WARN, BAD, INFO, HINT;

        int tone(int alpha) {
            return switch (this) {
                case OK -> UiTheme.good(alpha);
                case WARN -> UiTheme.warn(alpha);
                case BAD -> UiTheme.bad(alpha);
                default -> UiTheme.accent(alpha);
            };
        }

        Icon glyph() {
            return switch (this) {
                case OK -> Icon.CHECK;
                case WARN -> Icon.WARNING;
                case BAD -> Icon.CLOSE;
                default -> Icon.INFO;
            };
        }
    }

    public enum Role {
        TEXT, DIM, TONE;

        int of(int alpha, int tone) {
            return switch (this) {
                case DIM -> UiTheme.textFaint(alpha);
                case TONE -> tone;
                default -> UiTheme.text(alpha);
            };
        }
    }

    private final float gap;
    private final int limit;
    private final boolean upwards;
    private final long defaultHold;
    private final Runnable onPush;

    private final List<Alert> queue = new ArrayList<>();
    private Alert hint;
    private long lastFrame;

    private float hitX;
    private float hitY;
    private float hitW;
    private float hitH;

    public AlertStack(float gap, int limit, boolean upwards, long defaultHold, Runnable onPush) {
        this.gap = gap;
        this.limit = limit;
        this.upwards = upwards;
        this.defaultHold = defaultHold;
        this.onPush = onPush;
    }

    public Alert make(Kind kind) {
        return new Alert(kind, defaultHold);
    }

    public void push(Alert alert) {
        queue.add(alert);
        alert.enter(System.currentTimeMillis());
        if (onPush != null) onPush.run();
        while (queue.size() > limit) queue.remove(0).exit();
    }

    public void push(String id, Alert alert) {
        alert.id = id;
        for (Alert current : queue) {
            if (id.equals(current.id) && !current.exiting && current.same(alert)) return;
        }
        drop(id);
        push(alert);
    }

    public void drop(String id) {
        queue.removeIf(existing -> id.equals(existing.id));
    }

    public void limitMessages(int count) {
        int left = count;
        for (int i = queue.size() - 1; i >= 0; i--) {
            if (queue.get(i).message != null && left-- <= 0) queue.remove(i);
        }
    }

    public void hint(Alert alert) {
        if (hint != null && !hint.dead) {
            if (hint.exiting) hint.enter(System.currentTimeMillis());
            return;
        }
        hint = alert;
        hint.pinned = true;
        hint.enter(System.currentTimeMillis());
    }

    public void dismissHint() {
        if (hint != null && !hint.dead) hint.exit();
    }

    public void clear() {
        queue.clear();
        hint = null;
        lastFrame = 0L;
        hitW = hitH = 0f;
    }

    public float hitX() {
        return hitX;
    }

    public float hitY() {
        return hitY;
    }

    public float hitW() {
        return hitW;
    }

    public float hitH() {
        return hitH;
    }

    public void render(float anchorX, float anchorY) {
        long now = System.currentTimeMillis();
        float delta = lastFrame == 0L ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float maxWidth = Math.max(32f, Math.min(MAX_WIDTH, Render2D.getFixedScaledWidth() - PAD * 4f));

        if (hint != null) {
            hint.tick(now);
            if (hint.dead) hint = null;
            else hint.fit(maxWidth);
        }

        for (int i = queue.size() - 1; i >= 0; i--) {
            Alert alert = queue.get(i);
            alert.tick(now);
            if (alert.dead) queue.remove(i);
            else alert.fit(maxWidth);
        }

        hitW = 0f;
        hitH = 0f;

        boolean busy = !queue.isEmpty();
        if (!busy && hint != null && hint.visibility() > 0.01f) {
            hint.stackY = upwards ? -hint.height() : 0f;
            place(hint, anchorX, anchorY);
            return;
        }
        if (!busy) return;

        arrange(delta, Ui.motion());
        for (int i = 0, n = queue.size(); i < n; i++) {
            Alert alert = queue.get(i);
            if (alert.visibility() <= 0.01f) continue;
            place(alert, anchorX, anchorY);
        }
    }

    void arrange(float delta, boolean motion) {
        float offset = 0f;
        float edge = 0f;
        for (Alert alert : queue) {
            float target = upwards ? -offset - alert.height() : offset;
            if (!motion) alert.stackY = target;
            else if (!alert.placed) alert.stackY = target + (upwards ? -4f : 4f);
            else alert.stackY = Ease.damp(alert.stackY, target, delta, HudKit.MOVE);
            alert.stackY = upwards ? Math.min(alert.stackY, edge - alert.height()) : Math.max(alert.stackY, edge);
            alert.placed = true;
            edge = upwards ? alert.stackY - gap : alert.stackY + alert.height() + gap;
            offset += alert.height() + gap;
        }
    }

    private void place(Alert alert, float anchorX, float anchorY) {
        float width = alert.cachedWidth;
        float left = anchorX - width * 0.5f;
        float visibility = alert.visibility();
        float top = anchorY + alert.stackY;
        draw(alert, left, top, width, (int) (visibility * 255f));
        grow(left, top, width, alert.height());
    }

    private void grow(float x, float y, float w, float height) {
        if (hitW <= 0f) {
            hitX = x;
            hitY = y;
            hitW = w;
            hitH = height;
            return;
        }
        float left = Math.min(hitX, x);
        float top = Math.min(hitY, y);
        float right = Math.max(hitX + hitW, x + w);
        float bottom = Math.max(hitY + hitH, y + height);
        hitX = left;
        hitY = top;
        hitW = right - left;
        hitH = bottom - top;
    }

    private void draw(Alert alert, float left, float top, float width, int alpha) {
        if (alpha <= 2) return;
        float height = alert.height();
        int tone = alert.kind.tone(alpha);
        HudKit.plate(left, top, width, height, alpha, Ui.R);
        if (alert.message != null) {
            Render2D.texture(alert.logo, left + PAD, top + 5f, 10f, 10f, UiTheme.alpha(0xFFFFFFFF, alpha));
            float tx = left + PAD + 14f;
            Fonts.REGULAR.draw(alert.sender, tx, HudKit.baseline(top + 2f, 8f, TEXT), Ui.size(TEXT), UiTheme.text(alpha));
            Fonts.REGULAR.draw(alert.appLabel, left + width - PAD - Fonts.REGULAR.getWidth(alert.appLabel, Ui.size(5.5f)),
                    HudKit.baseline(top + 2f, 8f, 5.5f), Ui.size(5.5f), UiTheme.textFaint(alpha));
            Fonts.REGULAR.draw(alert.excerpt, tx, HudKit.baseline(top + 10f, 8f, TEXT), Ui.size(TEXT), UiTheme.textFaint(alpha));
            return;
        }
        Icon mark = alert.glyph == null ? alert.kind.glyph() : alert.glyph;
        mark.drawInRow(left + PAD, top, height, ICON, tone);
        float textX = left + PAD + ICON + HudKit.GAP;
        if (alert.lines.isEmpty()) {
            float cursor = textX;
            for (Part part : alert.parts) {
                HudKit.row(part.resolved, cursor, top, HEIGHT, TEXT, part.role.of(alpha, tone));
                cursor += part.measure();
            }
        } else {
            float rowY = top + (HEIGHT - HudKit.ROW_SM) * 0.5f;
            for (String line : alert.lines) {
                HudKit.row(line, textX, rowY, HudKit.ROW_SM, TEXT, UiTheme.text(alpha));
                rowY += HudKit.ROW_SM;
            }
        }
    }

    public static final class Alert {
        private final Kind kind;
        private final List<Part> parts = new ArrayList<>();

        private String id = "";
        private Icon glyph;
        private AppMessage message;
        private Identifier logo;
        private int count;
        private boolean preview;
        private String sender, excerpt, appLabel;
        private boolean pinned;
        private long holdMs;
        private long expireAt;

        private float stackY;
        private boolean placed;
        private float exitAlpha;
        private final FadeAnimation fadeIn = new FadeAnimation(220, Easings.CUBIC_OUT);
        private final FadeAnimation fadeOut = new FadeAnimation(FADE_MS, value -> Ease.smoothStep((float) value));
        private boolean exiting;
        private boolean dead;

        private float cachedWidth;
        private float wrapWidth;
        private Language cachedLanguage;
        private List<String> lines = List.of();

        private Alert(Kind kind, long holdMs) {
            this.kind = kind;
            this.holdMs = holdMs;
        }

        public Alert icon(Icon glyph) {
            this.glyph = glyph;
            return this;
        }

        public Alert message(AppMessage message, int count, boolean preview) {
            this.message = message;
            this.count = count;
            this.preview = preview;
            logo = Identifier.of("axelotol", "textures/apps/" + message.app().icon + ".png");
            return this;
        }

        public Alert seg(String text) {
            return seg(text, Role.TEXT);
        }

        public Alert seg(String text, Role role) {
            parts.add(new Part(text, role));
            cachedWidth = 0f;
            return this;
        }

        public Alert hold(long ms) {
            holdMs = ms;
            return this;
        }

        public Alert pin() {
            pinned = true;
            return this;
        }

        private boolean same(Alert other) {
            if (!java.util.Objects.equals(message, other.message) || count != other.count || preview != other.preview) return false;
            if (kind != other.kind || glyph != other.glyph || parts.size() != other.parts.size()) return false;
            for (int i = 0; i < parts.size(); i++) {
                Part a = parts.get(i), b = other.parts.get(i);
                if (a.role != b.role || !a.text.equals(b.text)) return false;
            }
            return true;
        }

        void enter(long now) {
            exiting = false;
            dead = false;
            placed = false;
            fadeIn.reset();
            fadeIn.setDirection(true);
            fadeOut.setDirection(false);
            expireAt = now + holdMs;
        }

        void exit() {
            if (exiting) return;
            exitAlpha = visibility();
            exiting = true;
            fadeOut.reset();
            fadeOut.setDirection(false);
        }

        void tick(long now) {
            if (!pinned && !exiting && now >= expireAt) exit();
            if (exiting && (!Ui.motion() || fadeOut.isFullyHidden())) dead = true;
        }

        float visibility() {
            if (!Ui.motion()) return exiting ? 0f : 1f;
            return exiting ? fadeOut.get() * exitAlpha : fadeIn.get();
        }

        float height() {
            if (message != null) return 20f;
            return HEIGHT + Math.max(0, lines.size() - 1) * HudKit.ROW_SM;
        }

        private void fit(float maxWidth) {
            Language language = Language.active();
            if (cachedWidth > 0f && language == cachedLanguage && maxWidth == wrapWidth) return;
            cachedLanguage = language;
            wrapWidth = maxWidth;
            if (message != null) {
                appLabel = message.app().title + (count > 1 ? " · " + count : "");
                String body = preview ? message.body() : LangDict.tr("Новое сообщение");
                if (preview && !message.chat().isBlank()) body = message.chat() + " · " + body;
                float appWidth = Fonts.REGULAR.getWidth(appLabel, Ui.size(5.5f));
                float titleWidth = Fonts.REGULAR.getWidth(message.sender(), Ui.size(TEXT)) + appWidth + 8f;
                float bodyWidth = Fonts.REGULAR.getWidth(body, Ui.size(TEXT));
                cachedWidth = Math.min(Math.min(maxWidth, 184f), Math.max(140f, Math.max(titleWidth, bodyWidth) + PAD * 2f + 14f));
                float available = cachedWidth - PAD * 2f - 14f;
                sender = Fonts.REGULAR.clip(message.sender(), available - appWidth - 8f, Ui.size(TEXT), "…");
                excerpt = Fonts.REGULAR.clip(body, available, Ui.size(TEXT), "…");
                return;
            }
            float textWidth = 0f;
            StringBuilder text = new StringBuilder();
            for (Part part : parts) {
                textWidth += part.measure();
                text.append(part.resolved);
            }
            float padding = PAD * 2f + ICON + HudKit.GAP;
            cachedWidth = Math.min(maxWidth, textWidth + padding);
            lines = textWidth + padding > maxWidth || text.indexOf("\n") >= 0
                    ? Ui.wrap(text.toString(), cachedWidth - padding, TEXT, 2) : List.of();
            if (!lines.isEmpty()) {
                float widest = 0f;
                for (String line : lines) widest = Math.max(widest, Ui.textWidth(line, TEXT));
                cachedWidth = Math.min(cachedWidth, widest + padding);
            }
        }
    }

    private static final class Part {
        final String text;
        final Role role;
        String resolved;
        float width;
        Language language;

        Part(String text, Role role) {
            this.text = text;
            this.role = role;
        }

        float measure() {
            Language active = Language.active();
            if (resolved == null || language != active) {
                language = active;
                resolved = LangDict.trPad(text);
                width = Ui.textWidth(resolved, TEXT);
            }
            return width;
        }
    }
}
