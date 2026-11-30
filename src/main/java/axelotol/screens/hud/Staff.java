package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.util.render.icon.Icon;
import axelotol.util.animations.Direction;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import axelotol.util.repository.staff.VanishDetector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

public class Staff extends AbstractHudElement {

    private static final Pattern NAME = Pattern.compile("^\\w{3,16}$");
    private static final Identifier STEVE = DefaultSkinHelper.getTexture();
    private static final float FACE_SZ  = 8f;
    private static final float DOT = 3f;
    private static final float ANIM_SPEED = 11f;

    private static final String[] KEYWORDS = {
            "helper", "moder", "admin", "owner", "curator", "куратор",
            "модер", "админ", "хелпер", "поддержка", "сотрудник", "стажёр",
            "стажер", "support", "staff", "разраб", "тех.админ", "техадмин",
            "гл.модер", "ст.модер", "ст.хелпер", "moderation", "модерация"
    };
    private static final int PREFIX_CACHE_LIMIT = 512;

    private static final class E {
        final String name;
        String status;
        Identifier skin;
        String cachedProtectedName;
        float cachedWidth = -1f;
        int nameEpoch = Integer.MIN_VALUE;
        int dot;

        E(String name, String status, Identifier skin) {
            this.name = name;
            this.status = status;
            this.skin = skin;
            this.dot = dotOf(status);
        }

        void status(String value) {
            if (!value.equals(status)) {
                status = value;
                dot = dotOf(value);
            }
        }

        String getProtectedName(int epoch) {
            if (nameEpoch != epoch || cachedProtectedName == null) {
                nameEpoch = epoch;
                String p = NameProtect.replace(name);
                if (!p.equals(cachedProtectedName)) {
                    cachedProtectedName = p;
                    cachedWidth = HudKit.w(p, HudKit.TEXT);
                }
            }
            return cachedProtectedName;
        }

        float getWidth(int epoch) {
            getProtectedName(epoch);
            return cachedWidth;
        }

        private static int dotOf(String status) {
            return switch (status.toLowerCase(Locale.ROOT)) {
                case "vanish" -> 0;
                case "gm3" -> 1;
                default -> 2;
            };
        }
    }

    private static final class TabName {
        String raw;
        String profile;
        String lower;
        Text display;
        String displayText = "";
    }

    private static final class TeamText {
        Text prefix;
        Text suffix;
        Text display;
        String prefixS;
        String suffixS;
        String displayS;
    }

    private final Map<String, E> data = new LinkedHashMap<>();
    private final Map<String, Float> animMap = new LinkedHashMap<>();
    private final Set<String> active = new HashSet<>();
    private final Map<String, Identifier> onlineSkinCache = new HashMap<>();
    private final List<PlayerListEntry> onlineEntries = new ArrayList<>();
    private final Map<String, PlayerListEntry> onlinePlayers = new HashMap<>();
    private final Map<String, Boolean> prefixCache = new HashMap<>();
    private final Set<PlayerListEntry> listed = Collections.newSetFromMap(new IdentityHashMap<>());
    private final IdentityHashMap<PlayerListEntry, TabName> tabNames = new IdentityHashMap<>();
    private final IdentityHashMap<Team, TeamText> teamCache = new IdentityHashMap<>();
    private final Map<String, Boolean> fakeTeams = new HashMap<>();
    private final Spring width = new Spring(86f, 16f);
    private long  lastTime = System.currentTimeMillis();
    private long pulseTime;
    private int nameEpoch;
    private int friendRevision = Integer.MIN_VALUE;
    private long lastNameCheck;

    public Staff() {
        super("Staff", Anchor.TOP_RIGHT, 8, 36, 86, (int) HudKit.HEAD, true);
        stopAnimation();
    }

    private int nameEpoch(long now) {
        int revision = axelotol.util.repository.friend.FriendUtils.getRevision();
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

    private Identifier skinOf(PlayerListEntry e) {
        try {
            SkinTextures s = e.getSkinTextures();
            if (s != null && s.body() != null && s.body().texturePath() != null) {
                return s.body().texturePath();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private Identifier resolveSkin(String profileName, PlayerListEntry e) {
        Identifier skin = onlineSkinCache.get(profileName);
        if (skin != null) return skin;
        if (e != null) {
            skin = skinOf(e);
            if (skin != null) {
                onlineSkinCache.put(profileName, skin);
                return skin;
            }
        }
        return STEVE;
    }

    private Identifier randomOnlineSkin() {
        int size = onlineEntries.size();
        if (size == 0) return STEVE;
        int start = ThreadLocalRandom.current().nextInt(size);
        for (int i = 0; i < Math.min(10, size); i++) {
            PlayerListEntry e = onlineEntries.get((start + i) % size);
            if (e.getProfile() != null && e.getProfile().name() != null) {
                Identifier skin = resolveSkin(e.getProfile().name(), e);
                if (skin != null && skin != STEVE) {
                    return skin;
                }
            }
        }
        return STEVE;
    }

    private boolean isEntryListed(PlayerListEntry entry) {
        if (entry == null) return false;
        return listed.contains(entry);
    }

    private boolean checkStaffPrefix(String text) {
        if (text == null || text.isEmpty()) return false;
        Boolean hit = prefixCache.get(text);
        if (hit != null) return hit;
        boolean value = matchStaffPrefix(text);
        if (prefixCache.size() >= PREFIX_CACHE_LIMIT) prefixCache.clear();
        prefixCache.put(text, value);
        return value;
    }

    private static boolean matchStaffPrefix(String text) {
        String norm = VanishDetector.normalizeFont(text);
        if (norm.isEmpty()) return false;
        for (String kw : KEYWORDS) {
            if (norm.contains(kw)) return true;
        }
        String compact = norm.replace(" ", "").replace("_", "").replace("-", "");
        if (compact.equals(norm)) return false;
        for (String kw : KEYWORDS) {
            if (compact.contains(kw)) return true;
        }
        return false;
    }

    @Override
    public void onPacket(axelotol.events.impl.PacketEvent e) {
        axelotol.util.repository.staff.VanishDetector.getInstance().onPacket(e);
    }

    private TabName tabName(PlayerListEntry entry) {
        String raw = entry.getProfile().name();
        TabName tab = tabNames.get(entry);
        if (tab == null || !raw.equals(tab.raw)) {
            if (tab == null) {
                if (tabNames.size() > 1024) tabNames.clear();
                tab = new TabName();
                tabNames.put(entry, tab);
            }
            tab.raw = raw;
            tab.profile = VanishDetector.formatName(raw);
            tab.lower = tab.profile.toLowerCase(Locale.ROOT);
        }
        Text display = entry.getDisplayName();
        if (display == null) {
            tab.display = null;
            tab.displayText = "";
        } else if (display != tab.display) {
            tab.display = display;
            tab.displayText = display.getString();
        }
        return tab;
    }

    private TeamText teamLine(Team team) {
        Text prefix = team.getPrefix();
        Text suffix = team.getSuffix();
        Text display = team.getDisplayName();
        TeamText line = teamCache.get(team);
        if (line != null && line.prefix == prefix && line.suffix == suffix && line.display == display) return line;
        if (line == null) {
            if (teamCache.size() > 512) teamCache.clear();
            line = new TeamText();
            teamCache.put(team, line);
        }
        line.prefix = prefix;
        line.suffix = suffix;
        line.display = display;
        line.prefixS = prefix.getString();
        line.suffixS = suffix.getString();
        line.displayS = display.getString();
        return line;
    }

    private boolean fakeTeam(String teamName) {
        if (teamName == null) return false;
        Boolean hit = fakeTeams.get(teamName);
        if (hit != null) return hit;
        boolean value = teamName.startsWith("CIT-") || teamName.startsWith("o_st_") || teamName.startsWith("o_st")
                || teamName.toLowerCase(Locale.ROOT).contains("fake");
        if (fakeTeams.size() > 1024) fakeTeams.clear();
        fakeTeams.put(teamName, value);
        return value;
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null || mc.player.networkHandler == null) {
            data.clear();
            active.clear();
            onlineSkinCache.clear();
            tabNames.clear();
            teamCache.clear();
            stopAnimation();
            return;
        }

        String myName = mc.player.getName().getString();
        active.clear();

        onlineEntries.clear();
        onlineEntries.addAll(mc.player.networkHandler.getPlayerList());

        listed.clear();
        listed.addAll(mc.player.networkHandler.getListedPlayerListEntries());

        onlinePlayers.clear();
        for (int i = 0, n = onlineEntries.size(); i < n; i++) {
            PlayerListEntry p = onlineEntries.get(i);
            if (p.getProfile() == null || p.getProfile().name() == null) continue;
            TabName tab = tabName(p);
            if (tab.profile.isEmpty()) continue;
            onlinePlayers.put(tab.lower, p);
            if (tab.profile.equalsIgnoreCase(myName)) continue;
            if (axelotol.util.repository.friend.FriendUtils.isFriend(tab.profile)) continue;
            boolean isUnlisted = !isEntryListed(p);
            boolean isSpectator = p.getGameMode() == net.minecraft.world.GameMode.SPECTATOR;
            boolean isStaffTab = checkStaffPrefix(tab.displayText) || axelotol.util.repository.staff.StaffUtils.isStaff(tab.profile);
            if (isUnlisted || isSpectator || isStaffTab) {
                active.add(tab.lower);
                animMap.putIfAbsent(tab.lower, 0f);
                Identifier sk = resolveSkin(tab.profile, p);
                String status = isUnlisted ? "vanish" : (isSpectator ? "gm3" : "active");
                E entry = data.get(tab.lower);
                if (entry == null) data.put(tab.lower, new E(tab.profile, status, sk));
                else {
                    entry.status(status);
                    entry.skin = sk;
                }
            }
        }

        VanishDetector vanishDetector = VanishDetector.getInstance();

        Scoreboard sb = mc.world.getScoreboard();
        for (Team t : sb.getTeams()) {
            if (fakeTeam(t.getName())) continue;
            TeamText line = teamLine(t);
            String prefix = line.prefixS;
            String suffix = line.suffixS;
            String teamDisplayName = line.displayS;

            for (String memberName : t.getPlayerList()) {
                if (memberName == null || memberName.isEmpty()) continue;
                String cleanName = VanishDetector.formatName(memberName);
                if (cleanName.isEmpty()) continue;
                if (!NAME.matcher(cleanName).matches()) continue;
                if (cleanName.equalsIgnoreCase(myName)) continue;
                if (axelotol.util.repository.friend.FriendUtils.isFriend(cleanName)) continue;

                boolean isManualStaff = axelotol.util.repository.staff.StaffUtils.isStaff(cleanName);
                boolean isKeywordStaff = checkStaffPrefix(prefix) || checkStaffPrefix(suffix) || checkStaffPrefix(teamDisplayName);

                if (isManualStaff || isKeywordStaff) {
                    String lowerName = cleanName.toLowerCase(Locale.ROOT);
                    active.add(lowerName);
                    animMap.putIfAbsent(lowerName, 0f);

                    PlayerListEntry tab = onlinePlayers.get(lowerName);
                    String status = "vanish";
                    if (tab != null) {
                        status = !isEntryListed(tab) ? "vanish" : (tab.getGameMode() == net.minecraft.world.GameMode.SPECTATOR ? "gm3" : "active");
                    }

                    Identifier skin = resolveSkin(cleanName, tab);
                    String actualName = tab != null ? tab.getProfile().name() : cleanName;
                    E entry = data.get(lowerName);
                    if (entry == null) {
                        data.put(lowerName, new E(actualName, status, skin));
                    } else {
                        entry.status(status);
                        entry.skin = skin;
                    }
                }
            }
        }

        for (Map.Entry<String, Set<String>> teamEntry : vanishDetector.getTeams().entrySet()) {
            String teamName = teamEntry.getKey();
            if (fakeTeam(teamName)) continue;

            for (String memberName : teamEntry.getValue()) {
                if (memberName == null || memberName.isEmpty()) continue;
                String cleanName = VanishDetector.formatName(memberName);
                if (cleanName.isEmpty()) continue;
                if (!NAME.matcher(cleanName).matches()) continue;
                if (cleanName.equalsIgnoreCase(myName)) continue;
                if (axelotol.util.repository.friend.FriendUtils.isFriend(cleanName)) continue;

                String lowerName = cleanName.toLowerCase(Locale.ROOT);
                if (active.contains(lowerName)) continue;

                boolean isManualStaff = axelotol.util.repository.staff.StaffUtils.isStaff(cleanName);
                boolean isKeywordStaff = checkStaffPrefix(teamName);

                if (isManualStaff || isKeywordStaff) {
                    active.add(lowerName);
                    animMap.putIfAbsent(lowerName, 0f);

                    PlayerListEntry tab = onlinePlayers.get(lowerName);
                    String status = "vanish";
                    if (tab != null) {
                        status = !isEntryListed(tab) ? "vanish" : (tab.getGameMode() == net.minecraft.world.GameMode.SPECTATOR ? "gm3" : "active");
                    }

                    Identifier skin = resolveSkin(cleanName, tab);
                    E entry = data.get(lowerName);
                    if (entry == null) {
                        data.put(lowerName, new E(cleanName, status, skin));
                    } else {
                        entry.status(status);
                        entry.skin = skin;
                    }
                }
            }
        }

        List<axelotol.util.repository.staff.Staff> manual =
                axelotol.util.repository.staff.StaffUtils.getStaffList();
        for (int i = 0, n = manual.size(); i < n; i++) {
            String cleanStaff = VanishDetector.formatName(manual.get(i).getName());
            if (cleanStaff.isEmpty()) continue;
            if (cleanStaff.equalsIgnoreCase(myName)) continue;
            if (axelotol.util.repository.friend.FriendUtils.isFriend(cleanStaff)) continue;

            String lowerName = cleanStaff.toLowerCase(Locale.ROOT);
            if (active.contains(lowerName)) continue;

            PlayerListEntry tab = onlinePlayers.get(lowerName);
            active.add(lowerName);
            animMap.putIfAbsent(lowerName, 0f);

            String status = "vanish";
            if (tab != null) {
                status = !isEntryListed(tab) ? "vanish" : (tab.getGameMode() == net.minecraft.world.GameMode.SPECTATOR ? "gm3" : "active");
            }

            Identifier skin = resolveSkin(cleanStaff, tab);
            E entry = data.get(lowerName);
            if (entry == null) {
                data.put(lowerName, new E(cleanStaff, status, skin));
            } else {
                entry.status(status);
                entry.skin = skin;
            }
        }

        for (Map.Entry<String, Long> vanishedEntry : vanishDetector.getVanishedStaff().entrySet()) {
            String cleanStaff = vanishedEntry.getKey();
            if (cleanStaff == null || cleanStaff.isEmpty()) continue;
            if (cleanStaff.equalsIgnoreCase(myName)) continue;
            if (axelotol.util.repository.friend.FriendUtils.isFriend(cleanStaff)) continue;

            String lowerName = cleanStaff.toLowerCase(Locale.ROOT);
            if (active.contains(lowerName)) continue;

            PlayerListEntry tab = onlinePlayers.get(lowerName);
            String status = "vanish";
            if (tab != null && isEntryListed(tab)) {
                status = tab.getGameMode() == net.minecraft.world.GameMode.SPECTATOR ? "gm3" : "active";
            }

            active.add(lowerName);
            animMap.putIfAbsent(lowerName, 0f);

            Identifier skin = resolveSkin(cleanStaff, tab);
            E entry = data.get(lowerName);
            if (entry == null) {
                data.put(lowerName, new E(cleanStaff, status, skin));
            } else {
                entry.status(status);
                entry.skin = skin;
            }
        }

        boolean show = !active.isEmpty() || !animMap.isEmpty() || isChat(mc.currentScreen);
        if (show) updateVisibility(true);
        else updateVisibility(false);
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        if (alpha <= 0) return;

        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastTime) / 1000f);
        lastTime = now;
        pulseTime = now;

        for (var it = animMap.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Float> e = it.next();
            float t = active.contains(e.getKey()) ? 1f : 0f;
            float v = e.getValue() + (t - e.getValue()) * Math.min(1f, dt * ANIM_SPEED);
            if (Math.abs(v - t) < 0.01f) v = t;
            if (v <= 0.01f && t == 0f) {
                it.remove();
                data.remove(e.getKey());
            } else {
                e.setValue(v);
            }
        }

        boolean haveData = !animMap.isEmpty();

        int epoch = nameEpoch(now);
        float maxRow = 0f;
        float rowsExtent = 0f;
        for (Map.Entry<String, Float> e : animMap.entrySet()) {
            rowsExtent += e.getValue();
            if (e.getValue() <= 0) continue;
            E info = data.get(e.getKey());
            if (info == null) continue;
            maxRow = Math.max(maxRow, info.getWidth(epoch) + FACE_SZ + HudKit.PAD * 2f + HudKit.GAP * 2f + DOT);
        }

        width.set(Math.max(Math.max(86f, HudKit.headWidth(Icon.SHIELD, "Staff", null)), maxRow));
        width.update(dt);

        float bodyH = haveData ? rowsExtent * HudKit.ROW_SM : 0f;
        float totalH = HudKit.listHeight(bodyH);

        float w = width.get();
        setWidth((int) Math.ceil(w));
        setHeight((int) Math.ceil(totalH));

        float x = getX();
        float y = getY();
        HudKit.Panel panel = HudKit.beginPanel(x, y, w, bodyH, Icon.SHIELD, "Staff", null, alpha);
        if (!panel.hasBody()) return;

        float rowY = panel.rowY;
        float screenH = Render2D.getFixedScaledHeight();
        float pulse = (float) ((Math.sin(pulseTime * 0.005) + 1.0) * 0.5);
        for (Map.Entry<String, Float> e : animMap.entrySet()) {
            float fade = e.getValue();
            if (fade <= 0) continue;
            E info = data.get(e.getKey());
            if (info != null && rowY + HudKit.ROW_SM >= -10 && rowY <= screenH + 10) {
                drawRow(rowY, w, info.skin != null ? info.skin : STEVE, info,
                        HudKit.rowAlpha(alpha, fade), epoch, pulse);
            }
            rowY += HudKit.rowStep(fade);
        }
        panel.end();
    }

    private void drawRow(float y, float w, Identifier skin, E info, int alpha, int epoch, float pulse) {
        float x = getX();
        float faceX = x + HudKit.PAD;
        float faceY = y + (HudKit.ROW_SM - FACE_SZ) * 0.5f;
        int tint = UiTheme.sheen(alpha);
        Render2D.texture(skin, faceX, faceY, FACE_SZ, FACE_SZ, 8f / 64f, 8f / 64f, 16f / 64f, 16f / 64f,
                tint, 1f, HudKit.R_SM);
        float hatSize = FACE_SZ * 1.14f;
        float hatOffset = (hatSize - FACE_SZ) * 0.5f;
        Render2D.texture(skin, faceX - hatOffset, faceY - hatOffset, hatSize, hatSize,
                40f / 64f, 8f / 64f, 48f / 64f, 16f / 64f, tint, 1f, HudKit.R_SM);

        int dotColor = switch (info.dot) {
            case 0 -> UiTheme.bad(255);
            case 1 -> UiTheme.warn(255);
            default -> UiTheme.good(255);
        };

        float dotX = x + w - DOT - HudKit.PAD;
        float dotY = y + (HudKit.ROW_SM - DOT) * 0.5f;
        float nameX = faceX + FACE_SZ + HudKit.GAP;
        Ui.textClipRow(info.getProtectedName(epoch), nameX, y, HudKit.ROW_SM,
                dotX - HudKit.GAP - nameX, HudKit.TEXT, UiTheme.text(alpha));

        Ui.statusDot(dotX + DOT * 0.5f, dotY + DOT * 0.5f, DOT, dotColor, alpha, info.dot == 2 ? 0f : pulse);
    }

    @Override
    public String getDisplayName() {
        return "Staff online";
    }
}
