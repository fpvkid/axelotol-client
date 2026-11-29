package axelotol.modules.impl.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.BoundingBoxControlEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.repository.friend.FriendUtils;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "HitBox", category = ModuleCategory.COMBAT, description = "Увеличение размера хитбоксов противников")
public class HitBox extends ModuleStructure {
    SliderSettings xzExpandSetting = new SliderSettings("Расширение XZ", "Позволяет расширить хитбокс по осям XZ")
            .setValue(0.2F).range(0.0F, 3.0F);

    SliderSettings yExpandSetting = new SliderSettings("Расширение Y", "Позволяет расширить хитбокс по оси Y")
            .setValue(0.0F).range(0.0F, 3.0F);

    private static HitBox instance;

    public HitBox() {
        super();
        instance = this;
        settings(xzExpandSetting, yExpandSetting);
    }

    public static HitBox getInstance() {
        HitBox inst = Instance.get(HitBox.class);
        return inst != null ? inst : instance;
    }

    public static boolean isEnabled() {
        HitBox inst = getInstance();
        return inst != null && inst.isState();
    }

    @EventHandler
    public void onBoundingBoxControl(BoundingBoxControlEvent event) {
        if (mc.player == null || !(event.getEntity() instanceof LivingEntity living)) return;
        if (living == mc.player || FriendUtils.isFriend(living)) return;
        if (living instanceof PlayerEntity player && AntiBot.isBot(player)) return;

        Box box = event.getBox();
        float halfXZ = xzExpandSetting.getValue() * 0.5f;
        float halfY = yExpandSetting.getValue() * 0.5f;
        event.setBox(new Box(
                box.minX - halfXZ, box.minY - halfY, box.minZ - halfXZ,
                box.maxX + halfXZ, box.maxY + halfY, box.maxZ + halfXZ
        ));
    }
}
