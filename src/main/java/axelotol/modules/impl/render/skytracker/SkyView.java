package axelotol.modules.impl.render.skytracker;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.render.skytracker.Contacts.Contact;
import axelotol.screens.hud.HudKit;
import axelotol.util.ColorUtil;
import axelotol.util.IMinecraft;
import axelotol.util.lang.LangDict;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class SkyView implements IMinecraft {
    private static final float RADIUS = 32f;
    private static final float CARD_W = 144f;
    private static final float CARD_GAP = 22f;
    private final Contacts contacts;
    private final RadarLayout layout = new RadarLayout();
    private final float[] boxes = new float[32];
    private int boxCount;

    public SkyView(Contacts contacts) {
        this.contacts = contacts;
    }

    public void world(int base) {
        for (int i = 0; i < Math.min(Contacts.WORLD_LIMIT, contacts.ordered.size()); i++) {
            Contact contact = contacts.ordered.get(i);
            if (contact.opacity < 0.01f) continue;
            Vec3d pos = contact.position;
            Vec3d anchor = contact.anchor();
            int alpha = fade(base >>> 24, contact.opacity * (contact == contacts.focus ? 0.95f : 0.65f));
            int color = UiTheme.alpha(tone(contact, base), alpha);
            double y = anchor.y + 0.035;
            boolean grounded = contact.ground != null && contact.sample.squaredDistanceTo(pos) <= 4.0;
            if (!grounded || pos.y - y > 0.2) {
                Render3D.drawLine(pos.x - 0.1, pos.y, pos.z, pos.x + 0.1, pos.y, pos.z, color, color, 1.2f, false);
                Render3D.drawLine(pos.x, pos.y, pos.z - 0.1, pos.x, pos.y, pos.z + 0.1, color, color, 1.2f, false);
            }
            if (!grounded) continue;
            double radius = Math.max(0.38, contact.player.getWidth() * 0.72);
            double stroke = radius * 0.42;
            int shadow = UiTheme.shade(fade(alpha, 0.7f));
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    double x = pos.x + radius * sx;
                    double z = pos.z + radius * sz;
                    Render3D.drawLine(x, y, z, x - stroke * sx, y, z, shadow, shadow, 3f, false);
                    Render3D.drawLine(x, y, z, x, y, z - stroke * sz, shadow, shadow, 3f, false);
                    Render3D.drawLine(x, y, z, x - stroke * sx, y, z, color, color, 1.4f, false);
                    Render3D.drawLine(x, y, z, x, y, z - stroke * sz, color, color, 1.4f, false);
                }
            }
            if (pos.y - y > 0.2) {
                Render3D.drawLine(pos.x, y, pos.z, pos.x, pos.y, pos.z,
                        ColorUtil.applyAlpha(color, 0.7f), ColorUtil.applyAlpha(color, 0.15f), 1.2f, false);
            }
        }
    }

    public void draw(float scale, int base, boolean radar, boolean world) {
        if (contacts.ordered.isEmpty()) return;
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        scale = Math.min(scale, Math.min((sw - 12f) / CARD_W, (sh - 12f) / 100f));
        if (scale <= 0f) return;
        float cardH = cardHeight(scale);
        float cx = sw * 0.5f;
        float cy = sh * 0.5f;
        float radius = RADIUS * scale;
        float cardX = cx + radius + CARD_GAP * scale;
        float cardY = cy - cardH * 0.5f;
        if (radar && cardX + CARD_W * scale > sw - 6f) {
            scale = Math.min(scale, (cy - 6f - cardHeight(0f)) / (RADIUS + CARD_GAP + 34f));
            if (scale <= 0f) return;
            radius = RADIUS * scale;
            cardH = cardHeight(scale);
            cardX = cx - CARD_W * scale * 0.5f;
            cardY = cy - radius - CARD_GAP * scale - cardH;
        }
        boxCount = 0;
        reserve(cx - 12f, cy - 12f, 24f, 24f);
        if (radar) {
            float reach = radius + 17f * scale;
            reserve(cx - reach, cy - reach, reach * 2f, reach * 2f);
            reserve(cardX, cardY, CARD_W * scale, cardH);
        }
        if (world) labels(scale, base, sw, sh);
        if (!radar) return;

        layout.clear();
        float shown = 0f;
        int overheadColor = base | 0xFF000000;
        for (int i = 0; i < contacts.ordered.size(); i++) {
            Contact contact = contacts.ordered.get(i);
            shown = Math.max(shown, contact.opacity);
            if (contact.opacity <= 0.05f) continue;
            if (contact.overhead && layout.overhead == 0) overheadColor = tone(contact, base);
            layout.add(i, contact.angle, contact.overhead);
        }
        int alpha = fade(base >>> 24, shown);
        guide(cx, cy, radius, scale, alpha);
        for (int i = 0; i < layout.size; i++) {
            RadarLayout.Mark mark = layout.get(i);
            Contact contact = contacts.ordered.get(mark.index);
            pointer(cx, cy, radius, scale, mark.angle, mark.count, contact == contacts.focus,
                    UiTheme.alpha(tone(contact, base), fade(base >>> 24, contact.opacity)));
        }
        if (layout.overhead > 0) overhead(cx, cy, radius, scale, layout.overhead, UiTheme.alpha(overheadColor, alpha));
        Contact focus = contacts.focus;
        if (focus == null || focus.opacity <= 0.01f) return;
        card(focus.name, focus.above, focus.distance, direction(focus.angle, focus.overhead), focus.friend,
                contacts.count, cardX, cardY, CARD_W * scale, cardH, scale,
                tone(focus, base), fade(base >>> 24, focus.opacity));
    }

    private void labels(float scale, int base, float sw, float sh) {
        int drawn = 0;
        float w = Math.min(128f * scale, sw - 12f);
        float h = tagHeight(scale);
        for (int i = 0; i < Math.min(Contacts.WORLD_LIMIT, contacts.ordered.size()) && drawn < 3; i++) {
            Contact contact = contacts.ordered.get(i);
            if (contact.opacity < 0.05f) continue;
            Vec3d anchor = contact.anchor().add(0, 0.35, 0);
            Vec3d point = Projection.worldSpaceToScreenSpace(anchor);
            if (!Double.isFinite(point.x) || !Double.isFinite(point.y) || point.z <= 0 || point.z >= 1) continue;
            float px = (float) point.x;
            float py = (float) point.y;
            if (px < 5 || px > sw - 5 || py < 5 || py > sh - 5) continue;
            float x = MathHelper.clamp(px - w * 0.5f, 5f, sw - w - 5f);
            float y = place(x, py - h - 7f * scale, w, h, sw, sh, scale);
            if (Float.isNaN(y)) continue;
            reserve(x, y, w, h);
            int alpha = fade(base >>> 24, contact.opacity * (contact == contacts.focus ? 1f : 0.85f));
            int color = UiTheme.alpha(tone(contact, base), alpha);
            Ui.fill(px - 0.3f * scale, y + h, 0.6f * scale, py - y - h, 0f, ColorUtil.applyAlpha(color, 0.5f));
            Ui.dot(px, py, 4f * scale, UiTheme.bg(alpha));
            Ui.dot(px, py, 2f * scale, color);
            tag(contact.name, contact.above, contact.distance, contact.friend, x, y, w, h, scale,
                    tone(contact, base), alpha);
            drawn++;
        }
    }

    private void guide(float cx, float cy, float radius, float scale, int alpha) {
        if (alpha <= 1) return;
        Render2D.outline(cx - radius, cy - radius, radius * 2f, radius * 2f, 1.5f * scale,
                UiTheme.shade(fade(alpha, 0.38f)), radius);
        Render2D.outline(cx - radius, cy - radius, radius * 2f, radius * 2f, 0.5f * scale,
                UiTheme.textFaint(fade(alpha, 0.35f)), radius);
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8.0;
            boolean cardinal = i % 4 == 0;
            float x = cx + (float) Math.sin(angle) * radius;
            float y = cy - (float) Math.cos(angle) * radius;
            Ui.dot(x, y, (cardinal ? 3.5f : 2.3f) * scale, UiTheme.shade(fade(alpha, 0.72f)));
            Ui.dot(x, y, (cardinal ? 1.7f : 0.8f) * scale,
                    UiTheme.textDim(fade(alpha, cardinal ? 0.85f : 0.5f)));
        }
    }

    private void pointer(float cx, float cy, float radius, float scale, float angle, int count,
                         boolean focus, int color) {
        double radians = Math.toRadians(angle);
        float dx = (float) Math.sin(radians);
        float dy = -(float) Math.cos(radians);
        float x = cx + dx * (radius + 2f * scale);
        float y = cy + dy * (radius + 2f * scale);
        float size = (focus ? 13f : 10f) * scale;
        int alpha = color >>> 24;
        if (focus) {
            Ui.dot(x, y, 15f * scale, UiTheme.bg(fade(alpha, 0.96f)));
            Ui.dot(x, y, 15f * scale, ColorUtil.applyAlpha(color, 0.16f));
            Render2D.outline(x - 7.5f * scale, y - 7.5f * scale, 15f * scale, 15f * scale,
                    0.6f * scale, ColorUtil.applyAlpha(color, 0.65f), 7.5f * scale);
        } else {
            Ui.dot(x, y, 10f * scale, UiTheme.shade(fade(alpha, 0.55f)));
        }
        Icon.ARROW_UP.drawSpinning(x, y + 0.6f * scale, size, UiTheme.shade(fade(alpha, 0.85f)), angle);
        Icon.ARROW_UP.drawSpinning(x, y, size, color, angle);
        if (count > 1) count(cx + dx * (radius + 14f * scale), cy + dy * (radius + 14f * scale), count, scale, color);
    }

    private void overhead(float cx, float cy, float radius, float scale, int count, int color) {
        String total = Integer.toString(count);
        float w = 13f * scale + (count > 1 ? Ui.textWidth(total, Ui.T_MICRO * scale) + 3f * scale : 0f);
        float h = 12f * scale;
        float x = cx - w * 0.5f;
        float y = cy - radius * 0.58f - h * 0.5f;
        Ui.fill(x, y, w, h, 3f * scale, UiTheme.bg(fade(color >>> 24, 0.96f)));
        Ui.hairline(x, y, w, h, 3f * scale, ColorUtil.applyAlpha(color, 0.55f));
        Icon.ARROW_UP.drawInBox(x + scale, y - 1.5f * scale, 11f * scale, h, 9f * scale, color);
        Icon.ARROW_UP.drawInBox(x + scale, y + 1.5f * scale, 11f * scale, h, 9f * scale, color);
        if (count > 1) Ui.textRow(total, x + 12f * scale, y, h, Ui.T_MICRO * scale, color);
    }

    private void count(float cx, float cy, int count, float scale, int color) {
        String value = Integer.toString(count);
        float size = Ui.T_MICRO * scale;
        float h = 9f * scale;
        float w = Math.max(h, Ui.textWidth(value, size) + 4f * scale);
        Ui.fill(cx - w * 0.5f, cy - h * 0.5f, w, h, 3f * scale, UiTheme.bg(fade(color >>> 24, 0.96f)));
        Ui.textCenteredRow(value, cx - w * 0.5f, cy - h * 0.5f, w, h, size, UiTheme.text(color >>> 24));
    }

    private void card(String name, double above, double distance, String direction, boolean friend, int count,
                      float x, float y, float w, float h, float scale, int color, int alpha) {
        if (alpha <= 1) return;
        float pad = 6f * scale;
        float textSize = Ui.T_SM * scale;
        float metaSize = Ui.T_MICRO * scale;
        float valueSize = Ui.size(9f * scale);
        float topH = Ui.titleHeight(textSize);
        float row = Ui.textHeight(metaSize);
        String height = "+" + Math.max(0, Math.round(above)) + " " + LangDict.tr("м");
        float valueWidth = Fonts.CODE.getWidth(height, valueSize);
        float badgeW = Math.max(40f * scale, valueWidth + 10f * scale);
        float badgeX = x + w - 4f * scale - badgeW;
        float right = badgeX - 5f * scale;
        int ink = UiTheme.alpha(UiTheme.mix(color, UiTheme.text(255), 0.35f), alpha);
        HudKit.plate(x, y, w, h, alpha, 5f * scale);
        Ui.hairline(x, y, w, h, 5f * scale, UiTheme.line(fade(alpha, 0.38f)));
        Ui.fill(badgeX, y + 4f * scale, badgeW, h - 8f * scale, 3f * scale,
                UiTheme.alpha(UiTheme.mix(UiTheme.inset(255), color, 0.12f), alpha));
        float valueY = y + (h - Fonts.CODE.getHeight(valueSize) - row - 2f * scale) * 0.5f;
        Fonts.CODE.draw(height, badgeX + (badgeW - valueWidth) * 0.5f, valueY, valueSize, ink);
        Ui.textCenteredRow("Высота", badgeX, valueY + Fonts.CODE.getHeight(valueSize) + 2f * scale,
                badgeW, row, metaSize, UiTheme.textDim(alpha));
        float nameRight = right;
        if (count > 1) {
            String total = Integer.toString(count);
            float countWidth = Ui.textWidth(total, metaSize);
            Ui.textRightRow(total, nameRight, y + pad, topH, metaSize, UiTheme.textDim(alpha));
            Icon.GROUPS.drawInRow(nameRight - countWidth - 9f * scale, y + pad, topH, 7f * scale, UiTheme.textDim(alpha));
            nameRight -= countWidth + 13f * scale;
        }
        Ui.titleClipRow(name, x + pad, y + pad, topH, nameRight - x - pad, textSize,
                friend ? UiTheme.good(alpha) : UiTheme.text(alpha));
        float metaY = y + h - pad - row;
        String meters = Math.max(0, Math.round(distance)) + " " + LangDict.tr("м");
        Ui.textRightRow(meters, right, metaY, row, metaSize, UiTheme.textDim(alpha));
        float available = right - Ui.textWidth(meters, metaSize) - x - pad - 5f * scale;
        String subtitle = friend ? LangDict.tr("Друг") + " · " + LangDict.tr(direction) : LangDict.tr(direction);
        Ui.textClipRow(subtitle, x + pad, metaY, row, available, metaSize, UiTheme.textDim(alpha));
    }

    private float cardHeight(float scale) {
        return Math.max(34f * scale, Fonts.CODE.getHeight(Ui.size(9f * scale))
                + Ui.textHeight(Ui.T_MICRO * scale) + 12f * scale);
    }

    private void tag(String name, double above, double distance, boolean friend, float x, float y,
                     float w, float h, float scale, int color, int alpha) {
        float pad = 4f * scale;
        float size = Ui.size(Ui.T_META * scale);
        String height = "+" + Math.max(0, Math.round(above)) + LangDict.tr("м");
        String meters = Math.max(0, Math.round(distance)) + " " + LangDict.tr("м");
        float heightW = Fonts.CODE.getWidth(height, size) + 8f * scale;
        float metersW = Ui.textWidth(meters, Ui.T_MICRO * scale);
        Ui.plate(x, y, w, h, 3f * scale, alpha);
        Ui.hairline(x, y, w, h, 3f * scale, UiTheme.alpha(color, fade(alpha, 0.4f)));
        Ui.fill(x + 2f * scale, y + 2f * scale, heightW, h - 4f * scale, 2f * scale,
                UiTheme.alpha(color, fade(alpha, 0.12f)));
        Fonts.CODE.draw(height, x + 6f * scale, y + (h - Fonts.CODE.getHeight(size)) * 0.5f, size,
                UiTheme.alpha(UiTheme.mix(color, UiTheme.text(255), 0.35f), alpha));
        float cursor = x + heightW + pad + 2f * scale;
        if (friend) {
            Icon.CHECK_CIRCLE.drawInRow(cursor, y, h, 7f * scale, UiTheme.good(alpha));
            cursor += 9f * scale;
        }
        Ui.titleClipRow(name, cursor, y, h, x + w - pad - metersW - pad - cursor,
                Ui.T_META * scale, UiTheme.text(alpha));
        Ui.textRightRow(meters, x + w - pad, y, h, Ui.T_MICRO * scale, UiTheme.textDim(alpha));
    }

    private float tagHeight(float scale) {
        return Math.max(Ui.titleHeight(Ui.T_META * scale), Fonts.CODE.getHeight(Ui.size(Ui.T_META * scale))) + 7f * scale;
    }

    public void preview(float x, float y, float w, float h, float scale, float zoom, int state, int alpha, int base,
                        boolean radar, boolean world, boolean friends, double minHeight, double range) {
        if (minHeight > range) {
            Ui.textCenteredRow("Высота больше дистанции", x, y, w, h - 12f * scale, Ui.T_META * scale, UiTheme.text(alpha));
            Ui.textCenteredRow("Увеличь дистанцию", x, y + 12f * scale, w, h, Ui.T_MICRO * scale, UiTheme.textDim(alpha));
            return;
        }
        float cardH = cardHeight(1f);
        float tagH = tagHeight(1f);
        float sceneW = radar ? CARD_W + 12f : 148f;
        float cx = sceneW * 0.5f;
        float cy = 4f + cardH + RADIUS + 11f;
        float tagY = radar ? cy + RADIUS + 10f : 12f;
        float floorY = tagY + tagH + 14f;
        float sceneH = world ? floorY + 8f : cy + RADIUS + 20f;
        scale = Math.min(scale, Math.min((w - 8f) / (sceneW * 1.3f), (h - 8f) / (sceneH * 1.3f))) * zoom;
        if (scale <= 0f) return;
        int opacity = fade(base >>> 24, alpha / 255f);
        int color = UiTheme.alpha(base | 0xFF000000, opacity);
        double above = Math.max(minHeight, Math.min(18, range * 0.55));
        double distance = state == 2 ? above : above + (range - above) * 0.42;
        float angle = state == 1 ? -48f : 28f;
        int targets = state == 1 ? (friends ? 5 : 4) : 1;
        Render2D.pushTransform(x + (w - sceneW * scale) * 0.5f, y + (h - sceneH * scale) * 0.5f, 0f, 0f, scale);
        try {
            if (world) {
                Ui.gradientV(cx - 0.4f, tagY + tagH, 0.8f, floorY - tagY - tagH,
                        0f, ColorUtil.applyAlpha(color, 0.2f), ColorUtil.applyAlpha(color, 0.65f));
                floor(cx, floorY, 28f, 10f, color);
                tag("Alex", above, distance, false, cx - 64f, tagY, 128f, tagH, 1f, base | 0xFF000000, opacity);
            }
            if (!radar) return;
            guide(cx, cy, RADIUS, 1f, opacity);
            Ui.dot(cx, cy, 1.5f, UiTheme.textFaint(opacity));
            if (state == 2) {
                overhead(cx, cy, RADIUS, 1f, 1, color);
            } else {
                pointer(cx, cy, RADIUS, 1f, angle, state == 1 ? 3 : 1, true, color);
                if (state == 1) {
                    pointer(cx, cy, RADIUS, 1f, 128f, 1, false, ColorUtil.applyAlpha(color, 0.75f));
                    if (friends) pointer(cx, cy, RADIUS, 1f, 55f, 1, false, UiTheme.good(opacity));
                }
            }
            card("Alex", above, distance, direction(angle, state == 2), false, targets,
                    6f, 4f, CARD_W, cardH, 1f, base | 0xFF000000, opacity);
        } finally {
            Render2D.popTransform();
        }
    }

    private void floor(float cx, float cy, float w, float h, int color) {
        float stroke = w * 0.2f;
        float thickness = Math.max(0.6f, w / 35f);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float x = cx + w * 0.5f * sx;
                float y = cy + h * 0.5f * sy;
                Ui.fill(sx < 0 ? x : x - stroke, y, stroke, thickness, thickness * 0.5f, color);
                Ui.fill(x, sy < 0 ? y : y - h * 0.4f, thickness, h * 0.4f, thickness * 0.5f, color);
            }
        }
    }

    private String direction(float angle, boolean overhead) {
        if (overhead) return "Над тобой";
        return switch (Math.floorMod(Math.round(angle / 45f), 8)) {
            case 0 -> "Спереди";
            case 1 -> "Справа спереди";
            case 2 -> "Справа";
            case 3 -> "Справа сзади";
            case 4 -> "Сзади";
            case 5 -> "Слева сзади";
            case 6 -> "Слева";
            default -> "Слева спереди";
        };
    }

    private int tone(Contact contact, int base) {
        return contact.friend ? UiTheme.good(255) : base | 0xFF000000;
    }

    private int fade(int alpha, float amount) {
        return MathHelper.clamp(Math.round(alpha * amount), 0, 255);
    }

    private void reserve(float x, float y, float w, float h) {
        int index = boxCount++ * 4;
        boxes[index] = x;
        boxes[index + 1] = y;
        boxes[index + 2] = w;
        boxes[index + 3] = h;
    }

    private float place(float x, float y, float w, float h, float sw, float sh, float scale) {
        for (int step = 0; step < 4; step++, y -= h + 4f * scale) {
            if (x < 4 || y < 4 || x + w > sw - 4 || y + h > sh - 4) continue;
            boolean free = true;
            for (int i = 0; i < boxCount * 4; i += 4) {
                if (x < boxes[i] + boxes[i + 2] + 3f && x + w + 3f > boxes[i]
                        && y < boxes[i + 1] + boxes[i + 3] + 3f && y + h + 3f > boxes[i + 1]) {
                    free = false;
                    break;
                }
            }
            if (free) return y;
        }
        return Float.NaN;
    }
}
