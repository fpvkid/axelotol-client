package axelotol.util.render.font;

final class Glyph {

    final float left, top, width, height, advance;
    final float u0, v0, u1, v1;

    Glyph(float left, float top, float width, float height, float advance,
          float u0, float v0, float u1, float v1) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        this.advance = advance;
        this.u0 = u0;
        this.v0 = v0;
        this.u1 = u1;
        this.v1 = v1;
    }

    boolean visible() {
        return width > 0f && height > 0f;
    }
}
