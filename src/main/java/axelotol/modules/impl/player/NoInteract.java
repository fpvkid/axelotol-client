package axelotol.modules.impl.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.util.Instance;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "NoInteract", category = ModuleCategory.PLAYER, description = "Блокировка нежелательных взаимодействий с блоками")
public class NoInteract extends ModuleStructure {
    public final MultiSelectSetting blocked = new MultiSelectSetting("Блокировать", "Типы блоков, которые нельзя открыть случайно")
            .value("Контейнеры", "Двери", "Механизмы", "Кровати")
            .selected("Контейнеры", "Двери", "Механизмы");
    public final BooleanSetting sneakBypass = new BooleanSetting("Обход с Shift", "Разрешать взаимодействие во время приседания")
            .setValue(true);

    public static NoInteract getInstance() {
        return Instance.get(NoInteract.class);
    }

    public NoInteract() {
        super();
        settings(blocked, sneakBypass);
    }

    public boolean shouldBlockCurrentTarget() {
        if (!isState() || mc.player == null || mc.world == null) return false;
        if (sneakBypass.isValue() && mc.player.isSneaking()) return false;
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return false;

        String path = Registries.BLOCK.getId(mc.world.getBlockState(hit.getBlockPos()).getBlock()).getPath();
        return blocked.isSelected("Контейнеры") && isContainer(path)
                || blocked.isSelected("Двери") && isDoor(path)
                || blocked.isSelected("Механизмы") && isMechanism(path)
                || blocked.isSelected("Кровати") && path.endsWith("_bed");
    }

    private static boolean isContainer(String path) {
        return path.contains("chest") || path.contains("barrel") || path.contains("shulker_box")
                || path.contains("furnace") || path.contains("hopper") || path.contains("dispenser")
                || path.contains("dropper") || path.contains("anvil") || path.contains("crafting_table")
                || path.contains("enchanting_table") || path.contains("brewing_stand");
    }

    private static boolean isDoor(String path) {
        return path.endsWith("_door") || path.endsWith("_trapdoor") || path.endsWith("_fence_gate");
    }

    private static boolean isMechanism(String path) {
        return path.endsWith("_button") || path.endsWith("_pressure_plate") || path.equals("lever")
                || path.equals("note_block") || path.equals("repeater") || path.equals("comparator");
    }
}
