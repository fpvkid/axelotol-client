package axelotol.modules.impl.render;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;

@FunctionRegister(name = "FullBright", category = ModuleCategory.RENDER, description = "Убирает темноту и повышает яркость")
public class FullBright extends ModuleStructure {
    public final SelectSetting mode = new SelectSetting("Режим", "Режим полного освещения")
            .value("Гамма", "Динамический")
            .selected("Гамма");

    public final SliderSettings strength = new SliderSettings("Яркость", "Сила полного освещения")
            .range(0.0F, 1.0F)
            .setValue(1.0F);

    private long lastTime = System.currentTimeMillis();
    private float currentStrength = 1.0F;
    private boolean needsUpdate = false;

    public static FullBright getInstance() {
        return Instance.get(FullBright.class);
    }

    public FullBright() {
        super();
        mode.onChange(() -> needsUpdate = true);
        strength.onChange(() -> needsUpdate = true);
        settings(mode, strength);
    }

    @Override
    public void activate() {
        needsUpdate = true;
    }

    @Override
    public void deactivate() {
        needsUpdate = true;
    }

    public boolean checkAndResetNeedsUpdate() {
        if (needsUpdate) {
            needsUpdate = false;
            return true;
        }
        return false;
    }

    public boolean isTransitionComplete() {
        if (mode.isSelected("Гамма")) {
            return true;
        }
        float target = 1.0F;
        if (mc.player != null && mc.world != null) {
            BlockPos pos = mc.player.getBlockPos();
            float blockLight = mc.world.getLightLevel(LightType.BLOCK, pos);
            float skyLight = mc.world.getLightLevel(LightType.SKY, pos);
            float ambientDarkness = mc.world.getAmbientDarkness();
            float adjustedSkyLight = skyLight * (1.0F - (ambientDarkness / 15.0F));
            float light = Math.max(blockLight, adjustedSkyLight);
            target = (1.0F - (light / 15.0F)) * strength.getValue();
        }
        return Math.abs(currentStrength - target) < 0.001F;
    }

    public float getStrength() {
        if (mode.isSelected("Гамма")) {
            return strength.getValue();
        }
        long now = System.currentTimeMillis();
        long diff = now - lastTime;
        if (diff > 0) {
            lastTime = now;
            float delta = diff / 1000.0F;
            if (delta > 0.1F) {
                delta = 0.1F;
            }
            float target = 1.0F;
            if (mc.player != null && mc.world != null) {
                BlockPos pos = mc.player.getBlockPos();
                float blockLight = mc.world.getLightLevel(LightType.BLOCK, pos);
                float skyLight = mc.world.getLightLevel(LightType.SKY, pos);
                float ambientDarkness = mc.world.getAmbientDarkness();
                float adjustedSkyLight = skyLight * (1.0F - (ambientDarkness / 15.0F));
                float light = Math.max(blockLight, adjustedSkyLight);
                target = (1.0F - (light / 15.0F)) * strength.getValue();
            }
            currentStrength += (target - currentStrength) * delta * 2.5F;
            if (currentStrength < 0.0F) {
                currentStrength = 0.0F;
            }
            if (currentStrength > 1.0F) {
                currentStrength = 1.0F;
            }
        }
        return currentStrength;
    }
}
