package axelotol.modules.impl.cosmetics;

import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.impl.cosmetics.model.ModelCards;
import axelotol.modules.impl.cosmetics.model.Models;
import axelotol.util.config.impl.cosmetics.CosmeticsConfig;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.render.Render2D;
import axelotol.util.ui.UiTheme;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

@FunctionRegister(name = "Аксессуары", category = ModuleCategory.ACCESSORIES, description = "Кастомные аксессуары персонажа", enabledByDefault = true)
public class Accessories extends ModuleStructure {

    public final SelectSetting head = new SelectSetting("Голова", "Аксессуар на голову")
            .value(ModelCards.options(Models.HEADS, "Нет", "Очки", "Маска клоуна", "Маска хакера"))
            .alias("Клоун", "Маска клоуна")
            .alias("Хакер", "Маска хакера")
            .selected("Очки");

    public final SelectSetting back = new SelectSetting("Спина", "Рюкзак или анимированные крылья на спину")
            .value("Нет",
                    "Рюкзак Adidas", "Рюкзак Gucci", "Рюкзак Hermes", "Рюкзак Labubu",
                    "Рюкзак Louis Vuitton", "Посох мага", "Рюкзак Nike", "Рюкзак Snoopy",
                    "Крылья Ангела", "Крылья Синего дракона", "Тёмные крылья", "Крылья Демона",
                    "Крылья Дракона", "Пасхальные крылья", "Крылья Гуля", "Крылья Пульс",
                    "Крылья Рокера", "Крылья Паука", "Крылья Трезубца", "Крылья Вулкана", "Крылья WOTA")
            .selected("Нет");

    public final SelectSetting wrist = new SelectSetting("Рука", "Аксессуар на запястье")
            .value("Нет", "Омнитрикс")
            .selected("Нет");

    public final MultiSelectSetting targets = new MultiSelectSetting("Отображать на", "На ком будет отображаться аксессуар")
            .value("Себя", "Друзей", "Других")
            .selected("Себя");

    public final SliderSettings scale = new SliderSettings("Размер", "Масштаб аксессуара")
            .range(0.7f, 1.4f)
            .setValue(1.0f);

    public final SliderSettings yOffset = new SliderSettings("Высота", "Смещение по высоте")
            .range(-0.1f, 0.1f)
            .setValue(0.0f);

    public final SliderSettings zOffset = new SliderSettings("Глубина", "Смещение вперед/назад")
            .range(-0.1f, 0.1f)
            .setValue(0.0f);

    public Accessories() {
        super();
        head.art("Очки", (x, y, w, h, a) -> AccessoryModel.GLASSES.drawFront(x, y, w, h, a));
        head.art("Маска клоуна", (x, y, w, h, a) -> AccessoryModel.CLOWN_MASK.drawFront(x, y, w, h, a));
        head.art("Маска хакера", (x, y, w, h, a) -> AccessoryModel.HACKER_MASK.drawFront(x, y, w, h, a));
        ModelCards.bind(head, Models.HEADS);
        bindEvoCards();
        java.util.function.Supplier<Boolean> active = () -> !head.isSelected("Нет") || !back.isSelected("Нет") || !wrist.isSelected("Нет");
        targets.visible(active);
        scale.visible(active);
        yOffset.visible(active);
        zOffset.visible(active);
        settings(head, back, wrist, targets, scale, yOffset, zOffset);
        CosmeticsConfig.watch(this);
    }

    private void bindEvoCards() {
        Map<String, String> backTex = new LinkedHashMap<>();
        backTex.put("Рюкзак Adidas", "backpacks/adidas");
        backTex.put("Рюкзак Gucci", "backpacks/gucci");
        backTex.put("Рюкзак Hermes", "backpacks/hermes");
        backTex.put("Рюкзак Labubu", "backpacks/labubu");
        backTex.put("Рюкзак Louis Vuitton", "backpacks/lui_vuitton");
        backTex.put("Посох мага", "backpacks/mage_staff");
        backTex.put("Рюкзак Nike", "backpacks/nike");
        backTex.put("Рюкзак Snoopy", "backpacks/snoopy");
        backTex.put("Крылья Ангела", "wings/angel_white");
        backTex.put("Крылья Синего дракона", "wings/blue_dragon");
        backTex.put("Тёмные крылья", "wings/dark");
        backTex.put("Крылья Демона", "wings/demon_red");
        backTex.put("Крылья Дракона", "wings/baby_dragon_white");
        backTex.put("Пасхальные крылья", "wings/easter");
        backTex.put("Крылья Гуля", "wings/ghoul");
        backTex.put("Крылья Пульс", "wings/pulse");
        backTex.put("Крылья Рокера", "wings/rocker");
        backTex.put("Крылья Паука", "wings/spider");
        backTex.put("Крылья Трезубца", "wings/trident");
        backTex.put("Крылья Вулкана", "wings/vulcano");
        backTex.put("Крылья WOTA", "wings/wota");
        for (Map.Entry<String, String> e : backTex.entrySet()) {
            Identifier tex = Identifier.of("axelotol", "textures/evocosmetic/" + e.getValue() + ".png");
            back.art(e.getKey(), (x, y, w, h, a) -> {
                float sz = Math.min(w, h);
                Render2D.texture(tex, x + (w - sz) * 0.5f, y + (h - sz) * 0.5f, sz, sz, UiTheme.sheen(a));
            });
        }
        Identifier watchTex = Identifier.of("axelotol", "textures/evocosmetic/watch/omnitrix.png");
        wrist.art("Омнитрикс", (x, y, w, h, a) -> {
            float sz = Math.min(w, h);
            Render2D.texture(watchTex, x + (w - sz) * 0.5f, y + (h - sz) * 0.5f, sz, sz, UiTheme.sheen(a));
        });
    }

    public static Accessories getInstance() {
        return Instance.get(Accessories.class);
    }
}
