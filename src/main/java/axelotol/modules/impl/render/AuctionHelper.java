package axelotol.modules.impl.render;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.screen.slot.Slot;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.HandledScreenEvent;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.screens.hud.NotificationCenter;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.lang.LangDict;
import axelotol.util.auction.AuctionLot;
import axelotol.util.auction.AuctionMarket;
import axelotol.util.auction.AuctionOverlay;
import axelotol.util.auction.AuctionPriceParser;
import axelotol.util.auction.AuctionUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@FunctionRegister(name = "AuctionHelper", category = ModuleCategory.RENDER, description = "Находит выгодные лоты на аукционе")
public class AuctionHelper extends ModuleStructure {
    private static final String MODE_DISCOUNT = "Выгода";
    private static final String MODE_CHEAP = "Дешёвые";
    private static final String MODE_BOTH = "Выгода + дешёвые";
    private static final String BASE_MEDIAN = "Медиана";
    private static final String BASE_MIN = "Минимум";
    private static final String BASE_AVG = "Среднее";
    private static final String COMPARE_UNIT = "За штуку";
    private static final String COMPARE_LOT = "За лот";
    private static final String SORT_PERCENT = "Процент";
    private static final String SORT_PROFIT = "Прибыль";
    private static final String SORT_PRICE = "Цена";

    private final SelectSetting mode = new SelectSetting("Что подсвечивать", "Выгода: дешевле рынка, Дешёвые: минимальная цена на странице")
            .value(MODE_DISCOUNT, MODE_CHEAP, MODE_BOTH)
            .selected(MODE_BOTH);
    private final SelectSetting compare = new SelectSetting("Сравнивать", "Цена за одну единицу или за весь лот")
            .value(COMPARE_UNIT, COMPARE_LOT)
            .selected(COMPARE_UNIT);
    private final SelectSetting baseline = new SelectSetting("База сравнения", "Как считать рыночную цену предмета")
            .value(BASE_MEDIAN, BASE_MIN, BASE_AVG)
            .selected(BASE_MEDIAN);
    private final SelectSetting sort = new SelectSetting("Сортировка", "По чему ранжировать найденные лоты")
            .value(SORT_PERCENT, SORT_PROFIT, SORT_PRICE)
            .selected(SORT_PERCENT);
    private final SliderSettings minProfit = new SliderSettings("Мин. прибыль, к", "Минимальная прибыль с лота (0 без ограничения)")
            .range(0, 5000)
            .setValue(0);
    private final SliderSettings minSamples = new SliderSettings("Мин. выборка", "Сколько цен нужно накопить, чтобы считать выгоду")
            .range(1, 8)
            .setValue(2);
    private final SliderSettings minDiscount = new SliderSettings("Порог выгоды, %", "Насколько лот должен быть дешевле рынка")
            .range(5, 90)
            .setValue(15);
    private final GroupSetting calcGroup = new GroupSetting("Расчёт", "Логика поиска выгодных лотов")
            .setValue(true)
            .settings(mode, compare, baseline, sort, minSamples, minDiscount, minProfit);

    private final SliderSettings minPrice = new SliderSettings("Мин. цена, к", "Игнорировать лоты дешевле (0 без ограничения)")
            .range(0, 1000)
            .setValue(0);
    private final SliderSettings maxPrice = new SliderSettings("Макс. цена, кк", "Игнорировать лоты дороже (0 без ограничения)")
            .range(0, 500)
            .setValue(0);
    private final GroupSetting limitGroup = new GroupSetting("Границы цены", "Отсечение слишком дешёвых и слишком дорогих лотов")
            .setValue(false)
            .settings(minPrice, maxPrice);

    private final MultiSelectSetting filters = new MultiSelectSetting("Пропускать", "Какие лоты не считать выгодными")
            .value("Шипы", "Проклятие утраты", "Повреждённые")
            .selected("Шипы", "Проклятие утраты");
    private final GroupSetting filterGroup = new GroupSetting("Фильтры", "Исключения из поиска")
            .setValue(false)
            .settings(filters);

    private final SliderSettings minPricedSlots = new SliderSettings("Порог обнаружения", "Сколько слотов с ценой считать аукционом")
            .range(2, 12)
            .setValue(4);
    private final SliderSettings memoryMinutes = new SliderSettings("Память цен, мин", "Как долго помнить цены для сравнения")
            .range(1, 60)
            .setValue(15);
    private final BooleanSetting debug = new BooleanSetting("Отладка", "Показывать статистику распознавания поверх GUI")
            .setValue(false);
    private final GroupSetting detectionGroup = new GroupSetting("Обнаружение", "Автоопределение аукциона и память цен")
            .setValue(false)
            .settings(minPricedSlots, memoryMinutes, debug);

    private final SliderSettings topCount = new SliderSettings("Лучших лотов", "Сколько предложений подсвечивать")
            .range(1, 9)
            .setValue(4);
    private final BooleanSetting panel = new BooleanSetting("Панель", "Список лучших лотов рядом с окном")
            .setValue(true);
    private final SelectSetting panelSide = new SelectSetting("Позиция панели", "С какой стороны от окна показывать панель")
            .value("Авто", "Слева", "Справа")
            .selected("Авто");
    private final BooleanSetting showRank = new BooleanSetting("Номер", "Показывать позицию лота")
            .setValue(true);
    private final BooleanSetting showDiscount = new BooleanSetting("Процент выгоды", "Показывать, насколько лот дешевле рынка")
            .setValue(true);
    private final BooleanSetting showPrice = new BooleanSetting("Цена", "Показывать цену на слоте")
            .setValue(false);
    private final BooleanSetting pulse = new BooleanSetting("Пульсация", "Анимировать рамку подсветки")
            .setValue(true);
    private final GroupSetting displayGroup = new GroupSetting("Отображение", "Внешний вид подсветки")
            .setValue(true)
            .settings(topCount, panel, panelSide, showRank, showDiscount, showPrice, pulse);

    private final BooleanSetting notify = new BooleanSetting("Уведомлять", "Показывать уведомление, когда на странице есть очень выгодный лот")
            .setValue(true);
    private final SliderSettings notifyAt = new SliderSettings("Порог уведомления, %", "С какой выгоды сообщать о находке")
            .range(20, 90)
            .setValue(40)
            .visible(notify::isValue);
    private final GroupSetting alertGroup = new GroupSetting("Уведомления", "Сообщения о лучших находках")
            .setValue(true)
            .settings(notify, notifyAt);

    private final AuctionMarket market = new AuctionMarket();
    private final AuctionOverlay overlay = new AuctionOverlay();
    private final List<AuctionLot> highlighted = new ArrayList<>();
    private final java.util.Map<Slot, AuctionLot> pageLots = new java.util.HashMap<>();
    private final java.util.Set<Integer> notified = new java.util.HashSet<>();
    private long pageMedian;
    private boolean needUpdate = true;
    private long lastUpdate;
    private long lastPurge;
    private int lastSyncId = -1;
    private int lastPageHash;
    private int lastPriced;
    private int filtersRevision = -1;
    private boolean skipThorns, skipVanishing, skipDamaged;
    private int lastOx, lastOy, lastBgW;

    public AuctionHelper() {
        super();
        settings(calcGroup, limitGroup, filterGroup, alertGroup, detectionGroup, displayGroup);
    }

    public static AuctionHelper getInstance() {
        return Instance.get(AuctionHelper.class);
    }

    @Override
    public void activate() {
        reset();
    }

    @Override
    public void deactivate() {
        reset();
        market.reset();
        notified.clear();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getType() == PacketEvent.Type.RECEIVE
                && (event.getPacket() instanceof ScreenHandlerSlotUpdateS2CPacket || event.getPacket() instanceof InventoryS2CPacket)) {
            needUpdate = true;
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!(mc.currentScreen instanceof HandledScreen<?>)) clearPage();
        long now = System.currentTimeMillis();
        if (now - lastPurge >= 30_000L) {
            market.setTtlMillis(memoryMinutes.getInt() * 60_000L);
            market.purgeExpired();
            lastPurge = now;
        }
    }

    @EventHandler
    public void onHandledScreen(HandledScreenEvent event) {
        if (!(mc.currentScreen instanceof HandledScreen<?> screen)) {
            highlighted.clear();
            return;
        }
        lastOx = (screen.width - event.getBackgroundWidth()) / 2;
        lastOy = (screen.height - event.getBackgroundHeight()) / 2;
        lastBgW = event.getBackgroundWidth();
        long now = System.currentTimeMillis();
        int syncId = screen.getScreenHandler().syncId;
        if (syncId != lastSyncId || needUpdate || now - lastUpdate >= 250L) {
            recompute(screen);
            lastSyncId = syncId;
            lastUpdate = now;
            needUpdate = false;
        }
        highlighted.removeIf(lot -> !lot.stillValid());
    }

    public boolean renderOverlay(DrawContext context, HandledScreen<?> screen) {
        if (highlighted.isEmpty() && !debug.isValue()) return false;
        Slot focused = screen instanceof axelotol.util.auction.HandledScreenAccessor acc ? acc.axelotol$getFocusedSlot() : null;
        var style = new AuctionOverlay.Style(showRank.isValue(), showDiscount.isValue(), showPrice.isValue(),
                pulse.isValue(), panel.isValue(), panelSide.getSelected());
        List<String> dbg = debug.isValue() ? List.of(
                "AuctionHelper: " + (lastPriced >= minPricedSlots.getInt() ? LangDict.tr("аукцион") : LangDict.tr("не аукцион")),
                LangDict.tr("лотов с ценой:") + " " + lastPriced + " / " + LangDict.tr("порог") + " " + minPricedSlots.getInt(),
                LangDict.tr("подсвечено:") + " " + highlighted.size(),
                LangDict.tr("предметов в памяти:") + " " + market.trackedItems()) : null;
        var view = new AuctionOverlay.View(highlighted, pageLots::get, market, LangDict.tr("лотов:") + " " + lastPriced, pageMedian, dbg);
        overlay.render(context, lastOx, lastOy, lastBgW > 0 ? lastBgW : 176, view, System.currentTimeMillis(), style, focused);
        return true;
    }

    private void recompute(HandledScreen<?> screen) {
        highlighted.clear();
        pageLots.clear();
        List<AuctionLot> lots = collect(screen);
        lastPriced = lots.size();
        lots.forEach(lot -> pageLots.put(lot.slot, lot));
        pageMedian = median(lots);
        int hash = pageHash(lots);
        if (hash != lastPageHash) {
            lots.forEach(lot -> market.remember(lot.fingerprint, lot.unitPrice));
            lastPageHash = hash;
        }
        if (lots.size() < minPricedSlots.getInt()) return;
        var base = baselineMode();
        int required = minSamples.getInt();
        double threshold = minDiscount.getValue();
        long profitFloor = (long) minProfit.getValue() * 1_000L;
        int limit = topCount.getInt();
        boolean perUnit = compare.isSelected(COMPARE_UNIT);
        List<AuctionLot> result = new ArrayList<>(limit);
        if (!mode.isSelected(MODE_CHEAP)) {
            java.util.Map<String, Long> refCache = new java.util.HashMap<>();
            List<AuctionLot> deals = new ArrayList<>();
            for (AuctionLot lot : lots) {
                long ref = refCache.computeIfAbsent(lot.fingerprint, fp -> market.baseline(fp, base, required));
                if (ref <= 0L || lot.unitPrice >= ref) continue;
                double discount = (ref - lot.unitPrice) * 100.0 / ref;
                if (discount < threshold) continue;
                int count = Math.max(1, lot.slot.getStack().getCount());
                long profit = (ref - lot.unitPrice) * count;
                if (profit < profitFloor) continue;
                lot.baselinePrice = perUnit ? ref : ref * count;
                lot.profit = profit;
                lot.discount = discount;
                lot.samples = market.sampleCount(lot.fingerprint);
                deals.add(lot);
            }
            deals.sort(dealOrder());
            deals.stream().limit(limit).forEach(result::add);
        }
        if (!mode.isSelected(MODE_DISCOUNT) && result.size() < limit) {
            lots.stream()
                    .filter(lot -> !result.contains(lot))
                    .sorted(Comparator.comparingLong((AuctionLot lot) -> lot.comparePrice))
                    .limit(limit - result.size())
                    .forEach(result::add);
        }
        result.forEach(lot -> lot.describe(perUnit));
        highlighted.addAll(result);
        announce(result);
    }

    private Comparator<AuctionLot> dealOrder() {
        if (sort.isSelected(SORT_PROFIT)) return Comparator.comparingLong((AuctionLot lot) -> -lot.profit);
        if (sort.isSelected(SORT_PRICE)) return Comparator.comparingLong((AuctionLot lot) -> lot.comparePrice);
        return Comparator.comparingDouble((AuctionLot lot) -> -lot.discount);
    }

    private void announce(List<AuctionLot> result) {
        if (!notify.isValue()) return;
        for (AuctionLot lot : result) {
            if (lot.discount < notifyAt.getValue() || !notified.add(lot.signature)) continue;
            NotificationCenter.get().success(AuctionMarket.displayName(lot.slot.getStack()) + ": -" + Math.round(lot.discount)
                    + "%, " + AuctionLot.compact(lot.comparePrice), 3500L);
            return;
        }
    }

    private static long median(List<AuctionLot> lots) {
        if (lots.isEmpty()) return 0L;
        long[] prices = lots.stream().mapToLong(lot -> lot.unitPrice).sorted().toArray();
        return prices[prices.length / 2];
    }

    private List<AuctionLot> collect(HandledScreen<?> screen) {
        List<AuctionLot> lots = new ArrayList<>();
        long floor = (long) minPrice.getValue() * 1_000L;
        long ceiling = (long) maxPrice.getValue() * 1_000_000L;
        boolean perUnit = compare.isSelected(COMPARE_UNIT);
        for (Slot slot : screen.getScreenHandler().slots) {
            if (mc.player != null && slot.inventory == mc.player.getInventory()) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty() || isFiltered(stack)) continue;
            AuctionPriceParser.Price price = AuctionPriceParser.parse(stack);
            if (!price.valid()) continue;
            int count = Math.max(1, stack.getCount());
            long unit = price.unit(count);
            if (unit <= 0L) continue;
            long cmp = perUnit ? unit : price.lot(count);
            if (floor > 0L && cmp < floor || ceiling > 0L && cmp > ceiling) continue;
            lots.add(new AuctionLot(slot, unit, cmp));
        }
        return lots;
    }

    private boolean isFiltered(ItemStack stack) {
        int revision = filters.getRevision();
        if (revision != filtersRevision) {
            filtersRevision = revision;
            skipThorns = filters.isSelected("Шипы");
            skipVanishing = filters.isSelected("Проклятие утраты");
            skipDamaged = filters.isSelected("Повреждённые");
        }
        return skipThorns && AuctionUtils.hasThornsEnchantment(stack)
                || skipVanishing && AuctionUtils.hasVanishingCurse(stack)
                || skipDamaged && stack.isDamageable() && stack.isDamaged();
    }

    private AuctionMarket.Baseline baselineMode() {
        if (baseline.isSelected(BASE_MIN)) return AuctionMarket.Baseline.MINIMUM;
        if (baseline.isSelected(BASE_AVG)) return AuctionMarket.Baseline.AVERAGE;
        return AuctionMarket.Baseline.MEDIAN;
    }

    private void clearPage() {
        highlighted.clear();
        pageLots.clear();
        overlay.reset();
        lastSyncId = -1;
        lastPageHash = 0;
        lastPriced = 0;
    }

    private void reset() {
        clearPage();
        needUpdate = true;
        lastUpdate = 0L;
        market.setTtlMillis(memoryMinutes.getInt() * 60_000L);
    }

    private static int pageHash(List<AuctionLot> lots) {
        int hash = lots.size();
        for (AuctionLot lot : lots) {
            hash = hash * 31 + lot.slot.getIndex();
            hash = hash * 31 + lot.signature;
            hash = hash * 31 + Long.hashCode(lot.unitPrice);
        }
        return hash;
    }
}
