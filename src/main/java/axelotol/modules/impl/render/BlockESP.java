package axelotol.modules.impl.render;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.ColorUtil;
import axelotol.util.lang.LangDict;
import axelotol.util.config.impl.blockesp.BlockESPConfig;
import axelotol.util.render.Render3D;
import axelotol.util.render.shader.WaterCaustic3D;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@FunctionRegister(name = "BlockESP", category = ModuleCategory.RENDER, description = "Подсвечивает выбранные блоки в мире")
public class BlockESP extends ModuleStructure {
    private static final int BLOCKS_PER_FRAME = 12_000;
    private static final long REFRESH_DELAY_MS = 1_000L;

    SelectSetting style = new SelectSetting("Стиль", "Способ выделения найденных блоков")
            .value("Контур", "Заливка", "Голограмма")
            .selected("Контур");
    ColorSetting color = new ColorSetting("Цвет", "Основной цвет подсветки")
            .value(ColorUtil.getColor(255, 80, 80, 255));
    ColorSetting patternColor = new ColorSetting("Цвет узора", "Дополнительный цвет голограммы")
            .value(0xFFFFFFFF)
            .visible(() -> style.isSelected("Голограмма"));
    SliderSettings range = new SliderSettings("Радиус", "Радиус поиска блоков")
            .range(8, 128)
            .setValue(32);
    TextSetting blockSearch = new TextSetting("Поиск блоков", "Поиск по названию или ID блока")
            .setApplyOnType(true);
    MultiSelectSetting blockSelection = createBlockSelection();
    SliderSettings alpha = new SliderSettings("Прозрачность", "Плотность заливки")
            .range(0.1F, 1.0F)
            .setValue(0.42F)
            .visible(() -> !style.isSelected("Контур"));
    SliderSettings speed = new SliderSettings("Анимация", "Скорость голограммы")
            .range(0.2F, 2.5F)
            .setValue(0.8F)
            .visible(() -> style.isSelected("Голограмма"));
    BooleanSetting notifyInChat = new BooleanSetting("Уведомления", "Показывать координаты новых блоков в чате")
            .setValue(false);

    final Set<String> blocksToHighlight = new HashSet<>();
    final Set<Block> highlightedBlocks = Collections.newSetFromMap(new IdentityHashMap<>());
    final Map<BlockPos, BlockState> pendingBlocks = new LinkedHashMap<>();
    final Set<BlockPos> notifiedBlocks = new HashSet<>();
    final List<SectionScan> scanSections = new ArrayList<>();
    final List<BlockPos> renderPos = new ArrayList<>();
    final List<VoxelShape> renderShapes = new ArrayList<>();
    final List<Box> renderBoxes = new ArrayList<>();
    final java.util.function.Predicate<BlockState> targeted = blockState -> highlightedBlocks.contains(blockState.getBlock());

    BlockPos scanCenter;
    int scanRange;
    int sectionCursor;
    int blockCursor;
    int targetVersion = Integer.MIN_VALUE;
    long nextRefresh;
    boolean scanning;
    boolean boxesBuilt;

    String styleKey;
    boolean hologram, fill;
    boolean emptyTargetsWarningShown;
    boolean syncingBlockSelection;

    public BlockESP() {
        super();
        blockSelection.onChange(this::applyBlockSelection);
        settings(style, color, patternColor, range, blockSearch, blockSelection, alpha, speed, notifyInChat);
    }

    public Set<String> getBlocksToHighlight() {
        return blocksToHighlight;
    }

    @Override
    public void activate() {
        syncBlocksFromConfig();
        notifiedBlocks.clear();
        emptyTargetsWarningShown = false;
    }

    @Override
    public void deactivate() {
        clearRender();
        notifiedBlocks.clear();
        resetScanner(true);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        syncBlocksFromConfig();
        clearRender();
        notifiedBlocks.clear();
    }

    @EventHandler
    public void onRender3D(WorldRenderEvent event) {
        if (!state || mc.world == null || mc.player == null) {
            clearRender();
            resetScanner(false);
            return;
        }

        if (blocksToHighlight.isEmpty()) {
            clearRender();
            resetScanner(false);
            if (!emptyTargetsWarningShown) {
                Chat.warn("Список BlockESP пуст. Выберите блоки в настройках BlockESP.");
                emptyTargetsWarningShown = true;
            }
            return;
        }

        emptyTargetsWarningShown = false;
        refreshTargets();
        updateScanner();
        renderHighlights();
    }

    public void syncBlocksFromConfig() {
        List<String> configured = BlockESPConfig.getInstance().getBlockList();
        syncingBlockSelection = true;
        try {
            blockSelection.setSelected(configured);
        } finally {
            syncingBlockSelection = false;
        }
        applyTargets(configured);
    }

    private void applyBlockSelection() {
        if (syncingBlockSelection) return;
        List<String> selected = blockSelection.getSelected().stream()
                .filter(this::isRegisteredBlock)
                .toList();
        if (selected.size() != blockSelection.getSelected().size()) {
            syncingBlockSelection = true;
            try {
                blockSelection.setSelected(selected);
            } finally {
                syncingBlockSelection = false;
            }
        }

        BlockESPConfig config = BlockESPConfig.getInstance();
        config.clear();
        selected.forEach(config::addBlock);
        applyTargets(selected);
    }

    private void applyTargets(List<String> targets) {
        blocksToHighlight.clear();
        blocksToHighlight.addAll(targets);
        clearRender();
        resetScanner(false);
    }

    private boolean isRegisteredBlock(String id) {
        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null) return false;
        Block block = Registries.BLOCK.get(identifier);
        return block != Blocks.AIR && Registries.BLOCK.getId(block).equals(identifier);
    }

    private MultiSelectSetting createBlockSelection() {
        List<BlockOption> options = new ArrayList<>();
        Map<String, Integer> duplicateNames = new LinkedHashMap<>();
        for (Identifier id : Registries.BLOCK.getIds()) {
            Block block = Registries.BLOCK.get(id);
            if (block.getDefaultState().isAir()) continue;
            String name = block.getName().getString();
            options.add(new BlockOption(id.toString(), name));
            duplicateNames.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }
        options.sort(Comparator.comparing(BlockOption::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(BlockOption::id));

        List<String> labels = new ArrayList<>(options.size());
        for (BlockOption option : options) {
            String label = duplicateNames.get(option.name().toLowerCase(Locale.ROOT)) > 1
                    ? option.name() + " [" + option.id() + "]"
                    : option.name();
            labels.add(label);
        }

        MultiSelectSetting selection = new MultiSelectSetting(
                "Блоки", "Выберите блоки для подсветки; список фильтруется поиском выше"
        ).value(labels.toArray(String[]::new));
        for (int i = 0; i < options.size(); i++) {
            BlockOption option = options.get(i);
            String label = labels.get(i);
            String normalizedLabel = label.toLowerCase(Locale.ROOT);
            selection.alias(label, option.id());
            selection.optionLabel(option.id(), label);
            selection.optionVisible(() -> matchesBlockSearch(normalizedLabel, option.id()), label);
        }
        return selection;
    }

    private boolean matchesBlockSearch(String label, String id) {
        String query = blockSearch.getText();
        if (query == null || query.isBlank()) return true;
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        return label.contains(normalizedQuery) || id.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    private void refreshTargets() {
        int version = 31 * blocksToHighlight.size() + blocksToHighlight.hashCode();
        if (version == targetVersion) return;

        targetVersion = version;
        highlightedBlocks.clear();
        for (String id : blocksToHighlight) {
            Identifier identifier = Identifier.tryParse(id);
            if (identifier == null) continue;
            Block block = Registries.BLOCK.get(identifier);
            if (block != Blocks.AIR && Registries.BLOCK.getId(block).equals(identifier)) {
                highlightedBlocks.add(block);
            }
        }
        resetScanner(false);
    }

    private void updateScanner() {
        if (highlightedBlocks.isEmpty()) {
            clearRender();
            return;
        }

        BlockPos playerPos = mc.player.getBlockPos();
        int currentRange = range.getInt();
        boolean moved = scanCenter != null && squaredDistance(scanCenter, playerPos) > 64.0;
        if (scanning && (moved || scanRange != currentRange)) {
            beginScan(playerPos, currentRange);
        }

        long now = System.currentTimeMillis();
        if (!scanning && now >= nextRefresh) {
            beginScan(playerPos, currentRange);
        }

        if (scanning) {
            scanBudget(BLOCKS_PER_FRAME);
        }
    }

    private void beginScan(BlockPos center, int radius) {
        scanCenter = center.toImmutable();
        scanRange = radius;
        scanSections.clear();
        pendingBlocks.clear();
        sectionCursor = 0;
        blockCursor = 0;
        scanning = true;

        int chunkRadius = (radius + 15) / 16;
        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        int minY = Math.max(mc.world.getBottomY(), center.getY() - radius);
        int maxY = Math.min(mc.world.getTopYInclusive(), center.getY() + radius);

        for (int chunkX = centerChunkX - chunkRadius; chunkX <= centerChunkX + chunkRadius; chunkX++) {
            for (int chunkZ = centerChunkZ - chunkRadius; chunkZ <= centerChunkZ + chunkRadius; chunkZ++) {
                if (!mc.world.getChunkManager().isChunkLoaded(chunkX, chunkZ)) continue;
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(chunkX, chunkZ);
                if (chunk == null) continue;

                ChunkSection[] sections = chunk.getSectionArray();
                for (int index = 0; index < sections.length; index++) {
                    ChunkSection section = sections[index];
                    if (section.isEmpty()) continue;
                    int originY = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(index));
                    if (originY > maxY || originY + 15 < minY) continue;
                    if (!section.hasAny(targeted)) continue;
                    scanSections.add(new SectionScan(chunkX << 4, originY, chunkZ << 4, section));
                }
            }
        }
    }

    private void scanBudget(int budget) {
        double radiusSquared = (double) scanRange * scanRange;
        int minY = Math.max(mc.world.getBottomY(), scanCenter.getY() - scanRange);
        int maxY = Math.min(mc.world.getTopYInclusive(), scanCenter.getY() + scanRange);

        while (budget > 0 && sectionCursor < scanSections.size()) {
            SectionScan scan = scanSections.get(sectionCursor);
            while (budget > 0 && blockCursor < 4096) {
                int index = blockCursor++;
                budget--;
                int localX = index & 15;
                int localZ = index >> 4 & 15;
                int localY = index >> 8 & 15;
                int x = scan.originX + localX;
                int y = scan.originY + localY;
                int z = scan.originZ + localZ;
                if (y < minY || y > maxY) continue;

                double dx = x + 0.5 - scanCenter.getX();
                double dy = y + 0.5 - scanCenter.getY();
                double dz = z + 0.5 - scanCenter.getZ();
                if (dx * dx + dy * dy + dz * dz > radiusSquared) continue;

                BlockState blockState = scan.section.getBlockState(localX, localY, localZ);
                if (highlightedBlocks.contains(blockState.getBlock())) {
                    pendingBlocks.put(new BlockPos(x, y, z), blockState);
                }
            }

            if (blockCursor >= 4096) {
                blockCursor = 0;
                sectionCursor++;
            }
        }

        if (sectionCursor >= scanSections.size()) {
            finishScan();
        }
    }

    private void finishScan() {
        if (notifyInChat.isValue()) {
            pendingBlocks.forEach((pos, blockState) -> {
                if (notifiedBlocks.add(pos)) {
                    notifyBlockFound(pos, Registries.BLOCK.getId(blockState.getBlock()).toString());
                }
            });
        }

        clearRender();
        pendingBlocks.forEach((pos, state) -> {
            VoxelShape shape = state.getOutlineShape(mc.world, pos);
            if (shape != null && !shape.isEmpty()) {
                renderPos.add(pos);
                renderShapes.add(shape);
            }
        });
        if (!notifiedBlocks.isEmpty()) notifiedBlocks.retainAll(new HashSet<>(renderPos));
        pendingBlocks.clear();
        scanSections.clear();
        scanning = false;
        nextRefresh = System.currentTimeMillis() + REFRESH_DELAY_MS;
    }

    private void renderHighlights() {
        int n = renderPos.size();
        if (n == 0) return;
        refreshStyle();

        if (hologram) {
            if (!boxesBuilt) buildBoxes();
            float time = (System.currentTimeMillis() % 1_000_000L) / 1000.0F * speed.getValue();
            WaterCaustic3D.begin();
            for (int i = 0, count = renderBoxes.size(); i < count; i++) {
                WaterCaustic3D.box(renderBoxes.get(i));
            }
            WaterCaustic3D.end(color.getColorNoAlpha(), patternColor.getColorNoAlpha(), alpha.getValue(), time, 0.72F);
            return;
        }

        int renderColor = ColorUtil.withAlpha(color.getColorNoAlpha(), fill ? (int) (alpha.getValue() * 255.0F) : 230);
        float thickness = fill ? 1.15F : 1.55F;
        for (int i = 0; i < n; i++) {
            Render3D.drawShapeAlternative(renderPos.get(i), renderShapes.get(i), renderColor, thickness, fill, false);
        }
    }

    private void refreshStyle() {
        String selected = style.getSelected();
        if (selected == styleKey) return;
        styleKey = selected;
        hologram = style.isSelected("Голограмма");
        fill = style.isSelected("Заливка");
    }

    private void buildBoxes() {
        renderBoxes.clear();
        for (int i = 0, n = renderPos.size(); i < n; i++) {
            BlockPos pos = renderPos.get(i);
            List<Box> boxes = renderShapes.get(i).getBoundingBoxes();
            for (int b = 0, count = boxes.size(); b < count; b++) {
                renderBoxes.add(boxes.get(b).offset(pos).expand(0.002));
            }
        }
        boxesBuilt = true;
    }

    private void clearRender() {
        renderPos.clear();
        renderShapes.clear();
        renderBoxes.clear();
        boxesBuilt = false;
    }

    private void resetScanner(boolean resetTargets) {
        scanSections.clear();
        pendingBlocks.clear();
        scanCenter = null;
        sectionCursor = 0;
        blockCursor = 0;
        nextRefresh = 0L;
        scanning = false;
        if (resetTargets) {
            highlightedBlocks.clear();
            targetVersion = Integer.MIN_VALUE;
        }
    }

    private double squaredDistance(BlockPos first, BlockPos second) {
        double dx = first.getX() - second.getX();
        double dy = first.getY() - second.getY();
        double dz = first.getZ() - second.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private void notifyBlockFound(BlockPos pos, String blockName) {
        Chat.info(LangDict.tr("Найден блок") + " " + blockName + " -> " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
    }

    private record BlockOption(String id, String name) {
    }

    private record SectionScan(int originX, int originY, int originZ, ChunkSection section) {
    }
}
