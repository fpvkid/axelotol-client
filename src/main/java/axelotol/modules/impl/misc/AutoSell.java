package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.ChatReceivedEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.chat.HumanChatTyper;
import axelotol.util.timer.TimerUtil;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

@FunctionRegister(
        name = "AutoSell",
        category = ModuleCategory.MISC,
        description = "Авто-продажа и перевыставление товаров на аукционе (FunTime и другие сервера)"
)
public class AutoSell extends ModuleStructure {
    private static final String SRV_FUNTIME = "FunTime";
    private static final String SRV_HOLLY = "HollyWorld";
    private static final String SRV_REALLY = "ReallyWorld";
    private static final String SRV_CUSTOM = "Свой";

    private static final String MODE_ALL = "Весь инвентарь";
    private static final String MODE_HOTBAR = "Только хотбар";
    private static final String MODE_SPECIFIC = "Конкретные предметы";

    private static final String RELIST_SMART = "Умный (ФТ)";
    private static final String RELIST_BTN = "Кнопка перевыставить";
    private static final String RELIST_TAKE = "Забрать и продать";

    private enum RelistState {
        IDLE,
        WAIT_MAIN_GUI,
        WAIT_STORAGE_GUI,
        PROCESS_STORAGE,
        WAIT_CLOSE
    }

    private final SelectSetting server = new SelectSetting(
            "Сервер",
            "Пресет аукциона: FunTime, HollyWorld, ReallyWorld или Свой"
    ).value(SRV_FUNTIME, SRV_HOLLY, SRV_REALLY, SRV_CUSTOM).selected(SRV_FUNTIME);

    private final SelectSetting sellMode = new SelectSetting(
            "Режим продажи",
            "Какие предметы выставлять на аукцион"
    ).value(MODE_ALL, MODE_HOTBAR, MODE_SPECIFIC).selected(MODE_HOTBAR);

    private final MultiSelectSetting itemSelection = createItemSelection()
            .visible(() -> sellMode.isSelected(MODE_SPECIFIC));

    private final BooleanSetting includeArmor = new BooleanSetting(
            "Продавать броню",
            "Включает слоты надетой брони в режиме «Весь инвентарь»"
    ).setValue(false).visible(() -> sellMode.isSelected(MODE_ALL));

    private final TextSetting price = new TextSetting(
            "Цена",
            "Цена продажи (подставляется вместо {price})"
    ).setText("1000");

    private final TextSetting customSellCmd = new TextSetting(
            "Команда продажи",
            "Шаблон команды продажи ({price} = цена)"
    ).setText("ah sell {price}").visible(() -> server.isSelected(SRV_CUSTOM));

    private final SliderSettings sellDelayMs = new SliderSettings(
            "Задержка продажи (мс)",
            "Пауза между выставлением предметов"
    ).range(400, 15000).setValue(3200);

    private final SliderSettings fullAhPauseSec = new SliderSettings(
            "Пауза полного АХ (с)",
            "Сколько ждать, если аукцион переполнен"
    ).range(5, 120).setValue(15);

    private final BooleanSetting autoRelist = new BooleanSetting(
            "Авто-перевыставление",
            "Периодически открывает /ah и перевыставляет/забирает истекшие товары"
    ).setValue(true);

    private final SelectSetting relistMode = new SelectSetting(
            "Способ",
            "Как перевыставлять товары в меню аукциона"
    ).value(RELIST_SMART, RELIST_BTN, RELIST_TAKE)
            .selected(RELIST_SMART)
            .visible(autoRelist::isValue);

    private final SliderSettings relistIntervalSec = new SliderSettings(
            "Интервал /ah (с)",
            "Как часто проверять истекшие товары"
    ).range(15, 600).setValue(90).visible(autoRelist::isValue);

    private final TextSetting customAhCmd = new TextSetting(
            "Команда /ah",
            "Команда открытия аукциона или хранилища"
    ).setText("ah").visible(() -> autoRelist.isValue() && server.isSelected(SRV_CUSTOM));

    private final TextSetting customStorageKeywords = new TextSetting(
            "Кнопки меню",
            "Ключевые слова кнопки хранилища/товаров через запятую"
    ).setText("хранилище,мои товары,непродан,истек,expired,storage")
            .visible(() -> autoRelist.isValue() && server.isSelected(SRV_CUSTOM));

    private final SliderSettings guiClickDelayMs = new SliderSettings(
            "Задержка в GUI (мс)",
            "Пауза между кликами внутри меню аукциона"
    ).range(200, 1500).setValue(550).visible(autoRelist::isValue);

    private final BooleanSetting relistOnEmpty = new BooleanSetting(
            "Проверять /ah если пусто",
            "Сразу проверяет /ah на истекшие товары, если в инвентаре нет предметов на продажу"
    ).setValue(true).visible(autoRelist::isValue);

    private final BooleanSetting humanTyping = new BooleanSetting(
            "Печать по буквам",
            "Набирает команды в чате по буквам"
    ).setValue(true);

    private final SelectSetting typeSpeed = new SelectSetting(
            "Скорость печати",
            "Скорость набора команды: Медленно (~600 мс), Средне (~400 мс), Быстро (~240 мс)"
    ).value("Медленно", "Средне", "Быстро")
            .selected("Средне")
            .visible(humanTyping::isValue);

    private final SliderSettings jitterMs = new SliderSettings(
            "Разброс (мс)",
            "Случайное добавление к задержке для имитации человека"
    ).range(0, 2500).setValue(1100);

    private final BooleanSetting antiAfk = new BooleanSetting(
            "Анти-АФК",
            "Лёгкие движения и повороты, чтобы не кикнуло за АФК"
    ).setValue(false);

    private final SliderSettings antiAfkInterval = new SliderSettings(
            "Интервал Анти-АФК (с)",
            "Как часто выполнять действие Анти-АФК"
    ).range(10, 120).setValue(25).visible(antiAfk::isValue);

    private final BooleanSetting humanBreaks = new BooleanSetting(
            "Человеческие паузы",
            "Случайные перерывы каждые несколько минут и плавный разброс интервалов (защита от бана на ФТ)"
    ).setValue(true);

    private final BooleanSetting autoDisable = new BooleanSetting(
            "Выключать если пусто",
            "Отключает AutoSell, когда подходящие предметы закончились"
    ).setValue(false);

    private final GroupSetting sellGroup = new GroupSetting(
            "Продажа",
            "Предметы, цена, команда и задержки выставления"
    ).setValue(true);

    private final GroupSetting relistGroup = new GroupSetting(
            "Перевыставление",
            "Автоматическое обновление истекших лотов на FunTime и других серверах"
    ).setValue(true);

    private final GroupSetting safetyGroup = new GroupSetting(
            "Безопасность и АФК",
            "Печать по буквам, рандомизация и Анти-АФК"
    ).setValue(false);

    private final HumanChatTyper typer = new HumanChatTyper();
    private final TimerUtil sellTimer = new TimerUtil();
    private final TimerUtil afkTimer = new TimerUtil();
    private final TimerUtil relistTimer = new TimerUtil();
    private final TimerUtil guiTimer = new TimerUtil();
    private final Random random = new Random();

    private RelistState relistState = RelistState.IDLE;
    private boolean relistPending;
    private int collectedInRelist;
    private long stateEnteredMs;
    private long currentSellJitter;
    private long currentGuiJitter;
    private long nextRelistWaitMs;
    private long nextAfkWaitMs;
    private long nextBreakAtMs;
    private long pauseSellUntilMs;
    private int sneakTicks;
    private int postSwapWaitTicks;
    private int invSwapStage;
    private int invSwapSourceSlot = -1;
    private int invSwapHotbarSlot = -1;
    private int relistClicksLeft;

    public AutoSell() {
        sellGroup.settings(sellMode, itemSelection, includeArmor, price, customSellCmd, sellDelayMs, fullAhPauseSec);
        relistGroup.settings(autoRelist, relistMode, relistIntervalSec, relistOnEmpty, customAhCmd, customStorageKeywords, guiClickDelayMs);
        safetyGroup.settings(humanTyping, typeSpeed, jitterMs, humanBreaks, antiAfk, antiAfkInterval, autoDisable);
        settings(server, sellGroup, relistGroup, safetyGroup);
    }

    @Override
    public void activate() {
        super.activate();
        sellTimer.reset();
        afkTimer.reset();
        relistTimer.reset();
        guiTimer.reset();
        typer.cancel();
        relistState = RelistState.IDLE;
        relistPending = false;
        pauseSellUntilMs = 0L;
        sneakTicks = 0;
        postSwapWaitTicks = 0;
        invSwapStage = 0;
        invSwapSourceSlot = -1;
        invSwapHotbarSlot = -1;
        relistClicksLeft = 0;
        scheduleNextBreak();
        rollJitter();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        typer.cancel();
        relistState = RelistState.IDLE;
        if (mc.options != null && sneakTicks > 0) {
            mc.options.sneakKey.setPressed(false);
        }
        if (mc.currentScreen instanceof InventoryScreen && invSwapStage > 0) {
            mc.setScreen(null);
        }
        sneakTicks = 0;
        postSwapWaitTicks = 0;
        invSwapStage = 0;
    }

    @EventHandler
    public void onChat(ChatReceivedEvent event) {
        if (!isState() || event.getMessage() == null) return;
        String msg = event.getMessage().toLowerCase(Locale.ROOT);
        if (msg.contains("капча") || msg.contains("captcha") || msg.contains("проверк")
                || msg.contains("вы не бот") || msg.contains("подтвердите")) {
            pauseSellUntilMs = System.currentTimeMillis() + 60_000L;
            typer.cancel();
            relistState = RelistState.IDLE;
            NotificationCenter.get().info("AutoSell: обнаружена проверка/капча, пауза 60с!", 5000L);
        } else if (msg.contains("максимум") || msg.contains("лимит") || msg.contains("переполнен")
                || msg.contains("не более") || msg.contains("слот") || msg.contains("limit") || msg.contains("too many")) {
            long basePause = (long) (fullAhPauseSec.getValue() * 1000L);
            long jitter = (long) (basePause * (0.8 + random.nextDouble() * 0.45));
            pauseSellUntilMs = System.currentTimeMillis() + jitter;
            NotificationCenter.get().info("AutoSell: АХ полон, жду освобождения слота (" + (jitter / 1000L) + "с)", 2500L);
        } else if (msg.contains("купил") || msg.contains("продан") || msg.contains("приобрёл")) {
            pauseSellUntilMs = 0L;
        } else if (msg.contains("слишком часто") || msg.contains("подождите") || msg.contains("cooldown")) {
            pauseSellUntilMs = Math.max(pauseSellUntilMs, System.currentTimeMillis() + 6000L + random.nextInt(4000));
            rollJitter();
        } else if (msg.contains("истек") || msg.contains("не куплено") || msg.contains("возвращен") || msg.contains("хранилищ")) {
            relistPending = true;
        } else if (msg.contains("нажать на предмет") || msg.contains("для входа на аукцион")) {
            relistState = RelistState.IDLE;
            if (mc.player != null) mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.player.networkHandler == null) return;

        if (sneakTicks > 0) {
            sneakTicks--;
            if (sneakTicks == 0 && mc.options != null) {
                mc.options.sneakKey.setPressed(false);
            }
        }

        if (typer.tick()) {
            return;
        }

        if (handleRelistState()) {
            return;
        }

        if (handleInvSwap()) {
            return;
        }

        tickAntiAfk();

        if (mc.currentScreen != null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now < pauseSellUntilMs) {
            return;
        }

        if (humanBreaks.isValue() && now >= nextBreakAtMs) {
            long breakMs = 15_000L + random.nextInt(23_000);
            pauseSellUntilMs = now + breakMs;
            scheduleNextBreak();
            return;
        }

        if (autoRelist.isValue() && countFreeInvSlots() >= 2
                && (relistPending || relistTimer.finished(nextRelistWaitMs))) {
            startRelist();
            return;
        }

        if (postSwapWaitTicks > 0) {
            postSwapWaitTicks--;
            if (postSwapWaitTicks == 0) {
                sendSellCommand();
            }
            return;
        }

        if (!sellTimer.finished((long) sellDelayMs.getValue() + currentSellJitter)) {
            return;
        }

        String cleanPrice = sanitizePrice(price.getText());
        if (cleanPrice.isEmpty()) {
            return;
        }

        int targetSlot = findNextSellSlot();
        if (targetSlot < 0) {
            if (autoRelist.isValue() && relistOnEmpty.isValue() && relistTimer.finished(nextRelistWaitMs)) {
                startRelist();
                return;
            }
            if (autoDisable.isValue() && !autoRelist.isValue()) {
                NotificationCenter.get().info("AutoSell: подходящие предметы закончились", 2500L);
                setState(false);
            }
            sellTimer.reset();
            return;
        }

        int hotbarSlot = targetSlot < 9 ? targetSlot : mc.player.getInventory().getSelectedSlot();
        if (mc.player.getInventory().getSelectedSlot() != hotbarSlot) {
            mc.player.getInventory().setSelectedSlot(hotbarSlot);
        }

        if (targetSlot >= 9) {
            if (mc.interactionManager == null) return;
            invSwapSourceSlot = targetSlot;
            invSwapHotbarSlot = hotbarSlot;
            invSwapStage = 1;
            postSwapWaitTicks = 5 + random.nextInt(5);
            mc.setScreen(new InventoryScreen(mc.player));
            return;
        }

        if (mc.player.getInventory().getSelectedSlot() != hotbarSlot) {
            mc.player.getInventory().setSelectedSlot(hotbarSlot);
            postSwapWaitTicks = 6 + random.nextInt(7);
            return;
        }

        sendSellCommand();
    }

    private void startRelist() {
        if (mc.player == null || mc.player.networkHandler == null) return;
        relistTimer.reset();
        relistPending = false;
        collectedInRelist = 0;
        relistState = RelistState.WAIT_MAIN_GUI;
        stateEnteredMs = System.currentTimeMillis();
        relistClicksLeft = Math.min(18, Math.max(1, countFreeInvSlots() - 1));
        String ahCmd = resolveAhCommand();
        if (humanTyping.isValue()) {
            typer.start("/" + ahCmd, typeSpeed.getSelected(), () -> {
                stateEnteredMs = System.currentTimeMillis();
                guiTimer.reset();
            });
        } else {
            mc.player.networkHandler.sendChatCommand(ahCmd);
            guiTimer.reset();
        }
    }

    private boolean handleInvSwap() {
        if (invSwapStage == 0) return false;
        if (mc.player == null || mc.interactionManager == null) {
            invSwapStage = 0;
            return false;
        }
        if (postSwapWaitTicks > 0) {
            postSwapWaitTicks--;
            return true;
        }
        if (invSwapStage == 1) {
            if (!(mc.currentScreen instanceof InventoryScreen)) {
                invSwapStage = 0;
                return false;
            }
            int screenSlot = toPlayerScreenSlot(invSwapSourceSlot);
            mc.interactionManager.clickSlot(
                    mc.player.playerScreenHandler.syncId,
                    screenSlot,
                    invSwapHotbarSlot,
                    SlotActionType.SWAP,
                    mc.player
            );
            invSwapStage = 2;
            postSwapWaitTicks = 4 + random.nextInt(5);
            return true;
        }
        if (invSwapStage == 2) {
            if (mc.currentScreen instanceof InventoryScreen) {
                mc.setScreen(null);
            }
            invSwapStage = 0;
            postSwapWaitTicks = 6 + random.nextInt(7);
            return true;
        }
        invSwapStage = 0;
        return false;
    }

    private void scheduleNextBreak() {
        nextBreakAtMs = System.currentTimeMillis() + (300_000L + random.nextInt(360_000));
    }

    private boolean handleRelistState() {
        if (relistState == RelistState.IDLE) return false;
        long now = System.currentTimeMillis();
        if (relistState == RelistState.WAIT_CLOSE) {
            if (guiTimer.finished(320L + random.nextInt(380)) || now - stateEnteredMs > 1200L) {
                if (mc.player != null && mc.currentScreen instanceof GenericContainerScreen) {
                    mc.player.closeHandledScreen();
                }
                relistState = RelistState.IDLE;
                relistTimer.reset();
                rollJitter();
                if (collectedInRelist > 0) {
                    NotificationCenter.get().info("AutoSell: забрано из хранилища (" + collectedInRelist + "), выставляю", 2000L);
                } else {
                    nextRelistWaitMs = (long) (nextRelistWaitMs * 1.5);
                }
                collectedInRelist = 0;
                sellTimer.reset();
                return false;
            }
            return true;
        }
        if (now - stateEnteredMs > 8000L) {
            if (mc.currentScreen instanceof GenericContainerScreen && mc.player != null) {
                mc.player.closeHandledScreen();
            }
            relistState = RelistState.IDLE;
            return false;
        }

        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            return true;
        }

        if (!guiTimer.finished((long) guiClickDelayMs.getValue() + currentGuiJitter)) {
            return true;
        }

        ScreenHandler handler = screen.getScreenHandler();
        int containerSlots = Math.max(0, handler.slots.size() - 36);
        if (containerSlots == 0) {
            relistState = RelistState.IDLE;
            return false;
        }

        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        if (title.contains("проверк") || title.contains("капча") || title.contains("captcha") || title.contains("бот")) {
            pauseSellUntilMs = now + 60_000L;
            relistState = RelistState.IDLE;
            NotificationCenter.get().info("AutoSell: проверка в меню! Пауза 60с", 5000L);
            return false;
        }
        int storageBtnInBottom = findSlotByKeywords(handler, Math.max(0, containerSlots - 9), containerSlots, resolveStorageKeywords());
        boolean hasRefreshOrBack = findSlotByKeywords(handler, Math.max(0, containerSlots - 9), containerSlots,
                new String[]{"обновить", "назад", "refresh", "back"}) >= 0;
        boolean inStorage = title.contains("хранилищ") || title.contains("непродан")
                || title.contains("истек") || title.contains("мои товар")
                || title.contains("expired") || title.contains("storage")
                || (hasRefreshOrBack && storageBtnInBottom < 0);

        if (relistState == RelistState.WAIT_MAIN_GUI && !inStorage) {
            int directRelist = findSlotByKeywords(handler, 0, containerSlots,
                    new String[]{"перевыставить вс", "перевыставить", "relist all", "relist"});
            if (directRelist >= 0 && !relistMode.isSelected(RELIST_TAKE)) {
                clickSlot(handler, directRelist);
                finishRelistSoon();
                return true;
            }

            int storageBtn = findSlotByKeywords(handler, 0, containerSlots, resolveStorageKeywords());
            if (storageBtn >= 0) {
                clickSlot(handler, storageBtn);
                relistState = RelistState.WAIT_STORAGE_GUI;
                stateEnteredMs = now;
                guiTimer.reset();
                return true;
            }

            finishRelistSoon();
            return true;
        }

        if (inStorage || relistState == RelistState.WAIT_STORAGE_GUI || relistState == RelistState.PROCESS_STORAGE) {
            relistState = RelistState.PROCESS_STORAGE;
            if (!relistMode.isSelected(RELIST_TAKE)) {
                int relistAll = findSlotByKeywords(handler, 0, containerSlots,
                        new String[]{"перевыставить вс", "перевыставить", "relist all", "relist", "вернуть вс"});
                if (relistAll >= 0) {
                    clickSlot(handler, relistAll);
                    NotificationCenter.get().info("AutoSell: товары перевыставлены", 2000L);
                    finishRelistSoon();
                    return true;
                }
            }

            int itemSlot = findExpiredItemSlot(handler, containerSlots, true);
            if (itemSlot >= 0 && relistClicksLeft > 0 && countFreeInvSlots() >= 2) {
                relistClicksLeft--;
                collectedInRelist++;
                clickSlot(handler, itemSlot);
                stateEnteredMs = now;
                guiTimer.reset();
                return true;
            }

            finishRelistSoon();
            return true;
        }
        return false;
    }

    private void finishRelistSoon() {
        relistState = RelistState.WAIT_CLOSE;
        stateEnteredMs = System.currentTimeMillis();
        guiTimer.reset();
    }

    private int countFreeInvSlots() {
        if (mc.player == null) return 0;
        int free = 0;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isEmpty()) free++;
        }
        return free;
    }

    private void clickSlot(ScreenHandler handler, int slotIndex) {
        if (mc.interactionManager == null || mc.player == null) return;
        mc.interactionManager.clickSlot(handler.syncId, slotIndex, 0, SlotActionType.PICKUP, mc.player);
        rollJitter();
    }

    private int findSlotByKeywords(ScreenHandler handler, int from, int to, String[] keywords) {
        for (int i = from; i < to; i++) {
            Slot s = handler.slots.get(i);
            ItemStack st = s.getStack();
            if (st.isEmpty()) continue;
            String text = collectItemText(st);
            for (String kw : keywords) {
                String k = kw.trim().toLowerCase(Locale.ROOT);
                if (!k.isEmpty() && text.contains(k)) {
                    return i;
                }
            }
        }
        return -1;
    }

    private int findExpiredItemSlot(ScreenHandler handler, int containerSlots, boolean inStorage) {
        // Верхние ряды (исключая нижнюю панель навигации)
        int limit = Math.max(0, containerSlots - 9);
        for (int i = 0; i < limit; i++) {
            ItemStack st = handler.slots.get(i).getStack();
            if (st.isEmpty()) continue;
            Item item = st.getItem();
            if (item == Items.BARRIER || item == Items.ARROW || item.getTranslationKey().contains("stained_glass_pane")) {
                continue;
            }
            String text = collectItemText(st);
            if (text.contains("обновить") || text.contains("назад") || text.contains("страниц")
                    || text.contains("поиск") || text.contains("сортировк") || text.contains("скрыть")) {
                continue;
            }
            if (inStorage || text.contains("истек") || text.contains("непродан") || text.contains("забрать")
                    || text.contains("перевыставить") || text.contains("expired") || text.contains("хранилищ")) {
                return i;
            }
        }
        return -1;
    }

    private String collectItemText(ItemStack stack) {
        StringBuilder sb = new StringBuilder();
        sb.append(stack.getName().getString().toLowerCase(Locale.ROOT));
        if (mc.player != null) {
            try {
                List<Text> tip = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
                for (Text t : tip) {
                    sb.append('\n').append(t.getString().toLowerCase(Locale.ROOT));
                }
            } catch (Exception ignored) {
            }
        }
        return sb.toString();
    }

    private String resolveAhCommand() {
        return switch (server.getSelected()) {
            case SRV_FUNTIME, SRV_HOLLY, SRV_REALLY -> "ah";
            default -> {
                String raw = customAhCmd.getText().trim();
                if (raw.startsWith("/")) raw = raw.substring(1);
                yield raw.isEmpty() ? "ah" : raw;
            }
        };
    }

    private String[] resolveStorageKeywords() {
        return switch (server.getSelected()) {
            case SRV_FUNTIME -> new String[]{"хранилище", "непродан", "мои товары", "ваши товары", "истек"};
            case SRV_HOLLY -> new String[]{"мои товары", "хранилище", "истек", "непродан"};
            case SRV_REALLY -> new String[]{"мои предметы", "мои товары", "истек", "хранилище"};
            default -> customStorageKeywords.getText().split(",");
        };
    }

    private String buildSellCommand(String cleanPrice) {
        String tpl = switch (server.getSelected()) {
            case SRV_FUNTIME, SRV_HOLLY, SRV_REALLY -> "ah sell {price}";
            default -> {
                String raw = customSellCmd.getText().trim();
                if (raw.startsWith("/")) raw = raw.substring(1);
                yield raw.isEmpty() ? "ah sell {price}" : raw;
            }
        };
        if (tpl.contains("{price}")) {
            return tpl.replace("{price}", cleanPrice);
        }
        return tpl + " " + cleanPrice;
    }

    private void sendSellCommand() {
        if (mc.player == null || mc.player.networkHandler == null) return;
        String cleanPrice = sanitizePrice(price.getText());
        if (cleanPrice.isEmpty() || mc.player.getMainHandStack().isEmpty()) {
            sellTimer.reset();
            rollJitter();
            return;
        }
        String cmd = buildSellCommand(cleanPrice);
        if (humanTyping.isValue()) {
            typer.start("/" + cmd, typeSpeed.getSelected(), () -> {
                sellTimer.reset();
                rollJitter();
            });
        } else {
            mc.player.networkHandler.sendChatCommand(cmd);
            sellTimer.reset();
            rollJitter();
        }
    }

    private void rollJitter() {
        int j = (int) jitterMs.getValue();
        currentSellJitter = j > 0 ? random.nextInt(j + 1) : 0L;
        currentGuiJitter = 140L + random.nextInt(320);
        long baseRelist = (long) (relistIntervalSec.getValue() * 1000L);
        nextRelistWaitMs = Math.max(10_000L, (long) (baseRelist * (0.78 + random.nextDouble() * 0.48)));
        long baseAfk = (long) (antiAfkInterval.getValue() * 1000.0f);
        nextAfkWaitMs = Math.max(6_000L, (long) (baseAfk * (0.65 + random.nextDouble() * 0.70)));
    }

    private static int toPlayerScreenSlot(int invSlot) {
        if (invSlot == 40) return 45;
        if (invSlot >= 36 && invSlot <= 39) return 44 - invSlot;
        return invSlot;
    }

    private void tickAntiAfk() {
        if (!antiAfk.isValue() || mc.currentScreen != null || mc.player == null) return;
        if (!afkTimer.finished(nextAfkWaitMs)) return;
        afkTimer.reset();
        long baseAfk = (long) (antiAfkInterval.getValue() * 1000.0f);
        nextAfkWaitMs = Math.max(6_000L, (long) (baseAfk * (0.65 + random.nextDouble() * 0.70)));

        int action = random.nextInt(3);
        switch (action) {
            case 0 -> {
                float yawDelta = (random.nextBoolean() ? 1f : -1f) * (1.5f + random.nextFloat() * 4.0f);
                float pitchDelta = (random.nextFloat() - 0.5f) * 2.2f;
                mc.player.setYaw(mc.player.getYaw() + yawDelta);
                mc.player.setPitch(Math.max(-89f, Math.min(89f, mc.player.getPitch() + pitchDelta)));
            }
            case 1 -> {
                if (mc.options != null) {
                    mc.options.sneakKey.setPressed(true);
                    sneakTicks = 3 + random.nextInt(5);
                }
            }
            default -> {
                if (mc.player.isOnGround() && random.nextInt(3) == 0) {
                    mc.player.jump();
                } else {
                    float yawDelta = (random.nextBoolean() ? 1f : -1f) * (2.0f + random.nextFloat() * 5.0f);
                    mc.player.setYaw(mc.player.getYaw() + yawDelta);
                }
            }
        }
    }

    private int findNextSellSlot() {
        if (mc.player == null) return -1;
        int maxSlot = sellMode.isSelected(MODE_HOTBAR) ? 8 : 35;
        boolean specific = sellMode.isSelected(MODE_SPECIFIC);
        List<String> selectedIds = specific ? itemSelection.getSelected() : List.of();
        if (specific && selectedIds.isEmpty()) {
            return -1;
        }

        for (int slot = 0; slot <= maxSlot; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty()) continue;
            if (!specific) {
                return slot;
            }
            String id = Registries.ITEM.getId(stack.getItem()).toString();
            if (selectedIds.contains(id)) {
                return slot;
            }
        }
        if (sellMode.isSelected(MODE_ALL)) {
            if (!mc.player.getInventory().getStack(40).isEmpty()) {
                return 40;
            }
            if (includeArmor.isValue()) {
                for (int slot = 36; slot <= 39; slot++) {
                    if (!mc.player.getInventory().getStack(slot).isEmpty()) {
                        return slot;
                    }
                }
            }
        }
        return -1;
    }

    private static String sanitizePrice(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return "";
        return trimmed.replaceAll("\\s+", "");
    }

    private static MultiSelectSetting createItemSelection() {
        record ItemOption(String id, String name) {}
        List<ItemOption> options = new ArrayList<>();
        Map<String, Integer> duplicateNames = new LinkedHashMap<>();

        for (Identifier id : Registries.ITEM.getIds()) {
            Item item = Registries.ITEM.get(id);
            if (item == Items.AIR) continue;
            String name = item.getName().getString();
            options.add(new ItemOption(id.toString(), name));
            duplicateNames.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
        }

        options.sort(Comparator.comparing(ItemOption::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(ItemOption::id));

        List<String> labels = new ArrayList<>(options.size());
        for (ItemOption option : options) {
            String label = duplicateNames.get(option.name().toLowerCase(Locale.ROOT)) > 1
                    ? option.name() + " [" + option.id() + "]"
                    : option.name();
            labels.add(label);
        }

        MultiSelectSetting selection = new MultiSelectSetting(
                "Предметы",
                "Выберите предметы для продажи или найдите их по названию и ID"
        ).value(labels.toArray(String[]::new)).searchable();

        for (int i = 0; i < options.size(); i++) {
            ItemOption option = options.get(i);
            String label = labels.get(i);
            selection.alias(label, option.id());
            selection.optionLabel(option.id(), label);
        }
        return selection;
    }
}
