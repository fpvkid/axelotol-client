package axelotol.util.modules;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.util.InputUtil;
import axelotol.util.IMinecraft;
import axelotol.util.bind.ModuleBind;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.KeyEvent;
import axelotol.screens.clickgui.ClickGui;
import axelotol.modules.module.ModuleStructure;
import org.lwjgl.glfw.GLFW;

import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModuleSwitcher implements IMinecraft {
    List<ModuleStructure> moduleStructures;

    public ModuleSwitcher(List<ModuleStructure> moduleStructures, EventManager eventManager) {
        this.moduleStructures = moduleStructures;
        eventManager.register(this);
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (mc.currentScreen != null) return;
        if (ClickGui.INSTANCE.shouldBlockModuleBinds()) return;

        boolean chord = false;
        if (event.type() == InputUtil.Type.KEYSYM && event.action() == GLFW.GLFW_PRESS) {
            for (ModuleStructure module : moduleStructures) {
                if (module.getType() != 1 || module.getKey() != event.key() || module.getBindModifiers() == 0) continue;
                if (ModuleBind.matchesModifiers(event.key(), module.getBindModifiers(), event.modifiers())) {
                    chord = true;
                    break;
                }
            }
        }

        for (ModuleStructure moduleStructure : moduleStructures) {
            if (moduleStructure.getKey() == GLFW.GLFW_KEY_UNKNOWN) continue;

            if (moduleStructure.getType() == 1) {
                if (event.type() != InputUtil.Type.KEYSYM) continue;
                if (event.key() != moduleStructure.getKey() || event.action() != 1) continue;
                if (moduleStructure.getBindModifiers() == 0) {
                    if (chord) continue;
                } else {
                    if (!ModuleBind.matchesModifiers(event.key(), moduleStructure.getBindModifiers(), event.modifiers())) continue;
                    event.cancel();
                }
                try {
                    moduleStructure.switchState();
                } catch (Exception ignored) {}
                continue;
            }

            if (moduleStructure.getType() == 0 && event.type() == InputUtil.Type.MOUSE) {
                boolean match = event.key() == moduleStructure.getKey()
                        || (event.key() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && moduleStructure.getKey() == 1002);
                if (match && event.action() == 1) {
                    try {
                        moduleStructure.switchState();
                    } catch (Exception ignored) {}
                }
            }
        }
    }
}
