package axelotol.util.auction;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.screen.slot.Slot;
import axelotol.modules.impl.misc.ContainerButtonsModule;
import axelotol.screens.hud.HudKit;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.lang.LangDict;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class AuctionOverlay {
    public record Style(boolean rank, boolean discount, boolean price, boolean pulse, boolean panel, String side) {}

    public record View(List<AuctionLot> lots, Function<Slot, AuctionLot> lookup, AuctionMarket market,
                       String status, long pageMedian, List<String> debug) {}

    private static final float PANEL_W = 150f;
    private static final float ROW_H = 22f;
    private static final float ROW_GAP = 2f;
    private static final float SUMMARY_H = 20f;
    private static final float INSPECT_H = 38f;
    private static final float TILE = 16f;
    private static final float APPEAR_MS = 260f;
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final float[] hover = new float[16];
    private final List<Runnable> texts = new ArrayList<>();
    private long shownAt;
    private long lastFrame;

    public void reset() {
        shownAt = 0L;
        java.util.Arrays.fill(hover, 0f);
    }

    public void render(DrawContext ctx, int ox, int oy, int bgW, View view, long now, Style style, Slot focused) {
        float scale = (float) mc.getWindow().getScaleFactor() / Render2D.getFixedGuiScale();
        float mx = (float) mc.mouse.getScaledX(mc.getWindow()) * scale;
        float my = (float) mc.mouse.getScaledY(mc.getWindow()) * scale;
        if (shownAt == 0L) shownAt = now;
        float dt = lastFrame == 0L ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float appear = Ease.outCubic(Ease.clamp01((now - shownAt) / APPEAR_MS));
        int alpha = (int) (255 * appear);
        List<AuctionLot> lots = view.lots();
        Layout lay = style.panel() && !lots.isEmpty() ? layout(ox, oy, bgW, lots.size(), scale, style) : null;
        int rowHit = lay == null ? -1 : rowAt(lay, lots.size(), mx, my);
        AuctionLot picked = rowHit >= 0 ? lots.get(rowHit) : focused != null ? view.lookup().apply(focused) : null;
        for (int i = 0; i < hover.length; i++) {
            float goal = i == rowHit ? 1f : 0f;
            hover[i] += (goal - hover[i]) * Math.min(1f, dt * 14f);
        }
        texts.clear();
        Render2D.beginOverlay();
        try {
            for (int i = 0; i < lots.size(); i++) slot(lots.get(i), i, ox, oy, now, style, scale, focused, rowHit, alpha);
            if (lay != null) panel(lay, view, lots, picked, rowHit, style, alpha, appear);
            if (view.debug() != null) debug(ox, oy, view.debug(), scale);
            Render2D.flushBatches();
            if (lay != null) items(ctx, lay, lots, scale, appear);
            texts.forEach(Runnable::run);
        } finally {
            Render2D.flushBatches();
            Render2D.endOverlay();
        }
    }

    private record Layout(float x, float y, float h) {}

    private Layout layout(int ox, int oy, int bgW, int rows, float scale, Style style) {
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        float boxX = ox * scale;
        float boxW = bgW * scale;
        ContainerButtonsModule cbm = Instance.get(ContainerButtonsModule.class);
        String pos = cbm != null && cbm.isState() ? cbm.getPosition().getSelected() : "";
        boolean btnLeft = "Слева".equals(pos);
        boolean btnRight = !pos.isEmpty() && !btnLeft && !"Сверху".equals(pos) && !"Снизу".equals(pos);
        float left = boxX - PANEL_W - 8f - (btnLeft ? 84f * scale : 0f);
        float right = boxX + boxW + 8f + (btnRight ? 84f * scale : 0f);
        float x;
        if ("Справа".equals(style.side())) x = right + PANEL_W <= sw - 4f ? right : left;
        else x = left >= 4f ? left : right;
        float h = HudKit.HEAD + 3f + SUMMARY_H + 3f + rows * (ROW_H + ROW_GAP) + 1f + INSPECT_H + 4f;
        x = Math.clamp(x, 4f, Math.max(4f, sw - PANEL_W - 4f));
        float y = Math.clamp(oy * scale, 6f, Math.max(6f, sh - h - 6f));
        return new Layout(x, y, h);
    }

    private float rowY(Layout lay, int i) {
        return lay.y() + HudKit.HEAD + 3f + SUMMARY_H + 3f + i * (ROW_H + ROW_GAP);
    }

    private int rowAt(Layout lay, int rows, float mx, float my) {
        if (mx < lay.x() + 3f || mx > lay.x() + PANEL_W - 3f) return -1;
        for (int i = 0; i < rows; i++) {
            float y = rowY(lay, i);
            if (my >= y && my < y + ROW_H) return i;
        }
        return -1;
    }

    private void slot(AuctionLot lot, int rank, int ox, int oy, long now, Style style, float scale,
                      Slot focused, int rowHit, int alpha) {
        int color = tier(lot);
        float wave = style.pulse() ? 0.8f + 0.2f * (float) Math.sin(now / 240.0 + rank * 0.8) : 1f;
        float link = hover[Math.min(rank, hover.length - 1)];
        float dim = rowHit >= 0 && rowHit != rank ? 0.45f : 1f;
        float x = (ox + lot.slot.x) * scale;
        float y = (oy + lot.slot.y) * scale;
        float size = 16f * scale;
        float radius = Math.max(2f, Ui.R_SM * scale);
        int a = (int) (alpha * dim);
        Ui.glow(x, y, size, size, radius, ColorUtil.applyAlpha(color, (int) (a * 0.5f * wave)), 0.6f + link * 0.8f);
        Ui.fill(x, y, size, size, radius, ColorUtil.applyAlpha(color, (int) (a * (0.11f + 0.12f * link) * wave)));
        Ui.outline(x, y, size, size, radius, Math.max(1f, (1f + link * 0.7f) * scale), ColorUtil.applyAlpha(color, (int) (a * 0.9f)));
        if (link > 0.02f) {
            float grow = 1.6f * scale * link;
            Ui.outline(x - grow, y - grow, size + grow * 2f, size + grow * 2f, radius + grow, Math.max(0.8f, 0.8f * scale),
                    ColorUtil.applyAlpha(color, (int) (a * 0.55f * link)));
        }
        if (lot.slot == focused) return;
        float ph = Math.max(6.5f, 5.6f * scale);
        if (style.discount() && lot.discount > 0.0) {
            String t = "-" + Math.round(lot.discount) + "%";
            float pw = HudKit.mw(t, HudKit.LABEL) + 4f;
            float px = x + (size - pw) * 0.5f;
            float py = y + size - ph * 0.55f;
            pill(px, py, pw, ph, color, a);
            float ty = py;
            texts.add(() -> HudKit.valueRow(t, px + 2f, ty, ph, HudKit.LABEL, ColorUtil.applyAlpha(color, a)));
        }
        if (style.price()) {
            float pw = HudKit.mw(lot.price, HudKit.LABEL) + 4f;
            float px = x + (size - pw) * 0.5f;
            float py = y - ph * 0.45f;
            pill(px, py, pw, ph, UiTheme.textDim(255), a);
            float ty = py;
            texts.add(() -> HudKit.valueRow(lot.price, px + 2f, ty, ph, HudKit.LABEL, UiTheme.text(a)));
        }
        if (style.rank() && rank < 3) {
            float d = Math.max(7f, 6.2f * scale);
            float cx = x + 1f * scale;
            float cy = y + 1f * scale;
            Ui.dot(cx, cy, d, ColorUtil.applyAlpha(color, a));
            String n = Integer.toString(rank + 1);
            texts.add(() -> HudKit.centerRow(n, cx - d * 0.5f, d, cy - d * 0.5f, d, HudKit.LABEL, UiTheme.onColor(color, a)));
        }
    }

    private void pill(float x, float y, float w, float h, int edge, int alpha) {
        Ui.fill(x, y, w, h, h * 0.5f, UiTheme.bg(Math.min(255, (int) (alpha * 0.94f))));
        Ui.hairline(x, y, w, h, h * 0.5f, ColorUtil.applyAlpha(edge, (int) (alpha * 0.55f)));
    }

    private void panel(Layout lay, View view, List<AuctionLot> lots, AuctionLot picked, int rowHit, Style style,
                       int alpha, float appear) {
        float x = lay.x();
        float y = lay.y() + (1f - appear) * 4f;
        HudKit.plate(x, y, PANEL_W, lay.h(), alpha, HudKit.R);
        Ui.hairline(x, y, PANEL_W, lay.h(), HudKit.R, UiTheme.lineSoft((int) (alpha * 0.45f)));
        HudKit.head(x, y, PANEL_W, Icon.SEARCH, "Аукцион", view.status(), alpha);
        float cx = x + 3f;
        float cw = PANEL_W - 6f;
        summary(cx, y + HudKit.HEAD + 3f, cw, view, lots, alpha);
        for (int i = 0; i < lots.size(); i++) {
            float k = HudKit.stagger(i, appear);
            if (k <= 0.01f) continue;
            row(cx, rowY(lay, i) + (1f - k) * 3f, cw, lots.get(i), (int) (alpha * k), hover[Math.min(i, hover.length - 1)]);
        }
        float iy = rowY(lay, lots.size()) + 1f;
        inspector(cx, iy, cw, picked, view.market(), rowHit >= 0, alpha);
    }

    private void summary(float x, float y, float w, View view, List<AuctionLot> lots, int alpha) {
        Ui.inset(x, y, w, SUMMARY_H, Ui.R_SM, alpha);
        double best = 0;
        long profit = 0;
        for (AuctionLot l : lots) {
            best = Math.max(best, l.discount);
            profit += l.profit;
        }
        String[] labels = {"ЛУЧШАЯ", "ПРИБЫЛЬ", "МЕДИАНА"};
        String[] values = {best > 0 ? "-" + Math.round(best) + "%" : "-", profit > 0 ? "+" + AuctionLot.compact(profit) : "-",
                view.pageMedian() > 0 ? AuctionLot.compact(view.pageMedian()) : "-"};
        int[] tones = {best > 0 ? UiTheme.good(alpha) : UiTheme.textDim(alpha), profit > 0 ? UiTheme.good(alpha) : UiTheme.textDim(alpha), UiTheme.text(alpha)};
        float cell = w / 3f;
        for (int i = 0; i < 3; i++) {
            float cx = x + cell * i + 5f;
            int idx = i;
            texts.add(() -> {
                HudKit.caps(labels[idx], cx, y + 2.5f, 5f, alpha);
                HudKit.valueRow(values[idx], cx, y + 9.5f, 8f, HudKit.TEXT, tones[idx]);
            });
        }
    }

    private void row(float x, float y, float w, AuctionLot lot, int alpha, float link) {
        int color = tier(lot);
        Ui.fill(x, y, w, ROW_H, Ui.R_SM, UiTheme.lift((int) (alpha * 0.07f)));
        Ui.hover(x, y, w, ROW_H, Ui.R_SM, alpha, link);
        Ui.hairline(x, y, w, ROW_H, Ui.R_SM, ColorUtil.applyAlpha(color, (int) (alpha * (0.14f + 0.45f * link))));
        float tx = x + 4f;
        float ty = y + (ROW_H - TILE) * 0.5f;
        Ui.inset(tx, ty, TILE, TILE, Ui.R_SM, alpha);
        float textX = tx + TILE + 4f;
        float right = x + w - 5f;
        float priceW = HudKit.mw(lot.price, HudKit.TEXT);
        String name = HudKit.clip(clean(lot.name), Math.max(20f, right - textX - priceW - 4f), HudKit.TEXT);
        String tag = lot.discount > 0.0 ? "-" + Math.round(lot.discount) + "%" : LangDict.tr("мин");
        float tagW = HudKit.mw(tag, HudKit.LABEL) + 5f;
        float line2 = y + 11.5f;
        String profit = lot.profit > 0L ? "+" + AuctionLot.compact(lot.profit) : "";
        float profitW = profit.isEmpty() ? 0f : HudKit.mw(profit, HudKit.LABEL);
        String detail = HudKit.clip(lot.detail, Math.max(10f, right - textX - tagW - profitW - 8f), HudKit.LABEL);
        Ui.fill(textX, line2 + 0.5f, tagW, 7f, 3.5f, ColorUtil.applyAlpha(color, (int) (alpha * 0.16f)));
        Ui.hairline(textX, line2 + 0.5f, tagW, 7f, 3.5f, ColorUtil.applyAlpha(color, (int) (alpha * 0.5f)));
        texts.add(() -> {
            HudKit.row(name, textX, y + 1.5f, 9f, HudKit.TEXT, UiTheme.text(alpha));
            HudKit.valueRight(lot.price, right, y + 1.5f, 9f, HudKit.TEXT, ColorUtil.applyAlpha(color, alpha));
            HudKit.valueRow(tag, textX + 2.5f, line2 + 0.5f, 7f, HudKit.LABEL, ColorUtil.applyAlpha(color, alpha));
            HudKit.row(detail, textX + tagW + 3f, line2 + 0.5f, 7f, HudKit.LABEL, UiTheme.textDim(alpha));
            if (!profit.isEmpty()) HudKit.valueRight(profit, right, line2 + 0.5f, 7f, HudKit.LABEL, UiTheme.good(alpha));
        });
    }

    private void inspector(float x, float y, float w, AuctionLot lot, AuctionMarket market, boolean fromPanel, int alpha) {
        Ui.inset(x, y, w, INSPECT_H, Ui.R_SM, alpha);
        float pad = 6f;
        AuctionMarket.Stats stats = lot == null ? null : market.stats(lot.fingerprint);
        if (lot == null || stats == null || stats.count() < 2) {
            String msg = lot == null ? LangDict.tr("Наведите на лот, чтобы увидеть рынок") : LangDict.tr("Мало данных по рынку, листайте страницы");
            texts.add(() -> {
                HudKit.caps("РЫНОК", x + pad, y + 3f, 5f, alpha);
                HudKit.centerRow(msg, x, w, y + 15f, 10f, HudKit.META, UiTheme.textDim(alpha));
            });
            return;
        }
        int color = tier(lot);
        float lo = Math.min(stats.min(), lot.unitPrice);
        float hi = Math.max(stats.max(), lot.unitPrice);
        float span = Math.max(1f, hi - lo);
        float tx = x + pad + 2f;
        float tw = w - pad * 2f - 4f;
        float ty = y + 16f;
        Ui.sunken(tx - 2f, ty - 1.5f, tw + 4f, 3f, 1.5f, alpha);
        float medX = tx + tw * (stats.median() - lo) / span;
        Ui.fill(tx - 2f, ty - 1.5f, Math.max(1.5f, medX - tx + 2f), 3f, 1.5f, ColorUtil.applyAlpha(color, (int) (alpha * 0.28f)));
        for (long p : stats.prices()) Ui.dot(tx + tw * (p - lo) / span, ty, 2.2f, UiTheme.textDim((int) (alpha * 0.55f)));
        Ui.dot(medX, ty, 4.2f, UiTheme.text(alpha));
        float lx = tx + tw * (lot.unitPrice - lo) / span;
        Ui.glow(lx - 3f, ty - 3f, 6f, 6f, 3f, ColorUtil.applyAlpha(color, (int) (alpha * 0.6f)), 0.7f);
        Ui.dot(lx, ty, 6f, ColorUtil.applyAlpha(color, alpha));
        String title = HudKit.clip(clean(lot.name), w - pad * 2f - 54f, HudKit.META);
        String count = LangDict.tr("выборка") + " " + stats.count();
        String min = LangDict.tr("мин") + " " + AuctionLot.compact(stats.min());
        String med = LangDict.tr("мед") + " " + AuctionLot.compact(stats.median());
        String max = LangDict.tr("макс") + " " + AuctionLot.compact(stats.max());
        texts.add(() -> {
            HudKit.valueRow(title, x + pad, y + 2.5f, 8f, HudKit.META, UiTheme.text(alpha));
            HudKit.rightRow(count, x + w - pad, y + 3f, 7f, HudKit.LABEL, UiTheme.textGhost(alpha));
            HudKit.row(min, x + pad, y + 24f, 8f, HudKit.LABEL, UiTheme.textDim(alpha));
            HudKit.centerRow(med, x, w, y + 24f, 8f, HudKit.LABEL, UiTheme.text(alpha));
            HudKit.rightRow(max, x + w - pad, y + 24f, 8f, HudKit.LABEL, UiTheme.textDim(alpha));
        });
    }

    private void items(DrawContext ctx, Layout lay, List<AuctionLot> lots, float scale, float appear) {
        float itemScale = 13f / (16f * scale);
        var matrices = ctx.getMatrices();
        for (int i = 0; i < lots.size(); i++) {
            if (HudKit.stagger(i, appear) <= 0.3f) continue;
            float ix = lay.x() + 3f + 4f + (TILE - 13f) * 0.5f;
            float iy = rowY(lay, i) + (ROW_H - 13f) * 0.5f;
            matrices.pushMatrix();
            matrices.translate(ix / scale, iy / scale);
            matrices.scale(itemScale, itemScale);
            ctx.drawItem(lots.get(i).slot.getStack(), 0, 0);
            matrices.popMatrix();
        }
    }

    private void debug(int ox, int oy, List<String> lines, float scale) {
        float x = ox * scale;
        float lineH = 9f;
        float h = lines.size() * lineH + 7f;
        float y = oy * scale - h - 4f;
        float w = 20f;
        for (String line : lines) w = Math.max(w, HudKit.w(line, HudKit.LABEL));
        w += 12f;
        HudKit.plate(x, y, w, h, 235, HudKit.R_SM);
        Ui.hairline(x, y, w, h, HudKit.R_SM, UiTheme.lineSoft(110));
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            float ly = y + 3.5f + i * lineH;
            texts.add(() -> HudKit.row(line, x + 6f, ly, lineH, HudKit.LABEL, UiTheme.good(255)));
        }
    }

    public static int tier(AuctionLot lot) {
        if (lot.discount >= 50.0) return UiTheme.good(255);
        if (lot.discount >= 25.0) return UiTheme.accentLift(255);
        if (lot.discount > 0.0) return UiTheme.warn(255);
        return UiTheme.textDim(255);
    }

    private static String clean(String text) {
        if (text == null || text.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if ((cp >= 0xE000 && cp <= 0xF8FF) || (cp >= 0xA000 && cp <= 0xAFFF)) continue;
            sb.appendCodePoint(cp);
        }
        return sb.toString().replaceAll("§[0-9a-fk-orA-FK-OR]", "").trim();
    }
}
