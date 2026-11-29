package axelotol.live;

import java.util.Objects;

public final class ChatLine {
    public final long id;
    public final int userId;
    public final String name;
    public final String role;
    public final String text;
    public final boolean system;
    public final long time;
    public final String gradient;
    public final String avatar;

    public ChatLine(int userId, String name, String role, String text, boolean system, long time) {
        this(userId, name, role, text, system, time, "", "");
    }

    public ChatLine(int userId, String name, String role, String text, boolean system, long time, String gradient) {
        this(userId, name, role, text, system, time, gradient, "");
    }

    public ChatLine(int userId, String name, String role, String text, boolean system, long time, String gradient, String avatar) {
        this(0, userId, name, role, text, system, time, gradient, avatar);
    }

    public ChatLine(long id, int userId, String name, String role, String text, boolean system, long time, String gradient, String avatar) {
        this.id = id;
        this.userId = userId;
        this.name = name == null ? "" : name;
        this.role = role == null ? "user" : role;
        this.text = text == null ? "" : text;
        this.system = system;
        this.time = time;
        this.gradient = gradient == null ? "" : gradient;
        this.avatar = avatar == null ? "" : avatar;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ChatLine l = (ChatLine) o;
        return id == l.id && userId == l.userId && system == l.system && time == l.time
                && name.equals(l.name) && role.equals(l.role) && text.equals(l.text)
                && gradient.equals(l.gradient) && avatar.equals(l.avatar);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, userId, name, role, text, system, time, gradient, avatar);
    }
}
