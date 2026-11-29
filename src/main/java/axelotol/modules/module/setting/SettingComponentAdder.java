package axelotol.modules.module.setting;

import axelotol.modules.module.setting.implement.*;
import axelotol.screens.clickgui.impl.settingsrender.*;
import axelotol.util.interfaces.AbstractSettingComponent;

import java.util.List;

public class SettingComponentAdder {

    public void addSettingComponent(List<Setting> settings, List<AbstractSettingComponent> components) {
        settings.forEach(setting -> {
            if (setting instanceof GroupSetting groupSetting) {
                components.add(new GroupComponent(groupSetting));
            } else if (setting instanceof BooleanSetting booleanSetting) {
                components.add(new CheckboxComponent(booleanSetting));
            } else if (setting instanceof BindSetting bindSetting) {
                components.add(new BindComponent(bindSetting));
            } else if (setting instanceof ColorSetting colorSetting) {
                components.add(new ColorComponent(colorSetting));
            } else if (setting instanceof TextSetting textSetting) {
                components.add(new TextComponent(textSetting));
            } else if (setting instanceof SliderSettings valueSetting) {
                components.add(new SliderComponent(valueSetting));
            } else if (setting instanceof ButtonSetting buttonSetting) {
                components.add(new ButtonComponent(buttonSetting));
            } else if (setting instanceof SelectSetting selectSetting) {
                components.add(selectSetting.isCards() ? new CardSelectComponent(selectSetting) : new SelectComponent(selectSetting));
            } else if (setting instanceof MultiSelectSetting multiSelectSetting) {
                components.add(new MultiSelectComponent(multiSelectSetting));
            }
        });
    }
}
