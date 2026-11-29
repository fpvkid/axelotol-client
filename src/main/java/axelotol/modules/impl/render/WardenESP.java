package axelotol.modules.impl.render;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.render.Render3D;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@FunctionRegister(name = "WardenESP", category = ModuleCategory.RENDER, description = "Подсвечивает сундуки Вардена на FunTime, крикуны, сенсоры и самого Вардена")
public class WardenESP extends ModuleStructure {

    public final BooleanSetting chests = new BooleanSetting("Сундуки", "Подсвечивать сундуки и сундуки-ловушки")
            .setValue(true);

    public final BooleanSetting extraContainers = new BooleanSetting("Бочки и шалкеры", "Подсвечивать бочки и шалкеры")
            .setValue(true);

    public final BooleanSetting sculk = new BooleanSetting("Крикуны и сенсоры", "Подсвечивать скалк-крикуны и сенсоры")
            .setValue(true);

    public final BooleanSetting wardenMob = new BooleanSetting("Варден", "Подсвечивать сущность Вардена")
            .setValue(true);

    public final SliderSettings range = new SliderSettings("Радиус", "Дистанция поиска блоков")
            .range(16, 96)
            .setValue(56);

    public final ColorSetting chestColor = new ColorSetting("Цвет сундуков", "Цвет рамки сундуков")
            .value(ColorUtil.getColor(0, 230, 210, 235));

    public final BooleanSetting notify = new BooleanSetting("Уведомления", "Писать координаты найденных сундуков в чат")
            .setValue(false);

    private final List<BlockPos> foundChests = new ArrayList<>();
    private final List<BlockPos> foundSculk = new ArrayList<>();
    private final Set<BlockPos> notified = new HashSet<>();
    private final StopWatch scanTimer = new StopWatch();

    public WardenESP() {
        super();
        settings(chests, extraContainers, sculk, wardenMob, range, chestColor, notify);
    }

    public static WardenESP getInstance() {
        return Instance.get(WardenESP.class);
    }

    @Override
    public void deactivate() {
        foundChests.clear();
        foundSculk.clear();
        notified.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        foundChests.clear();
        foundSculk.clear();
        notified.clear();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!scanTimer.finished(750L)) return;
        scanTimer.reset();

        foundChests.clear();
        foundSculk.clear();
        int rad = Math.round(range.getValue());
        BlockPos origin = mc.player.getBlockPos();

        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -20; dy <= 20; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    Block b = mc.world.getBlockState(pos).getBlock();
                    if (isTargetChest(b)) {
                        foundChests.add(pos);
                        if (notify.isValue() && notified.add(pos)) {
                            Chat.info("WardenESP: сундук на " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
                        }
                    } else if (sculk.isValue() && isSculkBlock(b)) {
                        foundSculk.add(pos);
                    }
                }
            }
        }
    }

    private boolean isTargetChest(Block b) {
        if (chests.isValue() && (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.ENDER_CHEST)) {
            return true;
        }
        return extraContainers.isValue() && (b == Blocks.BARREL || b.getTranslationKey().contains("shulker_box"));
    }

    private boolean isSculkBlock(Block b) {
        return b == Blocks.SCULK_SHRIEKER || b == Blocks.SCULK_SENSOR || b == Blocks.CALIBRATED_SCULK_SENSOR;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null) return;

        int cColor = chestColor.getColor();
        for (BlockPos pos : foundChests) {
            Render3D.drawBox(new Box(pos), cColor, 2.0F, true, true, false);
        }

        int sColor = ColorUtil.getColor(175, 90, 255, 190);
        for (BlockPos pos : foundSculk) {
            Render3D.drawBox(new Box(pos), sColor, 1.5F, true, false, false);
        }

        if (wardenMob.isValue()) {
            int wColor = ColorUtil.getColor(255, 55, 75, 240);
            for (WardenEntity warden : mc.world.getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(96), e -> e.isAlive())) {
                Render3D.drawEntityESP(warden, wColor, 2.5F, true, false);
            }
        }
    }
}
