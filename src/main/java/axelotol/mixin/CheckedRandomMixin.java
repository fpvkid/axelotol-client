package axelotol.mixin;

import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.GaussianGenerator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

import java.util.concurrent.atomic.AtomicLong;

@Mixin(CheckedRandom.class)
public class CheckedRandomMixin {
    @Shadow
    @Final
    private AtomicLong seed;

    @Shadow
    @Final
    private GaussianGenerator gaussianGenerator;

    @Overwrite
    public int next(int bits) {
        long l, m;
        do {
            l = this.seed.get();
            m = (l * 25214903917L + 11L) & 281474976710655L;
        } while (!this.seed.compareAndSet(l, m));
        return (int) (m >>> (48 - bits));
    }

    @Overwrite
    public void setSeed(long seed) {
        this.seed.set((seed ^ 25214903917L) & 281474976710655L);
        if (this.gaussianGenerator != null) {
            this.gaussianGenerator.reset();
        }
    }

    @Overwrite
    public synchronized double nextGaussian() {
        return this.gaussianGenerator.next();
    }
}
