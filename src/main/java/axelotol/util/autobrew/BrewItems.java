package axelotol.util.autobrew;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;

public final class BrewItems {

    private BrewItems() {
    }

    public static boolean isWaterBottle(ItemStack stack) {
        return stack.isOf(Items.POTION) && contents(stack).matches(Potions.WATER);
    }

    public static boolean isBrewedPotion(ItemStack stack) {
        if (stack.isOf(Items.SPLASH_POTION) || stack.isOf(Items.LINGERING_POTION)) {
            return true;
        }
        return stack.isOf(Items.POTION) && !contents(stack).matches(Potions.WATER);
    }

    public static boolean isBottleOrPotion(ItemStack stack) {
        return stack.isOf(Items.GLASS_BOTTLE)
                || stack.isOf(Items.POTION)
                || stack.isOf(Items.SPLASH_POTION)
                || stack.isOf(Items.LINGERING_POTION);
    }

    public static boolean isAwkward(ItemStack stack) {
        return stack.isOf(Items.POTION) && contents(stack).matches(Potions.AWKWARD);
    }

    public static boolean hasEffect(ItemStack stack) {
        return isBottleOrPotion(stack)
                && !stack.isOf(Items.GLASS_BOTTLE)
                && contents(stack).hasEffects();
    }

    public static boolean isExtended(ItemStack stack) {
        PotionContentsComponent contents = contents(stack);
        return contents.matches(Potions.LONG_STRENGTH)
                || contents.matches(Potions.LONG_SWIFTNESS)
                || contents.matches(Potions.LONG_FIRE_RESISTANCE);
    }

    public static boolean isUpgraded(ItemStack stack) {
        PotionContentsComponent contents = contents(stack);
        return contents.matches(Potions.STRONG_STRENGTH)
                || contents.matches(Potions.STRONG_SWIFTNESS);
    }

    private static PotionContentsComponent contents(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT);
    }
}
