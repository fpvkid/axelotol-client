package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.mozilla.javascript.NativeArray;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ScriptUtilApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public double lerp(double from, double to, double delta) {
        return from + (to - from) * clamp(delta, 0.0, 1.0);
    }

    public double round(double value, int digits) {
        double factor = Math.pow(10, Math.max(0, digits));
        return Math.round(value * factor) / factor;
    }

    public double random(double min, double max) {
        return min + Math.random() * (max - min);
    }

    public int randomInt(int min, int max) {
        return min + (int) Math.floor(Math.random() * (max - min + 1));
    }

    public String format(double value, int digits) {
        return String.format(Locale.ROOT, "%." + Math.max(0, digits) + "f", value);
    }

    public String formatTime(long millis) {
        long totalSeconds = Math.max(0, millis / 1000);
        return String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    public String duration(long millis) {
        long totalSeconds = Math.max(0, millis / 1000);
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }

    public String commas(double value) {
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }

    public String compact(double value) {
        double abs = Math.abs(value);
        if (abs >= 1.0E9) return format(value / 1.0E9, 1) + "B";
        if (abs >= 1.0E6) return format(value / 1.0E6, 1) + "M";
        if (abs >= 1000) return format(value / 1000, 1) + "K";
        return format(value, abs >= 100 ? 0 : 1);
    }

    public String clock() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    public String date(String pattern) {
        try {
            return LocalDateTime.now().format(DateTimeFormatter.ofPattern(
                    pattern == null || pattern.isBlank() ? "yyyy-MM-dd HH:mm:ss" : pattern));
        } catch (Exception exception) {
            return "";
        }
    }

    public long now() {
        return System.currentTimeMillis();
    }

    public long nanos() {
        return System.nanoTime();
    }

    public String uuid() {
        return UUID.randomUUID().toString();
    }

    public String pad(String text, int width, String filler) {
        String value = text == null ? "" : text;
        String unit = filler == null || filler.isEmpty() ? " " : filler.substring(0, 1);
        StringBuilder builder = new StringBuilder(value);
        while (builder.length() < width) builder.append(unit);
        return builder.toString();
    }

    public String padLeft(String text, int width, String filler) {
        String value = text == null ? "" : text;
        String unit = filler == null || filler.isEmpty() ? " " : filler.substring(0, 1);
        StringBuilder builder = new StringBuilder();
        while (builder.length() + value.length() < width) builder.append(unit);
        return builder + value;
    }

    public String repeat(String text, int times) {
        return text == null || times <= 0 ? "" : text.repeat(times);
    }

    public String upper(String text) {
        return text == null ? "" : text.toUpperCase(Locale.ROOT);
    }

    public String lower(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }

    public String title(String text) {
        if (text == null || text.isBlank()) return "";
        return Character.toUpperCase(text.charAt(0)) + text.substring(1).toLowerCase(Locale.ROOT);
    }

    public String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, Math.max(0, max - 1)) + "…";
    }

    public String strip(String text) {
        return text == null ? "" : text.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
    }

    public List<String> split(String text, String separator) {
        List<String> parts = new ArrayList<>();
        if (text == null || text.isEmpty()) return parts;
        for (String part : text.split(java.util.regex.Pattern.quote(separator == null ? " " : separator), -1)) {
            parts.add(part);
        }
        return parts;
    }

    public String join(NativeArray values, String separator) {
        if (values == null) return "";
        StringBuilder builder = new StringBuilder();
        String glue = separator == null ? "" : separator;
        for (int i = 0; i < values.getLength(); i++) {
            if (i > 0) builder.append(glue);
            Object value = values.get(i);
            builder.append(value == null ? "" : value);
        }
        return builder.toString();
    }

    public boolean matches(String text, String regex) {
        if (text == null || regex == null) return false;
        try {
            return text.matches(regex);
        } catch (Exception exception) {
            return false;
        }
    }

    public String base64(String text) {
        return text == null ? "" : Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    public String unbase64(String text) {
        try {
            return new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            return "";
        }
    }

    public String hex(double value) {
        return String.format(Locale.ROOT, "#%08X", ((long) value) & 0xFFFFFFFFL);
    }

    public int unhex(String text) {
        if (text == null) return 0;
        String value = text.trim().replace("#", "").replace("0x", "");
        try {
            long parsed = Long.parseLong(value, 16);
            if (value.length() <= 6) parsed |= 0xFF000000L;
            return (int) (parsed & 0xFFFFFFFFL);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    public int color(double red, double green, double blue, double alpha) {
        int a = (int) clamp(alpha, 0, 255);
        int r = (int) clamp(red, 0, 255);
        int g = (int) clamp(green, 0, 255);
        int b = (int) clamp(blue, 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public int alpha(double color, double alpha) {
        int base = (int) (((long) color) & 0xFFFFFFFFL);
        return ((int) clamp(alpha, 0, 255) << 24) | (base & 0x00FFFFFF);
    }

    public List<Object> unique(NativeArray values) {
        LinkedHashSet<Object> set = new LinkedHashSet<>();
        if (values != null) for (int i = 0; i < values.getLength(); i++) set.add(values.get(i));
        return new ArrayList<>(set);
    }

    public List<Object> slice(NativeArray values, int from, int count) {
        List<Object> list = new ArrayList<>();
        if (values == null) return list;
        int length = (int) values.getLength();
        for (int i = Math.max(0, from); i < Math.min(length, from + count); i++) list.add(values.get(i));
        return list;
    }

    public double distanceTo(Entity entity) {
        if (entity == null || MC.player == null) return Double.MAX_VALUE;
        return MC.player.distanceTo(entity);
    }

    public List<PlayerEntity> players() {
        List<PlayerEntity> players = new ArrayList<>();
        if (MC.world == null) return players;
        for (PlayerEntity player : MC.world.getPlayers()) {
            if (player != MC.player) players.add(player);
        }
        return players;
    }

    public List<Entity> entities() {
        List<Entity> entities = new ArrayList<>();
        if (MC.world == null) return entities;
        for (Entity entity : MC.world.getEntities()) entities.add(entity);
        return entities;
    }

    public PlayerEntity nearestPlayer(double maxDistance) {
        return players().stream()
                .filter(player -> distanceTo(player) <= maxDistance)
                .min(Comparator.comparingDouble(this::distanceTo))
                .orElse(null);
    }

    public Entity nearestEntity(double maxDistance) {
        return entities().stream()
                .filter(entity -> entity != MC.player)
                .filter(entity -> distanceTo(entity) <= maxDistance)
                .min(Comparator.comparingDouble(this::distanceTo))
                .orElse(null);
    }

    public Entity crosshairTarget() {
        if (MC.targetedEntity != null) return MC.targetedEntity;
        if (MC.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit) return hit.getEntity();
        return null;
    }

    public Vec3d lookingAtBlock() {
        if (MC.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit) return Vec3d.of(hit.getBlockPos());
        return null;
    }

    public double yawTo(Entity entity) {
        if (entity == null || MC.player == null) return 0.0;
        double dx = entity.getX() - MC.player.getX();
        double dz = entity.getZ() - MC.player.getZ();
        return Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
    }

    public double pitchTo(Entity entity) {
        if (entity == null || MC.player == null) return 0.0;
        double dx = entity.getX() - MC.player.getX();
        double dy = (entity.getY() + entity.getHeight() / 2.0) - MC.player.getEyeY();
        double dz = entity.getZ() - MC.player.getZ();
        return -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    }

    public boolean holdingItem(String itemId) {
        if (MC.player == null || itemId == null) return false;
        try {
            var stack = MC.player.getMainHandStack();
            return stack != null && stack.getItem().toString().toLowerCase(Locale.ROOT)
                    .contains(itemId.toLowerCase(Locale.ROOT));
        } catch (Throwable ignored) {
            return false;
        }
    }

    public double health() {
        return MC.player == null ? 0.0 : MC.player.getHealth();
    }

    public double speed() {
        if (MC.player == null) return 0.0;
        Vec3d velocity = MC.player.getVelocity();
        return Math.hypot(velocity.x, velocity.z) * 20.0;
    }
}
