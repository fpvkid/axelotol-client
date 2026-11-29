package axelotol.modules.impl.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;
import axelotol.util.render.Render2D;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.ui.UiTheme;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.screens.capes.CapeStudioScreen;
import axelotol.util.render.studio.CustomCapeStore;
import net.minecraft.util.AssetInfo;

import java.util.function.Supplier;

@FunctionRegister(name = "Плащи", category = ModuleCategory.CAPES, description = "Включает кастомный плащ клиента", enabledByDefault = true)
public class Cape extends ModuleStructure {
    private static final Identifier CAPE_TEX = Identifier.of("axelotol", "textures/capes/cape.png");
    private static final AssetInfo.TextureAssetInfo CAPE_ASSET = new AssetInfo.TextureAssetInfo(Identifier.of("axelotol", "capes/cape"));

    public final SelectSetting cape = new SelectSetting("Плащ", "Кастомный плащ игрока")
            .value("Нет", "Axelotol", "Свой")
            .selected("Axelotol");
    public final BooleanSetting physics = new BooleanSetting("Физика", "Добавляет плавное движение плаща")
            .setValue(true);
    public final MultiSelectSetting display = new MultiSelectSetting("Отображать на", "На ком отображать кастомный плащ")
            .value("Себя", "Друзья", "Остальных")
            .selected("Себя");
    public final ButtonSetting editor = new ButtonSetting("Редактор плащей", "Рисование, импорт PNG и выбор области изображения")
            .setButtonName("Открыть редактор").setRunnable(() -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.setScreen(new CapeStudioScreen(mc.currentScreen));
            });

    public Cape() {
        super();
        cape.art("Axelotol", (x, y, w, h, a) -> {
            float capeH = Math.min(h, w * 1.6f);
            float capeW = capeH * (10f / 16f);
            float ox = x + (w - capeW) * 0.5f;
            float oy = y + (h - capeH) * 0.5f;
            Render2D.texture(CAPE_TEX, ox, oy, capeW, capeH,
                    1f / 64f, 1f / 32f, 11f / 64f, 17f / 32f,
                    UiTheme.sheen(a), 1.5f);
        });
        cape.art("Свой", (x, y, w, h, a) -> {
            float ch = Math.min(h, w * 1.6f), cw = ch * 10f / 16f;
            Render2D.texture(CustomCapeStore.asset().texturePath(), x + (w - cw) * 0.5f, y + (h - ch) * 0.5f, cw, ch,
                    1f / 64f, 1f / 32f, 11f / 64f, 17f / 32f, UiTheme.sheen(a), 0f);
        });
        CustomCapeStore.warmup();
        Supplier<Boolean> active = () -> !"Нет".equals(cape.getSelected());
        physics.visible(active);
        display.visible(active);
        settings(cape, editor, physics, display);
        axelotol.util.config.impl.cosmetics.CosmeticsConfig.watch(this);
    }

    public static Cape getInstance() {
        return Instance.get(Cape.class);
    }

    public static AssetInfo.TextureAssetInfo asset() {
        Cape module = getInstance();
        return module != null && module.cape.isSelected("Свой") ? CustomCapeStore.asset()
                : CAPE_ASSET;
    }

    public static boolean isCapeEnabled() {
        return isCapeSelected() && getInstance().isState();
    }

    public static boolean isCapeSelected() {
        Cape cape = getInstance();
        return cape != null && cape.cape != null && !"Нет".equals(cape.cape.getSelected());
    }

    public static boolean isPhysicsEnabled() {
        return isCapeEnabled() && getInstance().physics.isValue();
    }

    public static boolean shouldDisplay(Entity entity) {
        if (entity == null || !isCapeEnabled()) return false;
        Cape cape = getInstance();
        var player = MinecraftClient.getInstance().player;
        if (player != null && entity.getId() == player.getId()) return cape.display.isSelected("Себя");
        if (FriendUtils.isFriend(entity)) return cape.display.isSelected("Друзья");
        return cape.display.isSelected("Остальных");
    }
}
