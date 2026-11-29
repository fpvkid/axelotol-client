package axelotol.util.auction;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

import java.util.Locale;

public final class AuctionLot {
    public final Slot slot;
    public final String fingerprint;
    public final int signature;
    public final long unitPrice;
    public final long comparePrice;
    public long baselinePrice;
    public long profit;
    public double discount;
    public int samples;
    public String name = "";
    public String price = "";
    public String detail = "";
    private long checkedAt;
    private boolean valid = true;

    public AuctionLot(Slot slot, long unitPrice, long comparePrice) {
        ItemStack stack = slot.getStack();
        this.slot = slot;
        this.fingerprint = AuctionMarket.fingerprint(stack);
        this.signature = signature(stack);
        this.unitPrice = unitPrice;
        this.comparePrice = comparePrice;
    }

    public void describe(boolean perUnit) {
        ItemStack stack = slot.getStack();
        name = AuctionMarket.displayName(stack);
        int count = Math.max(1, stack.getCount());
        price = compact(comparePrice) + (perUnit && count > 1 ? "/шт" : "");
        if (discount > 0.0) {
            detail = count > 1
                    ? count + " шт. · рынок ~" + compact(baselinePrice)
                    : "рынок ~" + compact(baselinePrice);
        } else {
            detail = count > 1 ? count + " шт. · мин. цена" : "мин. на странице";
        }
    }

    public void describe() {
        describe(false);
    }

    public boolean stillValid() {
        long now = System.currentTimeMillis();
        if (now - checkedAt < 100L) return valid;
        checkedAt = now;
        ItemStack stack = slot.getStack();
        valid = !stack.isEmpty() && signature(stack) == signature;
        return valid;
    }

    public static int signature(ItemStack stack) {
        int hash = stack.getItem().hashCode();
        hash = hash * 31 + stack.getCount();
        hash = hash * 31 + stack.getName().getString().hashCode();
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) hash = hash * 31 + line.getString().hashCode();
        }
        return hash;
    }

    public static String compact(long price) {
        if (price >= 1_000_000_000L) return trim(price / 1_000_000_000.0) + "б";
        if (price >= 1_000_000L) return trim(price / 1_000_000.0) + "кк";
        if (price >= 1_000L) return trim(price / 1_000.0) + "к";
        return Long.toString(price);
    }

    private static String trim(double value) {
        if (value >= 100.0) return String.format(Locale.US, "%.0f", value);
        String text = String.format(Locale.US, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
