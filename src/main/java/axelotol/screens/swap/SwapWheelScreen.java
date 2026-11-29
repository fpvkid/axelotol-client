package axelotol.screens.swap;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import axelotol.mixin.GameRendererAccessor;
import axelotol.screens.GameOverlayScreen;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.hud.HudLayer;
import axelotol.util.render.AfterGui;
import axelotol.util.render.Render2D;
import axelotol.util.render.item.ItemRender;
import axelotol.util.repository.swap.SwapEntry;
import axelotol.util.repository.swap.SwapWheel;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

public final class SwapWheelScreen extends Screen implements GameOverlayScreen {
    private final Consumer<SwapEntry> onPick;
    private final GuiLayout g = GuiLayout.preview();
    private final Spring open = new Spring(0f, 26f);
    private final Spring[] hover = new Spring[SwapWheel.CAPACITY];
    private final SwapEntry[] entries = new SwapEntry[SwapWheel.CAPACITY];
    private final ItemStack[] stacks = new ItemStack[SwapWheel.CAPACITY];
    private int selected = -1;
    private boolean released;
    private float lastX, lastY, cx, cy, scale, size;
    private long lastFrame = System.nanoTime();

    public SwapWheelScreen(Consumer<SwapEntry> onPick) {
        super(Text.of("AutoSwap"));
        this.onPick = onPick;
        for (int i = 0; i < hover.length; i++) hover[i] = new Spring(0f, 24f);
    }

    @Override
    protected void init() {
        SwapWheel wheel = SwapWheel.get();
        for (int i = 0; i < entries.length; i++) {
            entries[i] = wheel.at(i);
            stacks[i] = entries[i] == null ? ItemStack.EMPTY : entries[i].display(client.player);
        }
        layout();
        lastX = (float) client.mouse.getScaledX(client.getWindow()) / scale;
        lastY = (float) client.mouse.getScaledY(client.getWindow()) / scale;
    }

    @Override
    public void onDisplayed() {
        released = false;
        selected = -1;
        open.snap(0f).set(1f);
        for (Spring value : hover) value.snap(0f);
        lastFrame = System.nanoTime();
    }

    private void layout() {
        float vw = Render2D.getFixedScaledWidth(), vh = Render2D.getFixedScaledHeight();
        g.update(vw, vh);
        g.s = Math.min(g.s, Math.min((vw - 16f) / 224f, (vh - 16f) / 224f));
        scale = Render2D.getScaleMultiplier();
        cx = vw * 0.5f;
        cy = vh * 0.5f;
    }

    private void pointer(float mx, float my) {
        if (Math.abs(mx - lastX) + Math.abs(my - lastY) > 0.5f) {
            selected = WheelLayout.pick(mx - cx, my - cy, g.s);
            lastX = mx;
            lastY = my;
        }
    }

    public void releaseBind() {
        if (released) return;
        pointer((float) client.mouse.getScaledX(client.getWindow()) / scale,
                (float) client.mouse.getScaledY(client.getWindow()) / scale);
        if (available(selected)) confirm();
        else close();
    }

    private boolean available(int slot) {
        return slot >= 0 && slot < entries.length && entries[slot] != null && entries[slot].count(client.player) > 0;
    }

    private void confirm() {
        if (released || !available(selected)) return;
        released = true;
        onPick.accept(entries[selected]);
        super.close();
    }

    @Override
    public void close() {
        released = true;
        super.close();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float tickDelta) {
        if (client.player == null) {
            close();
            return;
        }
        if (HudLayer.shouldRender(client)) HudLayer.renderBehindScreen(context, tickDelta, mouseX, mouseY, tickDelta);
        GameRendererAccessor renderer = (GameRendererAccessor) client.gameRenderer;
        renderer.getGuiRenderer().render(renderer.getFogRenderer().getFogBuffer(FogRenderer.FogType.NONE));
        AfterGui.flush();
        context.state.clear();
        layout();
        pointer((float) client.mouse.getScaledX(client.getWindow()) / scale,
                (float) client.mouse.getScaledY(client.getWindow()) / scale);
        long now = System.nanoTime();
        float dt = Math.min(0.08f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        if (Ui.motion()) open.update(dt);
        else open.snap(1f);
        float progress = Ease.clamp01(open.get());
        int alpha = Math.round(255f * progress);
        size = g.s * (0.94f + 0.06f * progress);
        Render2D.beginOverlay();
        context.getMatrices().pushMatrix();
        context.getMatrices().scale(scale, scale);
        try {
            Ui.fill(0f, 0f, Render2D.getFixedScaledWidth(), Render2D.getFixedScaledHeight(), 0f, UiTheme.shade((int) (alpha * 0.2f)));
            float radius = 108f * size;
            Ui.softShadow(cx - radius, cy - radius, radius * 2f, radius * 2f, radius, alpha, 4f * size);
            for (int i = 0; i < entries.length; i++) sector(context, i, dt, alpha);
            title(alpha);
            Render2D.flushBatches();
        } finally {
            context.getMatrices().popMatrix();
            Render2D.endOverlay();
        }
    }

    private void sector(DrawContext context, int index, float dt, int alpha) {
        SwapEntry entry = entries[index];
        int count = entry == null ? 0 : entry.count(client.player);
        boolean active = selected == index;
        if (Ui.motion()) hover[index].toward(active).update(dt);
        else hover[index].snap(active ? 1f : 0f);
        float amount = Ease.clamp01(hover[index].get());
        float radius = 108f * size;
        float rotation = index * 45f + 90f;
        int tint = UiTheme.mix(UiTheme.base(255), count > 0 ? UiTheme.accent(255) : UiTheme.raisedHi(255), amount * 0.34f);
        Render2D.sector(cx - radius, cy - radius, radius * 2f, 64f * size, 43.4f, rotation,
                UiTheme.alpha(tint, Math.round(alpha * (entry == null ? 0.62f : 0.9f))));
        Render2D.sector(cx - radius, cy - radius, radius * 2f, 0.7f * size, 43.4f, rotation, UiTheme.line(alpha));
        if (amount > 0.01f) Render2D.sector(cx - radius, cy - radius, radius * 2f, 2f * size, 43.4f, rotation,
                count > 0 ? UiTheme.accent(Math.round(alpha * amount)) : UiTheme.textGhost(Math.round(alpha * amount)));
        float nx = cx + WheelLayout.x(index, size * 97f / WheelLayout.RADIUS);
        float ny = cy + WheelLayout.y(index, size * 97f / WheelLayout.RADIUS);
        Ui.titleCenteredRow(String.valueOf(index + 1), nx - 6f * size, ny - 5f * size, 12f * size, 10f * size,
                g.microSize, active ? UiTheme.text(alpha) : UiTheme.textGhost(alpha));
        if (entry == null) return;
        float itemScale = size * (1f + amount * 0.03f);
        ItemRender.drawItemCenteredWithContext(context, stacks[index], cx + WheelLayout.x(index, size),
                cy + WheelLayout.y(index, size), itemScale * 1.4f, alpha / 255f * (count > 0 ? 1f : 0.26f));
    }

    private void title(int alpha) {
        if (selected < 0 || entries[selected] == null) return;
        float radius = 40f * size;
        Ui.fill(cx - radius, cy - radius, radius * 2f, radius * 2f, radius, UiTheme.base(Math.round(alpha * 0.8f)));
        var lines = Ui.wrap(stacks[selected].getName().getString(), 68f * size, g.settingNameSize, 3);
        float height = 12f * size;
        float top = cy - lines.size() * height * 0.5f;
        for (int i = 0; i < lines.size(); i++) Ui.titleCenteredRow(lines.get(i), cx - radius, top + i * height,
                radius * 2f, height, g.settingNameSize, available(selected) ? UiTheme.text(alpha) : UiTheme.textFaint(alpha));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 1) close();
        else if (click.button() == 0) {
            selected = WheelLayout.pick((float) click.x() / scale - cx, (float) click.y() / scale - cy, g.s);
            confirm();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) close();
        else if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_8) {
            selected = key - GLFW.GLFW_KEY_1;
            confirm();
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) confirm();
        else if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN) step(1);
        else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP) step(-1);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0d) step(vertical < 0d ? 1 : -1);
        return true;
    }

    private void step(int direction) {
        int start = selected < 0 ? (direction > 0 ? -1 : 0) : selected;
        for (int i = 1; i <= entries.length; i++) {
            int next = Math.floorMod(start + direction * i, entries.length);
            if (!available(next)) continue;
            selected = next;
            return;
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
