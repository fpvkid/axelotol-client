package axelotol.util.render.studio;

import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.metadata.AnimationResourceMetadata;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.DirectoryResourcePack;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import axelotol.util.config.storage.AxelotolPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

public final class TextureStudioManager {
    public static final String PACK_ID = "axelotol_studio";
    public static final Identifier PREVIEW_ID = Identifier.of("axelotol", "studio/preview");
    public static final Identifier ONION_ID = Identifier.of("axelotol", "studio/onion");
    public static final Identifier ANIM_PREVIEW_ID = Identifier.of("axelotol", "studio/anim_preview");
    public static final Identifier STRIP_ID = Identifier.of("axelotol", "studio/strip");

    public enum Category {
        ALL("Все"),
        ITEMS("Предметы"),
        BLOCKS("Блоки"),
        ENTITIES("Сущности"),
        GUI("GUI"),
        EFFECTS("Эффекты"),
        MODIFIED("Свои");

        public final String label;

        Category(String label) {
            this.label = label;
        }
    }

    public record Entry(Identifier id, String shortName, String pathHint, Category category,
                        boolean modified, boolean animated) {}

    private static final class TextureSlot {
        final Identifier id;
        final String label;
        NativeImageBackedTexture tex;

        TextureSlot(Identifier id, String label) {
            this.id = id;
            this.label = label;
        }

        void upload(NativeImage img) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null || mc.getTextureManager() == null || img == null) {
                if (img != null) img.close();
                return;
            }
            try {
                if (tex != null && tex.getImage() != null
                        && tex.getGlTexture() != null && !tex.getGlTexture().isClosed()
                        && tex.getImage().getWidth() == img.getWidth()
                        && tex.getImage().getHeight() == img.getHeight()) {
                    tex.setImage(img);
                    tex.upload();
                } else {
                    if (tex != null) {
                        try {
                            tex.close();
                        } catch (Exception ignored) {
                        }
                    }
                    tex = new NativeImageBackedTexture(() -> label, img);
                    tex.upload();
                    mc.getTextureManager().registerTexture(id, tex);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static final String PACK_META = "{\"pack\":{\"pack_format\":46,\"min_format\":1,\"max_format\":999,\"description\":\"Axelotol Texture Studio\"}}";
    private static final float[] FULL_UV = {0f, 0f, 1f, 1f};

    private static List<Entry> catalog = List.of();
    private static Set<Identifier> overrides = new HashSet<>();
    private static Set<Identifier> overrideAnimated = new HashSet<>();
    private static Set<Identifier> resourceAnimated = new HashSet<>();
    private static final TextureSlot previewSlot = new TextureSlot(PREVIEW_ID, "axelotol:studio_preview");
    private static final TextureSlot onionSlot = new TextureSlot(ONION_ID, "axelotol:studio_onion");
    private static final TextureSlot animPreviewSlot = new TextureSlot(ANIM_PREVIEW_ID, "axelotol:studio_anim_preview");
    private static final TextureSlot stripSlot = new TextureSlot(STRIP_ID, "axelotol:studio_strip");
    private static boolean scanned;

    private TextureStudioManager() {}

    public static void ensureScanned(boolean force) {
        if (scanned && !force) return;
        scanned = true;
        refreshOverrides();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getResourceManager() == null) {
            catalog = List.of();
            return;
        }
        Map<Identifier, Resource> found = mc.getResourceManager().findResources("textures",
                id -> id.getPath().endsWith(".png") && !id.getNamespace().equals("axelotol"));
        Set<Identifier> animSet = new HashSet<>();
        List<Entry> list = new ArrayList<>(found.size());
        for (Map.Entry<Identifier, Resource> pair : found.entrySet()) {
            Identifier id = pair.getKey();
            Category cat = classify(id.getPath());
            if (cat == null) continue;
            Resource res = pair.getValue();
            boolean resAnim = hasAnimationMeta(res, id);
            if (resAnim) animSet.add(id);
            boolean mod = overrides.contains(id);
            boolean anim = mod ? overrideAnimated.contains(id) : resAnim;
            list.add(new Entry(id, shortName(id.getPath()), pathHint(id), cat, mod, anim));
        }
        resourceAnimated = animSet;
        list.sort(Comparator.comparing((Entry e) -> e.modified ? 0 : 1)
                .thenComparingInt(e -> e.category.ordinal())
                .thenComparing(e -> e.shortName, String.CASE_INSENSITIVE_ORDER));
        catalog = list;
    }

    private static boolean hasAnimationMeta(Resource res, Identifier pngId) {
        if (res == null || pngId == null) return false;
        try {
            InputSupplier<InputStream> metaSup = res.getPack().open(ResourceType.CLIENT_RESOURCES, metaId(pngId));
            if (metaSup == null) return false;
            return res.getMetadata().decode(AnimationResourceMetadata.SERIALIZER).isPresent();
        } catch (Exception ignored) {
            return false;
        }
    }

    public static List<Entry> entries(Category category, String query) {
        ensureScanned(false);
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Entry> out = new ArrayList<>();
        for (Entry e : catalog) {
            boolean mod = overrides.contains(e.id);
            boolean anim = mod ? overrideAnimated.contains(e.id) : resourceAnimated.contains(e.id);
            if (category == Category.MODIFIED) {
                if (!mod) continue;
            } else if (category != Category.ALL && e.category != category) {
                continue;
            }
            if (!needle.isEmpty()) {
                if (!e.shortName.toLowerCase(Locale.ROOT).contains(needle)
                        && !e.id.toString().toLowerCase(Locale.ROOT).contains(needle)) {
                    continue;
                }
            }
            out.add(mod == e.modified && anim == e.animated
                    ? e : new Entry(e.id, e.shortName, e.pathHint, e.category, mod, anim));
        }
        return out;
    }

    public static boolean isModified(Identifier id) {
        return id != null && overrides.contains(id);
    }

    public static int overrideCount() {
        return overrides.size();
    }

    public static boolean hasOverrides() {
        refreshOverrides();
        return !overrides.isEmpty();
    }

    public static void refreshOverrides() {
        Set<Identifier> next = new HashSet<>();
        Set<Identifier> nextAnim = new HashSet<>();
        Path assets = AxelotolPaths.texturePack().resolve("assets");
        if (Files.isDirectory(assets)) {
            try (Stream<Path> walk = Files.walk(assets)) {
                walk.filter(Files::isRegularFile).forEach(file -> {
                    String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                    boolean isPng = name.endsWith(".png");
                    boolean isMeta = name.endsWith(".png.mcmeta");
                    if (!isPng && !isMeta) return;
                    Path rel = assets.relativize(file);
                    if (rel.getNameCount() < 2) return;
                    String ns = rel.getName(0).toString();
                    StringBuilder path = new StringBuilder();
                    for (int i = 1; i < rel.getNameCount(); i++) {
                        if (i > 1) path.append('/');
                        path.append(rel.getName(i).toString());
                    }
                    String relPath = path.toString();
                    if (isPng) {
                        Identifier id = Identifier.tryParse(ns, relPath);
                        if (id != null) next.add(id);
                    } else {
                        Identifier id = Identifier.tryParse(ns, relPath.substring(0, relPath.length() - ".mcmeta".length()));
                        if (id != null) nextAnim.add(id);
                    }
                });
            } catch (IOException ignored) {
            }
        }
        overrides = next;
        overrideAnimated = nextAnim;
    }

    public static Path overridePath(Identifier id) {
        return AxelotolPaths.texturePack().resolve("assets").resolve(id.getNamespace()).resolve(id.getPath());
    }

    public static Path overrideMetaPath(Identifier id) {
        return AxelotolPaths.texturePack().resolve("assets").resolve(id.getNamespace()).resolve(id.getPath() + ".mcmeta");
    }

    public static Identifier metaId(Identifier pngId) {
        return Identifier.of(pngId.getNamespace(), pngId.getPath() + ".mcmeta");
    }

    public static NativeImage loadImage(Identifier id, boolean originalOnly) {
        if (id == null) return null;
        if (!originalOnly) {
            Path local = overridePath(id);
            if (Files.isRegularFile(local)) {
                try (InputStream in = Files.newInputStream(local)) {
                    return NativeImage.read(in);
                } catch (Exception ignored) {
                }
            }
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getResourceManager() == null) return null;
        try {
            List<Resource> all = mc.getResourceManager().getAllResources(id);
            for (int i = all.size() - 1; i >= 0; i--) {
                Resource res = all.get(i);
                if (originalOnly && PACK_ID.equals(res.getPackId())) continue;
                try (InputStream in = res.getInputStream()) {
                    return NativeImage.read(in);
                } catch (Exception ignored) {
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static String loadMcmeta(Identifier id, boolean originalOnly) {
        if (id == null) return null;
        if (!originalOnly) {
            Path localMeta = overrideMetaPath(id);
            if (Files.isRegularFile(localMeta)) {
                try {
                    return Files.readString(localMeta, StandardCharsets.UTF_8);
                } catch (Exception ignored) {
                }
            }
            Path localPng = overridePath(id);
            if (Files.isRegularFile(localPng)) {
                return null;
            }
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getResourceManager() == null) return null;
        try {
            List<Resource> all = mc.getResourceManager().getAllResources(id);
            Identifier mId = metaId(id);
            for (int i = all.size() - 1; i >= 0; i--) {
                Resource res = all.get(i);
                if (originalOnly && PACK_ID.equals(res.getPackId())) continue;
                InputSupplier<InputStream> metaSup = res.getPack().open(ResourceType.CLIENT_RESOURCES, mId);
                if (metaSup != null) {
                    try (InputStream in = metaSup.get()) {
                        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    } catch (Exception ignored) {
                    }
                }
                return null;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static AnimatedTexture loadTexture(Identifier id, boolean originalOnly) {
        if (id == null) return AnimatedTexture.empty(16, 16);
        String meta = loadMcmeta(id, originalOnly);
        boolean allowStrip = !id.getPath().contains("painting");
        try (NativeImage img = loadImage(id, originalOnly)) {
            if (img == null) return AnimatedTexture.empty(16, 16);
            return AnimatedTexture.fromImage(img, meta, allowStrip);
        } catch (Exception ignored) {
            return AnimatedTexture.empty(16, 16);
        }
    }

    public static boolean saveOverride(Identifier id, AnimatedTexture tex) {
        if (id == null || tex == null) return false;
        ensurePackMeta();
        Path target = overridePath(id);
        Path metaTarget = overrideMetaPath(id);
        AxelotolPaths.ensureDirectory(target.getParent());
        try (NativeImage img = tex.toStripImage()) {
            img.writeTo(target);
            String mcmeta = tex.buildMcmetaJson();
            if (mcmeta != null && !mcmeta.isBlank()) {
                Files.writeString(metaTarget, mcmeta, StandardCharsets.UTF_8);
                overrideAnimated.add(id);
            } else {
                Files.deleteIfExists(metaTarget);
                overrideAnimated.remove(id);
            }
            overrides.add(id);
            tex.clearDirty();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean saveOverride(Identifier id, PixelCanvas canvas) {
        if (id == null || canvas == null) return false;
        ensurePackMeta();
        Path target = overridePath(id);
        AxelotolPaths.ensureDirectory(target.getParent());
        try (NativeImage img = canvas.toNativeImage()) {
            img.writeTo(target);
            overrides.add(id);
            canvas.clearDirty();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean importPng(Identifier id, Path sourcePng) {
        if (id == null || sourcePng == null || !Files.isRegularFile(sourcePng)) return false;
        ensurePackMeta();
        Path target = overridePath(id);
        AxelotolPaths.ensureDirectory(target.getParent());
        try {
            Files.copy(sourcePng, target, StandardCopyOption.REPLACE_EXISTING);
            overrides.add(id);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static boolean deleteOverride(Identifier id) {
        if (id == null) return false;
        Path target = overridePath(id);
        Path metaTarget = overrideMetaPath(id);
        try {
            boolean removed = Files.deleteIfExists(target);
            Files.deleteIfExists(metaTarget);
            overrides.remove(id);
            overrideAnimated.remove(id);
            return removed;
        } catch (IOException e) {
            return false;
        }
    }

    public static void ensurePackMeta() {
        Path pack = AxelotolPaths.texturePack();
        AxelotolPaths.ensureDirectory(pack);
        Path meta = pack.resolve("pack.mcmeta");
        if (!Files.isRegularFile(meta)) {
            try {
                Files.writeString(meta, PACK_META, StandardCharsets.UTF_8);
            } catch (IOException ignored) {
            }
        }
    }

    public static ResourcePack createPack() {
        ensurePackMeta();
        ResourcePackInfo info = new ResourcePackInfo(
                PACK_ID,
                Text.literal("Axelotol Texture Studio"),
                ResourcePackSource.BUILTIN,
                Optional.empty()
        );
        return new DirectoryResourcePack(info, AxelotolPaths.texturePack());
    }

    public static void applyToGame() {
        ensurePackMeta();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        mc.execute(() -> {
            axelotol.util.render.item.ItemRender.clearCache();
            mc.reloadResources().thenRun(() -> scanned = false);
        });
    }

    public static void uploadPreview(PixelCanvas canvas) {
        if (canvas != null) previewSlot.upload(canvas.toNativeImage());
    }

    public static void uploadOnion(PixelCanvas canvas) {
        if (canvas != null) onionSlot.upload(canvas.toNativeImage());
    }

    public static void uploadAnimPreview(PixelCanvas canvas) {
        if (canvas != null) animPreviewSlot.upload(canvas.toNativeImage());
    }

    public static void uploadStrip(AnimatedTexture tex) {
        if (tex != null) stripSlot.upload(tex.toStripImage());
    }

    public static float[] listThumbnailUv(Identifier id, boolean animated) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getTextureManager() == null || id == null) return FULL_UV;
        try {
            AbstractTexture tex = mc.getTextureManager().getTexture(id);
            if (tex == null) return FULL_UV;
            GpuTexture gl = tex.getGlTexture();
            if (gl == null || gl.isClosed()) return FULL_UV;
            int gw = gl.getWidth(0);
            int gh = gl.getHeight(0);
            if (gw > 0 && gh > gw && gh % gw == 0 && (animated || gh >= gw * 3)) {
                return new float[]{0f, 0f, 1f, (float) gw / (float) gh};
            }
        } catch (Exception ignored) {
        }
        return FULL_UV;
    }

    private static Category classify(String path) {
        if (path.startsWith("textures/item/")) return Category.ITEMS;
        if (path.startsWith("textures/block/")) return Category.BLOCKS;
        if (path.startsWith("textures/entity/") || path.startsWith("textures/models/")) return Category.ENTITIES;
        if (path.startsWith("textures/gui/")) return Category.GUI;
        if (path.startsWith("textures/particle/") || path.startsWith("textures/mob_effect/")
                || path.startsWith("textures/environment/") || path.startsWith("textures/misc/")) {
            return Category.EFFECTS;
        }
        return null;
    }

    private static String shortName(String path) {
        int slash = path.lastIndexOf('/');
        String file = slash >= 0 ? path.substring(slash + 1) : path;
        return file.endsWith(".png") ? file.substring(0, file.length() - 4) : file;
    }

    private static String pathHint(Identifier id) {
        String p = id.getPath();
        if (p.startsWith("textures/")) p = p.substring("textures/".length());
        if (p.endsWith(".png")) p = p.substring(0, p.length() - 4);
        return "minecraft".equals(id.getNamespace()) ? p : id.getNamespace() + ":" + p;
    }
}
