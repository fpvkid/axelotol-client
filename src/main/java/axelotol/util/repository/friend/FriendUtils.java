package axelotol.util.repository.friend;

import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import axelotol.util.config.impl.friend.FriendConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Getter
@UtilityClass
public class FriendUtils {
    @Getter
    private final List<Friend> friends = new ArrayList<>();

    @Getter
    private int revision;

    public void addFriend(PlayerEntity player) {
        addFriend(player.getStringifiedName());
    }

    public void addFriend(String name) {
        if (!isFriend(name)) {
            friends.add(new Friend(name));
            revision++;
            FriendConfig.getInstance().markDirty();
        }
    }

    public void addFriendAndSave(String name) {
        addFriend(name);
        FriendConfig.getInstance().save();
    }

    public void removeFriend(PlayerEntity player) {
        removeFriend(player.getStringifiedName());
    }

    public void removeFriend(String name) {
        if (friends.removeIf(friend -> friend.getName().equalsIgnoreCase(name))) {
            revision++;
            FriendConfig.getInstance().markDirty();
        }
    }

    public void removeFriendAndSave(String name) {
        removeFriend(name);
        FriendConfig.getInstance().save();
    }

    public boolean isFriend(Entity entity) {
        if (entity instanceof PlayerEntity player) {
            return isFriend(player.getStringifiedName());
        }
        return false;
    }

    public boolean isFriend(String friend) {
        for (int i = 0; i < friends.size(); i++) {
            if (friends.get(i).getName().equalsIgnoreCase(friend)) return true;
        }
        return false;
    }

    public void clear() {
        if (!friends.isEmpty()) revision++;
        friends.clear();
    }

    public void clearAndSave() {
        clear();
        FriendConfig.getInstance().save();
    }

    public List<String> getFriendNames() {
        return friends.stream().map(Friend::getName).collect(Collectors.toList());
    }

    public int size() {
        return friends.size();
    }

    public void setFriends(List<String> names) {
        friends.clear();
        for (String name : names) {
            friends.add(new Friend(name));
        }
        revision++;
    }
}
