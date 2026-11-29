package axelotol.modules.impl.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.Instance;
import axelotol.util.panic.SelfDestructController;
import org.lwjgl.glfw.GLFW;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "SelfDestruct", category = ModuleCategory.MISC, description = "Мгновенно скрывает клиент при буйной шипучке (модератору)")
public class SelfDestruct extends ModuleStructure {

    public static SelfDestruct getInstance() {
        return Instance.get(SelfDestruct.class);
    }

    public BindSetting unlockKey = new BindSetting("Клавиша разблокировки", "Клавиша для восстановления клиента")
            .setKey(GLFW.GLFW_KEY_F8)
            .setType(1);

    public TextSetting resetSuffix = new TextSetting("Сбросить суффикс", "Суффикс в имени JAR для разблокировки")
            .setText("-selfbind");

    public BooleanSetting freeIdea = new BooleanSetting("Free IDEA", "Блокирует окно и процессы IntelliJ IDEA при панике")
            .setValue(false)
            .visible(axelotol.core.AccessLevel::isExtended);

    public SelfDestruct() {
        super();
        settings(unlockKey, resetSuffix, freeIdea);
    }

    @Override
    public void setState(boolean state) {
        if (state) {
            if (SelfDestructController.getInstance().isSelfDestructed()) {
                return;
            }
            super.setState(true);
            if (this.state) {
                super.setState(false);
            }
            return;
        }
        super.setState(false);
    }

    @Override
    public void activate() {
        SelfDestructController.getInstance().executeSelfDestruct();
    }

    @Override
    public boolean isTransientState() {
        return true;
    }

    @Override
    public void deactivate() {
    }
}
