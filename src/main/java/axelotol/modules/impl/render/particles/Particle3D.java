package axelotol.modules.impl.render.particles;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import axelotol.util.IMinecraft;
import axelotol.modules.impl.render.worldparticles.ParticleRenderer;
import axelotol.util.ColorUtil;
import axelotol.util.math.Projection;

import java.util.concurrent.ThreadLocalRandom;

public class Particle3D implements IMinecraft {

    public enum ParticleMode {
        HEART_3D,
        STAR_3D,
        CROWN,
        DOLLAR,
        HEART,
        LIGHTNING,
        LINE,
        RHOMBUS,
        SNOWFLAKE,
        STAR,
        STAR_ALT,
        TRIANGLE,
        RANDOM
    }

    private static final ParticleMode[] RANDOM_MODES = {
            ParticleMode.HEART_3D,
            ParticleMode.STAR_3D,
            ParticleMode.CROWN,
            ParticleMode.DOLLAR,
            ParticleMode.HEART,
            ParticleMode.LIGHTNING,
            ParticleMode.LINE,
            ParticleMode.RHOMBUS,
            ParticleMode.SNOWFLAKE,
            ParticleMode.STAR,
            ParticleMode.STAR_ALT,
            ParticleMode.TRIANGLE
    };

    private static final Identifier TEXTURE_CROWN = Identifier.of("axelotol", "textures/world/crown.png");
    private static final Identifier TEXTURE_DOLLAR = Identifier.of("axelotol", "textures/world/dollar.png");
    private static final Identifier TEXTURE_HEART = Identifier.of("axelotol", "textures/world/heart.png");
    private static final Identifier TEXTURE_LIGHTNING = Identifier.of("axelotol", "textures/world/lightning.png");
    private static final Identifier TEXTURE_LINE = Identifier.of("axelotol", "textures/world/line.png");
    private static final Identifier TEXTURE_RHOMBUS = Identifier.of("axelotol", "textures/world/rhombus.png");
    private static final Identifier TEXTURE_SNOWFLAKE = Identifier.of("axelotol", "textures/world/snowflake.png");
    private static final Identifier TEXTURE_STAR = Identifier.of("axelotol", "textures/world/star.png");
    private static final Identifier TEXTURE_STAR_ALT = Identifier.of("axelotol", "textures/world/star1.png");
    private static final Identifier TEXTURE_TRIANGLE = Identifier.of("axelotol", "textures/world/triangle.png");

    private static final RenderLayer[] LAYERS = new RenderLayer[ParticleMode.values().length];

    private static final Matrix4f MAT = new Matrix4f();
    private static final Matrix4f BILLBOARD = new Matrix4f();
    private static final BlockPos.Mutable MUTABLE_POS = new BlockPos.Mutable();
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final int FADE_IN_MS = 150;
    private static final int FADE_OUT_MS = 250;

    private double x, y, z;
    private double lastX, lastY, lastZ;
    private double velocityX, velocityY, velocityZ;
    private long start;
    private float phase;
    private int color;
    private float scale;
    private long lifeTimeMs;
    private float rotation;

    private float cachedAlpha = 0.0F;
    private long lastAlphaUpdate = 0L;
    private boolean fadingOut = false;
    private long fadeOutStart;
    private long fadeOutOffset;

    private float gravityStrength = 0.04f;

    private ParticleMode actualMode = ParticleMode.HEART_3D;
    private RenderLayer textureLayer;

    public Particle3D(double x, double y, double z, double vx, double vy, double vz, int color, float scale, float maxAgeSeconds) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        this.start = System.currentTimeMillis();
        this.phase = random.nextFloat() * 100.0f;
        this.rotation = random.nextFloat() * 360.0f;
        this.x = x;
        this.y = y;
        this.z = z;
        this.lastX = x;
        this.lastY = y;
        this.lastZ = z;
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.color = color;
        this.scale = scale;
        this.lifeTimeMs = (long) (maxAgeSeconds * 1000);
    }

    public Particle3D setGravity(float gravity) {
        this.gravityStrength = gravity;
        return this;
    }

    public Particle3D setMode(ParticleMode mode) {
        if (mode == ParticleMode.RANDOM) {
            this.actualMode = RANDOM_MODES[ThreadLocalRandom.current().nextInt(RANDOM_MODES.length)];
        } else {
            this.actualMode = mode;
        }
        this.textureLayer = layer(this.actualMode);
        return this;
    }

    public void update() {
        long now = System.currentTimeMillis();

        this.lastX = this.x;
        this.lastY = this.y;
        this.lastZ = this.z;

        this.velocityY -= gravityStrength;

        if (mc.world != null && crossesBlock()) {
            if (solid(this.x + this.velocityX, this.y, this.z)) {
                this.velocityX *= -0.8;
            } else {
                this.x += this.velocityX;
            }
            if (solid(this.x, this.y + this.velocityY, this.z)) {
                this.velocityX *= 0.999;
                this.velocityZ *= 0.999;
                this.velocityY *= -0.7;
            } else {
                this.y += this.velocityY;
            }
            if (solid(this.x, this.y, this.z + this.velocityZ)) {
                this.velocityZ *= -0.8;
            } else {
                this.z += this.velocityZ;
            }
        } else {
            this.x += this.velocityX;
            this.y += this.velocityY;
            this.z += this.velocityZ;
        }

        this.velocityX /= 0.999999;
        this.velocityZ /= 0.999999;

        this.rotation += 2.0f;

        if (!fadingOut && now - this.start > lifeTimeMs) {
            fadingOut = true;
            fadeOutStart = now;
            fadeOutOffset = FADE_OUT_MS - Math.min(FADE_OUT_MS, now - this.start);
        }

        if (now - this.lastAlphaUpdate > 16L) {
            this.cachedAlpha = fadingOut ? fadeOut(now) : fadeIn(now);
            this.lastAlphaUpdate = now;
        }
    }

    private float fadeIn(long now) {
        long elapsed = now - this.start;
        return elapsed > FADE_IN_MS ? 1.0F : ease(elapsed / (float) FADE_IN_MS);
    }

    private float fadeOut(long now) {
        long elapsed = now - fadeOutStart + fadeOutOffset;
        return elapsed > FADE_OUT_MS ? 0.0F : 1.0F - ease(elapsed / (float) FADE_OUT_MS);
    }

    private static float ease(float x) {
        if (x < 0.5F) return 2.0F * x * x;
        float tail = -2.0F * x + 2.0F;
        return 1.0F - tail * tail * 0.5F;
    }

    private boolean solid(double px, double py, double pz) {
        MUTABLE_POS.set(MathHelper.floor(px), MathHelper.floor(py), MathHelper.floor(pz));
        return mc.world.getBlockState(MUTABLE_POS).isFullCube(mc.world, MUTABLE_POS);
    }

    private boolean crossesBlock() {
        return MathHelper.floor(this.x + this.velocityX) != MathHelper.floor(this.x)
                || MathHelper.floor(this.y + this.velocityY) != MathHelper.floor(this.y)
                || MathHelper.floor(this.z + this.velocityZ) != MathHelper.floor(this.z);
    }

    public boolean isDead() {
        return fadingOut && this.cachedAlpha <= 0.0F;
    }

    public boolean isVisible(Vec3d cameraPos) {
        if (fadingOut && this.cachedAlpha <= 0.0F) return false;
        double dx = x - cameraPos.x;
        double dy = y - cameraPos.y;
        double dz = z - cameraPos.z;
        if ((dx * dx + dy * dy + dz * dz) > 3600.0) return false;
        return Projection.sphereInFrustum(x, y, z, scale);
    }

    private static RenderLayer layer(ParticleMode mode) {
        int index = mode.ordinal();
        RenderLayer cached = LAYERS[index];
        if (cached != null) return cached;
        Identifier texture = texture(mode);
        if (texture == null) return null;
        RenderLayer built = ParticleRenderer.textured(texture);
        LAYERS[index] = built;
        return built;
    }

    private static Identifier texture(ParticleMode mode) {
        return switch (mode) {
            case CROWN -> TEXTURE_CROWN;
            case DOLLAR -> TEXTURE_DOLLAR;
            case HEART -> TEXTURE_HEART;
            case LIGHTNING -> TEXTURE_LIGHTNING;
            case LINE -> TEXTURE_LINE;
            case RHOMBUS -> TEXTURE_RHOMBUS;
            case SNOWFLAKE -> TEXTURE_SNOWFLAKE;
            case STAR -> TEXTURE_STAR;
            case STAR_ALT -> TEXTURE_STAR_ALT;
            case TRIANGLE -> TEXTURE_TRIANGLE;
            default -> null;
        };
    }

    public void render(Matrix4f base, float glowSize, float partialTicks,
                       Vec3d cameraPos, float cameraYaw, float cameraPitch, long now) {
        float alpha = this.cachedAlpha;
        if (alpha <= 0.0F) return;

        float relX = (float) (MathHelper.lerp(partialTicks, this.lastX, this.x) - cameraPos.x);
        float relY = (float) (MathHelper.lerp(partialTicks, this.lastY, this.y) - cameraPos.y);
        float relZ = (float) (MathHelper.lerp(partialTicks, this.lastZ, this.z) - cameraPos.z);

        boolean heart3d = actualMode == ParticleMode.HEART_3D;
        boolean star3d = actualMode == ParticleMode.STAR_3D;

        ParticleRenderer.BILLBOARD.apply(base, relX, relY, relZ, cameraYaw, cameraPitch, BILLBOARD);

        if (heart3d || star3d) {
            float rotationAnim = (float) (now % 9000L) / 9000.0F * 360.0F;
            float s = scale * 0.5f;
            MAT.set(base)
                    .translate(relX, relY, relZ)
                    .rotateY((rotationAnim + this.phase) * DEG)
                    .rotateX(rotationAnim * 0.5F * DEG)
                    .scale(s);
            ParticleModel model = heart3d ? ParticleModel.HEART : ParticleModel.STAR;
            RenderLayer layer = ParticleRenderer.model(model.getTexture());
            VertexConsumer buffer = ParticleRenderer.buffer(layer);
            model.render(buffer, MAT, color, (int) (255 * alpha));
        } else if (textureLayer != null) {
            float size = scale * 0.5f;
            int r = (color >> 16) & 0xFF;
            int g = (color >> 8) & 0xFF;
            int b = color & 0xFF;
            int a = (int) (255 * alpha);

            MAT.set(BILLBOARD).rotateZ(rotation * DEG);
            VertexConsumer buffer = ParticleRenderer.buffer(textureLayer);
            float half = size / 2.0f;
            buffer.vertex(MAT, -half, -half, 0).texture(0, 0).color(r, g, b, a);
            buffer.vertex(MAT, -half, half, 0).texture(0, 1).color(r, g, b, a);
            buffer.vertex(MAT, half, half, 0).texture(1, 1).color(r, g, b, a);
            buffer.vertex(MAT, half, -half, 0).texture(1, 0).color(r, g, b, a);
        }

        int glowCol = ColorUtil.multAlpha(color, alpha);
        float size = scale * 0.5f;
        float glow = size * glowSize * (heart3d || star3d ? 1.0f / 3.0f : 0.2f);

        VertexConsumer buffer = ParticleRenderer.glowSample();
        ParticleRenderer.drawGlow(buffer, BILLBOARD, glowCol, (int) (140.0F * alpha), glow * 0.7f);
        ParticleRenderer.drawGlow(buffer, BILLBOARD, glowCol, (int) (70.0F * alpha), glow * 1.5f);
    }
}
