package axelotol.modules.module.script;

import axelotol.cmd.Placeholders;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.repository.staff.StaffUtils;
import axelotol.util.repository.staff.VanishDetector;

import java.util.ArrayList;
import java.util.List;

public final class ScriptAlertsApi {
    public void info(Object text) {
        NotificationCenter.get().info(str(text));
    }

    public void info(Object text, double ms) {
        NotificationCenter.get().info(str(text), Math.max(300L, (long) ms));
    }

    public void ok(Object text) {
        NotificationCenter.get().success(str(text));
    }

    public void ok(Object text, double ms) {
        NotificationCenter.get().success(str(text), Math.max(300L, (long) ms));
    }

    public void warn(Object text) {
        NotificationCenter.get().warn(str(text));
    }

    public void warn(Object text, double ms) {
        NotificationCenter.get().warn(str(text), Math.max(300L, (long) ms));
    }

    public void warnUnique(String id, Object text, double ms) {
        NotificationCenter.get().warnUnique(id == null ? "script" : id, str(text), Math.max(300L, (long) ms));
    }

    public void error(Object text) {
        NotificationCenter.get().error(str(text));
    }

    public void error(Object text, double ms) {
        NotificationCenter.get().error(str(text), Math.max(300L, (long) ms));
    }

    public void totem(String victim, int count) {
        NotificationCenter.get().totemPopped(victim == null ? "" : victim, count);
    }

    public void ownTotem(int left) {
        NotificationCenter.get().ownTotemPopped(left);
    }

    public void kill(String victim) {
        NotificationCenter.get().playerKilled(victim == null ? "" : victim);
    }

    public void clear() {
        NotificationCenter.get().clear();
    }

    public List<String> friends() {
        return FriendUtils.getFriendNames();
    }

    public boolean isFriend(String name) {
        return name != null && FriendUtils.isFriend(name);
    }

    public void addFriend(String name) {
        if (name != null && !name.isBlank()) FriendUtils.addFriendAndSave(name.trim());
    }

    public void removeFriend(String name) {
        if (name != null && !name.isBlank()) FriendUtils.removeFriendAndSave(name.trim());
    }

    public List<String> staff() {
        return StaffUtils.getStaffNames();
    }

    public boolean isStaff(String name) {
        return name != null && StaffUtils.isStaff(name);
    }

    public void addStaff(String name) {
        if (name != null && !name.isBlank()) StaffUtils.addStaffAndSave(name.trim());
    }

    public void removeStaff(String name) {
        if (name != null && !name.isBlank()) StaffUtils.removeStaffAndSave(name.trim());
    }

    public List<String> vanishedStaff() {
        return new ArrayList<>(VanishDetector.getInstance().getVanishedStaff().keySet());
    }

    public String normalizeFont(String text) {
        return VanishDetector.normalizeFont(text);
    }

    public String expand(String text) {
        return Placeholders.apply(text == null ? "" : text);
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
