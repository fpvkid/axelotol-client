package axelotol.screens.clickgui.impl.v2;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.Setting;
import axelotol.modules.module.setting.SettingComponentAdder;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.clickgui.impl.settingsrender.CardSelectComponent;
import axelotol.screens.clickgui.impl.settingsrender.GroupComponent;
import axelotol.util.bind.ModuleBind;
import axelotol.util.config.ConfigSystem;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.lang.Lang;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class ModuleRow {

    private final ModuleStructure module;
    private final List<AbstractSettingComponent> components = new ArrayList<>();
    private final List<CardSelectComponent> galleries;
    private final CardSelectComponent gallery;

    private final Spring hover = new Spring(0f, 18f);
    private final Spring select = new Spring(0f, 17f);
    private final Spring toggle = new Spring(0f, 16f);

    private boolean selected;
    private boolean bindMode;
    private boolean lastState;
    private String matchedHint = "";
    private long flipped;

    public ModuleRow(ModuleStructure module) {
        this.module = module;
        this.lastState = module.isState();
        this.toggle.snap(module.isState() ? 1f : 0f);
        new SettingComponentAdder().addSettingComponent(module.settings(), components);
        this.galleries = components.stream().filter(CardSelectComponent.class::isInstance)
                .map(CardSelectComponent.class::cast).toList();
        this.gallery = galleries.isEmpty() ? null : galleries.get(0);
    }

    public CardSelectComponent gallery() {
        return gallery;
    }

    private boolean inBody(AbstractSettingComponent component) {
        return !(component instanceof CardSelectComponent) && component.getSetting().isVisible();
    }

    public float galleryHeight(float w, GuiLayout g) {
        if (galleries.isEmpty()) return 0f;
        boolean showHeaders = galleries.size() > 1;
        float headerH = showHeaders ? g.scaled(13f) : 0f;
        float gap = showHeaders ? g.scaled(8f) : 0f;
        float total = 0f;
        for (int i = 0; i < galleries.size(); i++) {
            CardSelectComponent card = galleries.get(i);
            card.size(w, card.getTotalHeight());
            total += headerH + card.getTotalHeight();
            if (i < galleries.size() - 1) total += gap;
        }
        return total;
    }

    public void renderGallery(DrawContext context, float x, float y, float w, int alpha,
                              float mouseX, float mouseY, float delta, GuiLayout g) {
        boolean showHeaders = galleries.size() > 1;
        float headerH = showHeaders ? g.scaled(13f) : 0f;
        float gap = showHeaders ? g.scaled(8f) : 0f;
        float curY = y;
        for (int i = 0; i < galleries.size(); i++) {
            CardSelectComponent card = galleries.get(i);
            if (showHeaders) {
                Ui.boldRow(card.getSetting().getName(), x + g.scaled(2f), curY, headerH - g.scaled(2f),
                        g.scaled(6.2f), UiTheme.textFaint(alpha));
                curY += headerH;
            }
            card.position(x, curY);
            card.size(w, card.getTotalHeight());
            card.setAlphaMultiplier(alpha / 255f);
            card.render(context, (int) mouseX, (int) mouseY, delta);
            curY += card.getTotalHeight() + gap;
        }
    }

    public boolean galleryClick(float mouseX, float mouseY, int button) {
        for (CardSelectComponent card : galleries) {
            if (card.mouseClicked(mouseX, mouseY, button)) {
                if (button == 0) axelotol.util.config.impl.cosmetics.CosmeticsConfig.sync(module);
                if (button == 0 && module.getCategory() == ModuleCategory.PETS) {
                    SelectSetting selected = (SelectSetting) card.getSetting();
                    module.setState(!selected.isSelected("Нет"));
                }
                return true;
            }
        }
        return false;
    }

    public boolean syncState() {
        boolean state = module.isState();
        boolean changed = state != lastState;
        lastState = state;
        if (changed) flipped = System.currentTimeMillis();
        return changed;
    }

    public ModuleStructure module() {
        return module;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public void setBindMode(boolean bindMode) {
        this.bindMode = bindMode;
    }

    public boolean isBindMode() {
        return bindMode;
    }

    public boolean hasVisibleSettings() {
        for (AbstractSettingComponent component : components) {
            if (inBody(component)) return true;
        }
        return false;
    }

    public boolean hasModifiedSettings() {
        for (AbstractSettingComponent component : components) {
            if (component.getSetting().isVisible() && component.getSetting().isModified()) return true;
        }
        return false;
    }

    public void resetSettings() {
        for (AbstractSettingComponent component : components) {
            component.getSetting().reset();
        }
        try {
            ConfigSystem.getInstance().saveSoon();
        } catch (Exception ignored) {
        }
    }

    public void clearSearchMatch() {
        matchedHint = "";
        for (AbstractSettingComponent component : components) {
            component.setSearchMatched(false);
            if (component instanceof GroupComponent group) {
                for (AbstractSettingComponent child : group.getChildren()) child.setSearchMatched(false);
            }
        }
    }

    public int matchSettings(SearchField search, String query) {
        if (query == null || query.isBlank()) {
            clearSearchMatch();
            return -1;
        }
        int best = -1;
        String bestLabel = "";
        for (AbstractSettingComponent component : components) {
            Setting setting = component.getSetting();
            if (!setting.isVisible()) {
                component.setSearchMatched(false);
                continue;
            }
            int score = scoreSetting(setting, search);
            if (component instanceof GroupComponent group) {
                boolean childMatched = false;
                for (AbstractSettingComponent child : group.getChildren()) {
                    Setting sub = child.getSetting();
                    int subScore = sub.isVisible() ? scoreSetting(sub, search) : -1;
                    child.setSearchMatched(subScore >= 0);
                    if (subScore >= 0) {
                        childMatched = true;
                        if (best < 0 || subScore < best) {
                            best = subScore;
                            bestLabel = sub.getDisplayName();
                        }
                    }
                }
                component.setSearchMatched(score >= 0 || childMatched);
            } else {
                component.setSearchMatched(score >= 0);
            }
            if (score >= 0 && (best < 0 || score < best)) {
                best = score;
                bestLabel = setting.getDisplayName();
            }
        }
        matchedHint = best >= 0 ? Lang.t("search.param") + bestLabel : "";
        return best >= 0 ? best + 2 : -1;
    }

    private static int scoreSetting(Setting setting, SearchField search) {
        StringBuilder meta = new StringBuilder();
        if (setting.getDescription() != null) meta.append(setting.getDescription()).append(' ');
        if (setting instanceof SelectSetting select && select.getList() != null) {
            for (String item : select.getList()) meta.append(item).append(' ');
        } else if (setting instanceof MultiSelectSetting multi && multi.getList() != null) {
            for (String item : multi.visibleList()) meta.append(item).append(' ');
        }
        return search.score(setting.getDisplayName(), meta.toString());
    }

    public String bindLabel() {
        int key = module.getKey();
        if (key == GLFW.GLFW_KEY_UNKNOWN || key == -1) return "";
        return ModuleBind.formatDisplay(key, module.getBindModifiers());
    }

    public float settingsContentHeight(GuiLayout g) {
        float height = 0f;
        for (AbstractSettingComponent component : components) {
            if (!inBody(component)) continue;
            height += component.getTotalHeight() + g.settingGap;
        }
        return height <= 0f ? 0f : height - g.settingGap;
    }

    public void update(float delta, boolean hovered, GuiLayout g) {
        if (!Ui.motion()) {
            hover.snap(hovered ? 1f : 0f);
            select.snap(selected ? 1f : 0f);
            toggle.snap(module.isState() ? 1f : 0f);
            return;
        }
        hover.toward(hovered).update(delta);
        select.toward(selected).update(delta);
        toggle.toward(module.isState()).update(delta);
    }

    private static float pad(GuiLayout g) {
        return g.scaled(6f);
    }

    private static float tuneSize(GuiLayout g) {
        return Math.max(11f, g.scaled(12f));
    }

    public static float stateWidth(GuiLayout g) {
        return g.scaled(20f);
    }

    private static float stateHeight(GuiLayout g) {
        return g.scaled(11f);
    }

    private static float tuneX(float x, float w, GuiLayout g) {
        return x + w - pad(g) - stateWidth(g) - g.scaled(4f) - tuneSize(g);
    }

    public boolean overTune(float mouseX, float mouseY, float x, float y, float w, GuiLayout g) {
        return Ui.hit(mouseX, mouseY, tuneX(x, w, g), y, tuneSize(g), g.moduleRowH);
    }

    public boolean overCard(float mouseX, float mouseY, float x, float y, float w, GuiLayout g) {
        return Ui.hit(mouseX, mouseY, x, y, w, g.moduleRowH);
    }

    public void render(float x, float y, float w, int alpha, float mouseX, float mouseY, GuiLayout g) {
        if (alpha <= 2) return;
        float wave = Ui.motion() ? (System.currentTimeMillis() - flipped) / 520f : 1f;
        boolean hint = !matchedHint.isEmpty();
        paint(x, y, w, alpha, g, Ease.clamp01(hover.get()), Ease.clamp01(select.get()), Ease.clamp01(toggle.get()),
                overTune(mouseX, mouseY, x, y, w, g), hasVisibleSettings(), module.isFavorite(), module.getName(),
                hint ? matchedHint : module.getDescription(), hint, wave, lastState);
    }

    public static void paint(float x, float y, float w, int alpha, GuiLayout g, float hovered, float selection,
                             float enabled, boolean tuneHovered, boolean settings, boolean favorite, String name,
                             String description, boolean hint, float wave, boolean rippleOn) {
        float h = g.moduleRowH;
        float radius = g.radiusCard;
        Ui.fill(x, y, w, h, radius, UiTheme.bg((int) (alpha * 0.88f)));
        if (enabled > 0.01f) {
            Ui.fill(x, y, w, h, radius, UiTheme.accentWash(alpha, enabled * 0.24f));
        }
        Ui.row(x, y, w, h, radius, alpha, hovered, selection);
        int idleBorder = UiTheme.textGhost((int) (alpha * (0.65f + hovered * 0.35f)));
        int activeBorder = UiTheme.accent((int) (alpha * (0.82f + selection * 0.18f)));
        int borderColor = UiTheme.mix(idleBorder, activeBorder, Math.max(enabled * 0.90f, selection));
        Ui.hairline(x, y, w, h, radius, borderColor);
        if (enabled > 0.05f) {
            float barH = h * 0.52f;
            Ui.fill(x + g.scaled(1.5f), y + (h - barH) * 0.5f, g.scaled(2f), barH, g.scaled(1f),
                    UiTheme.accentLift((int) (alpha * enabled)));
        }

        float switchW = stateWidth(g);
        float switchH = stateHeight(g);
        float sx = x + w - pad(g) - switchW;
        Ui.toggle(sx, y + (h - switchH) * 0.5f, switchW, switchH, enabled, alpha);

        float tx = tuneX(x, w, g);
        float tune = tuneSize(g);
        float ty = y + (h - tune) * 0.5f;
        Ui.inset(tx, ty, tune, tune, tune * 0.5f, alpha);
        if (tuneHovered || selection > 0.02f) {
            Ui.fill(tx, ty, tune, tune, tune * 0.5f,
                    UiTheme.accentWash((int) (alpha * Math.max(selection, 0.5f)), tuneHovered ? 0.22f : 0.14f));
        }
        int tuneColor = selection > 0.5f
                ? UiTheme.accentLift(alpha)
                : UiTheme.mix(UiTheme.icon((int) (alpha * 0.65f)), UiTheme.text(alpha), tuneHovered ? 1f : selection);
        (settings ? Icon.SETTINGS : Icon.INFO).drawInBox(tx, ty, tune, tune, g.iconSm, tuneColor);

        float textX = x + pad(g);
        float nameH = Math.max(g.scaled(10f), Ui.titleHeight(g.moduleNameSize));
        float descriptionH = Math.max(g.scaled(10f), Ui.textHeight(g.metaSize) + g.scaled(2f));
        float gap = g.scaled(1.5f);
        float top = y + (h - nameH - descriptionH - gap) * 0.5f;
        float right = tx - g.scaled(3f);
        if (favorite) {
            Icon.STAR_FILL.drawInRow(right - g.iconSm, top, nameH, g.iconSm, UiTheme.iconOn(alpha));
            right -= g.iconSm + g.scaled(3f);
        }
        int nameColor = UiTheme.mix(UiTheme.textDim(alpha), UiTheme.accentLift(alpha), enabled * 0.85f);
        Ui.titleClipRow(name, textX, top, nameH, right - textX, g.moduleNameSize, nameColor);
        int subColor = hint ? UiTheme.accentLift(alpha)
                : UiTheme.textFaint(alpha);
        Ui.textClipRow(description, textX, top + nameH + gap, descriptionH, tx - g.scaled(3f) - textX, g.metaSize, subColor);
    }

    public void renderState(float x, float y, float h, int alpha, boolean hovered, GuiLayout g) {
        float switchW = stateWidth(g);
        float switchH = Math.min(h, stateHeight(g));
        Ui.toggle(x, y + (h - switchH) * 0.5f, switchW, switchH, Ease.clamp01(toggle.get()), alpha);
        if (hovered) Ui.hover(x, y + (h - switchH) * 0.5f, switchW, switchH, switchH * 0.5f, alpha, 1f);
    }

    private static void state(float x, float y, float size, float on, int alpha, GuiLayout g) {
        float pillR = size * 0.5f;
        Ui.fill(x, y, size, size, pillR, UiTheme.mix(UiTheme.sink((int) (alpha * 0.22f)), UiTheme.accentWash(alpha, 0.35f), on));
        Ui.hairline(x, y, size, size, pillR,
                UiTheme.mix(UiTheme.textFaint((int) (alpha * 0.55f)), UiTheme.accent(alpha), on));
        if (on > 0.01f) {
            float dot = size * (0.42f + 0.10f * on);
            Ui.fill(x + (size - dot) * 0.5f, y + (size - dot) * 0.5f, dot, dot, dot * 0.5f,
                    UiTheme.accentLift((int) (alpha * on)));
        }
    }

    public void renderSettings(DrawContext context, float x, float y, float w, int alpha, float reveal,
                               float mouseX, float mouseY, float delta, GuiLayout g) {
        float cursorY = y;
        int index = 0;
        for (AbstractSettingComponent component : components) {
            if (!inBody(component)) continue;
            float componentHeight = component.getTotalHeight();
            float in = Ease.outCubic(Ease.clamp01((reveal - 0.12f - Math.min(0.4f, index++ * 0.045f)) / 0.48f));
            component.position(x, cursorY + (1f - in) * g.scaled(5f));
            component.size(w, componentHeight);
            component.setAlphaMultiplier(alpha * in / 255f);
            component.render(context, (int) mouseX, (int) mouseY, delta);
            cursorY += componentHeight + g.settingGap;
        }
    }

    public AbstractSettingComponent componentAt(float mouseX, float mouseY) {
        for (AbstractSettingComponent component : components) {
            if (!inBody(component)) continue;
            if (Ui.hit(mouseX, mouseY, component.x, component.y, component.width, component.getTotalHeight())) {
                if (component instanceof GroupComponent group) {
                    return group.componentAt(mouseX, mouseY);
                }
                return component;
            }
        }
        return null;
    }

    public boolean mouseClickedBody(float mouseX, float mouseY, int button) {
        for (AbstractSettingComponent c : components) {
            if (c.getSetting().isVisible() && c.isCapturingKeys()) return c.mouseClicked(mouseX, mouseY, button);
        }
        AbstractSettingComponent component = componentAt(mouseX, mouseY);
        if (component != null) {
            for (AbstractSettingComponent other : components) other.collapseExcept(component);
        }
        return component != null && component.mouseClicked(mouseX, mouseY, button);
    }

    public void mouseReleased(float mouseX, float mouseY, int button) {
        for (AbstractSettingComponent component : components) {
            if (component.getSetting().isVisible()) component.mouseReleased(mouseX, mouseY, button);
        }
    }

    public boolean mouseDragged(float mouseX, float mouseY, int button, double deltaX, double deltaY) {
        for (AbstractSettingComponent component : components) {
            if (component.getSetting().isVisible()
                    && component.mouseDragged(mouseX, mouseY, button, deltaX, deltaY)) {
                return true;
            }
        }
        return false;
    }

    public boolean mouseScrolledBody(float mouseX, float mouseY, double amount) {
        AbstractSettingComponent component = componentAt(mouseX, mouseY);
        return component != null && component.mouseScrolled(mouseX, mouseY, amount);
    }

    public boolean isCapturingKeys() {
        for (AbstractSettingComponent component : components) {
            if (component.getSetting().isVisible() && component.isCapturingKeys()) return true;
        }
        return false;
    }

    public void releaseFocus() {
        for (AbstractSettingComponent component : components) component.releaseFocus();
    }

    public boolean keyPressed(int key, int scanCode, int modifiers) {
        for (AbstractSettingComponent component : components) {
            if (component.getSetting().isVisible() && component.keyPressed(key, scanCode, modifiers)) return true;
        }
        return false;
    }

    public boolean charTyped(char character, int modifiers) {
        for (AbstractSettingComponent component : components) {
            if (component.getSetting().isVisible() && component.charTyped(character, modifiers)) return true;
        }
        return false;
    }
}
