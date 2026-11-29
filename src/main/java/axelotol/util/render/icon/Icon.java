package axelotol.util.render.icon;

import axelotol.util.render.font.Fonts;

public enum Icon {
    SEARCH("search"),
    CLOSE("x"),
    CHECK("check"),
    CHECK_CIRCLE("circle-check"),
    EDIT("pencil"),
    COPY("copy"),
    SAVE("save"),
    SEND("send"),
    BACK("arrow-left"),
    CHEVRON_RIGHT("chevron-right"),
    EXPAND_MORE("chevron-down"),
    ARROW_UP("chevron-up"),
    FULLSCREEN("maximize-2"),
    DRAG("move"),
    SYNC("refresh-cw"),
    LOADER("loader-circle"),
    POWER("power"),
    LOCK("lock"),
    VISIBILITY("eye"),
    VISIBILITY_OFF("eye-off"),
    INFO("info"),
    WARNING("triangle-alert"),
    SETTINGS("settings"),
    SLIDERS("sliders-horizontal"),
    STAR("star"),
    STAR_FILL("star-fill"),
    DASHBOARD("layout-dashboard"),
    GRID("layout-grid"),
    COMBAT("swords"),
    RUN("wind"),
    EXTENSION("puzzle"),
    PERSON("user"),
    GROUPS("users"),
    PALETTE("palette"),
    FOLDER("folder"),
    KEYBOARD("keyboard"),
    CODE("code-xml"),
    SHIELD("shield"),
    PSYCHOLOGY("brain"),
    CLOUD("cloud"),
    PETS("paw-print"),
    CHAT("message-square"),
    NOTIFICATIONS("bell"),
    SCIENCE("flask-conical"),
    INVENTORY("backpack"),
    PIN("map-pin"),
    TIMER("timer"),
    MUSIC("music"),
    PLAY("play"),
    MEDIA_PLAY("media-play"),
    MEDIA_PAUSE("media-pause"),
    MEDIA_NEXT("media-next"),
    MEDIA_PREV("media-prev"),
    MEDIA_VOLUME("media-volume"),
    WIFI("wifi"),
    HAND("hand"),
    RECORD("circle-dot"),
    BUILD("wrench"),
    LANGUAGE("languages");

    private final String source;
    private String glyph;

    Icon(String source) {
        this.source = source;
    }

    private String glyph() {
        if (glyph == null) glyph = Fonts.ICONS.glyph(source);
        return glyph;
    }

    public void draw(float x, float y, float size, int color) {
        if (size <= 0f || (color >>> 24) == 0) return;
        Fonts.ICONS.draw(glyph(), x, y, size, color);
    }

    public void drawCentered(float centerX, float centerY, float size, int color) {
        draw(centerX - size * 0.5f, centerY - size * 0.5f, size, color);
    }

    public void drawInBox(float boxX, float boxY, float boxWidth, float boxHeight, float size, int color) {
        draw(boxX + (boxWidth - size) * 0.5f, boxY + (boxHeight - size) * 0.5f, size, color);
    }

    public void drawInRow(float x, float rowY, float rowHeight, float size, int color) {
        draw(x, rowY + (rowHeight - size) * 0.5f, size, color);
    }

    public void drawSpinning(float centerX, float centerY, float size, int color, float degrees) {
        if (size <= 0f || (color >>> 24) == 0) return;
        Fonts.ICONS.drawRotated(glyph(), centerX - size * 0.5f, centerY - size * 0.5f, size, color,
                degrees, centerX, centerY);
    }
}
