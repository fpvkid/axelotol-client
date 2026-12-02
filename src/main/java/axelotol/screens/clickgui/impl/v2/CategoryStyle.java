package axelotol.screens.clickgui.impl.v2;

import axelotol.modules.module.category.ModuleCategory;
import axelotol.util.lang.Lang;
import axelotol.util.render.icon.Icon;

public final class CategoryStyle {

    private CategoryStyle() {}

    public static boolean available(ModuleCategory category) {
        return category != ModuleCategory.PETS;
    }

    public static Icon icon(ModuleCategory category) {
        if (category == null) return Icon.GRID;
        return switch (category) {
            case COMBAT -> Icon.COMBAT;
            case PVE -> Icon.INVENTORY;
            case MOVEMENT -> Icon.RUN;
            case RENDER -> Icon.VISIBILITY;
            case PLAYER -> Icon.PERSON;
            case MISC -> Icon.EXTENSION;
            case THEME -> Icon.PALETTE;
            case MACROS -> Icon.EDIT;
            case WAYPOINTS -> Icon.PIN;
            case ACCESSORIES -> Icon.STAR;
            case KNIVES -> Icon.COMBAT;
            case CAPES -> Icon.SHIELD;
            case PETS -> Icon.PETS;
        };
    }

    public static String label(ModuleCategory category) {
        if (category == null) return Lang.t("cat.all");
        return switch (category) {
            case COMBAT -> Lang.t("cat.combat");
            case PVE -> Lang.t("cat.pve");
            case MOVEMENT -> Lang.t("cat.movement");
            case RENDER -> Lang.t("cat.render");
            case PLAYER -> Lang.t("cat.player");
            case MISC -> Lang.t("cat.misc");
            case THEME -> Lang.t("cat.theme");
            case MACROS -> Lang.t("cat.macros");
            case WAYPOINTS -> Lang.t("cat.waypoints");
            case ACCESSORIES -> Lang.t("cat.accessories");
            case KNIVES -> Lang.t("cat.knives");
            case CAPES -> Lang.t("cat.capes");
            case PETS -> Lang.t("cat.pets");
        };
    }
}
