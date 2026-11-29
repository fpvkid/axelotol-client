package axelotol.modules.module.script;

import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class ScriptThemeApi {

    public int accent(int alpha) {
        return UiTheme.accent(alpha);
    }

    public int accentSoft(int alpha) {
        return UiTheme.accentSoft(alpha);
    }

    public int accentDeep(int alpha) {
        return UiTheme.accentDeep(alpha);
    }

    public int accentLift(int alpha) {
        return UiTheme.accentLift(alpha);
    }

    public int accentWash(int alpha, double strength) {
        return UiTheme.accentWash(alpha, (float) strength);
    }

    public int text(int alpha) {
        return UiTheme.text(alpha);
    }

    public int textDim(int alpha) {
        return UiTheme.textDim(alpha);
    }

    public int textFaint(int alpha) {
        return UiTheme.textFaint(alpha);
    }

    public int textGhost(int alpha) {
        return UiTheme.textGhost(alpha);
    }

    public int icon(int alpha) {
        return UiTheme.icon(alpha);
    }

    public int iconOn(int alpha) {
        return UiTheme.iconOn(alpha);
    }

    public int base(int alpha) {
        return UiTheme.base(alpha);
    }

    public int bg(int alpha) {
        return UiTheme.bg(alpha);
    }

    public int raised(int alpha) {
        return UiTheme.raised(alpha);
    }

    public int raisedHi(int alpha) {
        return UiTheme.raisedHi(alpha);
    }

    public int inset(int alpha) {
        return UiTheme.inset(alpha);
    }

    public int insetDeep(int alpha) {
        return UiTheme.insetDeep(alpha);
    }

    public int line(int alpha) {
        return UiTheme.line(alpha);
    }

    public int lineSoft(int alpha) {
        return UiTheme.lineSoft(alpha);
    }

    public int sheen(int alpha) {
        return UiTheme.sheen(alpha);
    }

    public int shade(int alpha) {
        return UiTheme.shade(alpha);
    }

    public int lift(int alpha) {
        return UiTheme.lift(alpha);
    }

    public int sink(int alpha) {
        return UiTheme.sink(alpha);
    }

    public int knob(int alpha) {
        return UiTheme.knob(alpha);
    }

    public int good(int alpha) {
        return UiTheme.good(alpha);
    }

    public int warn(int alpha) {
        return UiTheme.warn(alpha);
    }

    public int bad(int alpha) {
        return UiTheme.bad(alpha);
    }

    public int state(boolean ok, int alpha) {
        return UiTheme.state(ok, alpha);
    }

    public int gauge(double ratio, int alpha) {
        return UiTheme.gauge((float) ratio, alpha);
    }

    public int onAccent(int alpha) {
        return UiTheme.onAccent(alpha);
    }

    public int onColor(double color, int alpha) {
        return UiTheme.onColor(ScriptGfxApi.rgb(color), alpha);
    }

    public boolean light() {
        return UiTheme.isLight();
    }

    public double size(double value) {
        return Ui.size((float) value);
    }

    public double unit() {
        return Ui.size(1f);
    }
}
