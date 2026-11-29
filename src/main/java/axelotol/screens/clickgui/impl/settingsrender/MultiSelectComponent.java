package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.screens.clickgui.impl.v2.SearchField;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.lang.LangDict;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.List;

public class MultiSelectComponent extends AbstractSettingComponent {

    private final MultiSelectSetting multiSelectSetting;
    private final Spring expand = new Spring(0f, 17f);
    private boolean expanded;
    private float menuScroll;
    private float menuTargetScroll;
    private List<String> previousVisibleOptions = List.of();
    private final SearchField searchField = new SearchField();

    public MultiSelectComponent(MultiSelectSetting setting) {
        super(setting);
        this.multiSelectSetting = setting;
    }

    private boolean hasActions() {
        return multiSelectSetting.visibleList().size() >= 3;
    }

    private float actionsHeight() {
        return hasActions() ? layout().scaled(13f) : 0f;
    }

    private float menuPad() {
        return layout().scaled(3f);
    }

    private float optionsHeight() {
        int count = multiSelectSetting.visibleList().size();
        if (count == 0 && multiSelectSetting.isSearchable() && !searchField.isEmpty()) return optionHeight();
        return count * optionHeight();
    }

    private float searchHeight() {
        return multiSelectSetting.isSearchable() ? layout().scaled(13f) : 0f;
    }

    private float menuHeight() {
        return searchHeight() + actionsHeight() + optionsHeight() + menuPad() * 2f;
    }

    private float visibleMenuHeight() {
        return Math.min(menuHeight(), layout().scaled(116f));
    }

    private float menuGap() {
        return layout().scaled(2.5f);
    }

    @Override
    public float getTotalHeight() {
        return rowHeight() + (visibleMenuHeight() + menuGap()) * expand.get();
    }

    private String summary() {
        List<String> selected = multiSelectSetting.getSelected();
        List<String> options = multiSelectSetting.getList();
        if (selected.isEmpty()) return axelotol.util.lang.Lang.t("common.nothing");
        if (selected.size() == options.size()) return axelotol.util.lang.Lang.t("common.all");
        if (selected.size() > 2) {
            return selected.size() + " " + axelotol.util.lang.Lang.t("common.of") + " " + options.size();
        }
        StringBuilder builder = new StringBuilder();
        for (String option : selected) {
            if (builder.length() > 0) builder.append(", ");
            builder.append(axelotol.util.lang.LangDict.tr(multiSelectSetting.optionLabel(option)));
        }
        return builder.toString();
    }

    private float chipWidth() {
        return Math.min(width * 0.56f, Math.max(layout().scaled(38f),
                Ui.textWidth(summary(), valueSize()) + layout().iconSm + layout().scaled(13f)));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        List<String> visibleOptions = multiSelectSetting.visibleList();
        if (!visibleOptions.equals(previousVisibleOptions)) {
            previousVisibleOptions = visibleOptions;
            menuScroll = 0f;
            menuTargetScroll = 0f;
        }
        expand.toward(expanded).update(delta);
        searchField.update(delta);
        menuScroll += (menuTargetScroll - menuScroll) * Math.min(1f, delta * 16f);
        boolean headerHovered = overRow(mouseX, mouseY);
        float hover = updateHover(headerHovered);

        float progress = expand.get();
        float iconSize = layout().iconSm;
        float chipW = chipWidth();
        float chipH = controlBarHeight();
        float chipX = x + width - rowPad() - chipW;
        float chipY = controlMidY(chipH);

        drawRowSurface(hover);
        drawLabel(multiSelectSetting.getDisplayName(), chipW + layout().scaled(6f), hover);

        Ui.chip(chipX, chipY, chipW, chipH, layout().radiusChip, alpha(), Math.max(hover, progress) * 0.85f);

        float iconX = chipX + chipW - layout().scaled(4f) - iconSize;
        float textX = chipX + layout().scaled(5f);
        Ui.textClipRow(summary(), textX, chipY, chipH, iconX - textX - layout().scaled(2f), valueSize(),
                valueColor(Math.max(hover, progress)));

        int iconColor = UiTheme.mix(UiTheme.icon(alpha()), UiTheme.iconOn(alpha()), Math.max(hover, progress));
        if (progress < 0.99f) {
            Icon.EXPAND_MORE.drawInRow(iconX, chipY, chipH, iconSize,
                    UiTheme.alpha(iconColor, (int) (((iconColor >>> 24) & 0xFF) * (1f - progress))));
        }
        if (progress > 0.01f) {
            Icon.ARROW_UP.drawInRow(iconX, chipY, chipH, iconSize, UiTheme.iconOn((int) (alpha() * progress)));
        }

        if (progress <= 0.01f) return;

        float menuX = x + layout().scaled(2f);
        float menuW = width - layout().scaled(4f);
        float menuY = y + rowHeight() + menuGap();
        float visH = visibleMenuHeight();

        Ui.clipStart(menuX, menuY, menuW, visH * progress);
        Ui.card(menuX, menuY, menuW, visH, layout().radiusRow, alpha());

        float searchTop = menuY + menuPad();
        float searchH = searchHeight();
        if (searchH > 0f) {
            float fieldH = Math.max(0f, searchH - layout().scaled(2f));
            searchField.render(menuX + layout().scaled(3f), searchTop + layout().scaled(1f),
                    menuW - layout().scaled(6f), fieldH, mouseX, mouseY, alpha(),
                    LangDict.tr("Поиск блоков"), layout(), false);
        }

        float actionsTop = searchTop + searchH;
        float listTop = actionsTop + actionsHeight();
        if (hasActions()) {
            float actY = actionsTop;
            float actH = actionsHeight() - layout().scaled(2f);
            float gap = layout().scaled(2.5f);
            float btnW = (menuW - layout().scaled(6f) - gap) * 0.5f;
            float leftX = menuX + layout().scaled(3f);
            float rightX = leftX + btnW + gap;
            boolean allOn = multiSelectSetting.visibleList().stream().allMatch(multiSelectSetting::isSelected);
            boolean noneOn = multiSelectSetting.getSelected().isEmpty();
            boolean overAll = mouseX >= leftX && mouseX <= leftX + btnW && mouseY >= actY && mouseY <= actY + actH;
            boolean overClear = mouseX >= rightX && mouseX <= rightX + btnW && mouseY >= actY && mouseY <= actY + actH;

            Ui.chip(leftX, actY, btnW, actH, layout().radiusControl, alpha(), allOn ? 0.9f : (overAll ? 0.65f : 0.2f));
            Ui.titleCenteredRow(axelotol.util.lang.Lang.t("common.all"), leftX, actY, btnW, actH,
                    layout().metaSize, allOn ? UiTheme.accentLift(alpha()) : UiTheme.textDim(alpha()));

            Ui.chip(rightX, actY, btnW, actH, layout().radiusControl, alpha(), overClear && !noneOn ? 0.65f : 0.2f);
            Ui.titleCenteredRow(axelotol.util.lang.Lang.t("common.clear"), rightX, actY, btnW, actH,
                    layout().metaSize, noneOn ? UiTheme.textGhost(alpha()) : UiTheme.textDim(alpha()));
        }

        float listVisH = visH - menuPad() * 2f - searchH - actionsHeight();
        Ui.clipStart(menuX, listTop, menuW, Math.max(0f, listVisH * progress));
        float optionY = listTop - menuScroll;
        float optionH = optionHeight();
        float box = layout().scaled(7f);
        for (String option : visibleOptions) {
            boolean isSelected = multiSelectSetting.isSelected(option);
            boolean optionHovered = mouseX >= menuX && mouseX <= menuX + menuW
                    && mouseY >= listTop && mouseY <= menuY + visH
                    && mouseY >= optionY && mouseY <= optionY + optionH;

            if (isSelected) {
                Ui.fill(menuX + layout().scaled(2f), optionY, menuW - layout().scaled(4f), optionH,
                        layout().radiusControl, UiTheme.accentWash(alpha(), 0.13f));
            } else if (optionHovered) {
                Ui.hover(menuX + layout().scaled(2f), optionY, menuW - layout().scaled(4f), optionH,
                        layout().radiusControl, alpha(), 1f);
            }

            float boxX = menuX + layout().scaled(6f);
            float boxY = optionY + (optionH - box) * 0.5f;
            Ui.checkBox(boxX, boxY, box, isSelected ? 1f : 0f, alpha());

            float optionTextX = boxX + box + layout().scaled(5f);
            Ui.textClipRow(axelotol.util.lang.LangDict.tr(option), optionTextX, optionY, optionH,
                    menuX + menuW - layout().scaled(6f) - optionTextX, nameSize(),
                    isSelected ? UiTheme.text(alpha())
                            : UiTheme.mix(UiTheme.textGhost(alpha()), UiTheme.text(alpha()),
                                    optionHovered ? 1f : 0.25f));
            optionY += optionH;
        }
        if (visibleOptions.isEmpty() && multiSelectSetting.isSearchable() && !searchField.isEmpty()) {
            float emptyTextX = menuX + layout().scaled(7f);
            Ui.textClipRow(LangDict.tr("Ничего не найдено"), emptyTextX, listTop, optionH,
                    menuX + menuW - layout().scaled(7f) - emptyTextX, nameSize(), UiTheme.textFaint(alpha()));
        }
        if (optionsHeight() > listVisH) {
            Ui.scrollbar(menuX + menuW - layout().scaled(2.5f), listTop,
                    listVisH, optionsHeight(), menuScroll, layout().scaled(1.8f), alpha());
        }
        Ui.clipEnd();
        Ui.clipEnd();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (overRow(mouseX, mouseY)) {
            releaseSearchFocus();
            if (button == 2) {
                multiSelectSetting.reset();
                return true;
            }
            if (button == 0 || button == 1) {
                expanded = !expanded;
                return true;
            }
            return false;
        }
        if (!expanded || expand.get() < 0.6f) {
            releaseSearchFocus();
            return false;
        }

        float menuX = x + layout().scaled(2f);
        float menuW = width - layout().scaled(4f);
        float menuTop = y + rowHeight() + menuGap();
        float menuBottom = menuTop + visibleMenuHeight();
        float searchH = searchHeight();
        if (searchH > 0f && searchField.mouseClicked((float) mouseX, (float) mouseY, button,
                menuX + layout().scaled(3f), menuTop + menuPad() + layout().scaled(1f),
                menuW - layout().scaled(6f), Math.max(0f, searchH - layout().scaled(2f)), layout())) {
            updateSearchQuery();
            return true;
        }
        releaseSearchFocus();
        if (button != 0) return false;

        if (hasActions()) {
            float actY = menuTop + menuPad() + searchH;
            float actH = actionsHeight() - layout().scaled(2f);
            float gap = layout().scaled(2.5f);
            float btnW = (menuW - layout().scaled(6f) - gap) * 0.5f;
            float leftX = menuX + layout().scaled(3f);
            float rightX = leftX + btnW + gap;
            if (mouseY >= actY && mouseY <= actY + actH) {
                if (mouseX >= leftX && mouseX <= leftX + btnW) {
                    List<String> selected = new ArrayList<>(multiSelectSetting.getSelected());
                    for (String option : multiSelectSetting.visibleList()) {
                        if (!multiSelectSetting.isSelected(option)) selected.add(option);
                    }
                    multiSelectSetting.setSelected(selected);
                    return true;
                }
                if (mouseX >= rightX && mouseX <= rightX + btnW) {
                    multiSelectSetting.setSelected(List.of());
                    return true;
                }
            }
        }

        float listTop = menuTop + menuPad() + searchH + actionsHeight();
        float optionY = listTop - menuScroll;
        for (String option : multiSelectSetting.visibleList()) {
            if (mouseX >= menuX && mouseX <= menuX + menuW
                    && mouseY >= listTop && mouseY <= menuBottom
                    && mouseY >= optionY && mouseY <= optionY + optionHeight()) {
                multiSelectSetting.toggle(option);
                return true;
            }
            optionY += optionHeight();
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        searchField.release();
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (!searchField.isFocused()) return false;
        return searchField.mouseDragged((float) mouseX, x + layout().scaled(5f), layout());
    }

    @Override
    public boolean isCapturingKeys() {
        return searchField.isFocused();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!searchField.isFocused()) return false;
        boolean handled = searchField.keyPressed(keyCode, modifiers);
        if (handled) updateSearchQuery();
        return handled;
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (!searchField.isFocused()) return false;
        boolean handled = searchField.charTyped(character);
        if (handled) updateSearchQuery();
        return handled;
    }

    private void updateSearchQuery() {
        multiSelectSetting.setSearchQuery(searchField.query());
        menuScroll = 0f;
        menuTargetScroll = 0f;
    }

    private void releaseSearchFocus() {
        searchField.setFocused(false);
        searchField.release();
    }

    public boolean isExpanded() {
        return expanded;
    }

    @Override
    public void collapse() {
        expanded = false;
        releaseSearchFocus();
    }

    @Override
    public void releaseFocus() {
        collapse();
    }

    @Override
    public boolean isHover(double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + getTotalHeight();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (!expanded || mouseX < x || mouseX > x + width
                || mouseY < y + rowHeight() || mouseY > y + getTotalHeight()) return false;
        float listVisH = visibleMenuHeight() - menuPad() * 2f - searchHeight() - actionsHeight();
        float max = Math.max(0f, optionsHeight() - listVisH);
        menuTargetScroll = Math.max(0f, Math.min(max, menuTargetScroll - (float) amount * optionHeight() * 2f));
        return true;
    }
}
