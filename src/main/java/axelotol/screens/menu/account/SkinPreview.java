package axelotol.screens.menu.account;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Uuids;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import axelotol.util.ui.Spring;

import java.util.Locale;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class SkinPreview implements AutoCloseable {
    private static final Map<PlayerEntityModel, Integer> COLORS = new IdentityHashMap<>();
    private CompletableFuture<?> pending;
    private PlayerEntityModel wide, slim;
    private final Spring yaw = new Spring(25f, 22f), pitch = new Spring(-5f, 22f);
    private final Spring reveal = new Spring(0f, 20f), reset = new Spring(0f, 22f);
    private SkinTextures skin = DefaultSkinHelper.getSteve();
    private String key = "", name = "", status = "account.skin.default";
    private UUID id;
    private long changed;
    private volatile int ticket;
    private float x, y, w, h;
    private float resetX, resetY, resetSize, top, bottom;
    private boolean dragging, requested;
    private volatile boolean closed;

    void select(UUID id, String name) {
        String next = (id == null ? "" : id.toString()) + ":" + name.toLowerCase(Locale.ROOT);
        if (next.equals(key)) return;
        ticket++;
        if (pending != null) pending.cancel(true);
        pending = null;
        key = next;
        this.name = name;
        this.id = id;
        changed = System.currentTimeMillis();
        requested = false;
        dragging = false;
        reveal.snap(0f).set(1f);
        SkinTextures cached = Profiles.cached(id, name);
        skin = cached == null ? DefaultSkinHelper.getSkinTextures(id == null ? Uuids.getOfflinePlayerUuid(name) : id) : cached;
        status = cached == null ? "account.skin.loading" : "account.skin.ready";
    }

    private void load() {
        requested = true;
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            status = "account.skin.default";
            return;
        }
        int request = ticket;
        pending = Profiles.load(id, name).whenComplete((result, error) -> MinecraftClient.getInstance().execute(() -> {
            if (closed || request != ticket) return;
            pending = null;
            if (error != null) status = "account.skin.failed";
            else if (result == null) status = "account.skin.default";
            else {
                skin = result;
                status = "account.skin.ready";
            }
        }));
    }

    void render(DrawContext context, float x, float y, float w, float h, float mx, float my, int a, GuiLayout g, float dt) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        if (!requested && System.currentTimeMillis() - changed > 250L) load();
        SkinTextures ready = Profiles.cached(id, name);
        if (ready != null) {
            skin = ready;
            status = "account.skin.ready";
        }
        boolean motion = Ui.motion();
        float turn = motion ? yaw.update(dt) : yaw.snap(yaw.target()).get();
        float tilt = motion ? pitch.update(dt) : pitch.snap(pitch.target()).get();
        float fade = motion ? reveal.update(dt) : reveal.snap(1f).get();
        int ink = Math.round(a * fade);
        float pad = g.scaled(8f), size = g.scaled(16f), rx = x + w - size, ry = y;
        resetX = rx;
        resetY = ry;
        resetSize = size;
        reset.toward(Ui.hit(mx, my, rx, ry, size, size));
        float over = motion ? reset.update(dt) : reset.snap(reset.target()).get();
        Ui.hover(rx, ry, size, size, g.radiusControl, a, over);
        Icon.SYNC.drawInBox(rx, ry, size, size, g.iconSm, UiTheme.textDim(a));
        top = y + g.scaled(6f);
        bottom = y + h - g.scaled(16f);
        float stageH = Math.max(20f, bottom - top);
        float shadowW = Math.min(w * 0.54f, stageH * 0.38f);
        Render2D.shadow(x + (w - shadowW) * 0.5f, bottom - g.scaled(7f), shadowW, g.scaled(4f),
                UiTheme.shade(ink / 2), g.scaled(3f), g.scaled(4f));
        if (ink > 2 && !name.isEmpty()) {
            if (wide == null) {
                var models = MinecraftClient.getInstance().getLoadedEntityModels();
                wide = new PlayerEntityModel(models.getModelPart(EntityModelLayers.PLAYER), false);
                slim = new PlayerEntityModel(net.minecraft.client.model.TexturedModelData.of(
                        PlayerEntityModel.getTexturedModelData(net.minecraft.client.model.Dilation.NONE, true), 64, 64).createModel(), true);
            }
            float mul = Render2D.getScaleMultiplier();
            PlayerEntityModel model = skin.model() == PlayerSkinType.SLIM ? slim : wide;
            COLORS.put(model, ink * 0x01010101);
            Render2D.flushBatches();
            context.addPlayerSkin(model, skin.body().texturePath(),
                    Math.min((stageH - g.scaled(16f)) / 2.125f, (w - pad * 2f) * 0.64f) * mul * Render2D.zoom(), tilt, turn, -1.0625f,
                    Math.round(Render2D.tx(x + pad) * mul), Math.round(Render2D.ty(top) * mul),
                    Math.round(Render2D.tx(x + w - pad) * mul), Math.round(Render2D.ty(bottom) * mul));
        }
        float fy = y + h - g.scaled(14f);
        Ui.textCenteredRow(Ui.clip(Lang.t("account.skin.drag"), w - pad * 2f, g.microSize), x + pad, fy,
                w - pad * 2f, g.scaled(14f), g.microSize, UiTheme.textGhost(a));
    }

    public static int tint(PlayerEntityModel model) {
        return COLORS.getOrDefault(model, -1);
    }

    boolean click(float mx, float my, int button, float scale) {
        if (!Ui.hit(mx, my, x, y, w, h)) return false;
        if (button == 1 || button == 0 && Ui.hit(mx, my, resetX, resetY, resetSize, resetSize)) {
            yaw.set(25f + Math.round((yaw.get() - 25f) / 360f) * 360f);
            pitch.set(-5f);
            if (status.equals("account.skin.failed")) requested = false;
        } else if (button == 0 && Ui.hit(mx, my, x + 8f * scale, top, w - 16f * scale, bottom - top)) {
            dragging = true;
        }
        return true;
    }

    boolean drag(float dx, float dy) {
        if (!dragging) return false;
        yaw.snap(yaw.get() + dx * 250f / Math.max(w, 1f));
        pitch.snap(Math.clamp(pitch.get() - dy * 80f / Math.max(h, 1f), -35f, 35f));
        return true;
    }

    void release() {
        dragging = false;
    }

    @Override
    public void close() {
        closed = true;
        dragging = false;
        COLORS.remove(wide);
        COLORS.remove(slim);
        ticket++;
        if (pending != null) pending.cancel(true);
    }
}
