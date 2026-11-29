package axelotol.modules.impl.combat.crystal;

import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.render.esp.LabelLayout;
import axelotol.modules.impl.render.Hud;
import axelotol.AxelotolClient;
import axelotol.screens.hud.HudKit;
import axelotol.util.ColorUtil;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.render.font.Fonts;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class CrystalView {
    private final LabelLayout layout = new LabelLayout();
    private final LabelLayout.Slot slot = new LabelLayout.Slot();
    private final List<LabelLayout.Slot> panels = new ArrayList<>();
    private BlockPos pos, previous;
    private String title = "", hit = "", self = "";
    private long seen, changed, pulse;

    public void show(BlockPos next, String title, float damage, float self, float progress) {
        long now = System.nanoTime();
        if (!next.equals(pos)) {
            previous = pos;
            pos = next;
            changed = now;
        }
        seen = now;
        this.title = title;
        hit = damage >= 0 ? String.format(Locale.ROOT, "%.1f", damage)
                : progress > 0 ? Math.round(progress * 100) + "%" : "";
        this.self = self >= 0 ? String.format(Locale.ROOT, "%.1f", self) : "";
    }

    public void sent() { pulse = System.nanoTime(); }

    public void clear() {
        pos = previous = null;
        seen = changed = pulse = 0;
    }

    private float alpha(long now) {
        return pos == null ? 0 : 1 - MathHelper.clamp((now - seen - 120_000_000L) / 260_000_000f, 0, 1);
    }

    public void draw(int color) {
        long now = System.nanoTime();
        float alpha = alpha(now);
        if (alpha <= 0) return;
        float fade = Ui.motion() ? MathHelper.clamp((now - changed) / 160_000_000f, 0, 1) : 1;
        if (previous != null && fade < 1) surface(previous, color, (1 - fade) * alpha * 0.35f);
        float flash = Ui.motion() ? 1 - MathHelper.clamp((now - pulse) / 220_000_000f, 0, 1) : 0;
        surface(pos, color, alpha * (0.78f + flash * 0.22f));
    }

    private void surface(BlockPos block, int color, float alpha) {
        double x = block.getX() + 0.5, y = block.getY() + 1.006, z = block.getZ() + 0.5;
        int center = ColorUtil.setAlpha(color, Math.round(12 * alpha));
        int fill = ColorUtil.setAlpha(color, Math.round(32 * alpha));
        int edge = ColorUtil.setAlpha(color, Math.round(155 * alpha));
        int clear = ColorUtil.setAlpha(color, 0);
        for (int i = 0; i < 36; i++) {
            int j = (i + 1) % 36, ca = i / 9, cb = j / 9;
            double a = (ca + i % 9 / 8.0) * Math.PI / 2, b = (cb + j % 9 / 8.0) * Math.PI / 2;
            double ax = Math.cos(a), az = Math.sin(a), bx = Math.cos(b), bz = Math.sin(b);
            double px = x + (ca == 0 || ca == 3 ? 0.34 : -0.34) + 0.14 * ax;
            double pz = z + (ca < 2 ? 0.34 : -0.34) + 0.14 * az;
            double qx = x + (cb == 0 || cb == 3 ? 0.34 : -0.34) + 0.14 * bx;
            double qz = z + (cb < 2 ? 0.34 : -0.34) + 0.14 * bz;
            double ix = px - 0.018 * ax, iz = pz - 0.018 * az;
            double jx = qx - 0.018 * bx, jz = qz - 0.018 * bz;
            Render3D.drawGradientQuad(x, y, z, jx, y, jz, ix, y, iz, x, y, z, center, fill, fill, center, true);
            Render3D.drawGradientQuad(ix, y, iz, jx, y, jz, qx, y, qz, px, y, pz, fill, fill, edge, edge, true);
            Render3D.drawGradientQuad(px, y, pz, qx, y, qz, qx + bx * 0.035, y, qz + bz * 0.035,
                    px + ax * 0.035, y, pz + az * 0.035, edge, edge, clear, clear, true);
        }
    }

    public void drawInfo(int color) {
        int alpha = Math.round(alpha(System.nanoTime()) * 255);
        if (alpha <= 0) return;
        Vec3d anchor = pos.toCenterPos().add(0, 0.55, 0);
        if (!Projection.isInFrontOfCamera(anchor)) return;
        Vec3d screen = Projection.worldSpaceToScreenSpace(anchor);
        if (screen.z <= 0 || screen.z >= 1) return;
        float size = Ui.size(7), small = Ui.size(6);
        float nameW = Fonts.MEDIUM.getWidth(title, size);
        float hitW = Fonts.CODE.getWidth(hit, small);
        float selfW = self.isEmpty() ? 0 : Fonts.REGULAR.getWidth("себе ", small) + Fonts.CODE.getWidth(self, small) + 6;
        float width = nameW + 10 + (hit.isEmpty() ? 0 : 8 + hitW) + selfW;
        float height = 14;
        layout.begin(Render2D.getFixedScaledWidth(), Render2D.getFixedScaledHeight(), 1);
        boolean blocked = reserveHud((float) screen.x - width / 2, (float) screen.y + 9, width, height);
        float anchorX = (float) screen.x, anchorY = (float) screen.y;
        boolean placed = blocked && layout.place(slot, anchorX + width / 2 + 14, anchorY + height + 12, anchorY + 12, width, height);
        if (!placed && blocked) placed = layout.place(slot, anchorX - width / 2 - 14, anchorY + height + 12, anchorY + 12, width, height);
        if (!placed && !layout.place(slot, anchorX, anchorY + height + 12, anchorY + 12, width, height)) return;
        float x = Ui.snap(slot.x), y = Ui.snap(slot.y);
        HudKit.plate(x, y, width, height, alpha, Ui.R);
        float cursor = x + 5;
        Fonts.MEDIUM.draw(title, cursor, y + (height - Fonts.MEDIUM.getHeight(size)) * 0.5f, size, UiTheme.text(alpha));
        cursor += nameW;
        if (hit.isEmpty()) return;
        Ui.fill(cursor + 3.5f, y + 4, 0.5f, height - 8, 0, UiTheme.line(alpha));
        cursor += 8;
        float textY = y + (height - Fonts.CODE.getHeight(small)) * 0.5f;
        Fonts.CODE.draw(hit, cursor, textY, small, ColorUtil.setAlpha(color, alpha));
        if (self.isEmpty()) return;
        cursor += hitW + 6;
        Fonts.REGULAR.draw("себе ", cursor, y + (height - Fonts.REGULAR.getHeight(small)) * 0.5f, small, UiTheme.textFaint(alpha));
        cursor += Fonts.REGULAR.getWidth("себе ", small);
        Fonts.CODE.draw(self, cursor, textY, small, UiTheme.textDim(alpha));
    }

    private boolean reserveHud(float x, float y, float width, float height) {
        Hud hud = Hud.getInstance();
        if (hud == null || !hud.isState()) return false;
        int index = 0;
        boolean blocked = false;
        for (var element : AxelotolClient.getInstance().getCore().getHudManager().getEnabledElements()) {
            if (!element.visible()) continue;
            if (index == panels.size()) panels.add(new LabelLayout.Slot());
            LabelLayout.Slot panel = panels.get(index++);
            panel.x = element.getX();
            panel.y = element.getY();
            panel.width = element.getWidth();
            panel.height = element.getHeight();
            layout.reserve(panel);
            if (x < panel.x + panel.width && x + width > panel.x && y < panel.y + panel.height && y + height > panel.y) blocked = true;
        }
        return blocked;
    }
}
