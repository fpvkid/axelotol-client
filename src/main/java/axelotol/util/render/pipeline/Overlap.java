package axelotol.util.render.pipeline;

import axelotol.util.render.Render2D;

public final class Overlap {
    public static final int RECT = 0;
    public static final int OUTLINE = 1;
    public static final int TEXTURE = 2;
    public static final int TEXT = 3;
    public static final int ESP_BOX = 4;

    private static final BatchOrder ORDER = new BatchOrder(5, 256, Overlap::flush);

    private Overlap() {}

    public static void claim(int slot, float x, float y, float w, float h) {
        ORDER.claim(slot, x, y, w, h);
    }

    public static void reset(int slot) {
        ORDER.reset(slot);
    }

    private static void flush(int slot) {
        switch (slot) {
            case RECT -> Render2D.flushRects();
            case OUTLINE -> Render2D.flushOutlines();
            case TEXTURE -> Render2D.flushTextures();
            case ESP_BOX -> Render2D.flushEspBoxes();
            default -> Render2D.flushText();
        }
    }
}
