package axelotol.util.render.studio;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import axelotol.util.render.Render2D;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

public enum StudioIcons {
    BRUSH,
    ERASER,
    FILL,
    LINE,
    PICKER,
    PAN,
    TINT,
    OUTLINE,
    FLIP_H,
    FLIP_V,
    ROTATE,
    CLEAR,
    ONION,
    STRIP;

    private static final int CELL = 64;
    private static final Identifier ATLAS_ID = Identifier.of("axelotol", "studio/icons");
    private static NativeImageBackedTexture atlasTexture;

    public void drawInBox(float bx, float by, float bw, float bh, float size, int color) {
        if (size <= 0f || (color >>> 24) == 0) return;
        ensureUploaded();
        int count = values().length;
        float u0 = (float) ordinal() / count;
        float u1 = (float) (ordinal() + 1) / count;
        float x = bx + (bw - size) * 0.5f;
        float y = by + (bh - size) * 0.5f;
        Render2D.textureSmooth(ATLAS_ID, x, y, size, size, u0, 0f, u1, 1f, color);
    }

    public static void ensureUploaded() {
        if (atlasTexture != null && atlasTexture.getGlTexture() != null && !atlasTexture.getGlTexture().isClosed()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getTextureManager() == null) return;
        StudioIcons[] all = values();
        int w = CELL * all.length;
        int h = CELL;
        BufferedImage buf = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = buf.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(Color.WHITE);

        for (int i = 0; i < all.length; i++) {
            Graphics2D sub = (Graphics2D) g.create(i * CELL, 0, CELL, CELL);
            float scale = CELL / 24f;
            sub.scale(scale, scale);
            sub.setStroke(new BasicStroke(2.15f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            sub.setColor(Color.WHITE);
            drawGlyph(sub, all[i]);
            sub.dispose();
        }
        g.dispose();

        NativeImage img = new NativeImage(w, h, true);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setColorArgb(x, y, buf.getRGB(x, y));
            }
        }
        if (atlasTexture != null) {
            try {
                atlasTexture.close();
            } catch (Exception ignored) {
            }
        }
        atlasTexture = new NativeImageBackedTexture(() -> "axelotol:studio_icons", img);
        atlasTexture.upload();
        mc.getTextureManager().registerTexture(ATLAS_ID, atlasTexture);
    }

    private static void drawGlyph(Graphics2D g, StudioIcons icon) {
        switch (icon) {
            case BRUSH -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(17.5f, 3.5f);
                p.lineTo(20.5f, 6.5f);
                p.lineTo(8.5f, 18.5f);
                p.lineTo(4f, 20f);
                p.lineTo(5.5f, 15.5f);
                p.closePath();
                g.draw(p);
                g.draw(new Line2D.Float(14.5f, 6.5f, 17.5f, 9.5f));
            }
            case ERASER -> {
                GeneralPath p = new GeneralPath();
                p.moveTo(7f, 20f);
                p.lineTo(3.5f, 16.5f);
                p.lineTo(14.5f, 5.5f);
                p.lineTo(20.5f, 11.5f);
                p.lineTo(12f, 20f);
                p.closePath();
                g.draw(p);
                g.draw(new Line2D.Float(9.5f, 10.5f, 15.5f, 16.5f));
                g.draw(new Line2D.Float(12f, 20f, 20.5f, 20f));
            }
            case FILL -> {
                GeneralPath bucket = new GeneralPath();
                bucket.moveTo(11f, 3.5f);
                bucket.lineTo(18f, 10.5f);
                bucket.lineTo(10.5f, 18f);
                bucket.lineTo(3.5f, 11f);
                bucket.closePath();
                g.draw(bucket);
                g.draw(new Line2D.Float(8.5f, 6f, 11.5f, 3f));
                GeneralPath drop = new GeneralPath();
                drop.moveTo(19f, 13.5f);
                drop.curveTo(21.2f, 16.2f, 21.5f, 17.8f, 21.5f, 18.6f);
                drop.curveTo(21.5f, 20f, 20.4f, 21f, 19f, 21f);
                drop.curveTo(17.6f, 21f, 16.5f, 20f, 16.5f, 18.6f);
                drop.curveTo(16.5f, 17.8f, 16.8f, 16.2f, 19f, 13.5f);
                drop.closePath();
                g.fill(drop);
            }
            case LINE -> {
                g.draw(new Line2D.Float(6.2f, 17.8f, 17.8f, 6.2f));
                g.fill(new Ellipse2D.Float(3.5f, 16.5f, 4f, 4f));
                g.fill(new Ellipse2D.Float(16.5f, 3.5f, 4f, 4f));
            }
            case PICKER -> {
                GeneralPath tube = new GeneralPath();
                tube.moveTo(13.5f, 7.5f);
                tube.lineTo(5.5f, 15.5f);
                tube.lineTo(4f, 20f);
                tube.lineTo(8.5f, 18.5f);
                tube.lineTo(16.5f, 10.5f);
                g.draw(tube);
                g.draw(new Line2D.Float(12f, 6f, 18f, 12f));
                GeneralPath bulb = new GeneralPath();
                bulb.moveTo(14.5f, 7f);
                bulb.lineTo(17.2f, 4.3f);
                bulb.curveTo(18.2f, 3.3f, 19.8f, 3.3f, 20.6f, 4.2f);
                bulb.curveTo(21.5f, 5f, 21.5f, 6.6f, 20.5f, 7.6f);
                bulb.lineTo(17.8f, 10.3f);
                g.draw(bulb);
            }
            case PAN -> {
                g.draw(new Line2D.Float(12f, 3.5f, 12f, 20.5f));
                g.draw(new Line2D.Float(3.5f, 12f, 20.5f, 12f));
                GeneralPath top = new GeneralPath();
                top.moveTo(9.2f, 6.3f);
                top.lineTo(12f, 3.5f);
                top.lineTo(14.8f, 6.3f);
                g.draw(top);
                GeneralPath bot = new GeneralPath();
                bot.moveTo(9.2f, 17.7f);
                bot.lineTo(12f, 20.5f);
                bot.lineTo(14.8f, 17.7f);
                g.draw(bot);
                GeneralPath left = new GeneralPath();
                left.moveTo(6.3f, 9.2f);
                left.lineTo(3.5f, 12f);
                left.lineTo(6.3f, 14.8f);
                g.draw(left);
                GeneralPath right = new GeneralPath();
                right.moveTo(17.7f, 9.2f);
                right.lineTo(20.5f, 12f);
                right.lineTo(17.7f, 14.8f);
                g.draw(right);
            }
            case TINT -> {
                GeneralPath drop = new GeneralPath();
                drop.moveTo(12f, 3.5f);
                drop.curveTo(16.5f, 9.2f, 18.5f, 12.2f, 18.5f, 14.8f);
                drop.curveTo(18.5f, 18.4f, 15.6f, 21f, 12f, 21f);
                drop.curveTo(8.4f, 21f, 5.5f, 18.4f, 5.5f, 14.8f);
                drop.curveTo(5.5f, 12.2f, 7.5f, 9.2f, 12f, 3.5f);
                drop.closePath();
                g.draw(drop);
                g.draw(new Arc2D.Float(8.5f, 11.5f, 7f, 6.5f, 210f, 60f, Arc2D.OPEN));
            }
            case OUTLINE -> {
                g.draw(new RoundRectangle2D.Float(3.5f, 3.5f, 17f, 17f, 3.5f, 3.5f));
                g.fill(new RoundRectangle2D.Float(8.2f, 8.2f, 7.6f, 7.6f, 1.8f, 1.8f));
            }
            case FLIP_H -> {
                g.draw(new Line2D.Float(12f, 3.5f, 12f, 20.5f));
                GeneralPath left = new GeneralPath();
                left.moveTo(8.5f, 6f);
                left.lineTo(3.5f, 18f);
                left.lineTo(8.5f, 18f);
                left.closePath();
                g.fill(left);
                GeneralPath right = new GeneralPath();
                right.moveTo(15.5f, 6f);
                right.lineTo(20.5f, 18f);
                right.lineTo(15.5f, 18f);
                right.closePath();
                g.draw(right);
            }
            case FLIP_V -> {
                g.draw(new Line2D.Float(3.5f, 12f, 20.5f, 12f));
                GeneralPath top = new GeneralPath();
                top.moveTo(6f, 8.5f);
                top.lineTo(18f, 3.5f);
                top.lineTo(18f, 8.5f);
                top.closePath();
                g.fill(top);
                GeneralPath bot = new GeneralPath();
                bot.moveTo(6f, 15.5f);
                bot.lineTo(18f, 20.5f);
                bot.lineTo(18f, 15.5f);
                bot.closePath();
                g.draw(bot);
            }
            case ROTATE -> {
                g.draw(new Arc2D.Float(4.5f, 4.5f, 15f, 15f, 35f, 290f, Arc2D.OPEN));
                GeneralPath head = new GeneralPath();
                head.moveTo(15.5f, 5f);
                head.lineTo(19.5f, 5f);
                head.lineTo(19.5f, 9f);
                g.draw(head);
            }
            case CLEAR -> {
                g.draw(new Line2D.Float(4f, 6.5f, 20f, 6.5f));
                g.draw(new Line2D.Float(9f, 6.5f, 9.8f, 4f));
                g.draw(new Line2D.Float(9.8f, 4f, 14.2f, 4f));
                g.draw(new Line2D.Float(14.2f, 4f, 15f, 6.5f));
                GeneralPath body = new GeneralPath();
                body.moveTo(6f, 6.5f);
                body.lineTo(7.2f, 19.5f);
                body.lineTo(16.8f, 19.5f);
                body.lineTo(18f, 6.5f);
                g.draw(body);
                g.draw(new Line2D.Float(10f, 10.5f, 10f, 16f));
                g.draw(new Line2D.Float(14f, 10.5f, 14f, 16f));
            }
            case ONION -> {
                g.setColor(new Color(255, 255, 255, 130));
                g.draw(new RoundRectangle2D.Float(3.5f, 3.5f, 11.5f, 11.5f, 2.5f, 2.5f));
                g.setColor(Color.WHITE);
                g.draw(new RoundRectangle2D.Float(9f, 9f, 11.5f, 11.5f, 2.5f, 2.5f));
            }
            case STRIP -> {
                g.draw(new RoundRectangle2D.Float(6f, 3f, 12f, 18f, 2.2f, 2.2f));
                g.draw(new Line2D.Float(6f, 9f, 18f, 9f));
                g.draw(new Line2D.Float(6f, 15f, 18f, 15f));
            }
        }
    }
}
