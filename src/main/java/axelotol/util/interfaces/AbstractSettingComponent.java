package axelotol.util.interfaces;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import axelotol.modules.module.setting.Setting;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

@Getter
@RequiredArgsConstructor
public abstract class AbstractSettingComponent extends AbstractComponent {

    private final Setting setting;

    protected float alphaMultiplier = 1f;
    protected final Spring hoverAnim = new Spring(0f, 18f);

    private long lastFrame = System.nanoTime();

    public void setAlphaMultiplier(float alpha) {
        this.alphaMultiplier = alpha;
    }

    protected GuiLayout layout() {
        return GuiLayout.INSTANCE;
    }

    protected float delta() {
        long now = System.nanoTime();
        float delta = Math.min(0.05f, Math.max(0f, (now - lastFrame) / 1_000_000_000f));
        lastFrame = now;
        return delta;
    }

    protected int alpha() {
        return (int) (255f * Ease.clamp01(alphaMultiplier));
    }

    protected int alpha(float scale) {
        return (int) (255f * Ease.clamp01(alphaMultiplier) * Ease.clamp01(scale));
    }

    protected int applyAlpha(int color, float extra) {
        return UiTheme.alpha(color, (int) (((color >>> 24) & 0xFF) * Ease.clamp01(alphaMultiplier * extra)));
    }

    protected int applyAlpha(int color) {
        return applyAlpha(color, 1f);
    }

    protected float nameSize() {
        return layout().settingNameSize;
    }

    protected float valueSize() {
        return layout().settingValueSize;
    }

    protected float rowHeight() {
        return layout().settingHeight;
    }

    public float getTotalHeight() {
        return rowHeight();
    }

    protected float controlBarHeight() {
        return layout().controlBarHeight;
    }

    protected float controlWidth() {
        return Math.min(layout().controlW, width * 0.52f);
    }

    protected float optionHeight() {
        return layout().optionHeight;
    }

    protected float rowPad() {
        return layout().rowPad;
    }

    protected float labelX() {
        return x + rowPad();
    }

    protected float controlRight(float controlWidth) {
        return x + width - rowPad() - controlWidth;
    }

    protected float controlMidY(float controlHeight) {
        return y + (rowHeight() - controlHeight) / 2f;
    }

    protected boolean overRow(double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + rowHeight();
    }

    protected boolean searchMatched;

    public void setSearchMatched(boolean searchMatched) {
        this.searchMatched = searchMatched;
    }

    protected float updateHover(boolean hovered) {
        return hoverAnim.toward(hovered).update(delta());
    }

    protected void drawRowSurface(float hover) {
        float h = getTotalHeight();
        Ui.fill(x, y, width, h, layout().radiusRow, UiTheme.raised((int) (alpha() * (UiTheme.isLight() ? 0.55f : 0.38f))));
        if (searchMatched) {
            Ui.fill(x, y, width, h, layout().radiusRow, UiTheme.accentWash(alpha(), 0.08f));
            Ui.hairline(x, y, width, h, layout().radiusRow, UiTheme.alpha(UiTheme.accent(alpha()), (int) (alpha() * 0.4f)));
        }
        Ui.hover(x, y, width, h, layout().radiusRow, alpha(), Ease.clamp01(hover));
    }

    protected void drawLabel(String name, float reservedRight, float hover) {
        drawLabelBlock(name, width - rowPad() * 2f - reservedRight - layout().scaled(4f), hover);
    }

    protected void drawLabelBlock(String name, float maxWidth, float hover) {
        int color = searchMatched
                ? UiTheme.accentLift(alpha())
                : UiTheme.text(alpha());
        Ui.titleClipRow(name, labelX(), y, rowHeight(), maxWidth, nameSize(), color);
    }

    protected int valueColor(float highlight) {
        return UiTheme.mix(UiTheme.textDim(alpha()), UiTheme.accentLift(alpha()), Ease.clamp01(highlight));
    }

    public boolean isCapturingKeys() {
        return false;
    }

    public void collapse() {
    }

    public void collapseExcept(AbstractSettingComponent keep) {
        if (this != keep) collapse();
    }

    public void releaseFocus() {
    }

    @Override
    public boolean isHover(double mouseX, double mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + getTotalHeight();
    }
}
