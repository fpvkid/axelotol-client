package axelotol.util.render.studio;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import axelotol.util.config.storage.AxelotolPaths;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;

public final class CustomCapeStore {
    public static final Identifier TEXTURE = Identifier.of("axelotol", "textures/studio/cape.png");
    public static final AssetInfo.TextureAssetInfo ASSET = new AssetInfo.TextureAssetInfo(Identifier.of("axelotol", "studio/cape"));
    private static final AssetInfo.TextureAssetInfo DEFAULT = new AssetInfo.TextureAssetInfo(Identifier.of("axelotol", "capes/cape"));
    private static volatile BufferedImage saved;
    private static CompletableFuture<BufferedImage> loading;
    private static NativeImageBackedTexture gpu;
    private static BufferedImage uploaded;

    private CustomCapeStore() {}

    public static synchronized void warmup() {
        if (loading != null) return;
        loading = CompletableFuture.supplyAsync(() -> {
            Path file = file();
            if (!Files.isRegularFile(file)) return null;
            try {
                BufferedImage image = CapeArt.read(file);
                CapeArt.face(image, false);
                return saved = image;
            } catch (IOException | IllegalArgumentException error) {
                return null;
            }
        });
    }

    public static Path file() {
        return AxelotolPaths.textures().resolve("cape.png");
    }

    public static AssetInfo.TextureAssetInfo asset() {
        warmup();
        BufferedImage image = saved;
        if (image == null) return DEFAULT;
        if (uploaded != image || gpu == null || gpu.getGlTexture() == null || gpu.getGlTexture().isClosed()) {
            gpu = upload(TEXTURE, gpu, image);
            uploaded = image;
        }
        return ASSET;
    }

    public static CompletableFuture<BufferedImage> load() {
        warmup();
        return loading;
    }

    public static void save(BufferedImage image) throws IOException {
        Path file = file();
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "cape-", ".png");
        try {
            if (!ImageIO.write(image, "PNG", tmp.toFile())) throw new IOException("Не удалось сохранить PNG");
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            saved = image;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public static NativeImageBackedTexture upload(Identifier id, NativeImageBackedTexture texture, BufferedImage image) {
        NativeImage nativeImage = new NativeImage(image.getWidth(), image.getHeight(), true);
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            nativeImage.setColorArgb(x, y, image.getRGB(x, y));
        }
        if (texture != null && texture.getImage() != null && texture.getGlTexture() != null && !texture.getGlTexture().isClosed()
                && texture.getImage().getWidth() == image.getWidth() && texture.getImage().getHeight() == image.getHeight()) {
            texture.setImage(nativeImage);
            texture.upload();
            return texture;
        }
        NativeImageBackedTexture next = new NativeImageBackedTexture(() -> id.toString(), nativeImage);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, next);
        return next;
    }
}
