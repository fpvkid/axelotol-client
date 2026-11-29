package axelotol.modules.impl.pve;

import axelotol.cmd.Chat;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.RotationUpdateEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;
import axelotol.util.autobrew.BlockInteractionHelper;
import axelotol.util.timer.StopWatch;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.BrewingStandScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

@FunctionRegister(name = "AutoPotionBrewer", category = ModuleCategory.PVE, description = "Автономно варит любое зелье в игре на выбор с обходами")
public class AutoPotionBrewer extends ModuleStructure {

    public enum PotionChoice {
        STRENGTH("Сила", true, Items.BLAZE_POWDER, null, true, true),
        SPEED("Скорость", true, Items.SUGAR, null, true, true),
        LEAPING("Прыгучесть", true, Items.RABBIT_FOOT, null, true, true),
        REGENERATION("Регенерация", true, Items.GHAST_TEAR, null, true, true),
        HEALING("Лечение", true, Items.GLISTERING_MELON_SLICE, null, true, false),
        FIRE_RESISTANCE("Огнестойкость", true, Items.MAGMA_CREAM, null, false, true),
        NIGHT_VISION("Ночное зрение", true, Items.GOLDEN_CARROT, null, false, true),
        INVISIBILITY("Невидимость", true, Items.GOLDEN_CARROT, Items.FERMENTED_SPIDER_EYE, false, true),
        WATER_BREATHING("Водное дыхание", true, Items.PUFFERFISH, null, false, true),
        SLOW_FALLING("Медленное падение", true, Items.PHANTOM_MEMBRANE, null, false, true),
        TURTLE_MASTER("Черепаший мастер", true, Items.TURTLE_SCUTE, null, true, true),
        POISON("Отравление", true, Items.SPIDER_EYE, null, true, true),
        SLOWNESS("Замедление", true, Items.SUGAR, Items.FERMENTED_SPIDER_EYE, true, true),
        WEAKNESS("Слабость", false, Items.FERMENTED_SPIDER_EYE, null, false, true),
        HARMING("Урон", true, Items.GLISTERING_MELON_SLICE, Items.FERMENTED_SPIDER_EYE, true, false);

        public final String label;
        public final boolean needsNetherWart;
        public final Item mainIngredient;
        public final Item invertIngredient;
        public final boolean supportsLevel2;
        public final boolean supportsRedstone;

        PotionChoice(String label, boolean needsNetherWart, Item mainIngredient, Item invertIngredient, boolean supportsLevel2, boolean supportsRedstone) {
            this.label = label;
            this.needsNetherWart = needsNetherWart;
            this.mainIngredient = mainIngredient;
            this.invertIngredient = invertIngredient;
            this.supportsLevel2 = supportsLevel2;
            this.supportsRedstone = supportsRedstone;
        }

        public static String[] labels() {
            PotionChoice[] values = values();
            String[] out = new String[values.length];
            for (int i = 0; i < values.length; i++) out[i] = values[i].label;
            return out;
        }

        public static PotionChoice byLabel(String label) {
            for (PotionChoice c : values()) {
                if (c.label.equalsIgnoreCase(label)) return c;
            }
            return STRENGTH;
        }
    }

    public final SelectSetting bypass = new SelectSetting("Обход", "Античит-профиль сервера")
            .value(PveBypass.Profile.labels())
            .selected(PveBypass.Profile.FUNTIME.label);

    public final SelectSetting potion = new SelectSetting("Зелье", "Какое зелье сварить")
            .value(PotionChoice.labels())
            .selected(PotionChoice.STRENGTH.label);

    public final SelectSetting level = new SelectSetting("Уровень", "Уровень эффекта")
            .value("Уровень I", "Уровень II (Светопыль)")
            .selected("Уровень II (Светопыль)");

    public final SelectSetting duration = new SelectSetting("Длительность", "Продление редстоуном")
            .value("Обычная", "Усиленная (Редстоун)")
            .selected("Обычная");

    public final SelectSetting form = new SelectSetting("Форма", "Тип зелья")
            .value("Обычное", "Взрывное (Порох)", "Туманное (Дыхание дракона)")
            .selected("Взрывное (Порох)");

    public final BooleanSetting autoOpen = new BooleanSetting("Авто-открытие", "Автоматически открывать ближайшую варочную стойку")
            .setValue(true);

    public final BooleanSetting autoRestart = new BooleanSetting("Авто-цикл", "Забирать готовые зелья и варить заново")
            .setValue(true);

    private final StopWatch stepTimer = new StopWatch();
    private final List<Item> stages = new ArrayList<>();
    private int stageIndex = 0;
    private boolean waitingForBrewStart = false;
    private boolean wasBrewing = false;
    private long nextDelayMs = 130L;
    private BlockPos standTarget;

    public AutoPotionBrewer() {
        super();
        settings(bypass, potion, level, duration, form, autoOpen, autoRestart);
        potion.onChange(this::resetStages);
        level.onChange(this::resetStages);
        duration.onChange(this::resetStages);
        form.onChange(this::resetStages);
    }

    public static AutoPotionBrewer getInstance() {
        return Instance.get(AutoPotionBrewer.class);
    }

    @Override
    public void activate() {
        resetStages();
    }

    @Override
    public void deactivate() {
        standTarget = null;
        waitingForBrewStart = false;
        wasBrewing = false;
    }

    private void resetStages() {
        stages.clear();
        PotionChoice choice = PotionChoice.byLabel(potion.getSelected());
        if (choice.needsNetherWart) stages.add(Items.NETHER_WART);
        stages.add(choice.mainIngredient);
        if (choice.invertIngredient != null) stages.add(choice.invertIngredient);

        if ("Уровень II (Светопыль)".equals(level.getSelected()) && choice.supportsLevel2) {
            stages.add(Items.GLOWSTONE_DUST);
        } else if ("Усиленная (Редстоун)".equals(duration.getSelected()) && choice.supportsRedstone) {
            stages.add(Items.REDSTONE);
        }

        if ("Взрывное (Порох)".equals(form.getSelected())) {
            stages.add(Items.GUNPOWDER);
        } else if ("Туманное (Дыхание дракона)".equals(form.getSelected())) {
            stages.add(Items.GUNPOWDER);
            stages.add(Items.DRAGON_BREATH);
        }
        stageIndex = 0;
        waitingForBrewStart = false;
        wasBrewing = false;
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (mc.player == null || mc.world == null || standTarget == null) return;
        if (mc.currentScreen instanceof BrewingStandScreen) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        Vec3d spot = BlockInteractionHelper.findVisibleSpot(standTarget);
        PveBypass.rotateTo(spot != null ? spot : Vec3d.ofCenter(standTarget), profile, this);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        PveBypass.Profile profile = PveBypass.Profile.byName(bypass.getSelected());
        if (!stepTimer.finished(nextDelayMs)) return;

        if (!(mc.currentScreen instanceof BrewingStandScreen) || !(mc.player.currentScreenHandler instanceof BrewingStandScreenHandler handler)) {
            if (autoOpen.isValue()) {
                tryOpenNearestStand(profile);
            }
            return;
        }

        standTarget = null;

        int brewTime = handler.getBrewTime();
        if (brewTime > 0) {
            wasBrewing = true;
            waitingForBrewStart = false;
            return;
        }

        if (waitingForBrewStart && !handler.getSlot(3).hasStack()) {
            waitingForBrewStart = false;
        }

        if (wasBrewing && brewTime == 0) {
            wasBrewing = false;
            stageIndex++;
        }

        // 1. Заправка огненного порошка (слот 4)
        if (handler.getFuel() <= 0 && !handler.getSlot(4).hasStack()) {
            int fuelSlot = findInventorySlot(handler, Items.BLAZE_POWDER, false);
            if (fuelSlot != -1) {
                moveItem(handler, fuelSlot, 4, profile);
                return;
            }
        }

        // 2. Если все этапы завершены — забираем зелья
        if (stageIndex >= stages.size()) {
            for (int bottleSlot = 0; bottleSlot < 3; bottleSlot++) {
                if (handler.getSlot(bottleSlot).hasStack()) {
                    quickMove(handler, bottleSlot, profile);
                    return;
                }
            }
            if (autoRestart.isValue()) {
                resetStages();
            } else {
                Chat.info("AutoPotionBrewer: варка завершена.");
                setState(false);
            }
            return;
        }

        // 3. Загружаем пузырьки воды в пустые слоты 0..2
        if (stageIndex == 0 && !handler.getSlot(3).hasStack()) {
            for (int bottleSlot = 0; bottleSlot < 3; bottleSlot++) {
                if (!handler.getSlot(bottleSlot).hasStack()) {
                    int waterSlot = findInventorySlot(handler, Items.POTION, true);
                    if (waterSlot != -1) {
                        moveItem(handler, waterSlot, bottleSlot, profile);
                        return;
                    }
                }
            }
        }

        boolean hasAnyBottle = handler.getSlot(0).hasStack() || handler.getSlot(1).hasStack() || handler.getSlot(2).hasStack();
        if (!hasAnyBottle) return;

        // 4. Кладём ингредиент текущего этапа в слот 3
        if (!handler.getSlot(3).hasStack()) {
            Item ingredient = stages.get(stageIndex);
            int ingSlot = findInventorySlot(handler, ingredient, false);
            if (ingSlot != -1) {
                moveItem(handler, ingSlot, 3, profile);
                waitingForBrewStart = true;
            }
        }
    }

    private void tryOpenNearestStand(PveBypass.Profile profile) {
        BlockPos origin = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDist = profile.reach * profile.reach;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!mc.world.getBlockState(pos).isOf(Blocks.BREWING_STAND)) continue;
                    double d = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (d <= bestDist) {
                        bestDist = d;
                        best = pos;
                    }
                }
            }
        }
        standTarget = best;
        if (best != null) {
            Vec3d spot = BlockInteractionHelper.findVisibleSpot(best);
            Vec3d hitVec = spot != null ? spot : Vec3d.ofCenter(best);
            BlockHitResult hit = new BlockHitResult(hitVec, Direction.UP, best, false);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            mc.player.swingHand(Hand.MAIN_HAND);
            scheduleDelay(profile.nextDelayMs() * 2L);
        }
    }

    private int findInventorySlot(BrewingStandScreenHandler handler, Item item, boolean waterOnly) {
        for (int i = 5; i < handler.slots.size(); i++) {
            ItemStack stack = handler.getSlot(i).getStack();
            if (stack.isEmpty() || !stack.isOf(item)) continue;
            if (waterOnly) {
                PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
                if (contents == null || !contents.matches(Potions.WATER)) continue;
            }
            return i;
        }
        return -1;
    }

    private void moveItem(BrewingStandScreenHandler handler, int fromSlot, int toSlot, PveBypass.Profile profile) {
        mc.interactionManager.clickSlot(handler.syncId, fromSlot, 0, SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(handler.syncId, toSlot, 0, SlotActionType.PICKUP, mc.player);
        if (!handler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(handler.syncId, fromSlot, 0, SlotActionType.PICKUP, mc.player);
        }
        scheduleDelay(profile.nextDelayMs());
    }

    private void quickMove(BrewingStandScreenHandler handler, int slot, PveBypass.Profile profile) {
        mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
        scheduleDelay(profile.nextDelayMs());
    }

    private void scheduleDelay(long ms) {
        stepTimer.reset();
        nextDelayMs = ms;
    }
}
