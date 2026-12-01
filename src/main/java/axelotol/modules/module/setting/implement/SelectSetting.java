package axelotol.modules.module.setting.implement;

import axelotol.modules.module.setting.Setting;
import lombok.Getter;
import net.minecraft.item.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

@Getter
public class SelectSetting extends Setting {
    private String selected, defaultSelected = "";
    private boolean defaultCaptured;
    private List<String> list;

    public SelectSetting(String name, String description) {
        super(name, description);
    }

    public SelectSetting value(String... values) {
        this.list = Arrays.asList(values);
        this.selected = list.isEmpty() ? "" : list.get(0);
        if (!defaultCaptured) this.defaultSelected = this.selected;
        return this;
    }

    public SelectSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    private Runnable onChange;
    private Predicate<String> optionEditable;
    private Consumer<String> onEditOption;

    public SelectSetting onChange(Runnable onChange) {
        this.onChange = onChange;
        return this;
    }

    public SelectSetting optionEditor(Predicate<String> optionEditable, Consumer<String> onEditOption) {
        this.optionEditable = optionEditable;
        this.onEditOption = onEditOption;
        return this;
    }

    public boolean isOptionEditable(String option) {
        return optionEditable != null && onEditOption != null && optionEditable.test(option);
    }

    public void editOption(String option) {
        if (isOptionEditable(option)) {
            onEditOption.accept(option);
        }
    }

    public SelectSetting selected(String string) {
        string = aliases.getOrDefault(string, string);
        if (list.contains(string)) {
            if (!defaultCaptured) this.defaultSelected = string;
            if (!string.equals(this.selected)) {
                this.selected = string;
                markDirty();
                if (onChange != null) onChange.run();
            }
        }
        return this;
    }

    public SelectSetting setSelected(String selected) {
        return selected(selected);
    }

    @Override
    public void captureDefault() {
        this.defaultSelected = selected == null ? "" : selected;
        this.defaultCaptured = true;
    }

    @Override
    public void reset() {
        if (defaultCaptured && defaultSelected != null && !defaultSelected.isEmpty()) {
            setSelected(defaultSelected);
        }
    }

    @Override
    public boolean isModified() {
        return defaultCaptured && defaultSelected != null && !defaultSelected.equals(selected);
    }

    @FunctionalInterface
    public interface Art {
        void draw(float x, float y, float w, float h, int alpha);
    }

    private final java.util.Map<String, Art> arts = new java.util.HashMap<>();
    private boolean cards;

    public SelectSetting art(String option, Art art) {
        arts.put(option, art);
        cards = true;
        return this;
    }

    public Art artOf(String option) {
        return arts.get(option);
    }

    public record ItemPreview(String title, String subtitle, List<ItemStack> items) {}

    @FunctionalInterface
    public interface ItemPreviewProvider {
        ItemPreview previewOf(String option);
    }

    private ItemPreviewProvider previewProvider;

    public SelectSetting preview(ItemPreviewProvider provider) {
        this.previewProvider = provider;
        return this;
    }

    public boolean hasItemPreview() {
        return previewProvider != null;
    }

    public ItemPreview itemPreviewFor(String option) {
        return previewProvider == null || option == null ? null : previewProvider.previewOf(option);
    }

    private final java.util.Map<String, String> aliases = new java.util.HashMap<>();

    public SelectSetting alias(String aliasName, String targetValue) {
        aliases.put(aliasName, targetValue);
        return this;
    }

    public boolean isSelected(String name) {
        if (selected.equals(name)) {
            return true;
        }
        String aliased = aliases.get(name);
        return aliased != null && selected.equals(aliased);
    }
}
