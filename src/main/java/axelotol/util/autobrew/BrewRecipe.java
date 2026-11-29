package axelotol.util.autobrew;

import lombok.Getter;
import net.minecraft.item.Item;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
public class BrewRecipe {

    public static final int BOTTLES_PER_STAND = 3;
    private static final int OPERATIONS_PER_FUEL = 20;

    public enum Effect {
        STRENGTH("Сила", Items.BLAZE_POWDER, true),
        SPEED("Скорость", Items.SUGAR, true),
        LEAPING("Прыгучесть", Items.RABBIT_FOOT, true),
        REGENERATION("Регенерация", Items.GHAST_TEAR, true),
        HEALING("Лечение", Items.GLISTERING_MELON_SLICE, true),
        POISON("Отравление", Items.SPIDER_EYE, true),
        TURTLE_MASTER("Черепаший мастер", Items.TURTLE_SCUTE, true),
        FIRE_RESISTANCE("Огнестойкость", Items.MAGMA_CREAM, false),
        NIGHT_VISION("Ночное зрение", Items.GOLDEN_CARROT, false),
        WATER_BREATHING("Дыхание под водой", Items.PUFFERFISH, false),
        SLOW_FALLING("Медленное падение", Items.PHANTOM_MEMBRANE, false);

        private final String displayName;
        private final Item ingredient;
        private final boolean supportsLevelTwo;

        Effect(String displayName, Item ingredient, boolean supportsLevelTwo) {
            this.displayName = displayName;
            this.ingredient = ingredient;
            this.supportsLevelTwo = supportsLevelTwo;
        }

        public String getDisplayName() {
            return displayName;
        }

        public Item getIngredient() {
            return ingredient;
        }

        public boolean supportsLevelTwo() {
            return supportsLevelTwo;
        }

        public static Effect byName(String name) {
            if (name != null) {
                for (Effect effect : values()) {
                    if (effect.displayName.equalsIgnoreCase(name)) {
                        return effect;
                    }
                }
            }
            return STRENGTH;
        }

        public static String[] names() {
            Effect[] values = values();
            String[] names = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                names[i] = values[i].displayName;
            }
            return names;
        }
    }

    private final String effectName;
    private final String levelName;
    private final String modifierName;

    private final List<Item> stages = new ArrayList<>();
    private Effect effect;
    private Item effectIngredient;
    private boolean levelDowngraded;

    public BrewRecipe(String effectName, String levelName, String modifierName) {
        this.effectName = effectName;
        this.levelName = levelName;
        this.modifierName = modifierName;
        build();
    }

    private void build() {
        boolean wantsLevelTwo = "Уровень II".equalsIgnoreCase(levelName);
        boolean wantsRedstone = modifierName.contains("Усиленное");
        boolean wantsGunpowder = modifierName.contains("Взрывное");

        effect = Effect.byName(effectName);
        effectIngredient = effect.getIngredient();

        levelDowngraded = wantsLevelTwo && !effect.supportsLevelTwo();
        boolean useGlowstone = wantsLevelTwo && effect.supportsLevelTwo();

        stages.clear();
        stages.add(Items.NETHER_WART);
        stages.add(effectIngredient);

        if (useGlowstone) {
            stages.add(Items.GLOWSTONE_DUST);
        } else if (wantsRedstone) {
            stages.add(Items.REDSTONE);
        }

        if (wantsGunpowder) {
            stages.add(Items.GUNPOWDER);
        }
    }

    public boolean supportsLevelTwo() {
        return effect != null && effect.supportsLevelTwo();
    }

    public int stageCount() {
        return stages.size();
    }

    public Item stage(int index) {
        return stages.get(index);
    }

    public List<Item> getStages() {
        return Collections.unmodifiableList(stages);
    }

    public Item fuelItem() {
        return Items.BLAZE_POWDER;
    }

    public Item bottleItem() {
        return Items.GLASS_BOTTLE;
    }

    public boolean isSplash() {
        return stages.contains(Items.GUNPOWDER);
    }

    public Map<Item, Integer> requirementsFor(int standCount) {
        int stands = Math.max(1, standCount);
        Map<Item, Integer> required = new LinkedHashMap<>();
        required.put(bottleItem(), BOTTLES_PER_STAND * stands);
        for (Item stage : stages) {
            required.merge(stage, stands, Integer::sum);
        }
        required.merge(fuelItem(), fuelChargesFor(stands), Integer::sum);
        return required;
    }

    public int perStand(Item item) {
        if (item == bottleItem()) {
            return BOTTLES_PER_STAND;
        }
        if (item == fuelItem() && !stages.contains(fuelItem())) {
            return fuelPerStand();
        }
        int count = 0;
        for (Item stage : stages) {
            if (stage == item) {
                count++;
            }
        }
        if (item == fuelItem()) {
            count += fuelPerStand();
        }
        return Math.max(1, count);
    }

    public int fuelPerStand() {
        return Math.max(1, (stageCount() + OPERATIONS_PER_FUEL - 1) / OPERATIONS_PER_FUEL);
    }

    public int fuelChargesFor(int standCount) {
        return fuelPerStand() * Math.max(1, standCount);
    }

    public String describe() {
        StringBuilder builder = new StringBuilder(effectName);
        builder.append(' ').append(levelDowngraded ? "Уровень I" : levelName);
        if (isSplash()) {
            builder.append(" взрывное");
        }
        if (stages.contains(Items.REDSTONE)) {
            builder.append(" усиленное");
        }
        return builder.toString();
    }
}
