package axelotol.util.render.font;

import java.util.HashMap;
import java.util.Map;

public final class FontRenderer {

    final FontPipeline pipeline = new FontPipeline();
    private final Map<String, FontAtlas> atlases = new HashMap<>();
    private boolean initialized;

    FontAtlas atlas(String name) {
        return atlases.computeIfAbsent(name, FontAtlas::new);
    }

    public void initialize() {
        if (initialized) return;
        atlas(Fonts.UI).load();
        initialized = true;
    }

    public boolean isInitialized() {
        return initialized;
    }

    public void invalidate() {
        initialized = false;
        atlases.values().forEach(FontAtlas::invalidate);
    }

    public void flush() {
        pipeline.flush();
    }

    public void close() {
        pipeline.close();
    }
}
