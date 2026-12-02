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
        Map<String, int[]> backStyle = new LinkedHashMap<>();
        backStyle.put("Рюкзак Adidas", new int[]{0, 0xFF1F242D, 0xFFFFFFFF});
        backStyle.put("Рюкзак Gucci", new int[]{0, 0xFF4A3728, 0xFFD9A441});
        backStyle.put("Рюкзак Hermes", new int[]{0, 0xFFE65100, 0xFFFFCC80});
        backStyle.put("Рюкзак Labubu", new int[]{0, 0xFFD7CCC8, 0xFFFF8A80});
        backStyle.put("Рюкзак Louis Vuitton", new int[]{0, 0xFF4E342E, 0xFFC8A96A});
        backStyle.put("Посох мага", new int[]{2, 0xFF6A1B9A, 0xFFCE93D8});
        backStyle.put("Рюкзак Nike", new int[]{0, 0xFF263238, 0xFF80CBC4});
        backStyle.put("Рюкзак Snoopy", new int[]{0, 0xFFECEFF1, 0xFF263238});
        backStyle.put("Крылья Ангела", new int[]{1, 0xFFE3F2FD, 0xFFFFFFFF});
        backStyle.put("Крылья Синего дракона", new int[]{1, 0xFF1565C0, 0xFF64B5F6});
        backStyle.put("Тёмные крылья", new int[]{1, 0xFF1C1C24, 0xFF7E57C2});
        backStyle.put("Крылья Демона", new int[]{1, 0xFF7F0000, 0xFFFF5252});
        backStyle.put("Крылья Дракона", new int[]{1, 0xFFB0BEC5, 0xFFFFFFFF});
        backStyle.put("Пасхальные крылья", new int[]{1, 0xFFF8BBD0, 0xFF80DEEA});
        backStyle.put("Крылья Гуля", new int[]{1, 0xFF212121, 0xFFE53935});
        backStyle.put("Крылья Пульс", new int[]{1, 0xFF006064, 0xFF26C6DA});
        backStyle.put("Крылья Рокера", new int[]{1, 0xFF263238, 0xFFFF4081});
        backStyle.put("Крылья Паука", new int[]{1, 0xFF1A1A2E, 0xFFFF1744});
        backStyle.put("Крылья Трезубца", new int[]{1, 0xFF004D40, 0xFF4DB6AC});
        backStyle.put("Крылья Вулкана", new int[]{1, 0xFF4E1500, 0xFFFF6D00});
        backStyle.put("Крылья WOTA", new int[]{1, 0xFF311B92, 0xFFB388FF});
        for (Map.Entry<String, int[]> e : backStyle.entrySet()) {
            int kind = e.getValue()[0];
            int mainCol = e.getValue()[1];
            int accentCol = e.getValue()[2];
            back.art(e.getKey(), (x, y, w, h, a) -> {
                float cx = x + w * 0.5f;
                float cy = y + h * 0.5f;
                float s = Math.min(w, h) * 0.34f;
                int ia = Math.max(0, Math.min(255, (int) (a * 255))) << 24;
                int c1 = ia | (mainCol & 0x00FFFFFF);
                int c2 = ia | (accentCol & 0x00FFFFFF);
                if (kind == 0) {
                    Render2D.rect(cx - s * 0.65f, cy - s * 0.72f, s * 1.3f, s * 1.44f, c1);
                    Render2D.rect(cx - s * 0.42f, cy - s * 0.92f, s * 0.84f, s * 0.28f, c2);
                    Render2D.rect(cx - s * 0.45f, cy + s * 0.06f, s * 0.9f, s * 0.5f, c2);
                } else if (kind == 2) {
                    Render2D.rect(cx - s * 0.12f, cy - s * 0.4f, s * 0.24f, s * 1.32f, c1);
                    Render2D.rect(cx - s * 0.42f, cy - s * 0.92f, s * 0.84f, s * 0.62f, c2);
                } else {
                    Render2D.rect(cx - s * 1.05f, cy - s * 0.58f, s * 0.85f, s * 0.95f, c1);
                    Render2D.rect(cx + s * 0.2f, cy - s * 0.58f, s * 0.85f, s * 0.95f, c1);
                    Render2D.rect(cx - s * 0.86f, cy - s * 0.36f, s * 0.55f, s * 0.55f, c2);
                    Render2D.rect(cx + s * 0.31f, cy - s * 0.36f, s * 0.55f, s * 0.55f, c2);
                }
            });
        }
        wrist.art("Омнитрикс", (x, y, w, h, a) -> {
            float cx = x + w * 0.5f;
            float cy = y + h * 0.5f;
            float s = Math.min(w, h) * 0.32f;
            int ia = Math.max(0, Math.min(255, (int) (a * 255))) << 24;
            int strap = ia | 0x00263238;
            int core = ia | 0x0076FF03;
            Render2D.rect(cx - s * 0.36f, cy - s * 1.0f, s * 0.72f, s * 2.0f, strap);
            Render2D.rect(cx - s * 0.65f, cy - s * 0.65f, s * 1.3f, s * 1.3f, core);
        });
    }

    public static Accessories getInstance() {
        return Instance.get(Accessories.class);
    }
}
