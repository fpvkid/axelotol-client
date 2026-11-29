package axelotol.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import axelotol.util.animations.Animation;
import axelotol.util.animations.Direction;
import axelotol.util.animations.OutBack;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;

public abstract class AbstractHudElement implements HudElement {

    public static final float MIN_SCALE = 0.6f;
    public static final float MAX_SCALE = 1.8f;
    public static final float MIN_OPACITY = 0.2f;

    protected int x, y, width, height;
    protected String name;
    protected boolean enabled = true;
    protected boolean draggable = true;

    private Anchor anchor;
    private float offX, offY;
    private final Anchor defaultAnchor;
    private final float defaultOffX, defaultOffY;
    private float scale = 1f;
    private float opacity = 1f;

    protected final MinecraftClient mc = MinecraftClient.getInstance();
    protected final Animation scaleAnimation = new OutBack().setMs(280).setValue(1);
    protected float lastTickDelta = 0f;
    private boolean chatEditPrimed;
    private float shownX = Float.NaN, shownY;
    private long frame;

    public AbstractHudElement(String name, Anchor anchor, float offX, float offY,
                              int width, int height, boolean draggable) {
        this.name = name;
        this.anchor = anchor;
        this.defaultAnchor = anchor;
        this.offX = offX;
        this.offY = offY;
        this.defaultOffX = offX;
        this.defaultOffY = offY;
        this.width = width;
        this.height = height;
        this.draggable = draggable;
        resolve();
    }

    public AbstractHudElement(String name, int x, int y, int width, int height, boolean draggable) {
        this(name, Anchor.TOP_LEFT, x, y, width, height, draggable);
    }

    protected float cw() {
        return width;
    }

    protected float ch() {
        return height;
    }

    protected boolean rtl() {
        return anchor.rtl();
    }

    protected float intro() {
        return Math.clamp(scaleAnimation.getOutput().floatValue(), 0f, 1f);
    }

    protected void size(float w, float h) {
        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(h));
    }

    private void resolve() {
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        if (sw <= 0f || sh <= 0f) return;
        this.x = Math.round(anchor.x(sw, getWidth(), offX));
        this.y = Math.round(anchor.y(sh, getHeight(), offY));
        this.x = Math.clamp(this.x, 2, Math.max(2, (int) sw - getWidth() - 2));
        this.y = Math.clamp(this.y, 2, Math.max(2, (int) sh - Math.round(HudKit.HEAD * scale) - 2));
    }

    private void capture() {
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        if (sw <= 0f || sh <= 0f) return;
        this.offX = anchor.offsetX(sw, getWidth(), x);
        this.offY = anchor.offsetY(sh, getHeight(), y);
    }

    protected boolean isChatEditMode() {
        return mc.currentScreen instanceof ChatScreen;
    }

    protected boolean shouldShow() {
        if (isChatEditMode()) return true;
        return !scaleAnimation.isFinished(Direction.BACKWARDS);
    }

    @Override
    public void render(DrawContext context, float tickDelta) {
        resolve();
        boolean chatEdit = isChatEditMode();

        if (chatEdit) {
            if (!chatEditPrimed) {
                chatEditPrimed = true;
                if (scaleAnimation.isFinished(Direction.BACKWARDS)) replayShowAnimation();
                else startAnimation();
            }
            this.lastTickDelta = tickDelta;
            scaleAnimation.update();
            paint(context, (int) (255 * opacity));
            return;
        }

        chatEditPrimed = false;
        if (!shouldShow()) return;

        this.lastTickDelta = tickDelta;
        scaleAnimation.update();

        float anim = scaleAnimation.getOutput().floatValue();
        float clamped = Math.clamp(anim, 0f, 1f);
        if (clamped <= 0f) return;

        int alpha = (int) (clamped * 255 * opacity);
        if (alpha <= 0) return;
        paint(context, alpha);
    }

    private void paint(DrawContext context, int alpha) {
        long now = System.nanoTime();
        float dt = frame == 0L ? 0.016f : Math.min(0.05f, (now - frame) / 1_000_000_000f);
        frame = now;
        boolean editing = isChatEditMode();
        if (!editing || Float.isNaN(shownX)) {
            shownX = x;
            shownY = y;
        } else {
            shownX = Ease.damp(shownX, x, dt, 24f);
            shownY = Ease.damp(shownY, y, dt, 24f);
        }
        float ox = shownX - x, oy = shownY - y;
        boolean transform = scale != 1f || Math.abs(ox) > 0.01f || Math.abs(oy) > 0.01f;
        if (!transform) {
            drawDraggable(context, alpha);
            return;
        }

        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x + ox, y + oy);
        matrices.scale(scale, scale);
        matrices.translate(-x, -y);
        Render2D.pushTransform(ox, oy, x, y, scale);
        drawDraggable(context, alpha);
        Render2D.popTransform();
        Render2D.flushBatches();
        matrices.popMatrix();
    }

    public abstract void drawDraggable(DrawContext context, int alpha);

    float shownX() {
        return Float.isNaN(shownX) ? x : shownX;
    }

    float shownY() {
        return Float.isNaN(shownX) ? y : shownY;
    }

    @Override
    public void tick() {
        resolve();
    }

    @Override
    public boolean visible() {
        return shouldShow();
    }

    public void startAnimation() {
        scaleAnimation.setDirection(Direction.FORWARDS);
    }

    public void stopAnimation() {
        scaleAnimation.setDirection(Direction.BACKWARDS);
    }

    public void replayShowAnimation() {
        scaleAnimation.setDirection(Direction.BACKWARDS);
        scaleAnimation.reset();
        scaleAnimation.setDirection(Direction.FORWARDS);
    }

    protected void updateVisibility(boolean show) {
        if (show) {
            if (scaleAnimation.isFinished(Direction.BACKWARDS)) replayShowAnimation();
            else startAnimation();
        } else if (!isChatEditMode()) {
            stopAnimation();
        }
    }

    protected boolean isChat(Screen screen) {
        return screen instanceof ChatScreen;
    }

    @Override
    public boolean draggable() {
        return draggable;
    }

    public float getLastTickDelta() {
        return lastTickDelta;
    }

    @Override
    public Anchor anchor() {
        return anchor;
    }

    @Override
    public void anchor(Anchor anchor) {
        if (anchor == null || anchor == this.anchor) return;
        this.anchor = anchor;
        capture();
        resolve();
    }

    @Override
    public float offsetX() {
        return offX;
    }

    @Override
    public float offsetY() {
        return offY;
    }

    @Override
    public void setOffset(float offX, float offY) {
        this.offX = offX;
        this.offY = offY;
        resolve();
    }

    @Override
    public float scale() {
        return scale;
    }

    @Override
    public void scale(float scale) {
        int previous = getHeight();
        this.scale = Math.clamp(scale, MIN_SCALE, MAX_SCALE);
        offY = anchor.resizeY(offY, previous, getHeight());
        resolve();
    }

    @Override
    public float opacity() {
        return opacity;
    }

    @Override
    public void opacity(float opacity) {
        this.opacity = Math.clamp(opacity, MIN_OPACITY, 1f);
    }

    @Override
    public void resetLayout() {
        this.anchor = defaultAnchor;
        this.offX = defaultOffX;
        this.offY = defaultOffY;
        this.scale = 1f;
        this.opacity = 1f;
        resolve();
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public int getX() {
        return x;
    }

    @Override
    public int getY() {
        return y;
    }

    @Override
    public void setX(int x) {
        this.x = x;
        capture();
    }

    @Override
    public void setY(int y) {
        this.y = y;
        capture();
    }

    @Override
    public int getWidth() {
        return Math.round(width * scale);
    }

    @Override
    public int getHeight() {
        return Math.round(height * scale);
    }

    @Override
    public void setWidth(int width) {
        this.width = width;
    }

    @Override
    public void setHeight(int height) {
        int previous = getHeight();
        this.height = height;
        offY = anchor.resizeY(offY, previous, getHeight());
    }
}
