package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.modules.impl.render.Hud;
import axelotol.util.animations.Direction;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import axelotol.util.timer.StopWatch;

import java.util.List;

public class TargetHud extends AbstractHudElement {

    private static final float WIDTH = 116f;
    private static final float HEIGHT = 34f;
    private static final float HEAD = 24f;
    private static final float PAD = 5f;
    private static final float NAME_H = 9f;
    private static final float BAR_H = 2.5f;
    private static final float GEAR_H = 8f;
    private static final float ITEM = 7f;
    private static final EquipmentSlot[] GEAR = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
            EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final Identifier STEVE = DefaultSkinHelper.getTexture();

    private final StopWatch holdout = new StopWatch();
    private LivingEntity lastTarget;
    private int lastTargetId = -1;

    private float visualHealth = Float.NaN;
    private float ghostHealth = Float.NaN;

    private float nameScroll;
    private boolean scrollForward = true;
    private long lastScrollTime;
    private long scrollPauseUntil;
    private String lastScrollName = "";

    private Identifier cachedSkin;
    private int cachedSkinTargetId = -1;
    private String cachedSkinName;

    private String cachedName;
    private int cachedNameTargetId = -1;
    private float cachedNameWidth;

    private int hpKey = Integer.MIN_VALUE;
    private String hpText = "0";
    private float hpTextW;

    private int absorbKey = Integer.MIN_VALUE;
    private String absorbText = "";

    private Hud cachedHud;
    private long lastHudCheck;
    private long lastUpdate = System.currentTimeMillis();

    public TargetHud() {
        super("TargetHud", Anchor.BOTTOM, 0, 112, (int) WIDTH, (int) HEIGHT, true);
        stopAnimation();
    }

    @Override
    protected boolean shouldShow() {
        if (isChatEditMode()) return true;
        return lastTarget != null && !scaleAnimation.isFinished(Direction.BACKWARDS);
    }

    @Override
    public boolean visible() {
        return shouldShow();
    }

    @Override
    public void tick() {
        LivingEntity target = kkkkk.target;

        if (target == null) {
            Hud hud = hud();
            if (hud != null && hud.thShowOnHover.isValue()
                    && mc.targetedEntity instanceof LivingEntity hovered) {
                target = hovered;
            }
        }

        if (target != null) {
            int id = target.getId();
            if (lastTarget == null || id != lastTargetId) {
                replayShowAnimation();
                resetTracking(target);
                invalidate();
                lastTargetId = id;
            }
            lastTarget = target;
            startAnimation();
            holdout.reset();
        } else if (isChat(mc.currentScreen)) {
            if (mc.player != null) {
                int id = mc.player.getId();
                if (lastTarget == null || id != lastTargetId) {
                    replayShowAnimation();
                    resetTracking(mc.player);
                    invalidate();
                    lastTargetId = id;
                }
                lastTarget = mc.player;
                updateVisibility(true);
                holdout.reset();
            }
        } else if (holdout.finished(650)) {
            stopAnimation();
            if (scaleAnimation.isFinished(Direction.BACKWARDS)) {
                lastTargetId = -1;
                lastTarget = null;
                invalidate();
            }
        }
    }

    private void resetTracking(LivingEntity entity) {
        visualHealth = axelotol.util.math.HealthResolver.getHealth(entity);
        ghostHealth = visualHealth;
    }

    private Hud hud() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = hud();
        if (hud == null) return List.of();
        return List.of(
                new HudSetting("Показывать при наводке", () -> hud.thShowOnHover.isValue(),
                        hud.thShowOnHover::setValue),
                new HudSetting("Привязка к цели в мире", () -> hud.th3dMode.isValue(),
                        hud.th3dMode::setValue)
        );
    }

    private void invalidate() {
        cachedSkin = null;
        cachedSkinTargetId = -1;
        cachedSkinName = null;
        cachedName = null;
        cachedNameTargetId = -1;
    }

    @Override
    public void render(DrawContext context, float tickDelta) {
        Hud hud = hud();
        if (hud != null && hud.th3dMode.isValue() && !isChatEditMode()) {
            if (!shouldShow() || lastTarget == null) return;

            Vec3d targetPos = lastTarget.getLerpedPos(tickDelta).add(0.0, lastTarget.getHeight() * 0.5, 0.0);
            if (!Projection.isInFrontOfCamera(targetPos)) return;
            Vec3d screen = Projection.worldSpaceToScreenSpace(targetPos);
            if (screen.z <= 0.0 || screen.z >= 1.0) return;

            this.lastTickDelta = tickDelta;
            scaleAnimation.update();

            float anim = Math.clamp(scaleAnimation.getOutput().floatValue(), 0f, 1f);
            if (anim <= 0f) return;
            int alpha = (int) (anim * 255);
            if (alpha <= 0) return;

            float screenX = Math.round((float) screen.x - WIDTH / 2f);
            float screenY = Math.round((float) screen.y - HEIGHT / 2f);

            Vec3d camPos = mc.gameRenderer.getCamera().getCameraPos();
            double dist = camPos.distanceTo(targetPos);
            float distScale = (float) Math.clamp(1.0 - (dist - 3.0) * 0.022, 0.45, 0.92);
            float totalScale = (0.9f + 0.1f * anim) * 0.85f * distScale;

            context.getMatrices().pushMatrix();
            float cx = screenX + WIDTH / 2f;
            float cy = screenY + HEIGHT / 2f;
            context.getMatrices().translate(cx, cy + (1f - anim) * 4f);
            context.getMatrices().scale(totalScale, totalScale);
            context.getMatrices().translate(-cx, -cy);
            Render2D.pushTransform(0f, (1f - anim) * 4f, cx, cy, totalScale);

            draw(context, alpha, screenX, screenY);

            Render2D.popTransform();
            Render2D.flushBatches();
            context.getMatrices().popMatrix();
            return;
        }

        super.render(context, tickDelta);
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        draw(context, alpha, Math.round(getX()), Math.round(getY()));
    }

    private void draw(DrawContext context, int alpha, float x, float y) {
        if (alpha <= 0 || lastTarget == null) return;
        long now = System.currentTimeMillis();
        float delta = Math.min(0.1f, (now - lastUpdate) / 1000f);
        lastUpdate = now;
        size(WIDTH, HEIGHT);
        float maxHp = Math.max(1f, lastTarget.getMaxHealth());
        float health = axelotol.util.math.HealthResolver.getHealth(lastTarget);
        float absorption = lastTarget.getAbsorptionAmount();
        int tone = UiTheme.gauge(Ease.clamp01(health / maxHp), alpha);
        HudKit.plate(x, y, WIDTH, HEIGHT, alpha);
        drawHead(x + PAD, y + (HEIGHT - HEAD) * 0.5f, alpha);
        float contentX = x + PAD + HEAD + PAD;
        float right = x + WIDTH - PAD;
        float nameY = y + PAD - 1f;
        int healthKey = Math.round(health * 10f);
        if (healthKey != hpKey) {
            hpKey = healthKey;
            hpText = compact(health);
            hpTextW = HudKit.w(hpText, HudKit.TEXT);
        }
        float absorptionWidth = 0f;
        if (absorption > 0.05f) {
            int key = Math.round(absorption * 10f);
            if (key != absorbKey) {
                absorbKey = key;
                absorbText = "+" + compact(absorption);
            }
            absorptionWidth = HudKit.w(absorbText, HudKit.LABEL) + HudKit.GAP_SM;
            HudKit.rightRow(absorbText, right, nameY, NAME_H, HudKit.LABEL, UiTheme.warn(alpha));
        }
        HudKit.rightRow(hpText, right - absorptionWidth, nameY, NAME_H, HudKit.TEXT, tone);
        drawName(contentX, nameY, right - contentX - hpTextW - absorptionWidth - HudKit.GAP, alpha);
        updateSmooth(health, delta);
        HudKit.ghostMeter(contentX, y + 16f, right - contentX, BAR_H,
                Ease.clamp01(visualHealth / maxHp), Ease.clamp01(ghostHealth / maxHp), tone, alpha);
        float gearY = y + HEIGHT - PAD - GEAR_H;
        float gearRight = right;
        String distance = distance();
        if (distance != null) {
            HudKit.rightRow(distance, right, gearY, GEAR_H, HudKit.LABEL, UiTheme.textFaint(alpha));
            gearRight -= distWidth + HudKit.GAP;
        }
        drawGear(context, contentX, gearY, gearRight, alpha);
    }

    private void drawGear(DrawContext context, float x, float y, float right, int alpha) {
        float cursor = x;
        float scale = ITEM / 16f;
        for (EquipmentSlot slot : GEAR) {
            if (cursor + ITEM > right) return;
            ItemStack stack = lastTarget.getEquippedStack(slot);
            if (stack.isEmpty()) continue;
            ItemRender.drawItemWithContext(context, stack, cursor, y + (GEAR_H - ITEM) * 0.5f, scale, alpha / 255f);
            cursor += ITEM + 1.5f;
        }
    }

    private void updateSmooth(float hp, float dt) {
        if (Float.isNaN(visualHealth) || visualHealth <= 0f) visualHealth = hp;
        else visualHealth = Ease.damp(visualHealth, hp, dt, 14f);

        if (Float.isNaN(ghostHealth) || ghostHealth < visualHealth) ghostHealth = visualHealth;
        else ghostHealth = Ease.damp(ghostHealth, visualHealth, dt, 2.4f);
    }

    private void drawHead(float x, float y, int alpha) {
        Identifier skin = skin();
        if (skin == null) return;

        int tint = UiTheme.sheen(alpha);
        if (lastTarget.hurtTime > 0) {
            int g = (int) (255 - lastTarget.hurtTime * 25.5f);
            tint = UiTheme.alpha(0xFF000000 | (255 << 16) | (g << 8) | g, alpha);
        }
        Render2D.texture(skin, x, y, HEAD, HEAD, 8f / 64f, 8f / 64f, 16f / 64f, 16f / 64f,
                tint, 1f, HudKit.R);
        Render2D.texture(skin, x, y, HEAD, HEAD, 40f / 64f, 8f / 64f, 48f / 64f, 16f / 64f,
                tint, 1f, HudKit.R);
    }

    private Identifier skin() {
        int id = lastTarget.getId();
        if (id == cachedSkinTargetId && cachedSkin != null) return cachedSkin;
        cachedSkinTargetId = id;
        cachedSkin = resolveSkin();
        return cachedSkin;
    }

    private Identifier resolveSkin() {
        if (lastTarget instanceof PlayerEntity player) {
            var profile = player.getGameProfile();
            if (profile != null) {
                String name = profile.name();
                if (name != null && name.equals(cachedSkinName) && cachedSkin != null) return cachedSkin;
                if (mc.player != null && mc.player.networkHandler != null && name != null) {
                    for (var entry : mc.player.networkHandler.getPlayerList()) {
                        if (entry.getProfile() != null && name.equals(entry.getProfile().name())) {
                            var textures = entry.getSkinTextures();
                            if (textures != null && textures.body() != null
                                    && textures.body().texturePath() != null) {
                                cachedSkinName = name;
                                return textures.body().texturePath();
                            }
                        }
                    }
                }
                cachedSkinName = name;
                return DefaultSkinHelper.getSkinTextures(player.getUuid()).body().texturePath();
            }
        }
        cachedSkinName = null;
        return STEVE;
    }

    private void drawName(float x, float y, float available, int alpha) {
        if (available <= 0f) return;
        String name = name();
        float full = cachedNameWidth;
        int color = UiTheme.text(alpha);

        if (full <= available) {
            lastScrollName = name;
            nameScroll = 0f;
            HudKit.valueRow(name, x, y, NAME_H, HudKit.TEXT, color);
            return;
        }

        if (!name.equals(lastScrollName)) {
            lastScrollName = name;
            nameScroll = 0f;
            scrollForward = true;
            lastScrollTime = 0L;
            scrollPauseUntil = System.currentTimeMillis() + 1400;
        }
        if (!Ui.motion()) {
            HudKit.valueRow(HudKit.clip(name, available, HudKit.TEXT), x, y, NAME_H, HudKit.TEXT, color);
            return;
        }
        advanceScroll(full, available);
        HudKit.clipStart(x, y - 1f, available, NAME_H + 2f);
        HudKit.valueRow(name, x - nameScroll, y, NAME_H, HudKit.TEXT, color);
        HudKit.clipEnd();
    }

    private void advanceScroll(float full, float available) {
        long now = System.currentTimeMillis();
        if (now < scrollPauseUntil) return;
        if (lastScrollTime == 0L) {
            lastScrollTime = now;
            scrollPauseUntil = now + 1400;
            return;
        }

        float limit = full - available;
        float dt = (now - lastScrollTime) / 1000f;
        lastScrollTime = now;

        if (scrollForward) {
            nameScroll += 16f * dt;
            if (nameScroll >= limit) {
                nameScroll = limit;
                scrollForward = false;
                scrollPauseUntil = now + 1100;
            }
        } else {
            nameScroll -= 16f * dt;
            if (nameScroll <= 0f) {
                nameScroll = 0f;
                scrollForward = true;
                scrollPauseUntil = now + 1400;
            }
        }
    }

    private int lastDist = -1;
    private String distStr = null;
    private float distWidth;

    private String distance() {
        if (mc.player == null || lastTarget == null || lastTarget == mc.player) return null;
        float distance = mc.player.distanceTo(lastTarget);
        if (!Float.isFinite(distance)) return null;
        int scaled = Math.round(distance * 10f);
        if (scaled != lastDist || distStr == null) {
            lastDist = scaled;
            distStr = (scaled / 10) + "." + Math.abs(scaled % 10) + "m";
            distWidth = HudKit.mw(distStr, HudKit.LABEL);
        }
        return distStr;
    }

    private String name() {
        int id = lastTarget.getId();
        if (id == cachedNameTargetId && cachedName != null) return cachedName;
        cachedNameTargetId = id;
        cachedName = NameProtect.replace(resolveName(lastTarget));
        cachedNameWidth = HudKit.mw(cachedName, HudKit.TEXT);
        return cachedName;
    }

    private static String compact(float value) {
        if (value >= 1000f) {
            int scaled = Math.round(value / 100f);
            int whole = scaled / 10;
            int tenth = scaled % 10;
            return tenth == 0 ? whole + "k" : whole + "." + tenth + "k";
        }
        if (value >= 100f) return String.valueOf(Math.round(value));
        int scaled = Math.round(value * 10f);
        return (scaled / 10) + "." + Math.abs(scaled % 10);
    }

    private String resolveName(LivingEntity entity) {
        if (entity == null) return "?";
        if (entity == mc.player) {
            var session = mc.getSession();
            if (session != null && session.getUsername() != null) return session.getUsername();
            return mc.player.getName().getString();
        }

        String name = "";
        if (entity instanceof PlayerEntity player) {
            var profile = player.getGameProfile();
            if (profile != null && profile.name() != null) name = profile.name();
        }
        if (name.isEmpty() || numeric(name)) {
            var entityName = entity.getName();
            if (entityName != null) name = strip(entityName.getString());
        }
        if (name.isEmpty() || numeric(name)) {
            var displayName = entity.getDisplayName();
            if (displayName != null) name = strip(displayName.getString());
        }
        if (name.isEmpty() || numeric(name)) {
            var typeName = entity.getType().getName();
            if (typeName != null) name = strip(typeName.getString());
        }
        return name.isEmpty() ? "?" : name;
    }

    private static String strip(String value) {
        if (value == null || value.isEmpty()) return "";
        int length = value.length();
        StringBuilder builder = null;
        for (int i = 0; i < length; i++) {
            char c = value.charAt(i);
            if (c == '§' && i + 1 < length) {
                if (builder == null) {
                    builder = new StringBuilder(length);
                    builder.append(value, 0, i);
                }
                i++;
            } else if (builder != null) {
                builder.append(c);
            }
        }
        return (builder != null ? builder.toString() : value).trim();
    }

    private static boolean numeric(String value) {
        if (value == null || value.isEmpty()) return true;
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) return false;
        }
        return true;
    }

    @Override
    public String getDisplayName() {
        return "Target HUD";
    }
}
