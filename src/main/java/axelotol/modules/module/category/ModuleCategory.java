package axelotol.modules.module.category;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum ModuleCategory {
    COMBAT("Combat"),
    PVE("PVE"),
    MOVEMENT("Movement"),
    RENDER("Render"),
    PLAYER("Player"),
    MISC("Misc"),
    THEME("THEME"),
    MACROS("Macros"),
    WAYPOINTS("Waypoints"),
    ACCESSORIES("Accessories"),
    KNIVES("Knives"),
    CAPES("Capes"),
    PETS("Pets");

    final String readableName;
}
