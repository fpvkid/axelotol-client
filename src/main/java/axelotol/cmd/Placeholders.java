package axelotol.cmd;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class Placeholders {

    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Map<String, String> DESCRIPTIONS = buildDescriptions();

    private Placeholders() {}

    public static String apply(String input) {
        if (input == null || input.isEmpty()) return input;
        if (input.indexOf('{') < 0) return input;
        return expand(input);
    }

    private static String expand(String input) {
        String s = input;
        s = replace(s, "{my}", myCoords());
        s = replace(s, "{here}", myCoords());
        s = replace(s, "{xz}", myCoordsXZ());
        s = replace(s, "{xyz}", myCoordsXYZ());
        s = replace(s, "{look}", lookedAtBlock());
        s = replace(s, "{near}", nearestPlayer());
        s = replace(s, "{forward}", offset(1, 0));
        s = replace(s, "{back}", offset(-1, 0));
        s = replace(s, "{up}", offset(0, 1));
        s = replace(s, "{down}", offset(0, -1));
        s = replace(s, "{x}", coord(playerX()));
        s = replace(s, "{y}", coord(playerY()));
        s = replace(s, "{z}", coord(playerZ()));
        s = replace(s, "{yaw}", playerYaw());
        s = replace(s, "{pitch}", playerPitch());
        s = replace(s, "{me}", playerName());
        s = replace(s, "{nick}", playerName());
        s = replace(s, "{target}", targetedPlayer());
        s = replace(s, "{server}", currentServer());
        s = replace(s, "{ip}", currentServer());
        s = replace(s, "{ping}", playerPing());
        s = replace(s, "{hp}", playerHealth());
        s = replace(s, "{world}", currentWorld());
        s = replace(s, "{date}", nowDate());
        s = replace(s, "{time}", nowTime());
        return s;
    }

    public static Map<String, String> descriptions() {
        return DESCRIPTIONS;
    }

    private static Map<String, String> buildDescriptions() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("{my}", "координаты для текущей команды");
        map.put("{here}", "то же что и {my}");
        map.put("{xyz}", "X Y Z текущей позиции");
        map.put("{xz}", "X Z текущей позиции");
        map.put("{look}", "координаты блока в прицеле");
        map.put("{near}", "ник ближайшего игрока");
        map.put("{forward}", "блок впереди");
        map.put("{back}", "блок сзади");
        map.put("{up}", "блок сверху");
        map.put("{down}", "блок снизу");
        map.put("{x}", "блок X");
        map.put("{y}", "блок Y");
        map.put("{z}", "блок Z");
        map.put("{yaw}", "поворот по горизонтали");
        map.put("{pitch}", "поворот по вертикали");
        map.put("{me}", "ваш ник");
        map.put("{nick}", "ваш ник");
        map.put("{target}", "ник игрока в прицеле");
        map.put("{server}", "адрес сервера");
        map.put("{ip}", "адрес сервера");
        map.put("{ping}", "пинг до сервера");
        map.put("{hp}", "текущее здоровье");
        map.put("{world}", "название измерения");
        map.put("{date}", "сегодняшняя дата");
        map.put("{time}", "текущее время");
        return map;
    }

    private static String replace(String input, String tag, String value) {
        if (value == null || input.indexOf(tag) < 0) return input;
        return input.replace(tag, value);
    }

    private static String myCoords() {
        if (mc.player == null) return null;
        return myCoordsXYZ();
    }

    private static String myCoordsXYZ() {
        if (mc.player == null) return null;
        return mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
    }

    private static String myCoordsXZ() {
        if (mc.player == null) return null;
        return mc.player.getBlockX() + " " + mc.player.getBlockZ();
    }

    private static Integer playerX() { return mc.player == null ? null : mc.player.getBlockX(); }
    private static Integer playerY() { return mc.player == null ? null : mc.player.getBlockY(); }
    private static Integer playerZ() { return mc.player == null ? null : mc.player.getBlockZ(); }

    private static String playerYaw() { return mc.player == null ? null : format1(mc.player.getYaw()); }
    private static String playerPitch() { return mc.player == null ? null : format1(mc.player.getPitch()); }

    private static String coord(Integer value) { return value == null ? null : String.valueOf(value); }
    private static String format1(double value) { return String.format(Locale.ROOT, "%.1f", value); }

    private static String playerName() {
        return mc.player == null ? null : mc.player.getGameProfile().name();
    }

    private static String currentServer() {
        if (mc.getCurrentServerEntry() != null) return mc.getCurrentServerEntry().address;
        if (mc.isInSingleplayer()) return "Singleplayer";
        return null;
    }

    private static String playerPing() {
        if (mc.player == null || mc.getNetworkHandler() == null) return null;
        var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? null : String.valueOf(entry.getLatency());
    }

    private static String playerHealth() {
        return mc.player == null ? null : format1(mc.player.getHealth());
    }

    private static String currentWorld() {
        if (mc.world == null) return null;
        String path = mc.world.getRegistryKey().getValue().getPath();
        return switch (path) {
            case "overworld" -> "Overworld";
            case "the_nether" -> "Nether";
            case "the_end" -> "End";
            default -> path;
        };
    }

    private static String targetedPlayer() {
        if (mc.crosshairTarget == null) return null;
        if (mc.crosshairTarget.getType() != HitResult.Type.ENTITY) return null;
        if (!(mc.crosshairTarget instanceof EntityHitResult hit)) return null;
        if (!(hit.getEntity() instanceof PlayerEntity p)) return null;
        return p.getGameProfile().name();
    }

    private static String nowDate() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    private static String nowTime() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    private static String lookedAtBlock() {
        if (mc.crosshairTarget == null) return null;
        if (mc.crosshairTarget.getType() != HitResult.Type.BLOCK) return null;
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return null;
        BlockPos pos = hit.getBlockPos();
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static String nearestPlayer() {
        if (mc.player == null || mc.world == null) return null;
        PlayerEntity nearest = null;
        double best = Double.MAX_VALUE;
        Vec3d self = mc.player.getEntityPos();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player) continue;
            double d = p.getEntityPos().squaredDistanceTo(self);
            if (d < best) { best = d; nearest = p; }
        }
        return nearest == null ? null : nearest.getGameProfile().name();
    }

    private static String offset(int forward, int up) {
        if (mc.player == null) return null;
        BlockPos base = mc.player.getBlockPos();
        if (forward == 0) return base.getX() + " " + (base.getY() + up) + " " + base.getZ();
        Vec3d facing = directionFromYaw(mc.player.getYaw());
        BlockPos pos = new BlockPos(
                (int) Math.round(base.getX() + facing.x * forward),
                base.getY() + up,
                (int) Math.round(base.getZ() + facing.z * forward));
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static Vec3d directionFromYaw(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3d(-Math.sin(r), 0, Math.cos(r));
    }
}
