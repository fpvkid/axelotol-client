package axelotol.screens.menu;

import axelotol.AxelotolClient;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class LoadingScreen {
    private static final LoadingScreen INSTANCE = new LoadingScreen();
    private static final float[] EDGES = {0f, 0.28f, 0.58f, 0.88f, 1f};
    private static final String[] STAGES = {"loading.stage.init", "loading.stage.textures", "loading.stage.shaders", "loading.stage.final"};

    private final Spring intro = new Spring(0f, 9f);
    private final Spring progress = new Spring(0f, 12f);
    private final Spring done = new Spring(0f, 14f);
    private final Spring swap = new Spring(1f, 14f);
    private long frame;
    private int stage = -1, previous;
    private boolean fontsReady;

    private LoadingScreen() {}

    public static LoadingScreen get() {
        return INSTANCE;
    }

    public void reset() {
        intro.snap(0f).set(1f);
        progress.snap(0f);
        done.snap(0f);
        swap.snap(1f);
        stage = -1;
        frame = 0L;
        fontsReady = false;
    }

    public void render(float value, float opacity) {
        float alpha = Ease.clamp01(opacity);
        if (alpha <= 0.003f) return;
        if (!fontsReady) {
            var client = AxelotolClient.getInstance();
            if (client != null && client.getCore() != null) {
                var renderer = client.getCore().getRenderCore().getFontRenderer();
                renderer.initialize();
                fontsReady = renderer.isInitialized();
            }
        }
        long now = System.nanoTime();
        float dt = frame == 0L ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        float enter = intro.set(1f).update(dt);
        float filled = progress.set(Math.max(progress.target(), Ease.clamp01(value))).update(dt);
        float finish = done.toward(value >= 1f).update(dt);
        int next = value >= 1f ? STAGES.length : index(filled);
        if (next != stage) {
            previous = Math.max(0, stage);
            if (stage >= 0) swap.snap(0f).set(1f);
            stage = next;
        }
        swap.update(dt);
        float w = Render2D.getFixedScaledWidth(), h = Render2D.getFixedScaledHeight();
        Render2D.beginOverlay();
        try {
            Backdrop.get().render(alpha, -1f, -1f, dt);
            if (fontsReady) paint(w, h, alpha, enter, filled, finish);
        } finally {
            Render2D.endOverlay();
        }
    }

    private static int index(float p) {
        for (int i = STAGES.length - 1; i > 0; i--) if (p >= EDGES[i]) return i;
        return 0;
    }

    private void paint(float w, float h, float alpha, float enter, float filled, float finish) {
        int a = Math.round(255f * alpha * Ease.clamp01(enter * 1.25f));
        if (a <= 2) return;
        float u = Math.clamp(Math.min(w / 520f, h / 320f), 0.78f, 1.2f), cx = w * 0.5f;
        float bw = Math.min(200f * u, w - 48f), bx = Ui.snap(cx - bw * 0.5f);
        float rise = Ui.motion() ? (1f - Ease.outCubic(enter)) * 12f * u : 0f;
        float top = Ui.snap(h * 0.5f - 40f * u + rise);

        float mark = 19.8f * u, cap = Ui.size(Ui.T_MICRO * Math.min(u, 1.12f));
        float word = Ui.BOLD_FONT.getWidth(Brand.WORDMARK, cap), brandW = mark + 5f * u + word;
        float brandX = cx - brandW * 0.5f;
        Brand.mark(brandX, top, mark, a / 255f * 0.9f);
        Ui.BOLD_FONT.draw(Brand.WORDMARK, Ui.snap(brandX + mark + 5f * u), Ui.snap(top + (mark - Ui.BOLD_FONT.getHeight(cap)) * 0.5f),
                cap, UiTheme.textFaint(a));

        float big = Ui.size(30f * Math.min(u, 1.12f)), small = Ui.size(11f * Math.min(u, 1.12f));
        String number = String.valueOf(Math.round(filled * 100f));
        float nw = Ui.BOLD_FONT.getWidth(number, big), pw = Ui.FONT.getWidth("%", small), nh = Ui.BOLD_FONT.getHeight(big);
        float ny = top + mark + 14f * u, nx = cx - (nw + 2f * u + pw) * 0.5f;

        Ui.BOLD_FONT.draw(number, Ui.snap(nx), Ui.snap(ny), big, UiTheme.mix(UiTheme.text(a), UiTheme.accentLift(a), finish));
        Ui.FONT.draw("%", Ui.snap(nx + nw + 2f * u), Ui.snap(ny + nh - Ui.FONT.getHeight(small) - 3f * u), small, UiTheme.textFaint(a));

        float by = Ui.snap(ny + nh + 14f * u), bh = 3f * u;
        Ui.progressBar(bx, by, bw, bh, filled, a);

        float ly = by + bh + 9f * u, lh = 10f * u, size = Ui.T_META * Math.min(u, 1.12f);
        float k = Ui.motion() ? Ease.outCubic(swap.get()) : 1f;
        if (k < 1f) Ui.textRow(label(previous), bx, ly - k * 5f * u, lh, size, UiTheme.textFaint((int) (a * (1f - k))));
        Ui.textRow(label(stage), bx, ly + (1f - k) * 5f * u, lh, size, stage >= STAGES.length ? UiTheme.good((int) (a * k)) : UiTheme.textDim((int) (a * k)));
        String count = Math.min(stage + 1, STAGES.length) + " / " + STAGES.length;
        Ui.textRightRow(count, bx + bw, ly, lh, size, UiTheme.textGhost((int) (a * (1f - finish))));
    }

    private static String label(int index) {
        return Lang.t(index >= STAGES.length ? "loading.ready" : STAGES[index]);
    }
}
