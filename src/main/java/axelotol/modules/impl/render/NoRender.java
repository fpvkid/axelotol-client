package axelotol.modules.impl.render;

import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;

import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;

@FunctionRegister(name = "NoRender", category = ModuleCategory.RENDER, description = "Отключает лишний рендер")
public class NoRender extends ModuleStructure {
    private static final Map<String, List<String>> SOUNDS = Map.of(
            "Тотем", List.of("totem"),
            "Порталы", List.of("portal", "end_gateway"),
            "Визер", List.of("wither"),
            "Дракон", List.of("ender_dragon"),
            "Молния", List.of("lightning_bolt"),
            "Взрывы", List.of("explode"),
            "Опыт", List.of("experience_orb"));

    public final MultiSelectSetting modeSetting = new MultiSelectSetting("Элементы", "Что не рисовать")
            .value("Огонь", "Плохие эффекты", "Обводка блока", "Блок в стене", "Темнота", "Урон", "Тошнота", "Скорборд", "Боссбар", "Зум эффектов", "Туман в воде", "Чёрные сердечки")
            .selected("Огонь", "Плохие эффекты", "Блок в стене", "Темнота", "Урон", "Тошнота", "Чёрные сердечки");

    private final MultiSelectSetting quietSounds = new MultiSelectSetting("Тише звуки", "Какие звуки приглушать")
            .value("Тотем", "Порталы", "Визер", "Дракон", "Молния", "Взрывы", "Опыт")
            .selected();

    private final SliderSettings soundVolume = new SliderSettings("Громкость", "Громкость приглушённых звуков в процентах (0 полностью заглушает). При изменении играет тестовый звук")
            .range(0, 100)
            .setValue(20)
            .visible(() -> !quietSounds.getSelected().isEmpty());

    private final GroupSetting soundGroup = new GroupSetting("Звуки", "Приглушение шумных звуков")
            .setValue(true)
            .settings(quietSounds, soundVolume);

    private final Map<String, Boolean> quietCache = new ConcurrentHashMap<>();
    private volatile int cacheRevision = -1;
    private long lastPreview;

    public NoRender() {
        super();
        soundVolume.onChange(this::preview);
        settings(modeSetting, soundGroup);
    }

    public static NoRender getInstance() {
        return Instance.get(NoRender.class);
    }

    public static boolean on(String element) {
        NoRender module = getInstance();
        return module != null && module.isState() && module.modeSetting.isSelected(element);
    }

    public static float soundScale(Identifier id) {
        NoRender module = getInstance();
        if (module == null || !module.isState()) return 1f;
        return module.isQuiet(id.getPath()) ? module.soundVolume.getValue() / 100f : 1f;
    }

    private boolean isQuiet(String path) {
        if (cacheRevision != quietSounds.getRevision()) {
            quietCache.clear();
            cacheRevision = quietSounds.getRevision();
        }
        return quietCache.computeIfAbsent(path, p -> quietSounds.getSelected().stream()
                .anyMatch(kind -> SOUNDS.get(kind).stream().anyMatch(p::contains)));
    }

    private void preview() {
        long now = System.currentTimeMillis();
        if (mc.player == null || now - lastPreview < 180L || soundVolume.getValue() <= 0f) return;
        lastPreview = now;
        mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), soundVolume.getValue() / 100f, 1.35f);
    }
}
