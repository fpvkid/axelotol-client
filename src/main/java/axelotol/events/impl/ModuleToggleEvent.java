package axelotol.events.impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import axelotol.events.api.events.Event;
import axelotol.modules.module.ModuleStructure;

@Getter
@AllArgsConstructor
public class ModuleToggleEvent implements Event {
    private final ModuleStructure module;
    private final boolean enabled;
}
