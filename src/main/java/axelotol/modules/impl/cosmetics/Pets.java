package axelotol.modules.impl.cosmetics;

import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.impl.cosmetics.pet.PetWorld;
import axelotol.modules.impl.cosmetics.model.ModelCards;
import axelotol.modules.impl.cosmetics.model.Models;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.config.impl.cosmetics.CosmeticsConfig;

@FunctionRegister(name = "Питомцы", category = ModuleCategory.PETS, description = "Объёмный спутник рядом с персонажем. Видим только в этом клиенте", enabledByDefault = true)
public final class Pets extends ModuleStructure {
    public final SelectSetting model = new SelectSetting("Питомец", "Нажми на карточку, чтобы призвать спутника. «Нет» убирает питомца")
            .value(ModelCards.options(Models.PETS, "Нет")).selected("Нет");
    public final SelectSetting behavior = new SelectSetting("Поведение", "Естественно: зверьки бегают, крылатые летают; на элитрах спутник летит следом")
            .value("Естественно", "По земле", "Полёт").selected("Естественно");
    public final SelectSetting position = new SelectSetting("Положение", "Где спутник следует за персонажем")
            .value("Справа", "Слева", "За спиной", "Орбита").selected("Справа");
    public final SliderSettings scale = new SliderSettings("Размер", "Размер питомца").range(0.5f, 1.5f).setValue(0.85f);
    public final SliderSettings distance = new SliderSettings("Дистанция", "Расстояние от персонажа в блоках").range(0.65f, 2f).setValue(0.9f);
    public final SliderSettings height = new SliderSettings("Высота", "Высота полёта над ногами игрока; наземные питомцы стоят на блоках").range(0.4f, 2.2f).setValue(1.15f);
    public final SliderSettings speed = new SliderSettings("Скорость", "Скорость следования; отставший питомец переходит на бег").range(0.6f, 2f).setValue(1);
    public final BooleanSetting roam = new BooleanSetting("Гулять рядом", "Когда стоишь, питомец исследует место рядом с тобой").setValue(true);
    public final BooleanSetting animate = new BooleanSetting("Анимация", "Шаги, подготовка к прыжку, падение, приземление, дыхание и движение деталей").setValue(true);
    public final MultiSelectSetting targets = new MultiSelectSetting("Отображать на", "На чьих персонажах показывать выбранного питомца")
            .value("Себя", "Друзей", "Других").selected("Себя");
    private final PetWorld companions = new PetWorld();

    public Pets() {
        ModelCards.bind(model, Models.PETS);
        settings(model, behavior, position, scale, distance, height, speed, roam, animate, targets);
        for (var setting : settings()) if (setting != model) setting.setVisible(() -> !model.isSelected("Нет"));
        CosmeticsConfig.watch(this);
    }

    @EventHandler
    public void tick(TickEvent event) {
        companions.tick(this);
    }

    @EventHandler
    public void worldChanged(WorldLoadEvent event) {
        companions.clear();
    }

    @Override
    public void deactivate() {
        companions.clear();
    }

    public void capture(Frustum frustum, float delta) {
        companions.capture(this, frustum, delta);
    }

    public void render(MatrixStack stack, OrderedRenderCommandQueue queue, Vec3d camera) {
        if (isState()) companions.render(stack, queue, camera);
    }

    public static Pets getInstance() {
        return Instance.get(Pets.class);
    }
}
