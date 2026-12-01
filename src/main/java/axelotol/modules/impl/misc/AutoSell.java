package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.timer.TimerUtil;
import axelotol.util.chat.HumanChatTyper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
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
        description = "Автоматически выставляет предметы на аукцион (/ah sell) с печатью по буквам и встроенным Анти-АФК"
)
public class AutoSell extends ModuleStructure {
    private static final String MODE_ALL = "Весь инвентарь";
    private static final String MODE_HOTBAR = "Только хотбар";
    private static final String MODE_SPECIFIC = "Конкретные предметы";

    private final SelectSetting sellMode = new SelectSetting(
            "Режим продажи",
            "Какие предметы выставлять на аукцион"
    ).value(MODE_ALL, MODE_HOTBAR, MODE_SPECIFIC).selected(MODE_HOTBAR);

    private final MultiSelectSetting itemSelection = createItemSelection()
            .visible(() -> sellMode.isSelected(MODE_SPECIFIC));

    private final TextSetting price = new TextSetting(
            "Цена",
            "Цена продажи для команды /ah sell <цена>"
    ).setText("1000");

    private final SliderSettings sellDelayMs = new SliderSettings(
            "Задержка продажи (мс)",
            "Пауза между выставлением предметов"
    ).range(500, 10000).setValue(2000);

    private final BooleanSetting humanTyping = new BooleanSetting(
            "Печать по буквам",
            "Набирает команду /ah sell по буквам в чате"
    ).setValue(true);

    private final SelectSetting typeSpeed = new SelectSetting(
            "Скорость печати",
            "Скорость набора команды: Медленно (~100 мс), Средне (~50 мс), Быстро (~20 мс)"
    ).value("Медленно", "Средне", "Быстро")
            .selected("Средне")
            .visible(humanTyping::isValue);

    private final BooleanSetting antiAfk = new BooleanSetting(
            "Анти-АФК",
            "Лёгкие движения и повороты, чтобы не кикнуло за АФК"
    ).setValue(true);

    private final SliderSettings antiAfkInterval = new SliderSettings(
            "Интервал Анти-АФК (с)",
            "Как часто выполнять действие Анти-АФК"
    ).range(10, 120).setValue(25).visible(antiAfk::isValue);

    private final BooleanSetting autoDisable = new BooleanSetting(
            "Выключать если пусто",
            "Отключает AutoSell, когда подходящие предметы закончились"
    ).setValue(false);

    private final BooleanSetting includeArmor = new BooleanSetting(
            "Продавать броню",
            "Включает слоты надетой брони в режиме «Весь инвентарь»"
    ).setValue(false).visible(() -> sellMode.isSelected(MODE_ALL));

    private final HumanChatTyper typer = new HumanChatTyper();
    private final TimerUtil sellTimer = new TimerUtil();
    private final TimerUtil afkTimer = new TimerUtil();
    private final Random random = new Random();
    private int afkStep;
    private int sneakTicks;
    private int postSwapWaitTicks;

    public AutoSell() {
        settings(
                sellMode,
                itemSelection,
                price,
                sellDelayMs,
                humanTyping,
                typeSpeed,
                antiAfk,
                antiAfkInterval,
                autoDisable,
                includeArmor
        );
    }

    @Override
    public void activate() {
        super.activate();
        sellTimer.reset();
        afkTimer.reset();
        typer.cancel();
        sneakTicks = 0;
        postSwapWaitTicks = 0;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        typer.cancel();
        if (mc.options != null && sneakTicks > 0) {
            mc.options.sneakKey.setPressed(false);
        }
        sneakTicks = 0;
        postSwapWaitTicks = 0;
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

        tickAntiAfk();

        if (mc.currentScreen != null) {
            return;
        }
        if (postSwapWaitTicks > 0) {
            postSwapWaitTicks--;
            if (postSwapWaitTicks == 0) {
                sendSellCommand();
            }
            return;
        }
        if (!sellTimer.finished((long) sellDelayMs.getValue())) {
            return;
        }

        String cleanPrice = sanitizePrice(price.getText());
        if (cleanPrice.isEmpty()) {
            return;
        }

        int targetSlot = findNextSellSlot();
        if (targetSlot < 0) {
            if (autoDisable.isValue()) {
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
            int screenSlot = toPlayerScreenSlot(targetSlot);
            mc.interactionManager.clickSlot(
                    mc.player.playerScreenHandler.syncId,
                    screenSlot,
                    hotbarSlot,
                    SlotActionType.SWAP,
                    mc.player
            );
            postSwapWaitTicks = 2;
            return;
        }

        sendSellCommand();
    }

    private void sendSellCommand() {
        if (mc.player == null || mc.player.networkHandler == null) return;
        String cleanPrice = sanitizePrice(price.getText());
        if (cleanPrice.isEmpty() || mc.player.getMainHandStack().isEmpty()) {
            sellTimer.reset();
            return;
        }
        String cmd = "/ah sell " + cleanPrice;
        if (humanTyping.isValue()) {
            typer.start(cmd, typeSpeed.getSelected(), sellTimer::reset);
        } else {
            mc.player.networkHandler.sendChatCommand("ah sell " + cleanPrice);
            sellTimer.reset();
        }
    }

    private static int toPlayerScreenSlot(int invSlot) {
        if (invSlot == 40) return 45; // offhand
        if (invSlot >= 36 && invSlot <= 39) return 44 - invSlot; // armor: 39->5, 38->6, 37->7, 36->8
        return invSlot; // main inventory 9..35
    }

    private void tickAntiAfk() {
        if (!antiAfk.isValue() || mc.currentScreen != null || mc.player == null) return;
        long intervalMs = (long) (antiAfkInterval.getValue() * 1000.0f);
        if (!afkTimer.finished(intervalMs)) return;
        afkTimer.reset();

        int mode = afkStep++ % 3;
        switch (mode) {
            case 0 -> {
                float yawDelta = (random.nextBoolean() ? 1f : -1f) * (1.2f + random.nextFloat() * 2.0f);
                float pitchDelta = (random.nextFloat() - 0.5f) * 1.4f;
                mc.player.setYaw(mc.player.getYaw() + yawDelta);
                mc.player.setPitch(Math.max(-89f, Math.min(89f, mc.player.getPitch() + pitchDelta)));
            }
            case 1 -> {
                if (mc.options != null) {
                    mc.options.sneakKey.setPressed(true);
                    sneakTicks = 4;
                }
            }
            default -> {
                if (mc.player.isOnGround()) {
                    mc.player.jump();
                } else {
                    mc.player.setYaw(mc.player.getYaw() + (random.nextBoolean() ? 1.5f : -1.5f));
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
