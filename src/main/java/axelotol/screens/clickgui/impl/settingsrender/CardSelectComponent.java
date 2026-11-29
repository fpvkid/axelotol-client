package axelotol.screens.clickgui.impl.settingsrender;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.interfaces.AbstractSettingComponent;
import axelotol.util.lang.LangDict;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.List;

public class CardSelectComponent extends AbstractSettingComponent {

    private final SelectSetting select;
    private final Spring[] hover;
    private final Spring[] pick;
    private float selX, selY;
    private int laid = -1;
    private final long born = System.currentTimeMillis();

    public CardSelectComponent(SelectSetting setting) {
        super(setting);
        this.select = setting;
        int n = setting.getList().size();
        hover = new Spring[n];
        pick = new Spring[n];
        for (int i = 0; i < n; i++) {
            hover[i] = new Spring(0f, 18f);
            pick[i] = new Spring(select.isSelected(setting.getList().get(i)) ? 1f : 0f, 18f);
        }
    }

    private int cols() {
        float min = layout().scaled(46f);
        int fit = (int) ((width - gap() * 2f + gap()) / (min + gap()));
        return Math.max(2, Math.min(4, Math.min(fit, select.getList().size())));
    }

    private float gap() {
        return layout().scaled(5f);
    }

    private float cardW() {
        int c = cols();
        return (width - gap() * 2f - gap() * (c - 1)) / c;
    }

    private float cardH() {
        return layout().scaled(44f);
    }

    private int rows() {
        return (select.getList().size() + cols() - 1) / cols();
    }

    @Override
    public float getTotalHeight() {
        return rows() * cardH() + (rows() - 1) * gap() + gap() * 2f;
    }

    private float cardX(int i) {
        return x + gap() + (i % cols()) * (cardW() + gap());
    }

    private float cardY(int i) {
        return y + gap() + (i / cols()) * (cardH() + gap());
    }

    private int cardAt(double mx, double my) {
        for (int i = 0; i < select.getList().size(); i++) {
            if (Ui.hit((float) mx, (float) my, cardX(i), cardY(i), cardW(), cardH())) return i;
        }
        return -1;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        List<String> options = select.getList();
        int n = options.size(), hovered = cardAt(mouseX, mouseY), chosen = -1;
        float w = cardW(), h = cardH(), r = layout().radiusRow, inner = layout().scaled(3f), label = layout().scaled(11f);
        float clock = (System.currentTimeMillis() - born) / 1000f;
        for (int i = 0; i < n; i++) if (select.isSelected(options.get(i))) chosen = i;
        float[] in = new float[n];
        for (int i = 0; i < n; i++) {
            in[i] = Ui.motion() ? Ease.outCubic(Ease.clamp01((clock - Math.min(0.35f, i * 0.04f)) / 0.3f)) : 1f;
            float hv = hover[i].toward(i == hovered).update(delta);
            int a = (int) (alpha() * in[i]);
            if (a <= 2) continue;
            Ui.inset(cardX(i), cardY(i), w, h, r, (int) (a * 0.95f));
            Ui.hover(cardX(i), cardY(i), w, h, r, a, hv);
        }
        if (chosen >= 0) {
            float tx = cardX(chosen) - x, ty = cardY(chosen) - y;
            if (laid != cols() || !Ui.motion()) {
                laid = cols();
                selX = tx;
                selY = ty;
            }
            selX = Ease.damp(selX, tx, delta, 16f);
            selY = Ease.damp(selY, ty, delta, 16f);
            float sx = x + selX, sy = y + selY;
            Ui.selection(sx, sy, w, h, r, alpha());
        }
        for (int i = 0; i < n; i++) {
            String option = options.get(i);
            float pk = pick[i].toward(i == chosen).update(delta);
            int a = (int) (alpha() * in[i]);
            if (a <= 2) continue;
            float cx = cardX(i), cy = cardY(i);
            float artH = h - label - inner;
            SelectSetting.Art art = select.artOf(option);
            if (art != null) art.draw(cx + inner, cy + inner, w - inner * 2f, artH, a);
            else Icon.CLOSE.drawInBox(cx + inner, cy + inner, w - inner * 2f, artH, layout().iconLg, UiTheme.textGhost((int) (a * 0.7f)));
            int textColor = UiTheme.mix(UiTheme.textDim(a), UiTheme.text(a), Math.max(pk, hover[i].get() * 0.8f));
            Ui.textCenteredRow(Ui.clip(LangDict.tr(option), w - inner * 2f, nameSize()), cx, cy + h - label, w, label, nameSize(), textColor);
            if (pk > 0.05f) {
                float mark = layout().iconSm + layout().scaled(3f), pop = mark * Ease.clamp01(pk);
                float mx = cx + w - inner - mark * 0.5f, my = cy + inner + mark * 0.5f;
                Icon.CHECK.drawInBox(mx - pop * 0.5f, my - pop * 0.5f, pop, pop, layout().iconSm * 0.75f, UiTheme.iconOn((int) (a * pk)));
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 2 && Ui.hit((float) mouseX, (float) mouseY, x, y, width, getTotalHeight())) {
            select.reset();
            return true;
        }
        if (button != 0) return false;
        int i = cardAt(mouseX, mouseY);
        if (i < 0) return false;
        select.setSelected(select.getList().get(i));
        return true;
    }
}
