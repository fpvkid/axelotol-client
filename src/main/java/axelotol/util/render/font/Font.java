package axelotol.util.render.font;

import net.minecraft.text.Text;
import axelotol.AxelotolClient;

public final class Font {

    private final String atlasName;
    private final String faceName;
    private FontRenderer renderer;
    private FontAtlas atlas;
    private Face face;
    private int revision;

    Font(String atlasName, String faceName) {
        this.atlasName = atlasName;
        this.faceName = faceName;
    }

    private Face face() {
        if (atlas == null) {
            renderer = AxelotolClient.getInstance().getCore().getRenderCore().getFontRenderer();
            atlas = renderer.atlas(atlasName);
        }
        if (face == null || revision != atlas.revision) {
            face = atlas.face(faceName);
            revision = atlas.revision;
        }
        return face;
    }

    public void draw(String text, float x, float y, float size, int color) {
        Face resolved = face();
        renderer.pipeline.draw(atlas, resolved, text, x, y, size, color, 0f, 0f, 0f);
    }

    public void draw(Text text, float x, float y, float size, int color) {
        if (text == null) return;
        Face resolved = face();
        renderer.pipeline.draw(atlas, resolved, text.asOrderedText(), x, y, size, color);
    }

    public void drawCentered(String text, float x, float y, float size, int color) {
        draw(text, x - getWidth(text, size) * 0.5f, y, size, color);
    }

    public void drawTracked(String text, float x, float y, float size, int color, float tracking) {
        Face resolved = face();
        renderer.pipeline.draw(atlas, resolved, text, x, y, size, color, 0f, 0f, 0f, tracking);
    }

    public float getWidthTracked(String text, float size, float tracking) {
        if (text == null || text.isEmpty()) return 0f;
        return (face().width(text) + tracking * (text.codePointCount(0, text.length()) - 1)) * size;
    }

    public void drawRotated(String text, float x, float y, float size, int color,
                            float degrees, float pivotX, float pivotY) {
        Face resolved = face();
        renderer.pipeline.draw(atlas, resolved, text, x, y, size, color, degrees, pivotX, pivotY);
    }

    public float getWidth(String text, float size) {
        return face().width(text) * size;
    }

    public float getWidth(Text text, float size) {
        return text == null ? 0f : face().width(text.asOrderedText()) * size;
    }

    public float getHeight(float size) {
        return face().lineHeight * size;
    }

    public int revision() {
        face();
        return revision;
    }

    public String clip(String text, float maxWidth, float size, String ellipsis) {
        return face().clip(text, maxWidth, size, ellipsis);
    }

    public String glyph(String icon) {
        return face().icon(icon);
    }
}
