package axelotol.mixin;

import com.mojang.serialization.DataResult;
import net.minecraft.resource.PackVersion;
import net.minecraft.util.dynamic.Range;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(PackVersion.Format.class)
public class PackVersionFormatMixin {
    @Shadow @Final private Optional<PackVersion> min;
    @Shadow @Final private Optional<PackVersion> max;
    @Shadow @Final private Optional<Integer> format;
    @Shadow @Final private Optional<Range<Integer>> supported;

    @Inject(method = "validate", at = @At("RETURN"), cancellable = true)
    private void relaxValidation(int maxFormat, boolean requireFormat, boolean requireSupported, String type, String field, CallbackInfoReturnable<DataResult<Range<PackVersion>>> cir) {
        if (cir.getReturnValue() != null && cir.getReturnValue().error().isPresent()) {
            if (min.isPresent() && max.isPresent()) {
                cir.setReturnValue(DataResult.success(new Range<>(min.get(), max.get())));
                return;
            }
            int fmt = format.orElse(0);
            int low = supported.map(Range::minInclusive).orElse(fmt);
            int high = supported.map(Range::maxInclusive).orElse(fmt);
            int minVal = Math.min(fmt, low);
            int maxVal = Math.max(fmt, high);
            if (minVal <= 0 && maxVal <= 0) {
                minVal = 1;
                maxVal = Math.max(maxFormat, 64);
            }
            cir.setReturnValue(DataResult.success(new Range<>(PackVersion.of(minVal, 0), PackVersion.of(Math.max(maxVal, maxFormat), 0))));
        }
    }
}
