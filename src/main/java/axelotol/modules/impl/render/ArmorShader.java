package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.render.clientpipeline.ClientPipelines;
import axelotol.util.render.shader.ArmorFx;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "ArmorShader", category = ModuleCategory.RENDER, description = "Добавляет красивые эффекты и свечение для брони игроков")
public class ArmorShader extends ModuleStructure {
    public static ArmorShader getInstance() {
        return Instance.get(ArmorShader.class);
    }

    public enum TargetType { ME, FRIEND, OTHER }
    public static final java.util.WeakHashMap<net.minecraft.client.render.entity.state.LivingEntityRenderState, TargetType> entityStates = new java.util.WeakHashMap<>();

    private static final float PULSE_DEPTH = 0.35f;
    private static final float SCALE_MIN = 0.3f;
    private static final float SCALE_SPAN = 2.7f;

    SelectSetting mode = new SelectSetting("Шейдер", "Какой эффект рисуется поверх брони")
            .value("Свечение", "Плазма", "Энергополе", "Голограмма", "Хрома", "Космос")
            .selected("Свечение");

    MultiSelectSetting targets = new MultiSelectSetting("Цели", "На чьей броне показывать шейдер")
            .value("Себя", "Друзей", "Остальных")
            .selected("Себя", "Друзей", "Остальных");

    ColorSetting color = new ColorSetting("Цвет шейдера", "Основной цвет эффекта шейдера")
            .value(0xFF00AAFF)
            .visible(() -> !mode.isSelected("Хрома"));

    SliderSettings power = new SliderSettings("Сила", "Насколько эффект перекрывает саму броню")
            .range(0.0f, 1.0f)
            .setValue(0.7f);

    SliderSettings bright = new SliderSettings("Яркость", "Свечение, которое добавляется поверх брони")
            .range(0.0f, 1.0f)
            .setValue(0.45f);

    SliderSettings edge = new SliderSettings("Контур", "Подсветка граней и силуэта брони")
            .range(0.0f, 1.0f)
            .setValue(0.6f);

    SliderSettings scale = new SliderSettings("Масштаб", "Размер узора эффекта")
            .range(0.3f, 3.0f)
            .setValue(1.0f);

    SliderSettings speed = new SliderSettings("Скорость", "Темп анимации шейдера")
            .range(0.1f, 3.0f)
            .setValue(1.0f);

    BooleanSetting pulse = new BooleanSetting("Пульсация", "Плавное дыхание яркости эффекта")
            .setValue(true);

    SliderSettings pulseSpeed = new SliderSettings("Скорость пульсации", "Как быстро дышит эффект")
            .range(0.2f, 3.0f)
            .setValue(1.0f)
            .visible(() -> pulse.isValue());

    public ArmorShader() {
        super();
        settings(mode, targets, color, power, bright, edge, scale, speed, pulse, pulseSpeed);
    }

    public com.mojang.blaze3d.buffers.GpuBufferSlice uniform() {
        return ArmorFx.write(color.getColorNoAlpha(), power.getValue(), bright.getValue(), edge.getValue(),
                (scale.getValue() - SCALE_MIN) / SCALE_SPAN, speed.getValue(),
                pulse.isValue() ? PULSE_DEPTH : 0f, pulseSpeed.getValue());
    }

    public RenderLayer getArmorLayer(Identifier texture, TargetType type, boolean gui, boolean preview) {
        if (!preview && (!isState() || !appliesTo(type))) return null;
        return switch (mode.getSelected()) {
            case "Свечение" -> (gui ? ClientPipelines.ARMOR_GLOW_PREVIEW : ClientPipelines.ARMOR_GLOW).apply(texture);
            case "Плазма" -> (gui ? ClientPipelines.ARMOR_PLASMA_PREVIEW : ClientPipelines.ARMOR_PLASMA).apply(texture);
            case "Энергополе" -> (gui ? ClientPipelines.ARMOR_SHIELD_PREVIEW : ClientPipelines.ARMOR_SHIELD).apply(texture);
            case "Голограмма" -> (gui ? ClientPipelines.ARMOR_HOLOGRAM_PREVIEW : ClientPipelines.ARMOR_HOLOGRAM).apply(texture);
            case "Хрома" -> (gui ? ClientPipelines.ARMOR_CHROMA_PREVIEW : ClientPipelines.ARMOR_CHROMA).apply(texture);
            case "Космос" -> (gui ? ClientPipelines.ARMOR_COSMOS_PREVIEW : ClientPipelines.ARMOR_COSMOS).apply(texture);
            default -> null;
        };
    }

    private boolean appliesTo(TargetType type) {
        if (type == TargetType.ME) return targets.isSelected("Себя");
        if (type == TargetType.FRIEND) return targets.isSelected("Друзей");
        return targets.isSelected("Остальных");
    }
}
