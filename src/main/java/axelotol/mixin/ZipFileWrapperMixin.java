package axelotol.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;

@Mixin(targets = "net.minecraft.resource.ZipResourcePack$ZipFileWrapper")
public class ZipFileWrapperMixin {

    @Shadow
    private File file;

    @Shadow
    private ZipFile zip;

    @Shadow
    private boolean closed;

    @Inject(method = "open", at = @At("HEAD"), cancellable = true)
    private void onOpen(CallbackInfoReturnable<ZipFile> cir) throws IOException {
        if (this.closed) {
            throw new IOException("Already closed");
        }
        if (this.zip == null) {
            try {

                this.zip = new ZipFile(this.file, StandardCharsets.UTF_8);
            } catch (IOException e) {
                try {

                    this.zip = new ZipFile(this.file, Charset.forName("Cp1251"));
                } catch (IOException ex) {
                    try {

                        this.zip = new ZipFile(this.file, Charset.defaultCharset());
                    } catch (IOException ex2) {

                        throw e;
                    }
                }
            }
        }
        if (this.zip != null) {
            cir.setReturnValue(this.zip);
        }
    }
}
