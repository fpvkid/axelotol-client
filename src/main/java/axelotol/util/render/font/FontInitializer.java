package axelotol.util.render.font;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import axelotol.AxelotolClient;

public class FontInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("FontInitializer");
    private static boolean registered = false;
    private static boolean initialized = false;

    public static void register() {
        if (registered) return;
        registered = true;

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!initialized && client.getResourceManager() != null && client.getWindow() != null) {
                try {
                    FontRenderer fontRenderer = AxelotolClient.getInstance().getCore().getRenderCore().getFontRenderer();
                    if (fontRenderer != null && !fontRenderer.isInitialized()) {
                        fontRenderer.initialize();
                        initialized = true;
                    }
                } catch (Exception e) {
                    LOGGER.error("Failed to initialize fonts", e);
                }
            }
        });

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.of("axelotol", "font_cache_reset");
            }

            @Override
            public void reload(ResourceManager manager) {
                VanillaLines.clear();
                initialized = false;
                try {
                    FontRenderer fontRenderer = AxelotolClient.getInstance().getCore().getRenderCore().getFontRenderer();
                    if (fontRenderer != null) fontRenderer.invalidate();
                } catch (Exception e) {
                    LOGGER.error("Failed to invalidate fonts on resource reload", e);
                }
            }
        });
    }

    public static boolean isInitialized() {
        return initialized;
    }
}
