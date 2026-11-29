package axelotol.util.render.item;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import axelotol.util.render.Render2D;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public class ItemRender {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Map<SpriteKey, CachedSprite> SPRITE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Item, CachedSprite> PLAIN_CACHE = new ConcurrentHashMap<>();
    private static final Map<Item, String> ITEM_NAMES = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Boolean> CONTEXT_SCREENS = new java.util.IdentityHashMap<>();
    private static final int FORCED_GUI_SCALE = 2;
    private static final int MAX_CACHE_ENTRIES = 2048;
    private static final Random RANDOM = Random.create();
    private static final ItemRenderState REUSABLE_STATE = new ItemRenderState();
    private static final java.util.ArrayList<GuiItem> MODELS = new java.util.ArrayList<>();
    private static int modelCursor;

    public static void beginFrame() {
        modelCursor = 0;
    }

    private static GuiItem model(float alpha) {
        if (modelCursor >= 256) return new GuiItem(alpha);
        if (modelCursor == MODELS.size()) MODELS.add(new GuiItem(alpha));
        GuiItem model = MODELS.get(modelCursor++);
        model.alpha(alpha);
        return model;
    }

    private static int getCurrentGuiScale() {
        int scale = mc.options.getGuiScale().getValue();
        if (scale == 0) {
            scale = mc.getWindow().calculateScaleFactor(0, mc.forcesUnicodeFont());
        }
        return scale;
    }

    private static float getScaleCompensation() {
        return (float) FORCED_GUI_SCALE / (float) getCurrentGuiScale();
    }

    public static boolean isBlockItem(ItemStack stack) {
        return stack.getItem() instanceof BlockItem;
    }

    public static boolean isPotionItem(ItemStack stack) {
        return stack.getItem() == Items.POTION ||
                stack.getItem() == Items.SPLASH_POTION ||
                stack.getItem() == Items.LINGERING_POTION ||
                stack.getItem() == Items.TIPPED_ARROW;
    }

    public static boolean hasGlint(ItemStack stack) {
        return stack.hasGlint();
    }

    public static boolean needsContextRender(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (isBlockItem(stack) || isPotionItem(stack) || hasGlint(stack)) {
            return true;
        }
        if (item == Items.SHIELD) {
            return true;
        }
        if (item == Items.PLAYER_HEAD || item == Items.ZOMBIE_HEAD || item == Items.SKELETON_SKULL
                || item == Items.WITHER_SKELETON_SKULL || item == Items.CREEPER_HEAD
                || item == Items.DRAGON_HEAD || item == Items.PIGLIN_HEAD) {
            return true;
        }
        if (stack.get(net.minecraft.component.DataComponentTypes.PROFILE) != null) {
            return true;
        }
        if (stack.get(net.minecraft.component.DataComponentTypes.BANNER_PATTERNS) != null) {
            return true;
        }
        return false;
    }

    public static boolean canUseContext() {
        var screen = mc.currentScreen;
        if (screen == null) return true;
        if (screen instanceof net.minecraft.client.gui.screen.ChatScreen) return true;
        Class<?> type = screen.getClass();
        Boolean cached = CONTEXT_SCREENS.get(type);
        if (cached == null) {
            cached = type.getName().startsWith("axelotol.screens.");
            CONTEXT_SCREENS.put(type, cached);
        }
        return cached;
    }

    public static void drawItem(ItemStack stack, float x, float y, float scale, float alpha) {
        drawItem(stack, x, y, scale, alpha, 0xFFFFFFFF);
    }

    public static void drawItem(ItemStack stack, float x, float y, float scale, float alpha, int tintColor) {
        if (stack.isEmpty() || alpha <= 0.01f) return;

        if (needsContextRender(stack) && canUseContext()) {
            return;
        }

        Sprite sprite = getSpriteForStack(stack);
        if (sprite != null) {
            int color = applyAlpha(tintColor, alpha);
            float size = 16 * scale;
            Render2D.drawSpriteSmooth(sprite, x, y, size, size, color);
        }
    }

    public static void drawBlockItem(DrawContext context, ItemStack stack, float x, float y, float scale, float alpha) {
        drawItemWithContext(context, stack, x, y, scale, alpha);
    }

    private static void drawSprite(ItemStack stack, float x, float y, float scale, float alpha) {
        Sprite sprite = getSpriteForStack(stack);
        if (sprite != null) {
            int color = applyAlpha(0xFFFFFFFF, alpha);
            float size = 16 * scale;
            Render2D.drawSpriteSmooth(sprite, x, y, size, size, color);
        }
    }

    public static void drawItemWithContext(DrawContext context, ItemStack stack, float x, float y, float scale, float alpha) {
        if (stack.isEmpty() || alpha <= 0f) return;

        if (!needsContextRender(stack) || !canUseContext()) {
            drawSprite(stack, x, y, scale, alpha);
            return;
        }
        drawModel(context, stack, x, y, scale, alpha);
    }

    public static void drawModel(DrawContext context, ItemStack stack, float x, float y, float scale, float alpha) {
        if (stack.isEmpty() || alpha <= 0f) return;
        if (!canUseContext()) {
            drawSprite(stack, x, y, scale, alpha);
            return;
        }
        Render2D.flushBatches();

        float size = 16 * scale;
        float centerX = x + size / 2f;
        float centerY = y + size / 2f;

        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();

        matrices.translate(centerX, centerY);
        matrices.scale(scale, scale);
        matrices.translate(-8, -8);

        GuiItem model = model(alpha);
        mc.getItemModelManager().clearAndUpdate(model, stack, ItemDisplayContext.GUI, mc.world, mc.player, 0);
        if (ITEM_NAMES.size() >= MAX_CACHE_ENTRIES) ITEM_NAMES.clear();
        String itemName = ITEM_NAMES.computeIfAbsent(stack.getItem(), it -> it.getName().getString());
        context.state.addItem(new ItemGuiElementRenderState(itemName,
                new Matrix3x2f(matrices), model, 0, 0, context.scissorStack.peekLast()));

        matrices.popMatrix();
    }

    public static void drawItemCentered(ItemStack stack, float centerX, float centerY, float scale, float alpha) {
        float size = 16 * scale;
        float x = centerX - size / 2f;
        float y = centerY - size / 2f;
        drawItem(stack, x, y, scale, alpha);
    }

    public static void drawItemCenteredWithContext(DrawContext context, ItemStack stack, float centerX, float centerY, float scale, float alpha) {
        float size = 16 * scale;
        float x = centerX - size / 2f;
        float y = centerY - size / 2f;
        drawItemWithContext(context, stack, x, y, scale, alpha);
    }

    private static Sprite getSpriteForStack(ItemStack stack) {
        if (isPlain(stack)) {
            Item item = stack.getItem();
            CachedSprite plain = PLAIN_CACHE.get(item);
            if (plain != null) return plain.sprite;
            Sprite sprite = resolveSprite(stack);
            if (sprite != null) {
                if (PLAIN_CACHE.size() >= MAX_CACHE_ENTRIES) PLAIN_CACHE.clear();
                PLAIN_CACHE.put(item, new CachedSprite(sprite));
            }
            return sprite;
        }

        SpriteKey cacheKey = getCacheKey(stack);
        CachedSprite cached = SPRITE_CACHE.get(cacheKey);
        if (cached != null) return cached.sprite;

        Sprite sprite = resolveSprite(stack);
        if (sprite != null) {
            if (SPRITE_CACHE.size() >= MAX_CACHE_ENTRIES) SPRITE_CACHE.clear();
            SPRITE_CACHE.put(cacheKey, new CachedSprite(sprite));
        }
        return sprite;
    }

    private static boolean isPlain(ItemStack stack) {
        return Objects.equals(stack.get(net.minecraft.component.DataComponentTypes.ITEM_MODEL),
                stack.getItem().getComponents().get(net.minecraft.component.DataComponentTypes.ITEM_MODEL))
                && stack.get(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA) == null
                && stack.get(net.minecraft.component.DataComponentTypes.POTION_CONTENTS) == null
                && stack.get(net.minecraft.component.DataComponentTypes.DYED_COLOR) == null
                && stack.get(net.minecraft.component.DataComponentTypes.TRIM) == null;
    }

    private static Sprite resolveSprite(ItemStack stack) {
        try {
            mc.getItemModelManager().clearAndUpdate(REUSABLE_STATE, stack, ItemDisplayContext.GUI, mc.world, null, 0);
            return REUSABLE_STATE.getParticleSprite(RANDOM);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static SpriteKey getCacheKey(ItemStack stack) {
        return new SpriteKey(stack.getItem(), stack.get(net.minecraft.component.DataComponentTypes.ITEM_MODEL),
                stack.get(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA),
                stack.get(net.minecraft.component.DataComponentTypes.POTION_CONTENTS),
                stack.get(net.minecraft.component.DataComponentTypes.DYED_COLOR),
                stack.get(net.minecraft.component.DataComponentTypes.TRIM));
    }

    private static int applyAlpha(int color, float alpha) {
        int a = (int) (((color >> 24) & 0xFF) * alpha);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static void clearCache() {
        SPRITE_CACHE.clear();
        PLAIN_CACHE.clear();
        ITEM_NAMES.clear();
        MODELS.clear();
        modelCursor = 0;
    }

    private record CachedSprite(Sprite sprite) {}
    private record SpriteKey(Item item, net.minecraft.util.Identifier model, Object custom, Object potion, Object dyed, Object trim) {}
}
