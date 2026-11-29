package axelotol.mixin;

import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.InputStream;

@Mixin(PackScreen.class)
public abstract class PackScreenMixin {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    @Shadow @Final private static Identifier UNKNOWN_PACK;

    @Inject(method = "loadPackIcon", at = @At("HEAD"), cancellable = true)
    private void axelotol$skipBrokenIcon(TextureManager textures, ResourcePackProfile profile, CallbackInfoReturnable<Identifier> cir) {
        try (ResourcePack pack = profile.createResourcePack()) {
            InputSupplier<InputStream> icon = pack.openRoot("pack.png");
            if (icon == null) return;
            try (InputStream in = icon.get()) {
                byte[] head = in.readNBytes(PNG.length);
                if (!java.util.Arrays.equals(head, PNG)) cir.setReturnValue(UNKNOWN_PACK);
            }
        } catch (Exception broken) {
            cir.setReturnValue(UNKNOWN_PACK);
        }
    }
}
