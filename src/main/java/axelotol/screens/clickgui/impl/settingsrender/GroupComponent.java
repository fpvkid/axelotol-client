package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.SettingComponentAdder;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.List;

public class GroupComponent extends AbstractSettingComponent {

    private final GroupSetting group;
    private final List<AbstractSettingComponent> children = new ArrayList<>();
    private final Spring expand;

    public GroupComponent(GroupSetting group) {
        super(group);
        this.group = group;
        this.expand = new Spring(group.isValue() ? 1f : 0f, 16f);
        new SettingComponentAdder().addSettingComponent(group.getSubSettings(), children);
    }

    private float headerHeight() {
        return rowHeight();
    }

    private float childrenHeight() {
        float height = layout().scaled(2f);
        for (AbstractSettingComponent child : children) {
            if (!child.getSetting().isVisible()) continue;
            height += child.getTotalHeight() + layout().settingGap;
        }
        return height;
    }

    @Override
    public float getTotalHeight() {
        return headerHeight() + childrenHeight() * expand.get();
    }

    public List<AbstractSettingComponent> getChildren() {
        return children;
    }

    private String countLabel() {
        int visible = 0;
        int active = 0;
        int booleans = 0;
        for (AbstractSettingComponent child : children) {
            if (!child.getSetting().isVisible()) continue;
            visible++;
            if (child.getSetting() instanceof axelotol.modules.module.setting.implement.BooleanSetting bool) {
                booleans++;
                if (bool.isValue()) active++;
            }
        }
        if (visible == 0) return "";
        if (booleans > 0 && active > 0) return active + "/" + visible;
        return String.valueOf(visible);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        expand.toward(group.isValue()).update(delta);
        float header = headerHeight();
        boolean headerHovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + header;
        float hover = updateHover(headerHovered);

        float progress = expand.get();
        float headH = header;

        drawRowSurface(hover);

        float iconSize = layout().iconSm;
        float iconX = x + width - rowPad() - iconSize;
        String count = countLabel();
        float countW = count.isEmpty() ? 0f : Ui.titleWidth(count, layout().metaSize) + layout().scaled(4f);
        if (!count.isEmpty()) {
            Ui.titleRow(count, iconX - countW, y, headH, layout().metaSize,
                    progress > 0.5f ? UiTheme.accentLift(alpha(0.85f)) : UiTheme.textGhost(alpha()));
        }

        float titleX = labelX();
        int titleColor = searchMatched
                ? UiTheme.accentLift(alpha())
                : UiTheme.mix(UiTheme.textDim(alpha()), UiTheme.text(alpha()),
                        Math.max(0.7f, Math.max(progress, hover)));
        Ui.titleClipRow(group.getDisplayName(), titleX, y, headH,
                iconX - countW - layout().scaled(3f) - titleX, valueSize(), titleColor);

        if (progress < 0.5f) {
            Icon.CHEVRON_RIGHT.drawInRow(iconX, y, headH, iconSize,
                    UiTheme.mix(UiTheme.icon(alpha()), UiTheme.text(alpha()), hover));
        } else {
            Icon.EXPAND_MORE.drawInRow(iconX, y, headH, iconSize,
                    UiTheme.iconOn(alpha()));
        }

        if (progress <= 0.01f) return;

        float fullHeight = childrenHeight();
        float bodyY = y + header;
        Ui.clipStart(x, bodyY, width, fullHeight * progress);
        Ui.sunken(x + layout().scaled(1.5f), bodyY + layout().scaled(0.8f),
                width - layout().scaled(3f), Math.max(0f, fullHeight - layout().scaled(1.6f)),
                layout().radiusRow, (int) (alpha() * progress * 0.4f));

        float childX = x + layout().scaled(3f);
        float childW = width - layout().scaled(6f);
        float childY = bodyY + layout().scaled(1.5f);
        for (AbstractSettingComponent child : children) {
            if (!child.getSetting().isVisible()) continue;
            float childHeight = child.getTotalHeight();
            child.position(childX, childY);
            child.size(childW, childHeight);
            child.setAlphaMultiplier(alphaMultiplier * progress);
            child.render(context, mouseX, mouseY, delta);
            childY += childHeight + layout().settingGap;
        }
        Ui.clipEnd();
    }

    public AbstractSettingComponent componentAt(double mouseX, double mouseY) {
        if (mouseY <= y + headerHeight() || expand.get() < 0.5f) return this;
        for (AbstractSettingComponent child : children) {
            if (!child.getSetting().isVisible()) continue;
            if (mouseX >= child.x && mouseX <= child.x + child.width
                    && mouseY >= child.y && mouseY <= child.y + child.getTotalHeight()) {
                if (child instanceof GroupComponent nested) return nested.componentAt(mouseX, mouseY);
                return child;
            }
        }
        return this;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseY >= y && mouseY <= y + headerHeight() && mouseX >= x && mouseX <= x + width) {
            if (button == 2) {
                group.reset();
                return true;
            }
            if (button == 0 || button == 1) {
                group.setValue(!group.isValue());
                return true;
            }
        }
        if (expand.get() < 0.5f) return false;
        AbstractSettingComponent component = componentAt(mouseX, mouseY);
        return component != this && component.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = false;
        for (AbstractSettingComponent child : children) {
            if (child.getSetting().isVisible()) handled |= child.mouseReleased(mouseX, mouseY, button);
        }
        return handled;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (expand.get() < 0.5f) return false;
        for (AbstractSettingComponent child : children) {
            if (child.getSetting().isVisible()
                    && child.mouseDragged(mouseX, mouseY, button, deltaX, deltaY)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (expand.get() < 0.5f) return false;
        AbstractSettingComponent component = componentAt(mouseX, mouseY);
        return component != this && component.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (expand.get() < 0.5f) return false;
        for (AbstractSettingComponent child : children) {
            if (child.getSetting().isVisible() && child.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (expand.get() < 0.5f) return false;
        for (AbstractSettingComponent child : children) {
            if (child.getSetting().isVisible() && child.charTyped(chr, modifiers)) return true;
        }
        return false;
    }

    @Override
    public boolean isCapturingKeys() {
        for (AbstractSettingComponent child : children) {
            if (child.getSetting().isVisible() && child.isCapturingKeys()) return true;
        }
        return false;
    }

    @Override
    public void collapseExcept(AbstractSettingComponent keep) {
        for (AbstractSettingComponent child : children) child.collapseExcept(keep);
    }

    @Override
    public void releaseFocus() {
        for (AbstractSettingComponent child : children) child.releaseFocus();
    }

    @Override
    public void tick() {
        for (AbstractSettingComponent child : children) child.tick();
    }
}
