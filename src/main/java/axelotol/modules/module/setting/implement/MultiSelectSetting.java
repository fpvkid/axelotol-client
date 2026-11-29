package axelotol.modules.module.setting.implement;

import axelotol.modules.module.setting.Setting;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

@Getter
@Setter
public class MultiSelectSetting extends Setting {
    private List<String> list, selected = new ArrayList<>(), defaultSelected = List.of();
    private boolean defaultCaptured;
    private boolean searchable;
    private String searchQuery = "";
    private int revision;
    @Getter(AccessLevel.NONE)
    private final Map<String, String> aliases = new HashMap<>();
    @Getter(AccessLevel.NONE)
    private final Map<String, String> optionLabels = new HashMap<>();
    @Getter(AccessLevel.NONE)
    private final Map<String, Supplier<Boolean>> optionVisibility = new HashMap<>();

    public MultiSelectSetting(String name, String description) {
        super(name, description);
    }

    public MultiSelectSetting value(String... settings) {
        list = Arrays.asList(settings);
        return this;
    }

    public MultiSelectSetting searchable() {
        searchable = true;
        return this;
    }

    public MultiSelectSetting selected(String... settings) {
        selected = new ArrayList<>();
        for (String setting : settings) selected.add(aliases.getOrDefault(setting, setting));
        if (!defaultCaptured) defaultSelected = List.copyOf(selected);
        revision++;
        return this;
    }

    public MultiSelectSetting setSelected(List<String> selected) {
        List<String> newSelected = new ArrayList<>();
        if (selected != null) {
            for (String setting : selected) {
                String value = aliases.getOrDefault(setting, setting);
                if (!newSelected.contains(value)) newSelected.add(value);
            }
        }
        if (!defaultCaptured) defaultSelected = List.copyOf(newSelected);
        if (!this.selected.equals(newSelected)) {
            this.selected = newSelected;
            revision++;
            markDirty();
            fireChange();
        }
        return this;
    }

    public MultiSelectSetting toggle(String name) {
        name = aliases.getOrDefault(name, name);
        if (selected.contains(name)) {
            selected.remove(name);
        } else {
            selected.add(name);
        }
        revision++;
        markDirty();
        fireChange();
        return this;
    }

    @Override
    public void captureDefault() {
        defaultSelected = List.copyOf(selected);
        defaultCaptured = true;
    }

    @Override
    public void reset() {
        if (defaultCaptured) setSelected(defaultSelected);
    }

    @Override
    public boolean isModified() {
        return defaultCaptured && (selected.size() != defaultSelected.size() || !selected.containsAll(defaultSelected));
    }

    public MultiSelectSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    public MultiSelectSetting optionVisible(Supplier<Boolean> visible, String... names) {
        for (String name : names) optionVisibility.put(name, visible);
        return this;
    }

    public List<String> visibleList() {
        if (list == null) return List.of();
        String query = searchable ? searchQuery.trim().toLowerCase(Locale.ROOT) : "";
        return list.stream()
                .filter(o -> optionVisibility.getOrDefault(o, () -> true).get())
                .filter(o -> matchesSearch(o, query))
                .toList();
    }

    private boolean matchesSearch(String option, String query) {
        if (query.isEmpty()) return true;
        String value = aliases.getOrDefault(option, option);
        String label = optionLabels.getOrDefault(value, optionLabels.getOrDefault(option, option));
        return label.toLowerCase(Locale.ROOT).contains(query)
                || value.toLowerCase(Locale.ROOT).contains(query);
    }

    public boolean isSelected(String name) {
        return selected.contains(aliases.getOrDefault(name, name));
    }

    public String optionLabel(String value) {
        return optionLabels.getOrDefault(value, value);
    }

    public MultiSelectSetting optionLabel(String value, String label) {
        optionLabels.put(value, label);
        return this;
    }

    public MultiSelectSetting alias(String name, String value) {
        aliases.put(name, value);
        return this;
    }
}
