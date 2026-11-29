package axelotol.screens.hud;

import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.UiTheme;

public class Coords extends AbstractHudElement {

    private static final String[] COMPASS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    private static final long REFRESH_MS = 120L;
    private static final long BIOME_MS = 500L;
    private static final long FLASH_MS = 1200L;
    private static final float PAD_X = HudKit.PAD;
    private static final float MAIN_H = HudKit.ROW;
    private static final float SUB_H = HudKit.ROW_SM;
    private static final float AXIS_GAP = HudKit.GAP + 1f;
    private static final float CHIP = HudKit.ICON_SM + HudKit.PAD_SM * 2f;

    private final Spring width = new Spring(78f, HudKit.MOVE);
    private final Spring height = new Spring(MAIN_H + HudKit.PAD_SM * 2f, HudKit.MOVE);
    private final Spring linkRow = new Spring(0f, HudKit.FADE);
    private final Spring facingRow = new Spring(0f, HudKit.FADE);
    private final Spring biomeRow = new Spring(0f, HudKit.FADE);
    private final Spring edit = new Spring(0f, HudKit.FADE);
    private final Spring hover = new Spring(0f, HudKit.FADE);
    private final Spring flash = new Spring(0f, HudKit.FADE);

    private Hud cachedHud;
    private long lastHudCheck, lastRefresh, lastBiome, copiedAt;
    private long lastFrame = System.currentTimeMillis();

    private String xText = "0", yText = "0", zText = "0";
    private String linkLabel = "", linkText = "";
    private String facingText = "S", angleText = "0°";
    private String biomePath = "", biomeText = "";
    private int px = Integer.MIN_VALUE, py, pz;
    private float copyX, copyY;

    public Coords() {
        super("Coords", Anchor.TOP_LEFT, 16, 36, 78, (int) (MAIN_H + HudKit.PAD_SM * 2f), true);
        startAnimation();
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = hud();
        if (hud == null) return List.of();
        return List.of(
            new HudSetting("Пересчёт", () -> hud.coordsNether.isValue(), hud.coordsNether::setValue),
            new HudSetting("Направление", () -> hud.coordsFacing.isValue(), hud.coordsFacing::setValue),
            new HudSetting("Биом", () -> hud.coordsBiome.isValue(), hud.coordsBiome::setValue)
        );
    }

    private Hud hud() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000L) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        refresh(now);

        Hud hud = hud();
        boolean showLink = (hud == null || hud.coordsNether.isValue()) && !linkText.isEmpty();
        boolean showFacing = hud == null || hud.coordsFacing.isValue();
        boolean showBiome = hud != null && hud.coordsBiome.isValue() && !biomeText.isEmpty();
        float intro = intro();
        float link = linkRow.toward(showLink).update(dt) * HudKit.stagger(1, intro);
        float face = facingRow.toward(showFacing).update(dt) * HudKit.stagger(2, intro);
        float biome = biomeRow.toward(showBiome).update(dt) * HudKit.stagger(3, intro);
        float editMode = edit.toward(isChatEditMode()).update(dt);
        float hit = flash.set(now - copiedAt < FLASH_MS ? 1f : 0f).update(dt);
        boolean copied = hit > 0.5f;

        float labelW = 0f;
        float valueW = 0f;
        if (showLink) {
            labelW = Math.max(labelW, HudKit.capsWidth(linkLabel));
            valueW = Math.max(valueW, subWidth(linkText, null));
        }
        if (showFacing) {
            labelW = Math.max(labelW, HudKit.capsWidth("Facing"));
            valueW = Math.max(valueW, subWidth(facingText, angleText));
        }
        if (showBiome) {
            labelW = Math.max(labelW, HudKit.capsWidth("Biome"));
            valueW = Math.max(valueW, subWidth(biomeText, null));
        }

        float mainW = HudKit.ICON_SM + HudKit.GAP + axisWidth(xText) + AXIS_GAP
                + axisWidth(yText) + AXIS_GAP + axisWidth(zText)
                + (CHIP + HudKit.GAP) * editMode;
        float subW = labelW <= 0f ? 0f : labelW + HudKit.GAP + 1f + valueW;
        float w = width.set(PAD_X * 2f + Math.max(mainW, subW)).update(dt);
        float h = height.set(HudKit.PAD_SM * 2f + MAIN_H + SUB_H * (link + face + biome)).update(dt);
        size(w, h);

        float x = getX();
        float y = getY();
        HudKit.plate(x, y, w, h, alpha);
        HudKit.clipStart(x + 0.5f, y + 0.5f, w - 1f, h - 1f);
        float rowY = y + HudKit.PAD_SM;
        int tone = UiTheme.mix(UiTheme.text(alpha), UiTheme.good(alpha), hit);
        (copied ? Icon.CHECK : Icon.PIN).drawInRow(x + PAD_X, rowY, MAIN_H, HudKit.ICON_SM,
                UiTheme.mix(UiTheme.icon(alpha), UiTheme.good(alpha), hit));
        float cursor = x + PAD_X + HudKit.ICON_SM + HudKit.GAP;
        cursor += axis("X", xText, cursor, rowY, alpha, tone) + AXIS_GAP;
        cursor += axis("Y", yText, cursor, rowY, alpha, tone) + AXIS_GAP;
        axis("Z", zText, cursor, rowY, alpha, tone);

        copyX = x + w - HudKit.PAD_SM - 0.5f - CHIP;
        copyY = rowY + (MAIN_H - CHIP) * 0.5f;
        if (editMode > 0.01f) {
            int chipAlpha = HudKit.fade(alpha, editMode);
            float lit = Math.max(hover.toward(overCopy()).update(dt), hit);
            HudKit.chip(copyX, copyY, CHIP, CHIP, chipAlpha, lit);
            (copied ? Icon.CHECK : Icon.COPY).drawInBox(copyX, copyY, CHIP, CHIP, HudKit.ICON_SM,
                    UiTheme.mix(UiTheme.icon(chipAlpha),
                            copied ? UiTheme.good(chipAlpha) : UiTheme.iconOn(chipAlpha), lit));
        }

        float labelX = x + PAD_X;
        float valueX = labelX + labelW + HudKit.GAP + 1f;
        float subY = rowY + MAIN_H;
        subY += sub(linkLabel, linkText, null, labelX, valueX, subY, link, alpha);
        subY += sub("Facing", facingText, angleText, labelX, valueX, subY, face, alpha);
        sub("Biome", biomeText, null, labelX, valueX, subY, biome, alpha);
        HudKit.clipEnd();
    }

    private float axis(String label, String value, float x, float rowY, int alpha, int tone) {
        HudKit.row(label, x, rowY, MAIN_H, HudKit.LABEL, UiTheme.textFaint(alpha));
        HudKit.row(value, x + HudKit.w(label, HudKit.LABEL) + HudKit.GAP_SM, rowY, MAIN_H, HudKit.TEXT, tone);
        return axisWidth(value);
    }

    private float sub(String label, String value, String trailing, float labelX, float valueX,
                      float y, float fade, int alpha) {
        if (fade <= 0.01f) return 0f;
        float h = SUB_H * fade;
        int rowAlpha = HudKit.rowAlpha(alpha, fade);
        HudKit.caps(label, labelX, y, h, rowAlpha);
        HudKit.row(value, valueX, y, h, HudKit.META, UiTheme.textDim(rowAlpha));
        if (trailing != null && !trailing.isEmpty()) {
            HudKit.row(trailing, valueX + HudKit.w(value, HudKit.META) + HudKit.GAP_SM, y, h,
                    HudKit.LABEL, UiTheme.textGhost(HudKit.fade(rowAlpha, 0.9f)));
        }
        return h;
    }

    private static float axisWidth(String value) {
        return HudKit.w("X", HudKit.LABEL) + HudKit.GAP_SM + HudKit.w(value, HudKit.TEXT);
    }

    private static float subWidth(String value, String trailing) {
        float w = HudKit.w(value, HudKit.META);
        if (trailing != null && !trailing.isEmpty()) {
            w += HudKit.GAP_SM + HudKit.w(trailing, HudKit.LABEL);
        }
        return w;
    }

    private boolean overCopy() {
        if (!isChatEditMode()) return false;
        var window = mc.getWindow();
        if (window == null || window.getWidth() <= 0 || window.getHeight() <= 0) return false;
        float mx = (float) (mc.mouse.getX() * Render2D.getFixedScaledWidth() / window.getWidth());
        float my = (float) (mc.mouse.getY() * Render2D.getFixedScaledHeight() / window.getHeight());
        return HudKit.hit(mx, my, copyX, copyY, CHIP, CHIP);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || edit.get() < 0.5f) return false;
        if (!HudKit.hit((float) mouseX, (float) mouseY, copyX, copyY, CHIP, CHIP)) return false;
        mc.keyboard.setClipboard(px + " " + py + " " + pz);
        copiedAt = System.currentTimeMillis();
        flash.snap(1f);
        return true;
    }

    private void refresh(long now) {
        if (mc.player == null || mc.world == null || now - lastRefresh < REFRESH_MS) return;
        lastRefresh = now;

        int cx = (int) Math.floor(mc.player.getX());
        int cy = (int) Math.floor(mc.player.getY());
        int cz = (int) Math.floor(mc.player.getZ());
        if (cx != px || cy != py || cz != pz) {
            px = cx;
            py = cy;
            pz = cz;
            xText = String.valueOf(cx);
            yText = String.valueOf(cy);
            zText = String.valueOf(cz);
            var dimension = mc.world.getRegistryKey();
            if (dimension == World.NETHER) {
                linkLabel = "Overworld";
                linkText = (cx * 8) + " " + cy + " " + (cz * 8);
            } else if (dimension == World.OVERWORLD) {
                linkLabel = "Nether";
                linkText = Math.floorDiv(cx, 8) + " " + cy + " " + Math.floorDiv(cz, 8);
            } else {
                linkLabel = "";
                linkText = "";
            }
        }

        float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
        facingText = COMPASS[Math.round(((yaw + 360f) % 360f) / 45f) % 8];
        angleText = Math.round(yaw) + "°";

        Hud hud = hud();
        if (hud != null && hud.coordsBiome.isValue() && now - lastBiome >= BIOME_MS) {
            lastBiome = now;
            String path = mc.world.getBiome(mc.player.getBlockPos())
                    .getKey().map(key -> key.getValue().getPath()).orElse("");
            if (!path.equals(biomePath)) {
                biomePath = path;
                biomeText = pretty(path);
            }
        }
    }

    private static String pretty(String path) {
        if (path.isEmpty()) return "";
        StringBuilder out = new StringBuilder(path.length());
        boolean upper = true;
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (c == '_') {
                out.append(' ');
                upper = true;
                continue;
            }
            out.append(upper ? Character.toUpperCase(c) : c);
            upper = false;
        }
        return out.toString();
    }
}
