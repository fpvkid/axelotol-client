package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.ChatReceivedEvent;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.repository.waypoint.Waypoint;
import axelotol.util.repository.waypoint.WaypointRepository;
import axelotol.util.ui.Ui;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@FunctionRegister(
        name = "Waypoints",
        category = ModuleCategory.WAYPOINTS,
        description = "3D-метки, авто-метка смерти, координаты ивентов из чата и стрелки на HUD",
        enabledByDefault = true
)
public class Waypoints extends ModuleStructure {
    private static final Pattern COORD_XYZ = Pattern.compile(
            "(?i)(?:x\\s*[:=]?\\s*)?(-?\\d{1,7})\\s*[,;\\s]+(?:y\\s*[:=]?\\s*)?(-?\\d{1,4})\\s*[,;\\s]+(?:z\\s*[:=]?\\s*)?(-?\\d{1,7})");
    private static final Pattern COORD_XZ = Pattern.compile(
            "(?i)x\\s*[:=]\\s*(-?\\d{1,7})[^\\d-]+z\\s*[:=]\\s*(-?\\d{1,7})");

    private final BooleanSetting deathWaypoint = new BooleanSetting(
            "Метка смерти",
            "Автоматически сохраняет место смерти"
    ).setValue(true);

    private final BooleanSetting onlyLastDeath = new BooleanSetting(
            "Только последняя смерть",
            "Оставляет только одно последнее место смерти (иначе хранит несколько)"
    ).setValue(true).visible(deathWaypoint::isValue);

    private final SliderSettings maxDeathWaypoints = new SliderSettings(
            "Кол-во меток смерти",
            "Сколько последних мест смерти хранить"
    ).range(1f, 10f).setValue(3f).visible(() -> deathWaypoint.isValue() && !onlyLastDeath.isValue());

    private final BooleanSetting chatCoords = new BooleanSetting(
            "Ловить из чата",
            "Автоматически ставит временную метку по координатам ивентов/чата"
    ).setValue(true);

    private final BooleanSetting renderBeam = new BooleanSetting(
            "3D-луч",
            "Вертикальный луч и кольцо на точке вейпоинта"
    ).setValue(true);

    private final BooleanSetting renderHudTag = new BooleanSetting(
            "Плашка с дистанцией",
            "Отображает название и расстояние в метрах над меткой"
    ).setValue(true);

    private final BooleanSetting hudCompass = new BooleanSetting(
            "Стрелки к меткам",
            "Показывает направление к меткам за пределами экрана"
    ).setValue(true);

    private final SliderSettings tagScale = new SliderSettings(
            "Размер меток",
            "Масштаб плашек и стрелок"
    ).range(0.7f, 1.6f).setValue(1.0f);

    private boolean wasDead;
    private int chatCounter = 1;
    private int deathCounter = 1;

    public Waypoints() {
        settings(deathWaypoint, onlyLastDeath, maxDeathWaypoints, chatCoords, renderBeam, renderHudTag, hudCompass, tagScale);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        boolean dead = mc.player.isDead() || mc.player.getHealth() <= 0f;
        if (dead && !wasDead && deathWaypoint.isValue()) {
            double x = Math.round(mc.player.getX() * 10.0) / 10.0;
            double y = Math.round(mc.player.getY() * 10.0) / 10.0;
            double z = Math.round(mc.player.getZ() * 10.0) / 10.0;
            String dim = WaypointRepository.currentDimension();
            String worldKey = WaypointRepository.currentWorldKey();
            WaypointRepository repo = WaypointRepository.getInstance();
            if (onlyLastDeath.isValue()) {
                repo.all().removeIf(w -> w.name().startsWith("Смерть") && WaypointRepository.sameWorld(w.worldKey(), worldKey));
                repo.addOrReplace(new Waypoint(
                        "Смерть", x, y, z, dim, worldKey, 0xFFFF5252, true, true, System.currentTimeMillis()
                ));
            } else {
                String label = "Смерть #" + (deathCounter++);
                repo.addOrReplace(new Waypoint(
                        label, x, y, z, dim, worldKey, 0xFFFF5252, true, true, System.currentTimeMillis()
                ));
                int max = Math.max(1, (int) maxDeathWaypoints.getValue());
                List<Waypoint> deaths = repo.forCurrentWorld().stream()
                        .filter(w -> w.name().startsWith("Смерть"))
                        .sorted((a, b) -> Long.compare(a.createdAtMs(), b.createdAtMs()))
                        .toList();
                if (deaths.size() > max) {
                    for (int i = 0; i < deaths.size() - max; i++) {
                        repo.remove(deaths.get(i).name(), worldKey);
                    }
                }
            }
            NotificationCenter.get().info("Вейпоинт смерти сохранён: " + (int) x + " " + (int) y + " " + (int) z, 3000L);
        }
        wasDead = dead;
    }

    @EventHandler
    public void onChat(ChatReceivedEvent event) {
        if (!isState() || !chatCoords.isValue() || mc.world == null) return;
        String raw = event.getMessage();
        if (raw == null || raw.isBlank()) return;
        String lower = raw.toLowerCase(Locale.ROOT);

        double x, y = 70.0, z;
        Matcher m3 = COORD_XYZ.matcher(raw);
        Matcher m2 = COORD_XZ.matcher(raw);
        if (m3.find()) {
            x = parseCoord(m3.group(1));
            y = MathHelper.clamp(parseCoord(m3.group(2)), -64, 320);
            z = parseCoord(m3.group(3));
        } else if (m2.find()) {
            x = parseCoord(m2.group(1));
            z = parseCoord(m2.group(2));
        } else {
            return;
        }
        if (Math.abs(x) > 30_000_000 || Math.abs(z) > 30_000_000) return;

        String label;
        int col;
        if (lower.contains("аир") || lower.contains("груз") || lower.contains("airdrop")) {
            label = "Аирдроп";
            col = 0xFFFFB74D;
        } else if (lower.contains("босс") || lower.contains("boss")) {
            label = "Босс";
            col = 0xFFFF5252;
        } else if (lower.contains("маяк") || lower.contains("мистик") || lower.contains("алтарь")) {
            label = "Ивент";
            col = 0xFFBA68C8;
        } else if (lower.contains("смерт") || lower.contains("коорд")) {
            label = "Координаты #" + (chatCounter++);
            col = 0xFF4FC3F7;
        } else {
            return;
        }

        WaypointRepository.getInstance().addOrReplace(new Waypoint(
                label, x, y, z, WaypointRepository.currentDimension(), WaypointRepository.currentWorldKey(), col, true, true, System.currentTimeMillis()
        ));
    }

    private static double parseCoord(String s) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || !renderBeam.isValue()) return;
        String dim = WaypointRepository.currentDimension();
        List<Waypoint> list = WaypointRepository.getInstance().forCurrentWorld();
        for (int i = 0; i < list.size(); i++) {
            Waypoint wp = list.get(i);
            if (!wp.enabled() || !dim.equals(wp.dimension())) continue;

            int baseCol = wp.color() | 0xFF000000;
            int topCol = (wp.color() & 0x00FFFFFF) | 0x22000000;
            double x = wp.x();
            double y = wp.y();
            double z = wp.z();

            Box beam = new Box(x - 0.25, Math.max(-64.0, y - 2.0), z - 0.25, x + 0.25, Math.min(320.0, y + 140.0), z + 0.25);
            Render3D.drawBox(beam, baseCol, 2.0f, true, true, false);
            Render3D.drawLine(x, y, z, x, Math.min(320.0, y + 180.0), z, baseCol, topCol, 3.0f, false);
            Render3D.drawCircle(x, y + 0.06, z, 0.7f, 24, baseCol, false);
            Render3D.drawCircle(x, y + 0.06, z, 1.25f, 24, (wp.color() & 0x00FFFFFF) | 0x99000000, false);
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (mc.player == null || mc.world == null || mc.options.hudHidden || ClickGui.isOpen()) return;
        String dim = WaypointRepository.currentDimension();
        List<Waypoint> list = WaypointRepository.getInstance().forCurrentWorld();
        if (list.isEmpty()) return;

        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        float sc = tagScale.getValue();
        Vec3d eye = mc.player.getEyePos();

        for (int i = 0; i < list.size(); i++) {
            Waypoint wp = list.get(i);
            if (!wp.enabled() || !dim.equals(wp.dimension())) continue;

            double dist = eye.distanceTo(new Vec3d(wp.x(), wp.y(), wp.z()));
            Vec3d labelPos = new Vec3d(wp.x(), wp.y() + 2.2, wp.z());
            Vec3d screen = Projection.worldSpaceToScreenSpace(labelPos);
            boolean onScreen = screen.z > 0.0 && screen.z < 1.0
                    && screen.x >= 0 && screen.x <= sw && screen.y >= 0 && screen.y <= sh;

            boolean isDeath = wp.name().startsWith("Смерть");
            if (onScreen && renderHudTag.isValue()) {
                String text = wp.name() + " · " + (int) Math.round(dist) + "м";
                float fontSize = 6.2f * sc;
                float tw = Ui.boldWidth(text, fontSize);
                float iconW = isDeath ? 9f * sc : 0f;
                float padX = 5f * sc;
                float padY = 2.5f * sc;
                float bw = tw + padX * 2f + iconW;
                float bh = fontSize + padY * 2f;
                float bx = (float) screen.x - bw * 0.5f;
                float by = (float) screen.y - bh * 0.5f;

                Render2D.rect(bx, by, bw, bh, 0xCC121218);
                Render2D.rect(bx, by, 2.2f * sc, bh, wp.color() | 0xFF000000);
                if (isDeath) {
                    drawSkullIcon(bx + padX + 3.5f * sc, by + bh * 0.5f, 7.0f * sc, 0xFFF2F4FA);
                    Ui.boldRow(text, bx + padX + iconW, by, bh, fontSize, 0xFFF2F4FA);
                } else {
                    Ui.boldCenteredRow(text, bx + 1f, by, bw, bh, fontSize, 0xFFF2F4FA);
                }
            } else if (!onScreen && hudCompass.isValue()) {
                double dx = wp.x() - mc.player.getX();
                double dz = wp.z() - mc.player.getZ();
                double yawRad = Math.toRadians(mc.player.getYaw());
                double fwdX = -Math.sin(yawRad);
                double fwdZ = Math.cos(yawRad);
                double rightX = -fwdZ;
                double rightZ = fwdX;
                double sx = dx * rightX + dz * rightZ;
                double sy = -(dx * fwdX + dz * fwdZ);
                double angle = Math.atan2(sy, sx);

                float r = 48f;
                float px = sw * 0.5f + (float) Math.cos(angle) * r;
                float py = sh * 0.5f + (float) Math.sin(angle) * r;
                int arrowCol = wp.color() | 0xFF000000;
                axelotol.util.render.icon.Icon.ARROW_UP.drawSpinning(
                        px, py, 9.5f * sc, arrowCol, (float) Math.toDegrees(angle) + 90f);

                if (isDeath) {
                    drawSkullIcon(px, py - 8.5f * sc, 6.5f * sc, 0xFFF2F4FA);
                }
                String shortTxt = wp.name() + " " + (int) Math.round(dist) + "м";
                Ui.textCentered(shortTxt, px, py + 7.5f * sc, 5.2f * sc, 0xFFEAECEF);
            }
        }
    }

    public static void drawSkullIcon(float cx, float cy, float size, int color) {
        float u = size / 8f;
        int col = color | 0xFF000000;
        // Череп + челюсть (пиксельный скелетик)
        Render2D.rect(cx - 3f * u, cy - 3.5f * u, 6f * u, 4.5f * u, col);
        Render2D.rect(cx - 2f * u, cy + 1f * u, 4f * u, 2f * u, col);
        // Глазницы и зубы (тёмные)
        int eye = 0xFF181820;
        Render2D.rect(cx - 2.2f * u, cy - 1.5f * u, 1.5f * u, 1.5f * u, eye);
        Render2D.rect(cx + 0.7f * u, cy - 1.5f * u, 1.5f * u, 1.5f * u, eye);
        Render2D.rect(cx - 0.5f * u, cy + 0.2f * u, 1f * u, 0.9f * u, eye);
        Render2D.rect(cx - 1.1f * u, cy + 1.9f * u, 0.7f * u, 1.1f * u, eye);
        Render2D.rect(cx + 0.4f * u, cy + 1.9f * u, 0.7f * u, 1.1f * u, eye);
    }
}
