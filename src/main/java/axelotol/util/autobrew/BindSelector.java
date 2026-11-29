package axelotol.util.autobrew;

import net.minecraft.block.BlockState;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import axelotol.cmd.Chat;
import axelotol.cmd.CommandManager;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.impl.player.AutoBrewing;
import axelotol.util.IMinecraft;
import axelotol.util.autobrew.AutoBrewRepository.LocationType;
import axelotol.util.render.Render3D;
import axelotol.util.timer.StopWatch;

import java.util.LinkedHashMap;
import java.util.Map;

public class BindSelector implements IMinecraft {

    private static final BindSelector INSTANCE = new BindSelector();

    private static final int COLOR_INGREDIENTS = 0x805FD38A;
    private static final int COLOR_OUTPUT = 0x80E8B84A;
    private static final int COLOR_STAND = 0x805FA8D3;
    private static final int COLOR_WATER = 0x803B82F6;
    private static final int COLOR_PREVIEW = 0x66FFFFFF;

    public static BindSelector getInstance() {
        return INSTANCE;
    }

    private final Map<BlockPos, LocationType> pending = new LinkedHashMap<>();
    private final Map<BlockPos, LocationType> initial = new LinkedHashMap<>();
    private final StopWatch clickDebounce = new StopWatch();
    private final StopWatch statusThrottle = new StopWatch();
    private BlockPos lastClicked;
    private boolean active;
    private boolean wipeConfirmed;

    private BindSelector() {
        EventManager.register(this);
    }

    public boolean isActive() {
        return active;
    }

    public int selectedCount() {
        return pending.size();
    }

    public void begin() {
        active = true;
        wipeConfirmed = false;
        pending.clear();
        initial.clear();
        lastClicked = null;
        statusThrottle.reset();

        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        for (Map.Entry<LocationType, java.util.List<BlockPos>> entry : repo.snapshot().entrySet()) {
            for (BlockPos pos : entry.getValue()) {
                pending.put(pos, entry.getKey());
                initial.put(pos, entry.getKey());
            }
        }

        Chat.ok("Режим привязки включён");
        Chat.send(
                Chat.text("Кликай "),
                Chat.muted("(ПКМ)"),
                Chat.text(" по блокам: "),
                Chat.value("зельеварки"),
                Chat.muted(" / "),
                Chat.value("источник воды"),
                Chat.muted(" / "),
                Chat.value("сундуки"));
        Chat.send(
                Chat.text("Сундуки помечай подряд — бот сам изучит содержимое, найдёт "),
                Chat.value("расходники"),
                Chat.text(" в любом из них и выберет, куда "),
                Chat.value("выгружать"));
        Chat.send(
                Chat.accent("Shift+клик"),
                Chat.text(" по сундуку "),
                Chat.muted("(необязательно)"),
                Chat.text(" — отвести его "),
                Chat.value("только под выгрузку"),
                Chat.muted(", повторный клик снимает выделение"));
        if (!initial.isEmpty()) {
            Chat.send(
                    Chat.text("Уже привязано и подсвечено: "),
                    Chat.value(String.valueOf(physicalCount())),
                    Chat.muted(" — можно снимать и добавлять"));
        }
        Chat.send(
                Chat.text("Готово — нажми "),
                Chat.run("[Сохранить]", prefix() + "autobrew save", "Применить выделение"),
                Chat.text(" или команду "),
                Chat.accent(prefix() + "autobrew save"));
        printStatus(true);
    }

    public void save() {
        if (!active) {
            Chat.warn("Режим привязки не активен");
            return;
        }

        AutoBrewRepository repo = AutoBrewRepository.getInstance();

        if (pending.isEmpty()) {
            if (initial.isEmpty()) {
                active = false;
                Chat.warn("Ничего не выделено, режим привязки выключен");
                return;
            }
            if (!wipeConfirmed) {
                wipeConfirmed = true;
                Chat.warn("Выделение пустое — сохранение удалит все "
                        + Chat.V + initial.size() + Chat.W + " привязанных точек");
                Chat.send(
                        Chat.text("Повтори "),
                        Chat.run("[Сохранить]", prefix() + "autobrew save", "Подтвердить удаление всех точек"),
                        Chat.text(" для подтверждения или "),
                        Chat.run("[Отмена]", prefix() + "autobrew cancel", "Выйти без изменений"));
                return;
            }
        }

        Map<LocationType, java.util.List<BlockPos>> selection = new LinkedHashMap<>();
        for (LocationType type : LocationType.values()) {
            selection.put(type, new java.util.ArrayList<>());
        }
        for (Map.Entry<BlockPos, LocationType> entry : pending.entrySet()) {
            selection.get(entry.getValue()).add(entry.getKey());
        }
        repo.applySelection(selection, mc.world);

        java.util.List<BlockPos> addedList = new java.util.ArrayList<>();
        java.util.List<BlockPos> removedList = new java.util.ArrayList<>();
        java.util.List<BlockPos> retypedList = new java.util.ArrayList<>();
        for (Map.Entry<BlockPos, LocationType> entry : pending.entrySet()) {
            LocationType before = initial.get(entry.getKey());
            if (before == null) {
                addedList.add(entry.getKey());
            } else if (before != entry.getValue()) {
                retypedList.add(entry.getKey());
            }
        }
        for (BlockPos pos : initial.keySet()) {
            if (!pending.containsKey(pos)) {
                removedList.add(pos);
            }
        }
        int added = groupCount(addedList);
        int removed = groupCount(removedList);
        int retyped = groupCount(retypedList);

        StringBuilder summary = new StringBuilder();
        for (LocationType type : LocationType.values()) {
            int count = type == LocationType.CHEST_INGREDIENTS || type == LocationType.CHEST_OUTPUT
                    ? repo.canonicalList(type, mc.world).size()
                    : repo.getList(type).size();
            if (count == 0) {
                continue;
            }
            if (summary.length() > 0) {
                summary.append(Chat.M).append(", ");
            }
            summary.append(Chat.V).append(type.getDisplayName())
                    .append(Chat.G).append(" x").append(count);
        }
        if (summary.length() == 0) {
            summary.append(Chat.V).append("пусто");
        }

        Chat.ok("Сохранено " + Chat.M + "(" + summary + Chat.M + ")");
        if (added > 0 || removed > 0 || retyped > 0) {
            Chat.send(
                    Chat.muted(" · "),
                    Chat.okT("+" + added),
                    Chat.muted("  "),
                    Chat.errT("-" + removed),
                    Chat.muted(retyped > 0 ? "  " : ""),
                    retyped > 0 ? Chat.warnT("сменили тип: " + retyped) : Chat.muted(""));
        } else {
            Chat.hint("Изменений нет");
        }

        java.util.List<String> missing = repo.describeMissing();
        if (missing.isEmpty()) {
            Chat.send(
                    Chat.muted(" · "),
                    Chat.okT("всё привязано"),
                    Chat.muted("  "),
                    Chat.run("[Запустить варку]", prefix() + "autobrew start", "Включить AutoBrewing"));
        } else {
            Chat.send(
                    Chat.muted(" · "),
                    Chat.text("Осталось привязать: "),
                    Chat.errT(String.join(", ", missing)));
        }

        pending.clear();
        initial.clear();
        lastClicked = null;
        active = false;
        wipeConfirmed = false;
    }

    public void cancel() {
        int size = pending.size();
        pending.clear();
        initial.clear();
        lastClicked = null;
        active = false;
        wipeConfirmed = false;
        Chat.info("Выделение сброшено без изменений " + Chat.M + "(" + Chat.V + size + Chat.M + ")");
    }

    public void status() {
        if (!active) {
            Chat.warn("Режим привязки не активен");
            return;
        }
        printStatus(true);
    }

    void onRepositoryCleared(LocationType type) {
        if (!active) {
            return;
        }
        if (type == null) {
            pending.clear();
            initial.clear();
        } else {
            pending.entrySet().removeIf(entry -> entry.getValue() == type);
            initial.entrySet().removeIf(entry -> entry.getValue() == type);
        }
        lastClicked = null;
        wipeConfirmed = false;
    }

    void onRepositoryRemoved(BlockPos pos) {
        if (!active || pos == null) {
            return;
        }
        pending.remove(pos);
        initial.remove(pos);
        if (pos.equals(lastClicked)) {
            lastClicked = null;
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!active || !event.isSend() || mc.player == null || mc.world == null) {
            return;
        }
        AutoBrewing module = AutoBrewing.getInstance();
        if (module != null && module.isState()) {
            return;
        }

        if (event.getPacket() instanceof PlayerInteractBlockC2SPacket packet) {
            BlockPos pos = packet.getBlockHitResult().getBlockPos();
            if (trySelect(pos)) {
                event.setCancelled(true);
            }
            return;
        }

        if (event.getPacket() instanceof PlayerInteractItemC2SPacket) {
            if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = ((BlockHitResult) mc.crosshairTarget).getBlockPos();
                if (trySelect(pos)) {
                    event.setCancelled(true);
                    return;
                }
            }
            BlockPos water = BlockInteractionHelper.raycastWater(4.5);
            if (water != null && trySelect(water)) {
                event.setCancelled(true);
            }
        }
    }

    private boolean trySelect(BlockPos pos) {
        LocationType type = classify(pos);
        if (type == null) {
            BlockPos water = BlockInteractionHelper.raycastWater(4.5);
            if (water != null) {
                pos = water;
                type = LocationType.WATER_SOURCE;
            }
        }
        if (type == null) {
            return false;
        }

        if (pos.equals(lastClicked) && !clickDebounce.finished(300)) {
            return true;
        }
        lastClicked = pos;
        clickDebounce.reset();
        wipeConfirmed = false;

        java.util.List<BlockPos> group = group(pos);
        boolean selected = false;
        for (BlockPos part : group) {
            if (pending.containsKey(part)) {
                selected = true;
                break;
            }
        }
        String doubled = group.size() > 1 ? Chat.M + " (двойной)" : "";

        if (selected) {
            for (BlockPos part : group) {
                pending.remove(part);
            }
            Chat.actionBar(Chat.E + "- " + Chat.T + "снято  " + Chat.M + plain(pos) + doubled
                    + Chat.T + "   всего " + Chat.V + physicalCount());
        } else {
            for (BlockPos part : group) {
                pending.put(part, type);
            }
            Chat.actionBar(Chat.G + "+ " + Chat.V + type.getDisplayName()
                    + Chat.M + "  " + plain(pos) + doubled
                    + Chat.T + "   всего " + Chat.V + physicalCount());
        }
        printStatus(false);
        return true;
    }

    private java.util.List<BlockPos> group(BlockPos pos) {
        java.util.List<BlockPos> group = new java.util.ArrayList<>();
        group.add(pos);
        BlockPos pair = AutoBrewRepository.pairOf(pos, mc.world);
        if (pair != null) {
            group.add(pair);
        }
        return group;
    }

    private int physicalCount() {
        return physicalCount(null);
    }

    private int physicalCount(LocationType filter) {
        java.util.List<BlockPos> source = new java.util.ArrayList<>();
        for (Map.Entry<BlockPos, LocationType> entry : pending.entrySet()) {
            if (filter == null || entry.getValue() == filter) {
                source.add(entry.getKey());
            }
        }
        return groupCount(source);
    }

    private int groupCount(java.util.Collection<BlockPos> positions) {
        java.util.Set<BlockPos> counted = new java.util.HashSet<>();
        int total = 0;
        for (BlockPos pos : positions) {
            if (counted.contains(pos)) {
                continue;
            }
            counted.add(pos);
            BlockPos pair = AutoBrewRepository.pairOf(pos, mc.world);
            if (pair != null && positions.contains(pair)) {
                counted.add(pair);
            }
            total++;
        }
        return total;
    }

    private LocationType classify(BlockPos pos) {
        if (BlockInteractionHelper.isWaterSource(pos)) {
            return LocationType.WATER_SOURCE;
        }
        BlockState state = mc.world.getBlockState(pos);
        if (state.getBlock() instanceof net.minecraft.block.BrewingStandBlock) {
            return LocationType.BREWING_STAND;
        }
        if (isContainer(state)) {
            return mc.player.isSneaking() ? LocationType.CHEST_OUTPUT : LocationType.CHEST_INGREDIENTS;
        }
        return null;
    }

    private static boolean isContainer(BlockState state) {
        net.minecraft.block.Block block = state.getBlock();
        return block instanceof net.minecraft.block.ChestBlock
                || block instanceof net.minecraft.block.BarrelBlock
                || block instanceof net.minecraft.block.ShulkerBoxBlock;
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (!active || mc.world == null || mc.player == null) {
            return;
        }
        for (Map.Entry<BlockPos, LocationType> entry : pending.entrySet()) {
            boolean fresh = !initial.containsKey(entry.getKey());
            drawBlock(entry.getKey(), colorFor(entry.getValue()), fresh ? 2.5F : 1.2F);
        }
        BlockPos preview = previewTarget();
        if (preview != null && !pending.containsKey(preview)) {
            drawBlock(preview, COLOR_PREVIEW, 1.5F);
        }
    }

    private BlockPos previewTarget() {
        if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = ((BlockHitResult) mc.crosshairTarget).getBlockPos();
            if (classify(pos) != null) {
                return pos;
            }
        }
        return BlockInteractionHelper.raycastWater(4.5);
    }

    private void drawBlock(BlockPos pos, int color, float thickness) {
        if (BlockInteractionHelper.isWaterSource(pos)) {
            double top = BlockInteractionHelper.waterSurfaceY(pos);
            Render3D.drawBox(new Box(
                    pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, top, pos.getZ() + 1.0),
                    color, thickness, true, true, false);
            return;
        }
        Render3D.drawBox(new Box(pos), color, thickness, true, true, false);
    }

    private int colorFor(LocationType type) {
        return switch (type) {
            case CHEST_INGREDIENTS -> COLOR_INGREDIENTS;
            case CHEST_OUTPUT -> COLOR_OUTPUT;
            case BREWING_STAND -> COLOR_STAND;
            case WATER_SOURCE -> COLOR_WATER;
        };
    }

    private void printStatus(boolean force) {
        if (!force && !statusThrottle.finished(4000)) {
            return;
        }
        statusThrottle.reset();

        Map<LocationType, Integer> counts = new LinkedHashMap<>();
        for (LocationType type : LocationType.values()) {
            counts.put(type, physicalCount(type));
        }

        StringBuilder summary = new StringBuilder();
        for (Map.Entry<LocationType, Integer> entry : counts.entrySet()) {
            if (entry.getValue() == 0) {
                continue;
            }
            if (summary.length() > 0) {
                summary.append(", ");
            }
            summary.append(entry.getKey().getDisplayName()).append(": ").append(entry.getValue());
        }
        if (summary.length() == 0) {
            summary.append("пусто");
        }

        StringBuilder absent = new StringBuilder();
        if (counts.get(LocationType.CHEST_INGREDIENTS) == 0 && counts.get(LocationType.CHEST_OUTPUT) == 0) {
            absent.append(LocationType.CHEST_INGREDIENTS.getDisplayName());
        }
        if (counts.get(LocationType.BREWING_STAND) == 0) {
            if (absent.length() > 0) {
                absent.append(", ");
            }
            absent.append(LocationType.BREWING_STAND.getDisplayName());
        }
        if (counts.get(LocationType.WATER_SOURCE) == 0) {
            if (absent.length() > 0) {
                absent.append(", ");
            }
            absent.append(LocationType.WATER_SOURCE.getDisplayName());
        }

        Chat.send(
                Chat.text("Выделено: "),
                Chat.value(String.valueOf(physicalCount())),
                Chat.muted(" (" + summary + ")  "),
                Chat.run("[Сохранить]", prefix() + "autobrew save", "Применить выделение"),
                Chat.muted(" "),
                Chat.run("[Отмена]", prefix() + "autobrew cancel", "Выйти без изменений"));

        if (absent.length() > 0) {
            Chat.send(
                    Chat.muted(" · "),
                    Chat.text("не хватает: "),
                    Chat.errT(absent.toString()));
        }
    }

    private String prefix() {
        CommandManager manager = CommandManager.getInstance();
        return manager != null ? manager.getPrefix() : ".";
    }

    private String plain(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }
}
