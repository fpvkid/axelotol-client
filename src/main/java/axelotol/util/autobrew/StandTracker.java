package axelotol.util.autobrew;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.BrewingStandScreenHandler;

public final class StandTracker {

    public static final int SLOT_BOTTLE_FIRST = 0;
    public static final int SLOT_BOTTLE_LAST = 2;
    public static final int SLOT_INGREDIENT = 3;
    public static final int SLOT_FUEL = 4;
    public static final int PLAYER_SLOT_START = 5;

    private StandTracker() {
    }

    public static int countWaterBottles(BrewingStandScreenHandler handler) {
        int count = 0;
        for (int slot = SLOT_BOTTLE_FIRST; slot <= SLOT_BOTTLE_LAST; slot++) {
            if (BrewItems.isWaterBottle(handler.getSlot(slot).getStack())) {
                count++;
            }
        }
        return count;
    }

    public static int countOccupiedBottleSlots(BrewingStandScreenHandler handler) {
        int count = 0;
        for (int slot = SLOT_BOTTLE_FIRST; slot <= SLOT_BOTTLE_LAST; slot++) {
            if (!handler.getSlot(slot).getStack().isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public static int findInPlayerPortion(BrewingStandScreenHandler handler, Item item) {
        for (int slot = PLAYER_SLOT_START; slot < handler.slots.size(); slot++) {
            if (handler.getSlot(slot).getStack().isOf(item)) {
                return slot;
            }
        }
        return -1;
    }

    public static int findWaterBottleInPlayerPortion(BrewingStandScreenHandler handler) {
        for (int slot = PLAYER_SLOT_START; slot < handler.slots.size(); slot++) {
            if (BrewItems.isWaterBottle(handler.getSlot(slot).getStack())) {
                return slot;
            }
        }
        return -1;
    }

    public static boolean needsFuel(BrewingStandScreenHandler handler) {
        if (handler.getFuel() > 0) {
            return false;
        }
        ItemStack fuelStack = handler.getSlot(SLOT_FUEL).getStack();
        return fuelStack.isEmpty() || !fuelStack.isOf(Items.BLAZE_POWDER);
    }

    public static ItemStack firstOccupiedBottle(BrewingStandScreenHandler handler) {
        for (int slot = SLOT_BOTTLE_FIRST; slot <= SLOT_BOTTLE_LAST; slot++) {
            ItemStack stack = handler.getSlot(slot).getStack();
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return null;
    }

    public static Item nextIngredientFor(BrewingStandScreenHandler handler, BrewRecipe recipe) {
        ItemStack sample = firstOccupiedBottle(handler);
        if (sample == null) {
            return null;
        }

        if (BrewItems.isWaterBottle(sample)) {
            return recipe.stage(0);
        }

        if (BrewItems.isAwkward(sample)) {
            return recipe.stageCount() > 1 ? recipe.stage(1) : null;
        }

        if (!BrewItems.hasEffect(sample)) {
            return null;
        }

        for (int index = 2; index < recipe.stageCount(); index++) {
            Item stage = recipe.stage(index);
            if (!stageAlreadyApplied(sample, stage)) {
                return stage;
            }
        }
        return null;
    }

    private static boolean stageAlreadyApplied(ItemStack stack, Item stage) {
        if (stage == Items.GUNPOWDER) {
            return stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION);
        }
        if (stage == Items.REDSTONE) {
            return BrewItems.isExtended(stack);
        }
        if (stage == Items.GLOWSTONE_DUST) {
            return BrewItems.isUpgraded(stack);
        }
        return false;
    }

    public static boolean isFinished(BrewingStandScreenHandler handler, BrewRecipe recipe) {
        ItemStack sample = firstOccupiedBottle(handler);
        if (sample == null) {
            return false;
        }
        return BrewItems.hasEffect(sample) && nextIngredientFor(handler, recipe) == null;
    }
}
