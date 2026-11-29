package axelotol.modules.impl.render.worldparticles;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import axelotol.util.IMinecraft;
import axelotol.util.ColorUtil;
import axelotol.util.math.Projection;
import axelotol.modules.impl.render.particles.ParticleModel;

import java.util.concurrent.ThreadLocalRandom;

public class Particle implements IMinecraft {

    public enum ParticleType {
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
        GLOW,
        RANDOM
    }

    private static final ParticleType[] RANDOM_TYPES = {
            ParticleType.HEART_3D,
            ParticleType.STAR_3D,
            ParticleType.CROWN,
            ParticleType.DOLLAR,
            ParticleType.HEART,
            ParticleType.LIGHTNING,
            ParticleType.LINE,
            ParticleType.RHOMBUS,
            ParticleType.SNOWFLAKE,
            ParticleType.STAR,
            ParticleType.STAR_ALT,
            ParticleType.TRIANGLE,
            ParticleType.GLOW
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
    private static final Identifier TEXTURE_GLOW = Identifier.of("axelotol", "textures/world/dashbloom.png");

    private static final BlockPos.Mutable MUTABLE_POS = new BlockPos.Mutable();
    private static final Matrix4f MAT = new Matrix4f();
    private static final Matrix4f GLOW_MAT = new Matrix4f();
    private static final RenderLayer[] LAYERS = new RenderLayer[ParticleType.values().length];
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final int FADE_IN_MS = 600;
    private static final int FADE_OUT_MS = 400;

    double x, y, z;
    double prevX, prevY, prevZ;
    double mX, mY, mZ;
    long start;
    float phase;
    float cachedAlpha = 0.0F;
    long lastAlphaUpdate = 0L;
    boolean fadingOut = false;
    long fadeOutStart;
    long fadeOutOffset;
    long lifeTimeMs;

    private ParticleType actualType;
    private RenderLayer textureLayer;
    private float rotation;
    private float rotationSpeed;
    private int randomColor;
    private long spawnTime;
    private boolean physicsEnabled = true;
    private float size = 0.5f;

    public Particle(double x, double y, double z, long lifeTimeMs) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        this.start = System.currentTimeMillis();
        this.spawnTime = this.start;
        this.phase = random.nextFloat() * 100.0f;
        this.x = x;
        this.y = y;
        this.z = z;
        this.prevX = x;
        this.prevY = y;
        this.prevZ = z;
        this.mX = (random.nextDouble() - 0.5) * 0.04;
        this.mY = (random.nextDouble() - 0.5) * 0.04;
        this.mZ = (random.nextDouble() - 0.5) * 0.04;
        this.lifeTimeMs = lifeTimeMs;
        this.rotation = random.nextFloat() * 360.0f;
        this.rotationSpeed = random.nextFloat() * 1.5f + 0.5f;
        this.randomColor = RANDOM_COLORS[random.nextInt(RANDOM_COLORS.length)];
        this.actualType = ParticleType.HEART_3D;
    }

    public Particle(double x, double y, double z, double mx, double my, double mz, long lifeTimeMs) {
        this(x, y, z, lifeTimeMs);
        this.mX = mx;
        this.mY = my;
        this.mZ = mz;
    }

    private static final int[] RANDOM_COLORS = {
            0xFFFF0000, 0xFFFF7F00, 0xFFFFFF00, 0xFF00FF00,
            0xFF00FFFF, 0xFF0000FF, 0xFF8B00FF, 0xFFFF00FF,
            0xFFFF1493, 0xFFFFFFFF, 0xFF00FF7F, 0xFFFF6347
    };

    public Particle setType(ParticleType type) {
        if (type == ParticleType.RANDOM) {
            this.actualType = RANDOM_TYPES[ThreadLocalRandom.current().nextInt(RANDOM_TYPES.length)];
        } else {
            this.actualType = type;
        }
        this.textureLayer = layer(this.actualType);
        return this;
    }

    private static RenderLayer layer(ParticleType type) {
        int index = type.ordinal();
        RenderLayer cached = LAYERS[index];
        if (cached != null) return cached;
        Identifier texture = getTextureForType(type);
        if (texture == null) return null;
        RenderLayer built = ParticleRenderer.textured(texture);
        LAYERS[index] = built;
        return built;
    }

    public Particle setPhysics(boolean enabled) {
        this.physicsEnabled = enabled;
        return this;
    }

    public Particle setSize(float size) {
        this.size = size;
        return this;
    }

    private static Identifier getTextureForType(ParticleType type) {
        return switch (type) {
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
            case GLOW -> TEXTURE_GLOW;
            default -> null;
        };
    }

    public boolean isVisible(Vec3d cameraPos, float radius) {
        if (this.cachedAlpha <= 0.0F) return false;
        double dx = this.x - cameraPos.x;
        double dy = this.y - cameraPos.y;
        double dz = this.z - cameraPos.z;
        if (dx * dx + dy * dy + dz * dz >= 22500.0) return false;
        return Projection.sphereInFrustum(this.x, this.y, this.z, radius);
    }

    public double getHorizontalDistanceSquaredTo(Vec3d pos) {
        double dx = this.x - pos.x;
        double dz = this.z - pos.z;
        return dx * dx + dz * dz;
    }

    public void startFadeOut() {
        if (!fadingOut) {
            fadingOut = true;
            fadeOutStart = System.currentTimeMillis();
            fadeOutOffset = 0L;
        }
    }

    public void update(long now) {
        if (mc.world == null) return;

        this.prevX = this.x;
        this.prevY = this.y;
        this.prevZ = this.z;

        double velMagSq = this.mX * this.mX + this.mY * this.mY + this.mZ * this.mZ;
        if (velMagSq > 1.0E-4 && crossesBlock()) {
            if (solid(this.x + this.mX, this.y, this.z)) {
                this.mX *= -0.8;
            } else {
                this.x = this.x + this.mX;
            }
            if (solid(this.x, this.y + this.mY, this.z)) {
                this.mY *= -0.8;
            } else {
                this.y = this.y + this.mY;
            }
            if (solid(this.x, this.y, this.z + this.mZ)) {
                this.mZ *= -0.8;
            } else {
                this.z = this.z + this.mZ;
            }
        } else {
            this.x = this.x + this.mX;
            this.y = this.y + this.mY;
            this.z = this.z + this.mZ;
        }

        this.mX *= 0.99;
        this.mY *= 0.99;
        this.mZ *= 0.99;

        if (physicsEnabled) {
            this.mY -= 0.0002;
        }

        this.rotation += this.rotationSpeed;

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
        return MathHelper.floor(this.x + this.mX) != MathHelper.floor(this.x)
                || MathHelper.floor(this.y + this.mY) != MathHelper.floor(this.y)
                || MathHelper.floor(this.z + this.mZ) != MathHelper.floor(this.z);
    }

    public boolean shouldRemove() {
        return fadingOut && this.cachedAlpha <= 0.0F;
    }

    public boolean isFadingOut() {
        return fadingOut;
    }

    public int getColor(int baseColor, boolean useRandomColor, boolean whiteOnSpawn, long now) {
        if (useRandomColor) {
            return ColorUtil.multAlpha(randomColor, cachedAlpha);
        }

        if (whiteOnSpawn) {
            long transitionDuration = 7000;
            long timeSinceSpawn = now - spawnTime;

            if (timeSinceSpawn < transitionDuration) {
                float progress = (float) timeSinceSpawn / transitionDuration;

                int targetR = (baseColor >> 16) & 0xFF;
                int targetG = (baseColor >> 8) & 0xFF;
                int targetB = baseColor & 0xFF;
                int targetA = (baseColor >> 24) & 0xFF;

                int r = (int) (255 + ((targetR - 255) * progress));
                int g = (int) (255 + ((targetG - 255) * progress));
                int b = (int) (255 + ((targetB - 255) * progress));

                int color = (targetA << 24) | (r << 16) | (g << 8) | b;
                return ColorUtil.multAlpha(color, cachedAlpha);
            }
        }

        return ColorUtil.multAlpha(baseColor, cachedAlpha);
    }

    public void render(Matrix4f base, Vec3d cameraPos, float partialTicks,
                       long now, int baseColor, float globalRotation, float cameraYaw, float cameraPitch,
                       float glowSize, boolean useRandomColor, boolean whiteOnSpawn, boolean whiteCenter) {

        float alpha = this.cachedAlpha;
        if (alpha <= 0.0F) return;

        float relX = (float) (prevX + (x - prevX) * partialTicks - cameraPos.x);
        float relY = (float) (prevY + (y - prevY) * partialTicks - cameraPos.y);
        float relZ = (float) (prevZ + (z - prevZ) * partialTicks - cameraPos.z);

        int color = getColor(baseColor, useRandomColor, whiteOnSpawn, now);
        boolean heart3d = actualType == ParticleType.HEART_3D;
        boolean star3d = actualType == ParticleType.STAR_3D;
        float itemSize = size * 0.5f;

        ParticleRenderer.BILLBOARD.apply(base, relX, relY, relZ, cameraYaw, cameraPitch, GLOW_MAT);

        if (heart3d || star3d) {
            MAT.set(base)
                    .translate(relX, relY, relZ)
                    .rotateY((globalRotation + this.phase) * DEG)
                    .rotateX(globalRotation * 0.5F * DEG)
                    .scale(itemSize);
            ParticleModel model = heart3d ? ParticleModel.HEART : ParticleModel.STAR;
            RenderLayer layer = ParticleRenderer.model(model.getTexture());
            VertexConsumer buffer = ParticleRenderer.buffer(layer);
            model.render(buffer, MAT, color, (int) (255 * alpha));
        } else if (textureLayer != null) {
            int r = (color >> 16) & 0xFF;
            int g = (color >> 8) & 0xFF;
            int b = color & 0xFF;
            int a = (int) (255 * alpha);

            MAT.set(GLOW_MAT).rotateZ(rotation * DEG);
            VertexConsumer buffer = ParticleRenderer.buffer(textureLayer);

            float half = itemSize / 2.0f;
            buffer.vertex(MAT, -half, -half, 0).texture(0, 0).color(r, g, b, a);
            buffer.vertex(MAT, -half, half, 0).texture(0, 1).color(r, g, b, a);
            buffer.vertex(MAT, half, half, 0).texture(1, 1).color(r, g, b, a);
            buffer.vertex(MAT, half, -half, 0).texture(1, 0).color(r, g, b, a);

            if (whiteCenter) {
                float centerSize = half * 0.5f;
                int whiteA = (int) (200 * alpha);
                buffer.vertex(MAT, -centerSize, -centerSize, 0.001f).texture(0, 0).color(255, 255, 255, whiteA);
                buffer.vertex(MAT, -centerSize, centerSize, 0.001f).texture(0, 1).color(255, 255, 255, whiteA);
                buffer.vertex(MAT, centerSize, centerSize, 0.001f).texture(1, 1).color(255, 255, 255, whiteA);
                buffer.vertex(MAT, centerSize, -centerSize, 0.001f).texture(1, 0).color(255, 255, 255, whiteA);
            }
        }

        float glowBase = itemSize * glowSize;
        ParticleRenderer.drawGlow(ParticleRenderer.glow(), GLOW_MAT, color,
                (int) (80.0F * alpha), glowBase * (heart3d || star3d ? 1.0f : 0.5f));
        ParticleRenderer.drawGlow(ParticleRenderer.glowSample(), GLOW_MAT, color,
                (int) (140.0F * alpha), glowBase * (heart3d || star3d ? (1.0f / 3.0f) : 0.2f));
    }
}
