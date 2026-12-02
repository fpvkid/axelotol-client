package axelotol.modules.impl.render;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.BlockBreakingEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.render.Render3D;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

@FunctionRegister(
        name = "BlockBreakFX",
        category = ModuleCategory.RENDER,
        description = "Свечение трещин, сжатие и разлёт осколков при ломании блоков"
)
public class BlockBreakFX extends ModuleStructure {
    private final SelectSetting style = new SelectSetting("Стиль", "Эффект разрушения блока")
            .value("Осколки + Сжатие", "Сжатие", "Только осколки")
            .selected("Осколки + Сжатие");

    private final BooleanSetting matchBlockColor = new BooleanSetting("Цвет блока", "Автоматически подбирает цвет под ломаемый блок")
            .setValue(true);

    private final ColorSetting color = new ColorSetting("Цвет", "Цвет свечения и осколков")
            .value(0xFF60CDFF).visible(() -> !matchBlockColor.isValue());

    private final BooleanSetting miningGlow = new BooleanSetting("Свечение при ломании", "Пульсирующая подсветка блока во время копания")
            .setValue(true);

    private final SliderSettings duration = new SliderSettings("Длительность", "Время анимации распада (сек)")
            .range(0.2f, 1.0f).setValue(0.48f);

    private final SliderSettings shardCount = new SliderSettings("Осколки", "Количество 3D-осколков при разрушении")
            .range(4f, 24f).setValue(12f).visible(() -> !style.isSelected("Сжатие"));

    private final List<BrokenBlock> activeFx = new ArrayList<>();
    private final Random rng = new Random();

    private BlockPos miningPos;
    private int miningColor = 0xFF60CDFF;
    private long lastMiningNs;

    public BlockBreakFX() {
        settings(style, matchBlockColor, color, miningGlow, duration, shardCount);
    }

    @Override
    public void deactivate() {
        super.deactivate();
        activeFx.clear();
        miningPos = null;
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        activeFx.clear();
        miningPos = null;
    }

    @EventHandler
    public void onBlockBreaking(BlockBreakingEvent event) {
        if (!isState() || mc.world == null) return;
        BlockPos pos = event.blockPos();
        if (pos == null) return;
        if (miningPos != null && !miningPos.equals(pos)) {
            checkAndSpawnIfBroken(miningPos, miningColor);
        }
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isAir()) {
            miningPos = pos.toImmutable();
            miningColor = resolveColor(state, pos);
            lastMiningNs = System.nanoTime();
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState() || mc.world == null) return;
        if (miningPos != null) {
            if (checkAndSpawnIfBroken(miningPos, miningColor)) {
                miningPos = null;
            } else if (System.nanoTime() - lastMiningNs > 350_000_000L) {
                miningPos = null;
            }
        }
    }

    private boolean checkAndSpawnIfBroken(BlockPos pos, int col) {
        if (mc.world == null) return false;
        if (mc.world.getBlockState(pos).isAir()) {
            spawnBreakEffect(pos, col);
            return true;
        }
        return false;
    }

    private int resolveColor(BlockState state, BlockPos pos) {
        if (matchBlockColor.isValue() && mc.world != null) {
            int mapCol = state.getMapColor(mc.world, pos).color;
            if (mapCol != 0) {
                return 0xFF000000 | mapCol;
            }
        }
        return color.getColor() | 0xFF000000;
    }

    private void spawnBreakEffect(BlockPos pos, int col) {
        int count = style.isSelected("Сжатие") ? 0 : Math.max(4, (int) shardCount.getValue());
        List<Shard> shards = new ArrayList<>(count);
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        for (int i = 0; i < count; i++) {
            double ox = (rng.nextDouble() - 0.5) * 0.6;
            double oy = (rng.nextDouble() - 0.5) * 0.6;
            double oz = (rng.nextDouble() - 0.5) * 0.6;
            double vx = ox * 3.4 + (rng.nextDouble() - 0.5) * 1.4;
            double vy = 1.2 + rng.nextDouble() * 2.2;
            double vz = oz * 3.4 + (rng.nextDouble() - 0.5) * 1.4;
            double size = 0.08 + rng.nextDouble() * 0.09;
            shards.add(new Shard(cx + ox, cy + oy, cz + oz, vx, vy, vz, size));
        }
        activeFx.add(new BrokenBlock(pos, col, System.nanoTime(), shards));
        if (activeFx.size() > 32) {
            activeFx.remove(0);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (!isState() || mc.world == null) return;
        long now = System.nanoTime();

        if (miningGlow.isValue() && miningPos != null && (now - lastMiningNs) < 220_000_000L) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(now * 1e-8 * 1.4);
            int aLine = (int) (130 + 110 * pulse);
            int aFill = (int) (24 + 34 * pulse);
            int rgb = miningColor & 0x00FFFFFF;
            Box box = new Box(miningPos).expand(0.004 + 0.008 * pulse);
            Render3D.drawBox(box, rgb | (aFill << 24), 1.5f, false, true, false);
            Render3D.drawBox(box, rgb | (aLine << 24), 1.8f, true, false, false);
        }

        double durSec = Math.max(0.15, duration.getValue());
        double durNs = durSec * 1_000_000_000.0;
        boolean drawShrink = !style.isSelected("Только осколки");
        boolean drawShards = !style.isSelected("Сжатие");

        Iterator<BrokenBlock> it = activeFx.iterator();
        while (it.hasNext()) {
            BrokenBlock fx = it.next();
            double t = (now - fx.startNs) / durNs;
            if (t >= 1.0) {
                it.remove();
                continue;
            }
            double dt = t * durSec;
            double ease = 1.0 - Math.pow(2.0, -8.0 * t);
            float fade = (float) (1.0 - t * t);
            int rgb = fx.color & 0x00FFFFFF;

            if (drawShrink) {
                double half = 0.5 * (1.0 - ease);
                if (half > 0.015) {
                    double cx = fx.pos.getX() + 0.5;
                    double cy = fx.pos.getY() + 0.5 - ease * 0.14;
                    double cz = fx.pos.getZ() + 0.5;
                    Box b = new Box(cx - half, cy - half, cz - half, cx + half, cy + half, cz + half);
                    int fillA = Math.max(8, (int) (75 * fade));
                    int lineA = Math.max(12, (int) (210 * fade));
                    Render3D.drawBox(b, rgb | (fillA << 24), 1.4f, false, true, false);
                    Render3D.drawBox(b, rgb | (lineA << 24), 1.8f, true, false, false);
                }
            }

            if (drawShards) {
                int shardFill = Math.max(10, (int) (140 * fade));
                int shardLine = Math.max(16, (int) (230 * fade));
                for (int i = 0; i < fx.shards.size(); i++) {
                    Shard s = fx.shards.get(i);
                    double sx = s.x + s.vx * dt;
                    double sy = s.y + s.vy * dt - 4.9 * dt * dt;
                    double sz = s.z + s.vz * dt;
                    double hs = s.size * (0.45 + 0.55 * fade);
                    Box sb = new Box(sx - hs, sy - hs, sz - hs, sx + hs, sy + hs, sz + hs);
                    Render3D.drawBox(sb, rgb | (shardFill << 24), 1.2f, false, true, false);
                    Render3D.drawBox(sb, rgb | (shardLine << 24), 1.4f, true, false, false);
                }
            }
        }
    }

    private record Shard(double x, double y, double z, double vx, double vy, double vz, double size) {}

    private record BrokenBlock(BlockPos pos, int color, long startNs, List<Shard> shards) {}
}
