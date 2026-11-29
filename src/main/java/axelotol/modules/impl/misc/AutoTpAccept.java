package axelotol.modules.impl.misc;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.util.network.Network;
import axelotol.util.repository.friend.Friend;
import axelotol.util.repository.friend.FriendUtils;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "AutoTpAccept", category = ModuleCategory.MISC, description = "Автоматически принимает запросы телепортации")
public class AutoTpAccept extends ModuleStructure {
    static final Pattern COLOR_CODE = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    static final String[] TP_MARKERS = {
            "has requested to teleport",
            "has requested teleport",
            "requests to teleport",
            "wants to teleport",
            "просит телепортироваться",
            "просит к вам телепортироваться",
            "просит к тебе телепортироваться",
            "хочет телепортироваться",
            "хочет к вам телепортироваться",
            "хочет к тебе телепортироваться",
            "желает телепортироваться",
            "запрос на телепортацию",
            "запрос телепортации",
            "телепортироваться к вам",
            "телепортироваться к тебе",
            "телепортировать вас к",
            "просит тп",
            "хочет тп",
            "запрос на тп",
            "/tpaccept",
            "/tpyes",
            "[принять]"
    };
    static final String[] SENDER_MARKERS = {
            "has requested",
            "requests to",
            "wants to",
            "просит",
            "хочет",
            "желает",
            "от игрока",
            "отправил"
    };
    static final String[] IGNORE_MARKERS = {
            "вы отправили",
            "отправили запрос",
            "запрос отправлен",
            "отправлен игроку",
            "request sent",
            "вы приняли",
            "принял",
            "принята",
            "принято",
            "принят ",
            "принят.",
            "принят!",
            "отклонен",
            "отклонён",
            "отменен",
            "отменён",
            "истек",
            "истёк",
            "accepted your",
            "accepted the",
            "denied",
            "cancelled",
            "expired",
            "нет активных запросов",
            "нет запросов",
            "no pending"
    };
    boolean canAccept;
    String pendingCmd = "tpaccept";
    String recentFriend;
    long recentTpAt;
    long lastAcceptAt;
    final BooleanSetting friendSetting = new BooleanSetting("Только друзья", "Будет принимать запросы только от друзей").setValue(true);
    final BooleanSetting skipInPvp = new BooleanSetting("Не принимать в PvP", "Не принимать запросы во время PvP-режима").setValue(false);

    public AutoTpAccept() {
        super();
        settings(friendSetting, skipInPvp);
    }

    @Override
    public void deactivate() {
        resetState();
        super.deactivate();
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (e.getType() != PacketEvent.Type.RECEIVE) return;
        if (e.getPacket() instanceof GameMessageS2CPacket m && !m.overlay()) {
            Text content = m.content();
            mc.execute(() -> handleChat(content));
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.player.networkHandler == null || !canAccept) return;
        if (skipInPvp.isValue() && Network.isPvp()) return;
        String cmd = pendingCmd != null && !pendingCmd.isBlank() ? pendingCmd : "tpaccept";
        if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();
        mc.player.networkHandler.sendChatCommand(cmd);
        canAccept = false;
        pendingCmd = "tpaccept";
        recentFriend = null;
        lastAcceptAt = System.currentTimeMillis();
    }

    private void handleChat(Text content) {
        if (mc.player == null || content == null) return;
        String low = clean(content.getString());
        if (low.isEmpty() || isIgnored(low)) {
            if (isTerminalStatus(low)) recentFriend = null;
            return;
        }
        long now = System.currentTimeMillis();
        String clickCmd = extractClickCmd(content);
        boolean tpLine = isTeleportMessage(low) || clickCmd != null;
        boolean headerRecent = now - recentTpAt <= 1500L;
        String friend = findFriend(low);
        if (friend == null && clickCmd != null) friend = findFriend(clean(clickCmd));
        if (friend != null && (tpLine || headerRecent)) {
            recentFriend = friend;
            recentTpAt = now;
        }
        if (tpLine) {
            recentTpAt = now;
            boolean senderLine = hasAny(low, SENDER_MARKERS);
            if (senderLine && friend == null) {
                if (friendSetting.isValue()) recentFriend = null;
            }
            if (!senderLine && !canAccept && now - lastAcceptAt <= 1000L && friend == null) return;
            boolean friendOk = !friendSetting.isValue() || friend != null || (recentFriend != null && headerRecent);
            if (friendOk) {
                if (clickCmd != null && !clickCmd.isBlank()) pendingCmd = clickCmd;
                else if (!canAccept) pendingCmd = "tpaccept";
                canAccept = true;
            }
        } else if (friend != null && headerRecent && !canAccept && now - lastAcceptAt > 1000L) {
            pendingCmd = "tpaccept";
            canAccept = true;
        }
    }

    private void resetState() {
        canAccept = false;
        pendingCmd = "tpaccept";
        recentFriend = null;
        recentTpAt = 0L;
    }
    private boolean isTeleportMessage(String low) {
        return hasAny(low, TP_MARKERS);
    }

    private static boolean isIgnored(String low) {
        return hasAny(low, IGNORE_MARKERS) || low.endsWith("принят");
    }

    private static boolean isTerminalStatus(String low) {
        return low.contains("принял") || low.contains("принято") || low.contains("отклон") || low.contains("отмен") || low.contains("истек") || low.contains("истёк") || low.contains("expired") || low.contains("denied");
    }

    private static boolean hasAny(String low, String[] markers) {
        for (String marker : markers) {
            if (low.contains(marker)) return true;
        }
        return false;
    }

    private static String clean(String s) {
        return s == null ? "" : COLOR_CODE.matcher(s).replaceAll("").toLowerCase(Locale.ROOT).trim();
    }

    private static String findFriend(String lowMsg) {
        if (lowMsg.isEmpty()) return null;
        String self = mc.player != null && mc.player.getGameProfile() != null ? mc.player.getGameProfile().name() : null;
        for (Friend friend : FriendUtils.getFriends()) {
            if (isFriendMatch(lowMsg, self, friend.getName())) return friend.getName();
        }
        return null;
    }

    private static boolean isFriendMatch(String lowMsg, String self, String name) {
        return name != null && !name.isBlank() && (self == null || !name.equalsIgnoreCase(self)) && matchesNick(lowMsg, name);
    }

    private static boolean matchesNick(String lowMsg, String name) {
        String needle = clean(name);
        if (needle.isEmpty()) return false;
        boolean asciiNick = true;
        for (int i = 0; i < needle.length(); i++) {
            if (!isNickChar(needle.charAt(i))) {
                asciiNick = false;
                break;
            }
        }
        if (!asciiNick) return lowMsg.contains(needle);
        int idx = 0;
        while ((idx = lowMsg.indexOf(needle, idx)) >= 0) {
            boolean leftOk = idx == 0 || !isNickChar(lowMsg.charAt(idx - 1));
            int end = idx + needle.length();
            boolean rightOk = end == lowMsg.length() || !isNickChar(lowMsg.charAt(end));
            if (leftOk && rightOk) return true;
            idx++;
        }
        return false;
    }

    private static boolean isNickChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
    }

    private static String extractClickCmd(Text txt) {
        if (txt == null) return null;
        Optional<String> found = txt.visit((style, str) -> {
            ClickEvent ce = style.getClickEvent();
            if (ce instanceof ClickEvent.RunCommand rc && rc.command() != null) {
                String cmd = rc.command().trim();
                if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();
                String low = cmd.toLowerCase(Locale.ROOT);
                if (isAcceptCmd(low, "tpaccept") || isAcceptCmd(low, "tpyes") || isAcceptCmd(low, "cmi tpaccept") || isAcceptCmd(low, "etpaccept") || isAcceptCmd(low, "essentials:tpaccept")) {
                    return Optional.of(cmd);
                }
            }
            return Optional.empty();
        }, Style.EMPTY);
        return found.orElse(null);
    }

    private static boolean isAcceptCmd(String low, String prefix) {
        return low.equals(prefix) || low.startsWith(prefix + " ");
    }
}
