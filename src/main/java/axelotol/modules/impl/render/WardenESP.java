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
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.ColorUtil;
import axelotol.util.Instance;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.item.ItemRender;
import axelotol.util.timer.StopWatch;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@FunctionRegister(name = "WardenESP", category = ModuleCategory.RENDER, description = "Подсветка сундуков данжа Вардена и самого Вардена с настраиваемой плашкой")
public class WardenESP extends ModuleStructure {

    private static final Pattern TIMER_MM_SS = Pattern.compile("(\\d{1,2}):(\\d{2})");
    private static final Pattern TIMER_MIN_SEC = Pattern.compile("(\\d+)\\s*(?:м|мин|m)\\s*(\\d+)\\s*(?:с|сек|s)");
    private static final Pattern TIMER_MINS = Pattern.compile("(\\d+)\\s*(?:м|мин|m)\\b");
    private static final Pattern TIMER_SECS = Pattern.compile("(\\d+)\\s*(?:с|сек|s)\\b");
    private static final ItemStack CHEST_ICON = new ItemStack(Items.CHEST);

    private static final class ChestEntry {
        final BlockPos pos;
        final Vec3d renderCenter;
        final String timer;
        final int seconds;

        ChestEntry(BlockPos pos, Vec3d renderCenter, String timer, int seconds) {
            this.pos = pos;
            this.renderCenter = renderCenter;
            this.timer = timer;
            this.seconds = seconds;
        }
    }

    public final BooleanSetting chests = new BooleanSetting("Сундуки", "Подсвечивать сундуки сквозь стены")
            .setValue(true);

    public final BooleanSetting wardenMob = new BooleanSetting("Варден", "Подсвечивать Вардена сквозь стены")
            .setValue(true);

    public final BooleanSetting timersOverlay = new BooleanSetting("Плашка таймера", "Красивая плашка с таймером над сундуком")
            .setValue(true);

    public final SelectSetting plateStyle = new SelectSetting("Стиль плашки", "Оформление 2D-плашки")
            .value("Стекло", "Тёмная", "Акцент")
            .selected("Стекло")
            .visible(timersOverlay::isValue);

    public final BooleanSetting showIcon = new BooleanSetting("Иконка", "Показывать иконку сундука на плашке")
            .setValue(true)
            .visible(timersOverlay::isValue);

    public final BooleanSetting showDistance = new BooleanSetting("Дистанция", "Показывать дистанцию до цели")
            .setValue(true)
            .visible(timersOverlay::isValue);

    public final BooleanSetting showProgressBar = new BooleanSetting("Полоска таймера", "Полоска оставшегося времени на плашке")
            .setValue(true)
            .visible(timersOverlay::isValue);

    public final BooleanSetting hideOriginalNametag = new BooleanSetting("Скрывать оригинал", "Скрывать оригинальный неймтаг/голограмму таймера")
            .setValue(true)
            .visible(timersOverlay::isValue);

    public final SliderSettings tagSize = new SliderSettings("Размер текста", "Размер шрифта на плашке")
            .range(7.0F, 14.0F)
            .setValue(9.5F)
            .visible(timersOverlay::isValue);

    public final SliderSettings plateRadius = new SliderSettings("Скругление", "Скругление углов плашки")
            .range(2.0F, 8.0F)
            .setValue(4.5F)
            .visible(timersOverlay::isValue);

    public final SliderSettings plateOpacity = new SliderSettings("Прозрачность", "Непрозрачность фона плашки (%)")
            .range(40, 100)
            .setValue(88)
            .visible(timersOverlay::isValue);

    public final SliderSettings range = new SliderSettings("Радиус", "Дистанция поиска сундуков")
            .range(16, 256)
            .setValue(80);

    public final ColorSetting chestColor = new ColorSetting("Цвет ожидания", "Цвет сундуков и плашки на таймере")
            .value(ColorUtil.getColor(255, 209, 102, 235));

    public final ColorSetting readyColor = new ColorSetting("Цвет готовности", "Цвет открытых сундуков")
            .value(ColorUtil.getColor(85, 255, 150, 240));

    public final ColorSetting wardenColor = new ColorSetting("Цвет Вардена", "Цвет подсветки и плашки Вардена")
            .value(ColorUtil.getColor(255, 85, 120, 240));

    private static final class HologramSample {
        final int entityId;
        final double x;
        final double y;
        final double z;
        final String text;
        final int secs;

        HologramSample(int entityId, double x, double y, double z, String text, int secs) {
            this.entityId = entityId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.text = text;
            this.secs = secs;
        }
    }

    private static final class PendingIcon {
        final float x;
        final float y;
        final float scale;
        final float alpha;

        PendingIcon(float x, float y, float scale, float alpha) {
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.alpha = alpha;
        }
    }

    private final List<ChestEntry> foundChests = new ArrayList<>();
    private final List<HologramSample> hologramScratch = new ArrayList<>();
    private final List<PendingIcon> pendingIcons = new ArrayList<>();
    private final List<WardenEntity> cachedWardens = new ArrayList<>();
    private final Set<Integer> hiddenHologramIds = new HashSet<>();
    private final Map<BlockPos, Integer> maxTimerSeen = new HashMap<>();
    private final Map<BlockPos, Long> chestUnlockAt = new HashMap<>();
    private final StopWatch scanTimer = new StopWatch();
    private int wardenCacheAge = Integer.MIN_VALUE;

    public WardenESP() {
        super();
        settings(chests, wardenMob, timersOverlay, plateStyle, showIcon, showDistance, showProgressBar, hideOriginalNametag,
                tagSize, plateRadius, plateOpacity, range, chestColor, readyColor, wardenColor);
    }

    public static WardenESP getInstance() {
        return Instance.get(WardenESP.class);
    }

    @Override
    public void deactivate() {
        foundChests.clear();
        hologramScratch.clear();
        pendingIcons.clear();
        cachedWardens.clear();
        hiddenHologramIds.clear();
        maxTimerSeen.clear();
        chestUnlockAt.clear();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        foundChests.clear();
        hologramScratch.clear();
        pendingIcons.clear();
        cachedWardens.clear();
        hiddenHologramIds.clear();
        maxTimerSeen.clear();
        chestUnlockAt.clear();
        wardenCacheAge = Integer.MIN_VALUE;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!scanTimer.finished(300L)) return;
        scanTimer.reset();

        foundChests.clear();
        if (!chests.isValue()) return;

        int rad = Math.round(range.getValue());
        BlockPos origin = mc.player.getBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        int minY = Math.max(mc.world.getBottomY(), oy - 28);
        int maxY = Math.min(mc.world.getTopYInclusive(), oy + 28);
        int radSq = rad * rad;
        int chunkRad = (rad + 15) >> 4;
        int centerCx = ox >> 4;
        int centerCz = oz >> 4;
        long now = System.currentTimeMillis();

        // Один запрос сущностей по всему радиусу вместо запроса на каждый сундук
        collectHolograms(ox, oy, oz, rad + 4);

        Set<BlockPos> seenHalves = new HashSet<>();
        for (int cx = centerCx - chunkRad; cx <= centerCx + chunkRad; cx++) {
            for (int cz = centerCz - chunkRad; cz <= centerCz + chunkRad; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) continue;
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                ChunkSection[] sections = chunk.getSectionArray();
                int baseX = cx << 4;
                int baseZ = cz << 4;
                for (int sIdx = 0; sIdx < sections.length; sIdx++) {
                    ChunkSection section = sections[sIdx];
                    if (section.isEmpty()) continue;
                    int sectionY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(sIdx));
                    if (sectionY > maxY || sectionY + 15 < minY) continue;
                    if (!section.hasAny(state -> isDungeonChest(state.getBlock()))) continue;
                    int yStart = Math.max(sectionY, minY) - sectionY;
                    int yEnd = Math.min(sectionY + 15, maxY) - sectionY;
                    for (int ly = yStart; ly <= yEnd; ly++) {
                        int wy = sectionY + ly;
                        for (int lx = 0; lx < 16; lx++) {
                            int wx = baseX + lx;
                            int dx = wx - ox;
                            if (dx * dx > radSq) continue;
                            for (int lz = 0; lz < 16; lz++) {
                                int wz = baseZ + lz;
                                int dz = wz - oz;
                                if (dx * dx + dz * dz > radSq) continue;
                                BlockState state = section.getBlockState(lx, ly, lz);
                                if (!isDungeonChest(state.getBlock())) continue;

                                BlockPos pos = new BlockPos(wx, wy, wz);
                                if (!seenHalves.add(pos)) continue;

                                Vec3d center = resolveChestCenter(pos, state, seenHalves);
                                String timer = matchHologramTimer(center.x, center.y + 1.0, center.z);
                                int secs = parseTimerSeconds(timer);
                                if (secs > 0) {
                                    maxTimerSeen.merge(pos, secs, Math::max);
                                    chestUnlockAt.put(pos, now + secs * 1000L);
                                } else if (secs == 0) {
                                    maxTimerSeen.remove(pos);
                                    chestUnlockAt.put(pos, now);
                                } else if (chestUnlockAt.containsKey(pos)) {
                                    long remMs = chestUnlockAt.get(pos) - now;
                                    secs = remMs <= 0L ? 0 : (int) ((remMs + 999L) / 1000L);
                                    timer = formatTimer(secs);
                                }
                                foundChests.add(new ChestEntry(pos, center, timer, secs));
                            }
                        }
                    }
                }
            }
        }
    }

    private Vec3d resolveChestCenter(BlockPos pos, BlockState state, Set<BlockPos> seenHalves) {
        if (state.contains(ChestBlock.CHEST_TYPE) && state.contains(ChestBlock.FACING)) {
            ChestType type = state.get(ChestBlock.CHEST_TYPE);
            if (type != ChestType.SINGLE) {
                Direction facing = state.get(ChestBlock.FACING);
                Direction neighborDir = type == ChestType.LEFT ? facing.rotateYClockwise() : facing.rotateYCounterclockwise();
                BlockPos other = pos.offset(neighborDir);
                seenHalves.add(other);
                return new Vec3d((pos.getX() + other.getX()) * 0.5 + 0.5, pos.getY() + 0.5, (pos.getZ() + other.getZ()) * 0.5 + 0.5);
            }
        }
        return Vec3d.ofCenter(pos);
    }

    private static boolean isDungeonChest(Block b) {
        return b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST;
    }

    public static int findTimerSecondsAbove(BlockPos chestPos) {
        return parseTimerSeconds(findTimerAbove(chestPos));
    }

    private void collectHolograms(int ox, int oy, int oz, int r) {
        hologramScratch.clear();
        hiddenHologramIds.clear();
        Box all = new Box(ox - r, oy - 30, oz - r, ox + r + 1, oy + 34, oz + r + 1);
        for (Entity e : mc.world.getOtherEntities(null, all,
                ent -> ent instanceof ArmorStandEntity || ent instanceof DisplayEntity.TextDisplayEntity || ent.hasCustomName())) {
            String text = extractHologramText(e);
            if (text == null || text.isBlank()) continue;
            hologramScratch.add(new HologramSample(e.getId(), e.getX(), e.getY(), e.getZ(), text, parseTimerSeconds(text)));
        }
    }

    private String matchHologramTimer(double cx, double cy, double cz) {
        String bestTimer = null;
        double bestTimerDist = Double.MAX_VALUE;
        String bestAny = null;
        double bestAnyDist = Double.MAX_VALUE;
        for (int i = 0, n = hologramScratch.size(); i < n; i++) {
            HologramSample s = hologramScratch.get(i);
            double dx = s.x - cx;
            double dz = s.z - cz;
            if (dx * dx + dz * dz > 6.25) continue;
            double dy = s.y - cy;
            if (dy < -1.8 || dy > 5.0) continue;
            hiddenHologramIds.add(s.entityId);
            double d = dx * dx + dy * dy + dz * dz;
            if (s.secs >= 0) {
                if (d < bestTimerDist) {
                    bestTimerDist = d;
                    bestTimer = s.text;
                }
            } else if (d < bestAnyDist) {
                bestAnyDist = d;
                bestAny = s.text;
            }
        }
        return bestTimer != null ? bestTimer : bestAny;
    }

    public static boolean shouldHideHologram(Entity entity) {
        if (entity == null) return false;
        WardenESP inst = getInstance();
        if (inst == null || !inst.isState() || !inst.timersOverlay.isValue() || !inst.hideOriginalNametag.isValue()) {
            return false;
        }
        if (!(entity instanceof ArmorStandEntity || entity instanceof DisplayEntity.TextDisplayEntity)) {
            return false;
        }
        if (inst.hiddenHologramIds.contains(entity.getId())) {
            return true;
        }
        String text = extractHologramText(entity);
        if (text == null || text.isBlank()) return false;
        if (parseTimerSeconds(text) >= 0) {
            return true;
        }
        double ex = entity.getX();
        double ey = entity.getY();
        double ez = entity.getZ();
        for (int i = 0, n = inst.foundChests.size(); i < n; i++) {
            Vec3d c = inst.foundChests.get(i).renderCenter;
            double dx = ex - c.x;
            double dz = ez - c.z;
            double dy = ey - c.y;
            if (dx * dx + dz * dz <= 6.25 && dy >= -1.0 && dy <= 5.5) {
                return true;
            }
        }
        return false;
    }

    private List<WardenEntity> getWardensCached() {
        if (mc.player == null || mc.world == null) return List.of();
        if (wardenCacheAge != mc.player.age) {
            wardenCacheAge = mc.player.age;
            cachedWardens.clear();
            double expand = Math.max(128.0, range.getValue());
            cachedWardens.addAll(mc.world.getEntitiesByClass(
                    WardenEntity.class, mc.player.getBoundingBox().expand(expand), Entity::isAlive));
        }
        return cachedWardens;
    }

    private static String formatTimer(int secs) {
        if (secs <= 0) return "Открыт";
        int mins = secs / 60;
        int rem = secs % 60;
        char[] buf = new char[5];
        buf[0] = (char) ('0' + (mins / 10) % 10);
        buf[1] = (char) ('0' + (mins % 10));
        buf[2] = ':';
        buf[3] = (char) ('0' + (rem / 10));
        buf[4] = (char) ('0' + (rem % 10));
        return new String(buf);
    }

    private static int parseTimerSeconds(String timer) {
        if (timer == null) return -1;
        String lower = timer.toLowerCase();
        if (lower.contains("открыт") || lower.contains("готов") || lower.contains("00:00")) {
            return 0;
        }
        Matcher mmss = TIMER_MM_SS.matcher(timer);
        if (mmss.find()) {
            int mins = Integer.parseInt(mmss.group(1));
            int secs = Integer.parseInt(mmss.group(2));
            return mins * 60 + secs;
        }
        Matcher minSec = TIMER_MIN_SEC.matcher(lower);
        if (minSec.find()) {
            int mins = Integer.parseInt(minSec.group(1));
            int secs = Integer.parseInt(minSec.group(2));
            return mins * 60 + secs;
        }
        Matcher minsOnly = TIMER_MINS.matcher(lower);
        if (minsOnly.find()) {
            return Integer.parseInt(minsOnly.group(1)) * 60;
        }
        Matcher sec = TIMER_SECS.matcher(lower);
        if (sec.find()) {
            return Integer.parseInt(sec.group(1));
        }
        return lower.contains("закрыт") ? 30 : -1;
    }

    public static String findTimerAbove(BlockPos chestPos) {
        if (mc.world == null || chestPos == null) return null;
        Box search = new Box(
                chestPos.getX() - 2.2, chestPos.getY() - 0.5, chestPos.getZ() - 2.2,
                chestPos.getX() + 3.2, chestPos.getY() + 6.0, chestPos.getZ() + 3.2
        );
        String bestTimerText = null;
        double bestTimerDist = Double.MAX_VALUE;
        String bestAnyText = null;
        double bestAnyDist = Double.MAX_VALUE;

        for (Entity e : mc.world.getOtherEntities(null, search,
                ent -> ent instanceof ArmorStandEntity || ent instanceof DisplayEntity.TextDisplayEntity || ent.hasCustomName())) {
            String text = extractHologramText(e);
            if (text == null || text.isBlank()) continue;
            double d = e.squaredDistanceTo(chestPos.getX() + 0.5, chestPos.getY() + 1.5, chestPos.getZ() + 0.5);
            if (parseTimerSeconds(text) >= 0) {
                if (d < bestTimerDist) {
                    bestTimerDist = d;
                    bestTimerText = text;
                }
            } else if (d < bestAnyDist) {
                bestAnyDist = d;
                bestAnyText = text;
            }
        }
        return bestTimerText != null ? bestTimerText : bestAnyText;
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
            int waitCol = chestColor.getColor();
            int readyCol = readyColor.getColor();
            for (ChestEntry entry : foundChests) {
                int boxColor = entry.seconds == 0 ? readyCol : waitCol;
                Render3D.drawBox(new Box(entry.pos), boxColor, 2.2F, true, true, false);
            }
        }

        if (wardenMob.isValue()) {
            int wColor = wardenColor.getColor();
            for (WardenEntity warden : getWardensCached()) {
                Render3D.drawEntityESP(warden, wColor, 2.4F, true, true);
            }
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (!timersOverlay.isValue() || mc.player == null || mc.world == null) return;
        DrawContext context = event.getDrawContext();
        float size = tagSize.getValue();
        float lineH = Fonts.MEDIUM.getHeight(size);
        pendingIcons.clear();
        int[] blurBudget = {4};

        if (chests.isValue()) {
            long now = System.currentTimeMillis();
            for (int i = 0, n = foundChests.size(); i < n; i++) {
                ChestEntry entry = foundChests.get(i);
                Vec3d worldPos = entry.renderCenter.add(0.0, 1.15, 0.0);
                if (!Projection.isInFrontOfCamera(worldPos)) continue;
                Vec3d screen = Projection.worldSpaceToScreenSpace(worldPos);
                if (screen.z <= 0.0 || screen.z >= 1.0) continue;

                int liveSecs = entry.seconds;
                String liveTimer = entry.timer;
                Long cachedUnlock = chestUnlockAt.get(entry.pos);
                if (cachedUnlock != null) {
                    long remMs = cachedUnlock - now;
                    liveSecs = remMs <= 0L ? 0 : (int) ((remMs + 999L) / 1000L);
                    if (liveTimer == null || liveTimer.isEmpty() || liveSecs >= 0) {
                        liveTimer = formatTimer(liveSecs);
                    }
                }

                boolean hasTimer = liveTimer != null && !liveTimer.isEmpty();
                boolean ready = hasTimer && (liveSecs == 0 || isReadyText(liveTimer));
                int accent = ready ? readyColor.getColor() : chestColor.getColor();
                String mainText = !hasTimer ? "Сундук" : (ready ? "Открыт" : liveTimer);
                int dist = (int) Math.round(mc.player.getEyePos().distanceTo(entry.renderCenter));
                String distText = showDistance.isValue() ? dist + "м" : null;

                float progress = -1.0F;
                if (showProgressBar.isValue() && hasTimer && liveSecs >= 0) {
                    int maxSecs = Math.max(liveSecs, maxTimerSeen.getOrDefault(entry.pos, Math.max(liveSecs, 30)));
                    progress = maxSecs <= 0 ? 1.0F : MathHelper.clamp(1.0F - (liveSecs / (float) maxSecs), 0.05F, 1.0F);
                }

                drawPlate((float) screen.x, (float) screen.y, mainText, distText,
                        size, lineH, accent, showIcon.isValue(), progress, blurBudget);
            }
        }

        if (wardenMob.isValue()) {
            float pt = event.getPartialTicks();
            int wAccent = wardenColor.getColor();
            List<WardenEntity> wardens = getWardensCached();
            for (int i = 0, n = wardens.size(); i < n; i++) {
                WardenEntity warden = wardens.get(i);
                double px = MathHelper.lerp(pt, warden.lastX, warden.getX());
                double py = MathHelper.lerp(pt, warden.lastY, warden.getY()) + warden.getHeight() + 0.55;
                double pz = MathHelper.lerp(pt, warden.lastZ, warden.getZ());
                Vec3d worldPos = new Vec3d(px, py, pz);
                if (!Projection.isInFrontOfCamera(worldPos)) continue;
                Vec3d screen = Projection.worldSpaceToScreenSpace(worldPos);
                if (screen.z <= 0.0 || screen.z >= 1.0) continue;

                int dist = (int) Math.round(mc.player.distanceTo(warden));
                String distText = showDistance.isValue() ? dist + "м" : null;
                drawPlate((float) screen.x, (float) screen.y, "Варден", distText,
                        size, lineH, wAccent, false, -1.0F, blurBudget);
            }
        }

        // Второй проход: рисуем все иконки сундуков одним батчем после плашек и текста
        for (int i = 0, n = pendingIcons.size(); i < n; i++) {
            PendingIcon icon = pendingIcons.get(i);
            ItemRender.drawItemWithContext(context, CHEST_ICON, icon.x, icon.y, icon.scale, icon.alpha);
        }
    }

    private void drawPlate(float cx, float cy, String mainText, String distText,
                           float size, float lineH, int accentColor, boolean withChestIcon, float progress, int[] blurBudget) {
        int bgAlpha = MathHelper.clamp(Math.round(plateOpacity.getValue() * 2.55F), 80, 255);
        float radius = plateRadius.getValue();
        float padX = 6.5F;
        float padY = 3.5F;
        float iconSize = withChestIcon ? Math.max(10.0F, lineH + 1.0F) : 0.0F;
        float iconGap = withChestIcon ? 4.0F : 0.0F;
        float dotSize = withChestIcon ? 0.0F : 4.5F;
        float dotGap = withChestIcon ? 0.0F : 5.0F;

        String sep = " · ";
        float mainW = Fonts.MEDIUM.getWidth(mainText, size);
        float sepW = distText != null ? Fonts.MEDIUM.getWidth(sep, size) : 0.0F;
        float distW = distText != null ? Fonts.MEDIUM.getWidth(distText, size) : 0.0F;
        float barH = progress >= 0.0F ? 2.0F : 0.0F;
        float barGap = progress >= 0.0F ? 3.0F : 0.0F;

        float contentW = iconSize + iconGap + dotSize + dotGap + mainW + sepW + distW;
        float boxW = contentW + padX * 2.0F;
        float boxH = lineH + padY * 2.0F + barGap + barH;
        float x = Math.round(cx - boxW * 0.5F);
        float y = Math.round(cy - boxH * 0.5F);

        Ui.softShadow(x, y, boxW, boxH, radius, (int) (bgAlpha * 0.55F), 3.0F);

        String style = plateStyle.getSelected();
        if ("Стекло".equals(style) && blurBudget[0] > 0) {
            blurBudget[0]--;
            Ui.glass(x, y, boxW, boxH, radius, bgAlpha);
        } else if ("Акцент".equals(style)) {
            int tintedBg = ColorUtil.getColor(
                    (accentColor >> 16) & 0xFF,
                    (accentColor >> 8) & 0xFF,
                    accentColor & 0xFF,
                    Math.round(bgAlpha * 0.22F)
            );
            Render2D.rect(x, y, boxW, boxH, ColorUtil.getColor(12, 14, 20, bgAlpha), radius);
            Render2D.rect(x, y, boxW, boxH, tintedBg, radius);
        } else {
            Render2D.rect(x, y, boxW, boxH, ColorUtil.getColor(10, 12, 17, bgAlpha), radius);
        }

        int borderCol = ColorUtil.getColor(
                (accentColor >> 16) & 0xFF,
                (accentColor >> 8) & 0xFF,
                accentColor & 0xFF,
                Math.round(bgAlpha * 0.52F)
        );
        Render2D.outline(x, y, boxW, boxH, 0.85F, borderCol, radius);

        float cursorX = x + padX;
        float textY = y + padY;

        if (withChestIcon) {
            float iy = textY + (lineH - iconSize) * 0.5F;
            pendingIcons.add(new PendingIcon(cursorX, iy, iconSize / 16.0F, bgAlpha / 255.0F));
            cursorX += iconSize + iconGap;
        } else {
            float dy = textY + (lineH - dotSize) * 0.5F;
            Render2D.rect(cursorX, dy, dotSize, dotSize, accentColor, dotSize * 0.5F);
            cursorX += dotSize + dotGap;
        }

        int primaryTextCol = UiTheme.alpha(accentColor | 0xFF000000, Math.min(255, bgAlpha + 30));
        Fonts.MEDIUM.draw(mainText, cursorX, textY, size, primaryTextCol);
        cursorX += mainW;

        if (distText != null) {
            Fonts.MEDIUM.draw(sep, cursorX, textY, size, ColorUtil.getColor(180, 190, 210, Math.round(bgAlpha * 0.55F)));
            cursorX += sepW;
            Fonts.MEDIUM.draw(distText, cursorX, textY, size, ColorUtil.getColor(225, 232, 244, Math.round(bgAlpha * 0.88F)));
        }

        if (progress >= 0.0F) {
            float barX = x + padX;
            float barY = y + padY + lineH + barGap;
            float barW = boxW - padX * 2.0F;
            Render2D.rect(barX, barY, barW, barH, ColorUtil.getColor(255, 255, 255, Math.round(bgAlpha * 0.14F)), barH * 0.5F);
            Render2D.rect(barX, barY, Math.max(barH, barW * progress), barH, borderCol, barH * 0.5F);
        }
    }

    private static boolean isReadyText(String timer) {
        if (timer == null) return false;
        String lower = timer.toLowerCase();
        return lower.contains("открыт") || lower.contains("готов") || lower.contains("00:00");
    }
}
