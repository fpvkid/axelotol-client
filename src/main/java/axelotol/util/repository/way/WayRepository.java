package axelotol.util.repository.way;

import lombok.Getter;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import axelotol.util.IMinecraft;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.DrawEvent;
import axelotol.util.config.impl.way.WayConfig;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Font;
import axelotol.util.render.font.Fonts;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Getter
public class WayRepository implements IMinecraft {
    private static WayRepository instance;
    private final List<Way> wayList = new ArrayList<>();

    public WayRepository() {
        instance = this;
    }

    public static WayRepository getInstance() {
        if (instance == null) {
            instance = new WayRepository();
        }
        return instance;
    }

    public void init() {
        EventManager.register(this);
        WayConfig.getInstance().load();
    }

    public boolean isEmpty() {
        return wayList.isEmpty();
    }

    public void addWay(String name, BlockPos pos, String server) {
        wayList.add(new Way(name, pos, normalizeServerAddress(server)));
        WayConfig.getInstance().markDirty();
    }

    public void addWayAndSave(String name, BlockPos pos, String server) {
        addWay(name, pos, server);
        WayConfig.getInstance().save();
    }

    public boolean hasWay(String name) {
        return wayList.stream().anyMatch(way -> way.name().equalsIgnoreCase(name));
    }

    public Optional<Way> getWay(String name) {
        return wayList.stream()
                .filter(way -> way.name().equalsIgnoreCase(name))
                .findFirst();
    }

    public void deleteWay(String name) {
        if (wayList.removeIf(way -> way.name().equalsIgnoreCase(name))) {
            WayConfig.getInstance().markDirty();
        }
    }

    public void deleteWayAndSave(String name) {
        deleteWay(name);
        WayConfig.getInstance().save();
    }

    public void clearList() {
        if (!wayList.isEmpty()) {
            wayList.clear();
            WayConfig.getInstance().markDirty();
        }
    }

    public void clearListAndSave() {
        clearList();
        WayConfig.getInstance().save();
    }

    public int size() {
        return wayList.size();
    }

    public List<String> getWayNames() {
        return wayList.stream().map(Way::name).collect(Collectors.toList());
    }

    public List<String> getWayNamesForServer(String server) {
        String normalized = normalizeServerAddress(server);
        return wayList.stream()
                .filter(way -> way.server().equalsIgnoreCase(normalized))
                .map(Way::name)
                .collect(Collectors.toList());
    }

    public void setWays(List<Way> ways) {
        wayList.clear();
        wayList.addAll(ways);
    }

    public String getCurrentServer() {
        if (mc.isInSingleplayer()) {
            return "singleplayer";
        }
        if (mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null) {
            return "";
        }
        return normalizeServerAddress(mc.getNetworkHandler().getServerInfo().address);
    }

    public static String normalizeServerAddress(String address) {
        if (address == null) return "";
        address = address.trim().toLowerCase();
        if (address.equalsIgnoreCase("singleplayer")) {
            return "singleplayer";
        }
        if (address.contains(":")) {
            address = address.split(":")[0];
        }
        return address;
    }

    private boolean isInFrontOfCamera(Vec3d worldPos) {
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null || !camera.isReady()) return false;

        Vec3d cameraPos = camera.getCameraPos();
        Vec3d toPoint = worldPos.subtract(cameraPos);

        float yaw = camera.getYaw();
        float pitch = camera.getPitch();

        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);

        double lookX = -Math.sin(yawRad) * Math.cos(pitchRad);
        double lookY = -Math.sin(pitchRad);
        double lookZ = Math.cos(yawRad) * Math.cos(pitchRad);

        Vec3d lookDir = new Vec3d(lookX, lookY, lookZ);

        return lookDir.dotProduct(toPoint) > 0;
    }

    @EventHandler
    public void onRender2D(DrawEvent event) {
        if (isEmpty() || mc.player == null || mc.world == null) return;
        String currentServer = getCurrentServer();
        if (currentServer.isEmpty()) return;

        for (Way way : wayList) {
            if (!way.server().equalsIgnoreCase(currentServer)) continue;

            Vec3d wayVec = way.pos().toCenterPos();

            if (!isInFrontOfCamera(wayVec)) continue;

            Vec3d screenPos = Projection.worldSpaceToScreenSpace(wayVec);

            if (screenPos.z <= 0) continue;

            double distance = mc.player.getEntityPos().distanceTo(wayVec);
            String text = way.name() + " - " + String.format("%.1f", distance) + "m";

            Font font = Fonts.BOLD;
            float fontSize = 6f;
            float textWidth = font.getWidth(text, fontSize);
            float textHeight = font.getHeight(fontSize);
            float padding = 3f;

            float x = (float) screenPos.x - textWidth / 2;
            float y = (float) screenPos.y - textHeight / 2;

            Render2D.rect(
                    x - padding,
                    y - padding + 0.5f,
                    textWidth + padding * 2,
                    textHeight + padding * 2,
                    0xE0131315,
                    2f
            );

            font.drawCentered(text, (float) screenPos.x, y + 1f, fontSize, 0xFFFFFFFF);
        }
    }
}
