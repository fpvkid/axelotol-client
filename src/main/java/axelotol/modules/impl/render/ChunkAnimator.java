package axelotol.modules.impl.render;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

@FunctionRegister(
        name = "ChunkAnimator",
        category = ModuleCategory.RENDER,
        description = "Плавная анимация появления новых чанков при прогрузке"
)
public class ChunkAnimator extends ModuleStructure {
    private static ChunkAnimator instance;

    private final SelectSetting mode = new SelectSetting("Режим", "Направление появления чанков")
            .value("Снизу", "Сверху", "Горизонт", "От камеры")
            .selected("Снизу");

    private final SliderSettings duration = new SliderSettings("Длительность", "Время выезда чанка (сек)")
            .range(0.2f, 2.5f).setValue(0.85f);

    private final SliderSettings distance = new SliderSettings("Смещение", "Начальная дистанция выезда в блоках")
            .range(8f, 128f).setValue(48f);

    private final Long2LongOpenHashMap seenSections = new Long2LongOpenHashMap();
    private final Long2LongOpenHashMap lastBuildTimes = new Long2LongOpenHashMap();
    private long activeSinceNs;

    public ChunkAnimator() {
        settings(mode, duration, distance);
        instance = this;
        seenSections.defaultReturnValue(-1L);
        lastBuildTimes.defaultReturnValue(-1L);
    }

    public static ChunkAnimator getInstance() {
        return instance;
    }

    @Override
    public void activate() {
        super.activate();
        reset();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        seenSections.clear();
        lastBuildTimes.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        reset();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        reset();
    }

    public void reset() {
        seenSections.clear();
        lastBuildTimes.clear();
        activeSinceNs = System.nanoTime();
    }

    public double[] computeOffset(int ox, int oy, int oz, long latestBuildTime,
                                  double camX, double camY, double camZ) {
        if (!isState()) return null;
        long now = System.nanoTime();
        long key = ((long) ox & 0xFFFFFL) | (((long) oy & 0xFFFL) << 20) | (((long) oz & 0xFFFFFL) << 32);

        double realCamZ = mc.player != null ? mc.player.getZ() : camZ;
        long firstSeen = seenSections.get(key);
        long prevBuild = lastBuildTimes.get(key);

        if (firstSeen == -1L) {
            seenSections.put(key, now);
            lastBuildTimes.put(key, latestBuildTime);
            firstSeen = now;
        } else if (latestBuildTime > prevBuild) {
            lastBuildTimes.put(key, latestBuildTime);
            double distFromCam = Math.hypot((ox + 64.0) - camX, (oz + 64.0) - realCamZ);
            if (distFromCam > 128.0) {
                seenSections.put(key, now);
                firstSeen = now;
            }
        }

        double durNs = Math.max(0.05, duration.getValue()) * 1_000_000_000.0;
        double t = (now - firstSeen) / durNs;
        if (t >= 1.0) {
            return null;
        }
        t = Math.max(0.0, t);
        double ease = 1.0 - Math.pow(2.0, -10.0 * t);
        double inv = 1.0 - ease;
        double dist = distance.getValue() * inv;

        String m = mode.getSelected();
        if ("Сверху".equals(m)) {
            return new double[]{0.0, dist, 0.0};
        } else if ("Горизонт".equals(m) || "От камеры".equals(m)) {
            double cx = ox + 32.0 - camX;
            double cz = oz + 32.0 - realCamZ;
            double len = Math.hypot(cx, cz);
            if (len > 1e-3) {
                double dx = (cx / len) * dist;
                double dz = (cz / len) * dist;
                double dy = "От камеры".equals(m) ? -dist * 0.45 : 0.0;
                return new double[]{dx, dy, dz};
            }
        }
        return new double[]{0.0, -dist, 0.0};
    }

    public Matrix4fc transformChunkMatrix(Matrix4fc base, long sectionPos, BlockPos origin,
                                          double camX, double camY, double camZ) {
        if (!isState()) return base;
        long now = System.nanoTime();
        // Пропускаем первые 250 мс после входа в мир/включения, чтобы стартовые чанки не дёргались
        if (now - activeSinceNs < 250_000_000L) {
            seenSections.putIfAbsent(sectionPos, now - (long) (duration.getValue() * 1_000_000_000L));
            return base;
        }

        long firstSeen = seenSections.get(sectionPos);
        if (firstSeen == -1L) {
            seenSections.put(sectionPos, now);
            firstSeen = now;
        }

        double durNs = Math.max(0.05, duration.getValue()) * 1_000_000_000.0;
        double t = (now - firstSeen) / durNs;
        if (t >= 1.0) {
            return base;
        }
        t = Math.max(0.0, t);
        // Expo-out easing
        double ease = 1.0 - Math.pow(2.0, -10.0 * t);
        float inv = (float) (1.0 - ease);
        float dist = distance.getValue() * inv;

        Matrix4f out = new Matrix4f(base);
        String m = mode.getSelected();
        if ("Сверху".equals(m)) {
            out.translate(0f, dist, 0f);
        } else if ("Горизонт".equals(m) || "От камеры".equals(m)) {
            double cx = origin.getX() + 8.0 - camX;
            double cz = origin.getZ() + 8.0 - camZ;
            double len = Math.hypot(cx, cz);
            if (len > 1e-3) {
                float dx = (float) ((cx / len) * dist);
                float dz = (float) ((cz / len) * dist);
                float dy = "От камеры".equals(m) ? -dist * 0.45f : 0f;
                out.translate(dx, dy, dz);
            } else {
                out.translate(0f, -dist, 0f);
            }
        } else {
            out.translate(0f, -dist, 0f);
        }
        return out;
    }
}
