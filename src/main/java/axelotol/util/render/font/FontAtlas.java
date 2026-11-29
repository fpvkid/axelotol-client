package axelotol.util.render.font;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

final class FontAtlas {

    private static final Logger LOGGER = LoggerFactory.getLogger("FontAtlas");

    final Identifier texture;
    private final Identifier json;
    private final boolean formatted;
    private final Map<String, Face> faces = new HashMap<>();
    private Face primary = new Face();
    float width = 512f, height = 512f, range = 4f;
    private volatile boolean loaded;
    volatile int revision;

    FontAtlas(String name) {
        this.json = Identifier.of("axelotol", "fonts/" + name + ".json");
        this.texture = Identifier.of("axelotol", "fonts/" + name + ".png");
        this.formatted = !"code".equals(name);
    }

    Face face(String name) {
        load();
        Face face = name == null ? null : faces.get(name);
        return face != null ? face : primary;
    }

    void load() {
        if (loaded) return;
        synchronized (this) {
            if (loaded) return;
            try {
                read();
            } catch (IOException | RuntimeException failed) {
                LOGGER.error("Font atlas {} is unusable", json, failed);
            }
            loaded = true;
        }
    }

    void invalidate() {
        synchronized (this) {
            loaded = false;
            revision++;
        }
    }

    private void read() throws IOException {
        MinecraftClient client = MinecraftClient.getInstance();
        var resources = client.getResourceManager();
        try (InputStream in = resources.getResourceOrThrow(texture).getInputStream()) {
            NativeImage image = NativeImage.read(in);
            client.getTextureManager().registerTexture(texture,
                    new NativeImageBackedTexture(() -> "axelotol:" + texture.getPath(), image));
        }
        JsonObject root;
        try (Reader reader = new InputStreamReader(resources.getResourceOrThrow(json).getInputStream(),
                StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(reader).getAsJsonObject();
        }
        JsonObject atlas = root.getAsJsonObject("atlas");
        width = atlas.get("width").getAsFloat();
        height = atlas.get("height").getAsFloat();
        range = atlas.get("distanceRange").getAsFloat();
        boolean bottom = !atlas.has("yOrigin") || "bottom".equalsIgnoreCase(atlas.get("yOrigin").getAsString());
        faces.clear();
        if (!root.has("variants")) {
            primary = new Face(root, width, height, bottom, formatted);
            return;
        }
        for (JsonElement element : root.getAsJsonArray("variants")) {
            JsonObject variant = element.getAsJsonObject();
            faces.put(variant.get("name").getAsString(), new Face(variant, width, height, bottom, formatted));
        }
        Face strong = faces.get("semibold");
        if (strong != null) {
            for (Face face : faces.values()) {
                if (face.xHeight > 0f) face.bold = strong;
            }
        }
        primary = faces.getOrDefault("regular", primary);
    }
}
