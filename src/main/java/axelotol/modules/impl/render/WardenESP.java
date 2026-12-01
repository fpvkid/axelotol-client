package axelotol.modules.impl.render;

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
import java.util.List;
import java.util.Map;

@FunctionRegister(name = "WardenESP", category = ModuleCategory.RENDER, description = "Подсветка сундуков данжа Вардена и самого Вардена сквозь стены с большим таймером")
public class WardenESP extends ModuleStructure {

    public final BooleanSetting chests = new BooleanSetting("Сундуки", "Подсвечивать сундуки сквозь стены")
            .setValue(true);

    public final BooleanSetting wardenMob = new BooleanSetting("Варден", "Подсвечивать Вардена сквозь стены")
            .setValue(true);

    public final BooleanSetting timersOverlay = new BooleanSetting("Таймер-неймтаг", "Большой неймтаг с таймером над сундуком сквозь стены")
            .setValue(true);

    public final SliderSettings tagSize = new SliderSettings("Размер таймера", "Размер текста неймтага")
            .range(6.0F, 15.0F)
            .setValue(10.0F);

    public final SliderSettings range = new SliderSettings("Радиус", "Дистанция поиска сундуков")
            .range(16, 128)
            .setValue(80);

    public final ColorSetting chestColor = new ColorSetting("Цвет сундуков", "Цвет подсветки сундуков")
            .value(ColorUtil.getColor(0, 230, 210, 235));

    private final List<BlockPos> foundChests = new ArrayList<>();
    private final Map<BlockPos, String> chestTimers = new HashMap<>();
    private final StopWatch scanTimer = new StopWatch();

    public WardenESP() {
        super();
        settings(chests, wardenMob, timersOverlay, tagSize, range, chestColor);
    }

    public static WardenESP getInstance() {
        return Instance.get(WardenESP.class);
    }

    @Override
    public void deactivate() {
        foundChests.clear();
        chestTimers.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        foundChests.clear();
        chestTimers.clear();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!scanTimer.finished(350L)) return;
        scanTimer.reset();

        foundChests.clear();
        chestTimers.clear();
        if (!chests.isValue()) return;

        int rad = Math.round(range.getValue());
        BlockPos origin = mc.player.getBlockPos();

        for (int dx = -rad; dx <= rad; dx++) {
            for (int dy = -28; dy <= 28; dy++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    Block b = mc.world.getBlockState(pos).getBlock();
                    if (b != Blocks.CHEST && b != Blocks.TRAPPED_CHEST) continue;
                    foundChests.add(pos);
                    String timer = findTimerAbove(pos);
                    if (timer != null && !timer.isEmpty()) {
                        chestTimers.put(pos, timer);
                    }
                }
            }
        }
    }

    private static final java.util.regex.Pattern TIMER_MM_SS = java.util.regex.Pattern.compile("(\\d{1,2}):(\\d{2})");
    private static final java.util.regex.Pattern TIMER_SECS = java.util.regex.Pattern.compile("(\\d+)\\s*(?:с|сек|s)\\b");

    public static int findTimerSecondsAbove(BlockPos chestPos) {
        String timer = findTimerAbove(chestPos);
        if (timer == null) return -1;
        String lower = timer.toLowerCase();
        if (lower.contains("открыт") || lower.contains("готов") || lower.contains("00:00")) {
            return 0;
        }
        java.util.regex.Matcher mmss = TIMER_MM_SS.matcher(timer);
        if (mmss.find()) {
            int mins = Integer.parseInt(mmss.group(1));
            int secs = Integer.parseInt(mmss.group(2));
            return mins * 60 + secs;
        }
        java.util.regex.Matcher sec = TIMER_SECS.matcher(lower);
        if (sec.find()) {
            return Integer.parseInt(sec.group(1));
        }
        return lower.contains("закрыт") ? 30 : -1;
    }

    public static String findTimerAbove(BlockPos chestPos) {
        if (mc.world == null || chestPos == null) return null;
        Box search = new Box(
                chestPos.getX() - 1.5, chestPos.getY() - 0.5, chestPos.getZ() - 1.5,
                chestPos.getX() + 2.5, chestPos.getY() + 5.0, chestPos.getZ() + 2.5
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

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null) return;

        if (chests.isValue()) {
            int cColor = chestColor.getColor();
            for (BlockPos pos : foundChests) {
                String timer = chestTimers.get(pos);
                int boxColor = isReadyText(timer) ? ColorUtil.getColor(85, 255, 150, 235) : cColor;
                Render3D.drawBox(new Box(pos), boxColor, 2.5F, true, true, false);
            }
        }

        if (wardenMob.isValue()) {
            int wColor = ColorUtil.getColor(255, 55, 75, 240);
            for (WardenEntity warden : mc.world.getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(128), Entity::isAlive)) {
                Render3D.drawEntityESP(warden, wColor, 2.5F, true, true);
            }
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (!timersOverlay.isValue() || mc.player == null || mc.world == null) return;
        float size = tagSize.getValue();
        float lineH = Fonts.MEDIUM.getHeight(size);

        if (chests.isValue()) {
            for (BlockPos pos : foundChests) {
                String timer = chestTimers.get(pos);
                if (timer == null || timer.isEmpty()) continue;

                Vec3d worldPos = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.65, pos.getZ() + 0.5);
                if (!Projection.isInFrontOfCamera(worldPos)) continue;
                Vec3d screen = Projection.worldSpaceToScreenSpace(worldPos);
                if (screen.z <= 0.0 || screen.z >= 1.0) continue;

                int dist = (int) Math.round(Math.sqrt(mc.player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)));
                String label = timer + "  [" + dist + "м]";
                int textColor = isReadyText(timer) ? 0xFF55FF99 : 0xFFFFD166;
                int borderColor = isReadyText(timer) ? 0x9955FF99 : 0x77FFD166;

                drawNametag((float) screen.x, (float) screen.y, label, size, lineH, textColor, borderColor);
            }
        }

        if (wardenMob.isValue()) {
            float pt = event.getPartialTicks();
            for (WardenEntity warden : mc.world.getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(128), Entity::isAlive)) {
                double px = MathHelper.lerp(pt, warden.lastX, warden.getX());
                double py = MathHelper.lerp(pt, warden.lastY, warden.getY()) + warden.getHeight() + 0.55;
                double pz = MathHelper.lerp(pt, warden.lastZ, warden.getZ());
                Vec3d worldPos = new Vec3d(px, py, pz);
                if (!Projection.isInFrontOfCamera(worldPos)) continue;
                Vec3d screen = Projection.worldSpaceToScreenSpace(worldPos);
                if (screen.z <= 0.0 || screen.z >= 1.0) continue;
                int dist = (int) Math.round(mc.player.distanceTo(warden));
                drawNametag((float) screen.x, (float) screen.y, "ВАРДЕН  [" + dist + "м]", size, lineH, 0xFFFF5578, 0x99FF5578);
            }
        }
    }

    private void drawNametag(float cx, float cy, String text, float size, float lineH, int color, int borderColor) {
        float w = Fonts.MEDIUM.getWidth(text, size);
        float padX = 6.5F;
        float padY = 2.8F;
        float x = cx - w * 0.5F;
        float y = cy - lineH * 0.5F;
        float h = lineH + padY * 2.0F;
        Render2D.rect(x - padX, y - padY, w + padX * 2.0F, h, 0xE0080A0F, 3.0F);
        Render2D.outline(x - padX, y - padY, w + padX * 2.0F, h, 1.0F, borderColor, 3.0F);
        Fonts.MEDIUM.draw(text, x, y, size, color);
    }

    private static boolean isReadyText(String timer) {
        if (timer == null) return false;
        String lower = timer.toLowerCase();
        return lower.contains("открыт") || lower.contains("готов") || lower.contains("00:00");
    }
}
