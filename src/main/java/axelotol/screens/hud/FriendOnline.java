package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.icon.Icon;
import axelotol.util.animations.Direction;
import axelotol.util.repository.friend.Friend;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class FriendOnline extends AbstractHudElement {

    private static final Identifier STEVE = DefaultSkinHelper.getTexture();
    private static final float FACE = 7.4f;
    private static final float MIN_WIDTH = 84f;
    private final IdentityHashMap<PlayerListEntry, String> tabKeys = new IdentityHashMap<>();
    private final Map<Integer, String> nearKeys = new HashMap<>();

    private static final class Entry {
        final String name;
        Identifier skin;
        String distanceText;
        String display;
        int nameRevision = Integer.MIN_VALUE;
        int distance = Integer.MIN_VALUE;

        Entry(String name, Identifier skin) {
            this.name = name;
            this.skin = skin;
        }

        void distance(Float value) {
            if (value == null) {
                distanceText = null;
                distance = Integer.MIN_VALUE;
                return;
            }
            int rounded = Math.round(value);
            if (rounded != distance || distanceText == null) {
                distance = rounded;
                distanceText = rounded + "m";
            }
        }

        String display(int revision) {
            if (display == null || nameRevision != revision) {
                nameRevision = revision;
                display = NameProtect.replace(name);
            }
            return display;
        }
    }

    private final Map<String, Entry> data = new LinkedHashMap<>();
    private final Map<String, Float> animMap = new LinkedHashMap<>();
    private final Set<String> active = new HashSet<>();
    private final Map<String, Float> distances = new HashMap<>();
    private final Map<String, PlayerListEntry> tabEntries = new HashMap<>();
    private final List<String> removals = new ArrayList<>();
    private final Spring width = new Spring(MIN_WIDTH, 16f);

    private float maxDistanceW;
    private long lastTime = System.currentTimeMillis();

    private Hud cachedHud;
    private long lastHudCheck;
    private int nameEpoch;
    private int friendRevision = Integer.MIN_VALUE;
    private long lastNameCheck;

    public FriendOnline() {
        super("FriendOnline", Anchor.TOP_LEFT, 16, 132, (int) MIN_WIDTH, (int) HudKit.HEAD, true);
        stopAnimation();
    }

    private Hud hud() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000L) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    private int nameEpoch(long now) {
        int revision = FriendUtils.getRevision();
        if (revision != friendRevision || now - lastNameCheck > 1000L) {
            friendRevision = revision;
            lastNameCheck = now;
            nameEpoch++;
        }
        return nameEpoch;
    }

    @Override
    protected boolean shouldShow() {
        if (isChatEditMode()) return true;
        return !scaleAnimation.isFinished(Direction.BACKWARDS);
    }

    @Override
    public boolean visible() {
        return shouldShow();
    }

    private boolean showDistance() {
        Hud hud = hud();
        return hud == null || hud.friendDistance.isValue();
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = hud();
        if (hud == null) return List.of();
        return List.of(new HudSetting("Дистанция", () -> hud.friendDistance.isValue(),
                hud.friendDistance::setValue));
    }

    private Identifier skinOf(PlayerListEntry entry) {
        try {
            SkinTextures textures = entry.getSkinTextures();
            if (textures != null && textures.body() != null && textures.body().texturePath() != null) {
                return textures.body().texturePath();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String tabKey(PlayerListEntry entry) {
        String hit = tabKeys.get(entry);
        if (hit != null) return hit;
        hit = entry.getProfile().name().toLowerCase(Locale.ROOT);
        if (tabKeys.size() > 1024) tabKeys.clear();
        tabKeys.put(entry, hit);
        return hit;
    }

    private String nearKey(PlayerEntity player) {
        int id = player.getId();
        if ((player.age & 15) != 0) {
            String hit = nearKeys.get(id);
            if (hit != null) return hit;
        }
        String lower = player.getName().getString().toLowerCase(Locale.ROOT);
        if (nearKeys.size() > 256) nearKeys.clear();
        nearKeys.put(id, lower);
        return lower;
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null || mc.player.networkHandler == null) {
            data.clear();
            active.clear();
            tabEntries.clear();
            distances.clear();
            tabKeys.clear();
            nearKeys.clear();
            stopAnimation();
            return;
        }

        active.clear();
        tabEntries.clear();
        distances.clear();

        boolean distance = showDistance();

        for (PlayerListEntry entry : mc.player.networkHandler.getPlayerList()) {
            if (entry.getProfile() == null || entry.getProfile().name() == null) continue;
            tabEntries.put(tabKey(entry), entry);
        }

        if (distance) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player) continue;
                distances.put(nearKey(player), mc.player.distanceTo(player));
            }
        }

        String self = mc.player.getName().getString();

        for (Friend friend : FriendUtils.getFriends()) {
            String name = friend.getName();
            if (name == null || name.isBlank() || name.equalsIgnoreCase(self)) continue;

            String key = name.toLowerCase(Locale.ROOT);
            PlayerListEntry tab = tabEntries.get(key);
            if (tab == null) continue;

            active.add(key);
            Identifier skin = skinOf(tab);
            Entry entry = data.get(key);
            if (entry == null) {
                entry = new Entry(tab.getProfile().name(), skin);
                data.put(key, entry);
            } else if (skin != null) {
                entry.skin = skin;
            }

            entry.distance(distance ? distances.get(key) : null);
            animMap.putIfAbsent(key, 0f);
        }

        updateVisibility(!active.isEmpty() || !animMap.isEmpty() || isChat(mc.currentScreen));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;

        removals.clear();
        for (Map.Entry<String, Float> item : animMap.entrySet()) {
            float target = active.contains(item.getKey()) ? 1f : 0f;
            float value = Ease.damp(item.getValue(), target, dt, 13f);
            if (value <= 0.01f && target == 0f) removals.add(item.getKey());
            else item.setValue(value);
        }
        for (String key : removals) {
            animMap.remove(key);
            data.remove(key);
        }

        maxDistanceW = 0f;
        float maxName = 0f;
        float extent = 0f;
        int epoch = nameEpoch(now);
        for (Map.Entry<String, Float> item : animMap.entrySet()) {
            extent += item.getValue();
            if (item.getValue() <= 0f) continue;
            Entry entry = data.get(item.getKey());
            if (entry == null) continue;
            maxName = Math.max(maxName, HudKit.w(entry.display(epoch), HudKit.TEXT));
            if (entry.distanceText != null) {
                maxDistanceW = Math.max(maxDistanceW, Ui.titleWidth(entry.distanceText, HudKit.LABEL));
            }
        }

        float target = Math.max(HudKit.headWidth(Icon.GROUPS, "Friends", null),
                HudKit.PAD * 2f + FACE + HudKit.GAP + maxName + HudKit.GAP * 2f + maxDistanceW);
        width.set(Math.max(MIN_WIDTH, target)).update(dt);

        float w = width.get();
        float bodyH = extent * HudKit.ROW_SM;
        float totalH = HudKit.listHeight(bodyH);

        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(totalH));

        float x = getX();
        float y = getY();

        HudKit.Panel panel = HudKit.beginPanel(x, y, w, bodyH, Icon.GROUPS, "Friends", null, alpha);
        if (!panel.hasBody()) return;

        float rowY = panel.rowY;
        for (Map.Entry<String, Float> item : animMap.entrySet()) {
            float fade = item.getValue();
            if (fade <= 0f) continue;
            Entry entry = data.get(item.getKey());
            if (entry == null) continue;
            row(x, rowY, w, entry, HudKit.rowAlpha(alpha, fade), epoch);
            rowY += HudKit.rowStep(fade);
        }
        panel.end();
    }

    private void row(float x, float y, float w, Entry entry, int alpha, int epoch) {
        float faceX = x + HudKit.PAD;
        Ui.head(entry.skin != null ? entry.skin : STEVE, faceX,
                y + (HudKit.ROW_SM - FACE) * 0.5f, FACE, HudKit.R_SM, alpha);

        float nameX = faceX + FACE + HudKit.GAP;
        float reserved = entry.distanceText != null ? maxDistanceW + HudKit.GAP : 0f;
        Ui.textClipRow(entry.display(epoch), nameX, y, HudKit.ROW_SM,
                x + w - HudKit.PAD - reserved - nameX, HudKit.TEXT, UiTheme.text(alpha));

        if (entry.distanceText != null) {
            Ui.titleRightRow(entry.distanceText, x + w - HudKit.PAD, y, HudKit.ROW_SM, HudKit.LABEL,
                    UiTheme.textFaint(alpha));
        }
    }

    @Override
    public String getDisplayName() {
        return "Friend online";
    }
}
