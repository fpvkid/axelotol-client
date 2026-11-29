package axelotol.modules.impl.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.InputEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.hud.NotificationCenter;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.swap.SwapWheelEditor;
import axelotol.screens.swap.SwapWheelScreen;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.inventory.SwapExecutor;
import axelotol.util.inventory.SwapSettings;
import axelotol.util.repository.swap.SwapEntry;
import axelotol.util.repository.swap.SwapWheel;

import java.util.Comparator;
import java.util.function.Predicate;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "AutoSwap", category = ModuleCategory.COMBAT, description = "Меняет предметы в левой руке по кнопке или через колесо выбора")
public class AutoSwap extends ModuleStructure {

    private static final String PAIR = "Пара предметов";
    private static final String WHEEL = "Колесо свапа";
    private static final int OFFHAND_SCREEN_SLOT = 45;

    private final SelectSetting target = new SelectSetting("Что свапать", "Пара предметов или колесо выбора")
            .value(PAIR, WHEEL)
            .selected(PAIR);

    private final SelectSetting mode = new SelectSetting("Режим", "Способ свапа")
            .value("Instant", "Legit", "Свой")
            .selected("Legit");

    private final BindSetting swapBind = new BindSetting("Кнопка свапа", "Нажми для быстрого свапа, удерживай для выбора предмета");

    private final SelectSetting firstItem = new SelectSetting("Основной предмет", "Первый предмет")
            .value("Totem of Undying", "Player Head", "Golden Apple", "Shield")
            .visible(() -> target.getSelected().equals(PAIR));

    private final SelectSetting secondItem = new SelectSetting("Вторичный предмет", "Второй предмет")
            .value("Totem of Undying", "Player Head", "Golden Apple", "Shield")
            .visible(() -> target.getSelected().equals(PAIR));

    private final ButtonSetting editWheel = new ButtonSetting("Настроить колесо", "Восемь слотов, быстрый предмет и готовые наборы")
            .setButtonName("Открыть")
            .visible(() -> target.getSelected().equals(WHEEL));

    private final SliderSettings holdDelay = new SliderSettings("Задержка колеса", "Мс удержания до открытия меню выбора")
            .range(0, 400).setValue(140)
            .visible(() -> target.getSelected().equals(WHEEL));

    private final BooleanSetting custom = new BooleanSetting("Тонкая настройка", "Ручные задержки и стопы")
            .setValue(false)
            .visible(() -> mode.getSelected().equals("Свой"));

    private final BooleanSetting stopMovement = new BooleanSetting("Стоп движение", "Остановить WASD")
            .setValue(true).visible(this::tuning);

    private final BooleanSetting stopSprint = new BooleanSetting("Стоп спринт", "Остановить спринт")
            .setValue(true).visible(this::tuning);

    private final BooleanSetting closeInventory = new BooleanSetting("Закрыть инвентарь", "Отправить пакет закрытия")
            .setValue(true).visible(this::tuning);

    private final SliderSettings preStopMin = new SliderSettings("До стопа (мин)", "Мс до остановки")
            .range(0, 300).setValue(0).visible(this::tuning);

    private final SliderSettings preStopMax = new SliderSettings("До стопа (макс)", "Мс до остановки")
            .range(0, 300).setValue(50).visible(this::tuning);

    private final SliderSettings waitStopMin = new SliderSettings("Ожидание стопа (мин)", "Мс ожидания остановки")
            .range(0, 500).setValue(50).visible(this::tuning);

    private final SliderSettings waitStopMax = new SliderSettings("Ожидание стопа (макс)", "Мс ожидания остановки")
            .range(0, 500).setValue(150).visible(this::tuning);

    private final SliderSettings preSwapMin = new SliderSettings("До свапа (мин)", "Мс перед свапом")
            .range(0, 300).setValue(20).visible(this::tuning);

    private final SliderSettings preSwapMax = new SliderSettings("До свапа (макс)", "Мс перед свапом")
            .range(0, 300).setValue(100).visible(this::tuning);

    private final SliderSettings postSwapMin = new SliderSettings("После свапа (мин)", "Мс после свапа")
            .range(0, 300).setValue(20).visible(this::tuning);

    private final SliderSettings postSwapMax = new SliderSettings("После свапа (макс)", "Мс после свапа")
            .range(0, 300).setValue(80).visible(this::tuning);

    private final SliderSettings resumeMin = new SliderSettings("Восстановление (мин)", "Мс до восстановления")
            .range(0, 300).setValue(50).visible(this::tuning);

    private final SliderSettings resumeMax = new SliderSettings("Восстановление (макс)", "Мс до восстановления")
            .range(0, 300).setValue(150).visible(this::tuning);

    private final SliderSettings velocityThreshold = new SliderSettings("Порог скорости", "Порог для определения остановки")
            .range(0.0001f, 0.05f).setValue(0.001f).visible(this::tuning);

    private final SwapExecutor executor = new SwapExecutor();

    private long holdSince;
    private boolean wheelOpen;

    public AutoSwap() {
        super();
        editWheel.setRunnable(this::openEditor);
        settings(
                target, mode, swapBind, firstItem, secondItem, editWheel, holdDelay, custom,
                stopMovement, stopSprint, closeInventory,
                preStopMin, preStopMax, waitStopMin, waitStopMax,
                preSwapMin, preSwapMax, postSwapMin, postSwapMax,
                resumeMin, resumeMax, velocityThreshold
        );
    }

    private boolean tuning() {
        return mode.getSelected().equals("Свой") && custom.isValue();
    }

    private void openEditor() {
        if (mc.player == null || mc.world == null) {
            Chat.warn("Колесо настраивается в игре");
            return;
        }
        Screen parent = mc.currentScreen;
        boolean returnToGui = ClickGui.isOpen();
        mc.setScreen(new SwapWheelEditor(SwapWheel.get(), () -> {
            mc.setScreen(parent);
            if (returnToGui) {
                ClickGui.INSTANCE.openGui();
                ClickGui.INSTANCE.focusAndShowModule(this);
            }
        }));
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (e.isKeyDown(swapBind.getKey())) {
            if (executor.isRunning()) return;
            if (wheelMode()) {
                holdSince = System.currentTimeMillis();
            } else {
                swapPair();
            }
            return;
        }
        if (!e.isKeyReleased(swapBind.getKey(), true)) return;
        if (!wheelMode()) return;
        if (wheelOpen) {
            closeWheel();
        } else if (holdSince != 0L) {
            holdSince = 0L;
            swapQuick();
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) return;
        executor.tick();
        if (wheelOpen && !(mc.currentScreen instanceof SwapWheelScreen)) wheelOpen = false;
        if (!wheelOpen && mc.currentScreen != null) {
            holdSince = 0L;
            return;
        }
        if (!wheelMode() || wheelOpen || holdSince == 0L) return;
        if (System.currentTimeMillis() - holdSince < holdDelay.getInt()) return;
        holdSince = 0L;
        openWheel();
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.player == null) return;
        if (executor.isBlocking()) {
            e.setDirectionalLow(false, false, false, false);
            e.setJumping(false);
        }
    }

    private boolean wheelMode() {
        return target.getSelected().equals(WHEEL);
    }

    private void openWheel() {
        if (SwapWheel.get().isEmpty()) {
            Chat.warn("Колесо пустое, добавь предметы в настройках AutoSwap");
            return;
        }
        wheelOpen = true;
        mc.setScreen(new SwapWheelScreen(this::pick));
    }

    private void closeWheel() {
        wheelOpen = false;
        if (mc.currentScreen instanceof SwapWheelScreen screen) screen.releaseBind();
    }

    private void swapQuick() {
        SwapWheel wheel = SwapWheel.get();
        SwapEntry entry = wheel.at(wheel.quickSlot());
        if (entry == null) {
            Chat.warn("Колесо пустое, добавь предметы в настройках AutoSwap");
            return;
        }
        swapTo(entry);
    }

    private void pick(SwapEntry entry) {
        wheelOpen = false;
        swapTo(entry);
    }

    private void swapTo(SwapEntry entry) {
        if (executor.isRunning()) return;
        if (entry.matches(mc.player.getOffHandStack())) return;
        Slot slot = InventoryUtils.findSlot(s -> s.id != OFFHAND_SCREEN_SLOT && !s.getStack().isEmpty()
                && entry.matches(s.getStack()));
        if (slot == null) {
            Chat.err("Нет предмета в инвентаре: " + entry.stack().getName().getString());
            return;
        }
        run(slot);
    }

    private void swapPair() {
        Slot hotbar = findPairSlot(s -> s.id >= 36 && s.id <= 44);
        Slot slot = hotbar != null ? hotbar : findPairSlot(s -> s.id >= 9 && s.id <= 35);
        if (slot == null) {
            Chat.err("Предмет не найден в инвентаре");
            return;
        }
        run(slot);
    }

    private void run(Slot slot) {
        int id = slot.id;
        var player = mc.player;
        var handler = player.currentScreenHandler;
        ItemStack wanted = slot.getStack().copy();
        ItemStack previous = player.getOffHandStack().copy();
        String from = mc.player.getOffHandStack().isEmpty()
                ? "Воздух" : mc.player.getOffHandStack().getName().getString();
        String to = slot.getStack().getName().getString();
        executor.execute(() -> {
            if (mc.player != player || player.currentScreenHandler != handler
                    || !ItemStack.areEqual(slot.getStack(), wanted) || !ItemStack.areEqual(player.getOffHandStack(), previous)) return;
            if (InventoryUtils.swap(id, OFFHAND_SCREEN_SLOT)) NotificationCenter.notifySwap("AutoSwap", from + " → " + to);
        }, buildSettings());
    }

    private SwapSettings buildSettings() {
        return switch (mode.getSelected()) {
            case "Instant" -> SwapSettings.instant();
            case "Legit" -> SwapSettings.legit();
            default -> custom.isValue()
                    ? new SwapSettings()
                    .stopMovement(stopMovement.isValue())
                    .stopSprint(stopSprint.isValue())
                    .closeInventory(closeInventory.isValue())
                    .preStopDelay(preStopMin.getInt(), preStopMax.getInt())
                    .waitStopDelay(waitStopMin.getInt(), waitStopMax.getInt())
                    .preSwapDelay(preSwapMin.getInt(), preSwapMax.getInt())
                    .postSwapDelay(postSwapMin.getInt(), postSwapMax.getInt())
                    .resumeDelay(resumeMin.getInt(), resumeMax.getInt())
                    .velocityThreshold(velocityThreshold.getValue())
                    : SwapSettings.defaults();
        };
    }

    private Slot findPairSlot(Predicate<Slot> range) {
        Predicate<Slot> base = s -> s.id != OFFHAND_SCREEN_SLOT && !s.getStack().isEmpty() && range.test(s);
        Item first = itemOf(firstItem.getSelected());
        Item second = itemOf(secondItem.getSelected());
        ItemStack offHand = mc.player.getOffHandStack();
        Item offHandItem = offHand.getItem();
        Predicate<Slot> diff = base.and(s -> !isSame(s.getStack(), offHand));

        if (offHandItem == first) {
            Slot slot = pick(second, diff);
            if (slot != null) return slot;
            if (first == second) return null;
            return pick(first, diff);
        }
        if (offHandItem == second) {
            Slot slot = pick(first, diff);
            if (slot != null) return slot;
            return pick(second, diff);
        }
        Slot slot = pick(first, diff);
        return slot != null ? slot : pick(second, diff);
    }

    private static boolean isSame(ItemStack a, ItemStack b) {
        if (a == b) return true;
        if (a.isEmpty() || b.isEmpty()) return a.isEmpty() && b.isEmpty();
        if (a.getItem() != b.getItem()) return false;
        if (ItemStack.areItemsAndComponentsEqual(a, b)) return true;
        return a.getName().getString().equals(b.getName().getString());
    }

    private static Slot pick(Item item, Predicate<Slot> filter) {
        return InventoryUtils.findSlot(item, filter, Comparator.comparing(s -> s.getStack().hasEnchantments()));
    }

    private static Item itemOf(String name) {
        return switch (name) {
            case "Totem of Undying", "Тотем бессмертия" -> Items.TOTEM_OF_UNDYING;
            case "Player Head", "Голова игрока", "Сфера", "Шар" -> Items.PLAYER_HEAD;
            case "Golden Apple", "Золотое яблоко" -> Items.GOLDEN_APPLE;
            case "Shield", "Щит" -> Items.SHIELD;
            default -> Items.AIR;
        };
    }

    @Override
    public void deactivate() {
        executor.cancel();
        holdSince = 0L;
        if (wheelOpen && mc.currentScreen instanceof SwapWheelScreen screen) screen.close();
        wheelOpen = false;
    }
}
