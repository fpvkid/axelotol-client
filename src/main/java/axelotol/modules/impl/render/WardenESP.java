package axelotol.modules.impl.render;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DrawEvent;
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
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.render.font.Fonts;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@FunctionRegister(name = "WardenESP", category = ModuleCategory.RENDER, description = "Подсвечивает сундуки данжа Вардена на FunTime и рисует большой неймтаг-таймер сквозь стены")
public class WardenESP extends ModuleStructure {

    public final BooleanSetting onlyWithTimer = new BooleanSetting("Только с таймером", "Игнорировать обычные сундуки без голограммы-таймера")
            .setValue(true);

    public final BooleanSetting chests = new BooleanSetting("Сундуки", "Подсвечивать сундуки данжа Вардена")
            .setValue(true);

    public final BooleanSetting extraContainers = new BooleanSetting("Бочки и шалкеры", "Подсвечивать бочки и шалкеры с таймером")
            .setValue(true);

    public final BooleanSetting timersOverlay = new BooleanSetting("Неймтаг-таймеры", "Большой неймтаг с таймером и дистанцией сквозь стены")
            .setValue(true);

    public final SliderSettings tagSize = new SliderSettings("Размер таймера", "Размер текста неймтага над сундуком")
            .range(6.0F, 14.0F)
            .setValue(9.5F);

    public final BooleanSetting sculk = new BooleanSetting("Крикуны и сенсоры", "Подсвечивать скалк-крикуны и сенсоры")
            .setValue(true);

    public final BooleanSetting wardenMob = new BooleanSetting("Варден", "Подсвечивать сущность Вардена")
            .setValue(true);

    public final SliderSettings range = new SliderSettings("Радиус", "Дистанция поиска")
            .range(16, 128)
            .setValue(64);

    public final ColorSetting chestColor = new ColorSetting("Цвет сундуков", "Цвет рамки сундуков")
            .value(ColorUtil.getColor(0, 230, 210, 235));

    public final BooleanSetting notify = new BooleanSetting("Уведомления", "Писать координаты найденных сундуков в чат")
            .setValue(false);

    private final List<BlockPos> foundChests = new ArrayList<>();
    private final List<BlockPos> foundSculk = new ArrayList<>();
    private final Map<BlockPos, String> chestTimers = new HashMap<>();
    private final Set<BlockPos> notified = new HashSet<>();
    private final StopWatch scanTimer = new StopWatch();

    public WardenESP() {
        super();
        settings(onlyWithTimer, chests, extraContainers, timersOverlay, tagSize, sculk, wardenMob, range, chestColor, notify);
    }

    public static WardenESP getInstance() {
        return Instance.get(WardenESP.class);
    }

    @Override
    public void deactivate() {
        foundChests.clear();
        foundSculk.clear();
        chestTimers.clear();
        notified.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        foundChests.clear();
        foundSculk.clear();
        chestTimers.clear();
        notified.clear();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!scanTimer.finished(400L)) return;
        scanTimer.reset();

        foundChests.clear();
        foundSculk.clear();
        chestTimers.clear();

        int rad = Math.round(range.getValue());
        BlockPos origin = mc.player.getBlockPos();

        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -24; dy <= 24; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    Block b = mc.world.getBlockState(pos).getBlock();
                    if (isTargetChest(b)) {
                        String timer = findTimerAbove(pos);
                        if (onlyWithTimer.isValue() && (timer == null || timer.isEmpty())) {
                            continue;
                        }
                        foundChests.add(pos);
                        if (timer != null && !timer.isEmpty()) {
                            chestTimers.put(pos, timer);
                        }
                        if (notify.isValue() && notified.add(pos)) {
                            String extra = timer != null ? " (" + timer + ")" : "";
                            Chat.info("WardenESP: сундук " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + extra);
                        }
                    } else if (sculk.isValue() && isSculkBlock(b)) {
                        foundSculk.add(pos);
                    }
                }
            }
        }
    }

    public static String findTimerAbove(BlockPos chestPos) {
        if (mc.world == null || chestPos == null) return null;
        Box search = new Box(
                chestPos.getX() - 1.5, chestPos.getY() - 0.5, chestPos.getZ() - 1.5,
                chestPos.getX() + 2.5, chestPos.getY() + 4.8, chestPos.getZ() + 2.5
        );
        String bestText = null;
        double bestDist = Double.MAX_VALUE;

        for (Entity e : mc.world.getOtherEntities(null, search, ent -> ent instanceof ArmorStandEntity || ent instanceof DisplayEntity.TextDisplayEntity)) {
            String text = extractHologramText(e);
            if (text == null || text.isBlank()) continue;
            double d = e.squaredDistanceTo(chestPos.getX() + 0.5, chestPos.getY() + 1.5, chestPos.getZ() + 0.5);
            if (d < bestDist) {
                bestDist = d;
                bestText = text;
            }
        }
        return bestText;
    }

    private static String extractHologramText(Entity e) {
        Text raw = null;
        if (e instanceof DisplayEntity.TextDisplayEntity td) {
            raw = td.getText();
        } else if (e instanceof ArmorStandEntity && e.hasCustomName()) {
            raw = e.getCustomName();
        }
        if (raw == null) return null;
        String stripped = Formatting.strip(raw.getString());
        if (stripped == null) return null;
        stripped = stripped.trim().replaceAll("\\s+", " ");
        return stripped.isEmpty() ? null : stripped;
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
            String timer = chestTimers.get(pos);
            int boxColor = isReadyText(timer) ? ColorUtil.getColor(85, 255, 150, 235) : cColor;
            Render3D.drawBox(new Box(pos), boxColor, 2.5F, true, true, false);
        }

        int sColor = ColorUtil.getColor(175, 90, 255, 190);
        for (BlockPos pos : foundSculk) {
            Render3D.drawBox(new Box(pos), sColor, 1.5F, true, false, false);
        }

        if (wardenMob.isValue()) {
            int wColor = ColorUtil.getColor(255, 55, 75, 240);
            for (WardenEntity warden : mc.world.getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(128), Entity::isAlive)) {
                Render3D.drawEntityESP(warden, wColor, 2.5F, true, false);
            }
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (!timersOverlay.isValue() || mc.player == null || mc.world == null) return;
        float size = tagSize.getValue();
        float lineH = Fonts.MEDIUM.getHeight(size);

        for (BlockPos pos : foundChests) {
            String timer = chestTimers.get(pos);
            if (onlyWithTimer.isValue() && (timer == null || timer.isEmpty())) continue;

            Vec3d worldPos = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.65, pos.getZ() + 0.5);
            Vec3d screen = Projection.worldSpaceToScreenSpace(worldPos);
            if (screen.z <= 0.0 || screen.z >= 1.0) continue;

            int dist = (int) Math.round(Math.sqrt(mc.player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)));
            String label = timer != null ? (timer + "  [" + dist + "м]") : ("Сундук  [" + dist + "м]");
            int textColor = isReadyText(timer) ? 0xFF55FF99 : (timer != null ? 0xFFFFD166 : 0xFFE0E0E0);
            int borderColor = isReadyText(timer) ? 0x8855FF99 : 0x55FFD166;

            drawNametag((float) screen.x, (float) screen.y, label, size, lineH, textColor, borderColor);
        }

        if (wardenMob.isValue()) {
            float pt = event.getPartialTicks();
            for (WardenEntity warden : mc.world.getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(128), Entity::isAlive)) {
                double px = MathHelper.lerp(pt, warden.lastX, warden.getX());
                double py = MathHelper.lerp(pt, warden.lastY, warden.getY()) + warden.getHeight() + 0.55;
                double pz = MathHelper.lerp(pt, warden.lastZ, warden.getZ());
                Vec3d screen = Projection.worldSpaceToScreenSpace(new Vec3d(px, py, pz));
                if (screen.z <= 0.0 || screen.z >= 1.0) continue;
                int dist = (int) Math.round(mc.player.distanceTo(warden));
                drawNametag((float) screen.x, (float) screen.y, "ВАРДЕН  [" + dist + "м]", size, lineH, 0xFFFF5578, 0x88FF5578);
            }
        }
    }

    private void drawNametag(float cx, float cy, String text, float size, float lineH, int color, int borderColor) {
        float w = Fonts.MEDIUM.getWidth(text, size);
        float padX = 6.0F;
        float padY = 2.5F;
        float x = cx - w * 0.5F;
        float y = cy - lineH * 0.5F;
        float h = lineH + padY * 2.0F;
        Render2D.rect(x - padX, y - padY, w + padX * 2.0F, h, 0xDC080A0F, 3.0F);
        Render2D.outline(x - padX, y - padY, w + padX * 2.0F, h, 1.0F, borderColor, 3.0F);
        Fonts.MEDIUM.draw(text, x, y, size, color);
    }

    private static boolean isReadyText(String timer) {
        if (timer == null) return false;
        String lower = timer.toLowerCase();
        return lower.contains("открыт") || lower.contains("готов") || lower.contains("00:00");
    }
}
