package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.clickgui.ClickGui;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.List;

public class SelectComponent extends AbstractSettingComponent {

    private static final int SEGMENT_LIMIT = 3;

    private final SelectSetting selectSetting;
    private final Spring expand = new Spring(0f, 17f);
    private final Spring segmentPill = new Spring(0f, 22f);
    private boolean expanded;
    private float menuScroll;
    private float menuTargetScroll;

    public SelectComponent(SelectSetting setting) {
        super(setting);
        this.selectSetting = setting;
        this.segmentPill.snap(selectedIndex());
    }

    private int selectedIndex() {
        List<String> options = selectSetting.getList();
        for (int i = 0; i < options.size(); i++) {
            if (selectSetting.isSelected(options.get(i))) return i;
        }
        return 0;
    }

    private float segmentWidth(String option) {
        return Ui.textWidth(tr(option), valueSize()) + layout().scaled(11f);
    }

    private static String tr(String option) {
        return axelotol.util.lang.LangDict.tr(option);
    }

    private float segmentsWidth() {
        float total = 0f;
        for (String option : selectSetting.getList()) total += segmentWidth(option);
        return total;
    }

    private boolean segmented() {
        List<String> options = selectSetting.getList();
        if (options.size() < 2 || options.size() > SEGMENT_LIMIT) return false;
        float label = Ui.titleWidth(selectSetting.getDisplayName(), nameSize());
        float available = width - rowPad() * 2f - label - layout().scaled(8f);
        return segmentsWidth() <= available;
    }

    private float menuPad() {
        return layout().scaled(3f);
    }

    private float menuHeight() {
        return selectSetting.getList().size() * optionHeight() + menuPad() * 2f;
    }

    private float visibleMenuHeight() {
        return Math.min(menuHeight(), layout().scaled(92f));
    }

    private float menuGap() {
        return layout().scaled(2.5f);
    }

    @Override
    public float getTotalHeight() {
        if (segmented()) return rowHeight();
        return rowHeight() + (visibleMenuHeight() + menuGap()) * expand.get();
    }

    private float chipWidth() {
        float text = Ui.textWidth(tr(selectSetting.getSelected()), valueSize());
        return Math.min(width * 0.56f, Math.max(layout().scaled(38f),
                text + layout().iconSm + layout().scaled(13f)));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean segments = segmented();
        if (segments && expanded) expanded = false;

        expand.toward(expanded).update(delta);
        segmentPill.set(selectedIndex()).update(delta);
        menuScroll += (menuTargetScroll - menuScroll) * Math.min(1f, delta * 16f);

        boolean headerHovered = overRow(mouseX, mouseY);
        float hover = updateHover(headerHovered);

        if (segments) {
            renderSegments(mouseX, mouseY, hover);
            return;
        }

        if (headerHovered && !expanded && selectSetting.hasItemPreview()) {
            ClickGui.INSTANCE.setItemPreview(selectSetting.itemPreviewFor(selectSetting.getSelected()));
        }

        float progress = expand.get();
        float iconSize = layout().iconSm;
        String selected = selectSetting.getSelected();
        float chipW = chipWidth();
        float chipH = controlBarHeight();
        float chipX = x + width - rowPad() - chipW;
        float chipY = controlMidY(chipH);

        drawRowSurface(hover);
        drawLabel(selectSetting.getDisplayName(), chipW + layout().scaled(6f), hover);

        Ui.chip(chipX, chipY, chipW, chipH, layout().radiusChip, alpha(), Math.max(hover, progress) * 0.85f);

        float iconX = chipX + chipW - layout().scaled(4f) - iconSize;
        float textX = chipX + layout().scaled(5f);
        Ui.textClipRow(tr(selected), textX, chipY, chipH, iconX - textX - layout().scaled(2f), valueSize(),
                valueColor(Math.max(hover, progress)));

        int iconColor = UiTheme.mix(UiTheme.icon(alpha()), UiTheme.iconOn(alpha()), Math.max(hover, progress));
        if (progress < 0.99f) {
            Icon.EXPAND_MORE.drawInRow(iconX, chipY, chipH, iconSize,
                    UiTheme.alpha(iconColor, (int) (((iconColor >>> 24) & 0xFF) * (1f - progress))));
        }
        if (progress > 0.01f) {
            Icon.ARROW_UP.drawInRow(iconX, chipY, chipH, iconSize,
                    UiTheme.iconOn((int) (alpha() * progress)));
        }

        if (progress <= 0.01f) return;

        float menuX = x + layout().scaled(2f);
        float menuW = width - layout().scaled(4f);
        float menuY = y + rowHeight() + menuGap();
        float visibleHeight = visibleMenuHeight() * progress;

        Ui.clipStart(menuX, menuY, menuW, visibleHeight);
        Ui.card(menuX, menuY, menuW, visibleMenuHeight(), layout().radiusRow, alpha());

        float optionY = menuY + menuPad() - menuScroll;
        float optionH = optionHeight();
        float textLeft = menuX + layout().scaled(7f);
        float textRight = menuX + menuW - layout().scaled(8f);
        List<String> options = selectSetting.getList();
        for (String option : options) {
            boolean isSelected = selectSetting.isSelected(option);
            boolean optionHovered = mouseX >= menuX && mouseX <= menuX + menuW
                    && mouseY >= optionY && mouseY <= optionY + optionH;
            if (optionHovered && selectSetting.hasItemPreview()) {
                ClickGui.INSTANCE.setItemPreview(selectSetting.itemPreviewFor(option));
            }

            if (isSelected) {
                Ui.fill(menuX + layout().scaled(2f), optionY, menuW - layout().scaled(4f), optionH,
                        layout().radiusControl, UiTheme.accentWash(alpha(), 0.2f));
            } else if (optionHovered) {
                Ui.hover(menuX + layout().scaled(2f), optionY, menuW - layout().scaled(4f), optionH,
                        layout().radiusControl, alpha(), 1f);
            }

            int optionColor = isSelected
                    ? UiTheme.text(alpha())
                    : UiTheme.mix(UiTheme.textGhost(alpha()), UiTheme.text(alpha()), optionHovered ? 1f : 0.3f);
            float mark = layout().iconSm;
            boolean editable = selectSetting.isOptionEditable(option);
            float iconsWidth = (isSelected ? mark + layout().scaled(3f) : 0f)
                    + (editable ? mark + layout().scaled(4f) : 0f);
            Ui.textClipRow(tr(option), textLeft, optionY, optionH,
                    textRight - textLeft - iconsWidth,
                    nameSize(), optionColor);

            if (editable) {
                float editX = textRight - mark - (isSelected ? mark + layout().scaled(4f) : 0f);
                boolean editHovered = optionHovered && mouseX >= editX - layout().scaled(2f)
                        && mouseX <= editX + mark + layout().scaled(2f);
                int editColor = editHovered
                        ? UiTheme.accentLift(alpha())
                        : UiTheme.mix(UiTheme.textGhost(alpha()), UiTheme.text(alpha()), optionHovered ? 0.7f : 0.35f);
                Icon.EDIT.drawInRow(editX, optionY, optionH, mark, editColor);
            }
            if (isSelected) {
                Icon.CHECK.drawInRow(textRight - mark, optionY, optionH, mark, UiTheme.iconOn(alpha()));
            }
            optionY += optionH;
        }
        if (menuHeight() > visibleMenuHeight()) {
            Ui.scrollbar(menuX + menuW - layout().scaled(2.5f), menuY + menuPad(),
                    visibleMenuHeight() - menuPad() * 2f, menuHeight() - menuPad() * 2f,
                    menuScroll, layout().scaled(1.8f), alpha());
        }
        Ui.clipEnd();
    }

    private void renderSegments(int mouseX, int mouseY, float hover) {
        List<String> options = selectSetting.getList();
        float total = segmentsWidth();
        float trackX = x + width - rowPad() - total;
        float trackH = controlBarHeight();
        float trackY = controlMidY(trackH);
        float radius = layout().radiusChip;

        drawRowSurface(hover);
        drawLabel(selectSetting.getDisplayName(), total + layout().scaled(6f), hover);

        Ui.inset(trackX, trackY, total, trackH, radius, alpha(0.9f));

        float pill = Ease.clamp01(segmentPill.get() / Math.max(1, options.size() - 1))
                * (options.size() - 1);
        int lower = (int) Math.floor(pill);
        int upper = Math.min(options.size() - 1, lower + 1);
        float fraction = pill - lower;
        float pillX = Ease.mix(segmentX(trackX, lower), segmentX(trackX, upper), fraction);
        float pillW = Ease.mix(segmentWidth(options.get(lower)), segmentWidth(options.get(upper)), fraction);
        float bevel = layout().scaled(0.8f);
        Ui.activeFill(pillX + bevel, trackY + bevel, pillW - bevel * 2f, trackH - bevel * 2f,
                layout().radiusControl, alpha(0.96f));

        float cursor = trackX;
        for (String option : options) {
            float segW = segmentWidth(option);
            boolean isSelected = selectSetting.isSelected(option);
            boolean segHovered = mouseX >= cursor && mouseX <= cursor + segW
                    && mouseY >= y && mouseY <= y + rowHeight();
            if (segHovered && selectSetting.hasItemPreview()) {
                ClickGui.INSTANCE.setItemPreview(selectSetting.itemPreviewFor(option));
            }
            int color = isSelected
                    ? UiTheme.onAccent(alpha())
                    : UiTheme.mix(UiTheme.textGhost(alpha()), UiTheme.text(alpha()), segHovered ? 1f : 0.35f);
            Ui.textCenteredRow(tr(option), cursor, trackY, segW, trackH, valueSize(), color);
            cursor += segW;
        }
    }

    private float segmentX(float trackX, int index) {
        float cursor = trackX;
        List<String> options = selectSetting.getList();
        for (int i = 0; i < index && i < options.size(); i++) {
            cursor += segmentWidth(options.get(i));
        }
        return cursor;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 2 && overRow(mouseX, mouseY)) {
            selectSetting.reset();
            expanded = false;
            return true;
        }
        if (button != 0 && button != 1) return false;

        if (segmented()) {
            if (!overRow(mouseX, mouseY)) return false;
            List<String> options = selectSetting.getList();
            float total = segmentsWidth();
            float trackX = x + width - rowPad() - total;
            float cursor = trackX;
            for (String option : options) {
                float segW = segmentWidth(option);
                if (mouseX >= cursor && mouseX <= cursor + segW) {
                    selectSetting.setSelected(option);
                    return true;
                }
                cursor += segW;
            }
            cycle(button == 1 ? -1 : 1);
            return true;
        }

        if (overRow(mouseX, mouseY)) {
            if (button == 1) {
                cycle(1);
                return true;
            }
            expanded = !expanded;
            return true;
        }
        if (button != 0) return false;
        if (!expanded || expand.get() < 0.6f) return false;

        float menuX = x + layout().scaled(2f);
        float menuW = width - layout().scaled(4f);
        float menuTop = y + rowHeight() + menuGap();
        float menuBottom = menuTop + visibleMenuHeight();
        float optionY = menuTop + menuPad() - menuScroll;
        float textRight = menuX + menuW - layout().scaled(8f);
        float mark = layout().iconSm;
        for (String option : selectSetting.getList()) {
            if (mouseX >= menuX && mouseX <= menuX + menuW
                    && mouseY >= menuTop && mouseY <= menuBottom
                    && mouseY >= optionY && mouseY <= optionY + optionHeight()) {
                if (selectSetting.isOptionEditable(option)) {
                    boolean isSelected = selectSetting.isSelected(option);
                    float editX = textRight - mark - (isSelected ? mark + layout().scaled(4f) : 0f);
                    if (mouseX >= editX - layout().scaled(2f) && mouseX <= editX + mark + layout().scaled(2f)) {
                        expanded = false;
                        menuTargetScroll = 0f;
                        selectSetting.editOption(option);
                        return true;
                    }
                }
                selectSetting.setSelected(option);
                expanded = false;
                menuTargetScroll = 0f;
                return true;
            }
            optionY += optionHeight();
        }
        return false;
    }

    private void cycle(int direction) {
        List<String> options = selectSetting.getList();
        if (options.isEmpty()) return;
        int next = Math.floorMod(selectedIndex() + direction, options.size());
        selectSetting.setSelected(options.get(next));
    }

    @Override
    public boolean isHover(double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y
                && mouseY <= y + rowHeight() + (segmented() ? 0f
                : (visibleMenuHeight() + menuGap()) * Ease.clamp01(expand.get()));
    }

    public boolean isExpanded() {
        return expanded;
    }

    @Override
    public void collapse() {
        expanded = false;
    }

    @Override
    public void releaseFocus() {
        expanded = false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (segmented() || !expanded || !isHover(mouseX, mouseY)) return false;
        float max = Math.max(0f, menuHeight() - visibleMenuHeight());
        menuTargetScroll = Math.max(0f, Math.min(max, menuTargetScroll - (float) amount * optionHeight() * 2f));
        return true;
    }
}
