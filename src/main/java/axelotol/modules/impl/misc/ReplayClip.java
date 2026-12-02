package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.CameraPositionEvent;
import axelotol.events.impl.DrawEvent;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.TickEvent;
import axelotol.events.impl.WorldRenderEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.hud.NotificationCenter;
import axelotol.screens.menu.ReplayPlaybackScreen;
import axelotol.screens.menu.ReplayViewerScreen;
import axelotol.util.Instance;
import axelotol.util.math.Projection;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.repository.waypoint.WaypointRepository;
import axelotol.util.ui.Ui;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@FunctionRegister(
        name = "ReplayClip",
        category = ModuleCategory.MISC,
        description = "Всегда записывает последние 5 минут боя в буфер с просмотром и сохранением"
)
public class ReplayClip extends ModuleStructure {
    private static final Gson GSON = new GsonBuilder().create();
    private static final int SAMPLE_INTERVAL_TICKS = 2; // 10 Hz

    private final SliderSettings bufferMinutes = new SliderSettings("Буфер (мин)", "Сколько последних минут хранить в памяти")
            .range(1f, 5f).setValue(5f);

    private final SliderSettings radius = new SliderSettings("Радиус записи", "Дистанция захвата игроков вокруг")
            .range(20f, 150f).setValue(64f);

    private final BindSetting saveBind = new BindSetting("Сохранить клип", "Быстро сохранить буфер в файл");

    private final ButtonSetting openViewerBtn = new ButtonSetting("Открыть реплеи", "Просмотр, воспроизведение и скачивание клипов")
            .setButtonName("Открыть")
            .setRunnable(this::openViewer);

    private final ButtonSetting saveNowBtn = new ButtonSetting("Сохранить сейчас", "Записать текущий 5-минутный буфер на диск")
            .setButtonName("Сохранить")
            .setRunnable(this::saveBufferToFile);

    private final ArrayDeque<ReplayFrame> buffer = new ArrayDeque<>();
    private int tickCounter;

    // Playback state
    private ReplayClipData activePlayback;
    private boolean playing;
    private long playTimeMs;
    private long lastRenderNs;
    private float playSpeed = 1.0f;
    private boolean followSelf = true;

    public ReplayClip() {
        settings(bufferMinutes, radius, saveBind, openViewerBtn, saveNowBtn);
    }

    public static ReplayClip getInstance() {
        return Instance.get(ReplayClip.class);
    }

    public void openViewer() {
        if (mc != null) {
            mc.execute(() -> mc.setScreen(new ReplayViewerScreen(mc.currentScreen)));
        }
    }

    public File getReplayDir() {
        File root = mc != null ? mc.runDirectory : new File(".");
        File dir = new File(root, "axelotol/replays");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public List<File> listSavedReplays() {
        File dir = getReplayDir();
        File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".json"));
        if (files == null || files.length == 0) return List.of();
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return Arrays.asList(files);
    }

    public synchronized ReplayClipData snapshotBuffer() {
        if (buffer.isEmpty()) return null;
        List<ReplayFrame> raw = new ArrayList<>(buffer);
        long baseT = raw.get(0).t;
        List<ReplayFrame> normalized = new ArrayList<>(raw.size());
        for (int i = 0; i < raw.size(); i++) {
            ReplayFrame f = raw.get(i);
            normalized.add(new ReplayFrame(f.t - baseT, f.entities));
        }
        long dur = normalized.get(normalized.size() - 1).t;
        return new ReplayClipData(
                WaypointRepository.currentWorldKey(),
                System.currentTimeMillis(),
                dur,
                normalized
        );
    }

    public int getBufferFrameCount() {
        synchronized (this) {
            return buffer.size();
        }
    }

    public long getBufferDurationMs() {
        synchronized (this) {
            if (buffer.size() < 2) return 0L;
            return buffer.peekLast().t - buffer.peekFirst().t;
        }
    }

    public File saveBufferToFile() {
        ReplayClipData data = snapshotBuffer();
        if (data == null || data.frames == null || data.frames.isEmpty()) {
            NotificationCenter.get().info("Буфер реплея пока пуст", 2500L);
            return null;
        }
        return saveClipToFile(data);
    }

    public File saveClipToFile(ReplayClipData data) {
        if (data == null || data.frames == null || data.frames.isEmpty()) return null;
        File dir = getReplayDir();
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
        File out = new File(dir, "replay_" + stamp + ".json");
        try (FileWriter writer = new FileWriter(out, StandardCharsets.UTF_8)) {
            GSON.toJson(data, writer);
            NotificationCenter.get().info("Реплей сохранён: " + out.getName(), 3500L);
            return out;
        } catch (Exception e) {
            NotificationCenter.get().info("Ошибка сохранения реплея: " + e.getMessage(), 3500L);
            return null;
        }
    }

    public ReplayClipData loadReplay(File file) {
        if (file == null || !file.exists()) return null;
        try (FileReader reader = new FileReader(file, StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, ReplayClipData.class);
        } catch (Exception e) {
            return null;
        }
    }

    public void startPlayback(ReplayClipData data) {
        if (data == null || data.frames == null || data.frames.isEmpty()) {
            NotificationCenter.get().info("Реплей пуст", 2200L);
            return;
        }
        this.activePlayback = data;
        this.playing = true;
        this.playTimeMs = 0L;
        this.lastRenderNs = System.nanoTime();
        if (mc != null) {
            mc.execute(() -> mc.setScreen(new ReplayPlaybackScreen(mc.currentScreen, this, data)));
        }
    }

    public void stopPlayback() {
        this.activePlayback = null;
        this.playing = false;
    }

    public boolean isPlayingBack() {
        return activePlayback != null;
    }

    public boolean isPaused() {
        return !playing;
    }

    public void togglePause() {
        playing = !playing;
        lastRenderNs = System.nanoTime();
    }

    public long getPlayTimeMs() {
        return playTimeMs;
    }

    public void setPlayTimeMs(long ms) {
        if (activePlayback == null) return;
        this.playTimeMs = Math.max(0L, Math.min(activePlayback.durationMs, ms));
        this.lastRenderNs = System.nanoTime();
    }

    public float getPlaySpeed() {
        return playSpeed;
    }

    public void cyclePlaySpeed() {
        if (playSpeed < 0.75f) playSpeed = 1.0f;
        else if (playSpeed < 1.5f) playSpeed = 2.0f;
        else if (playSpeed < 3.0f) playSpeed = 4.0f;
        else playSpeed = 0.5f;
    }

    public boolean isFollowSelf() {
        return followSelf;
    }

    public void toggleFollowSelf() {
        followSelf = !followSelf;
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (!isState() || mc.currentScreen != null) return;
        if (event.isKeyDown(saveBind.getKey())) {
            saveBufferToFile();
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isState() || mc.player == null || mc.world == null) return;
        if (activePlayback != null) return; // не пишем поверх во время просмотра
        if ((tickCounter++ % SAMPLE_INTERVAL_TICKS) != 0) return;

        long now = System.currentTimeMillis();
        double maxDistSq = radius.getValue() * radius.getValue();
        List<EntitySnap> snaps = new ArrayList<>();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == null) continue;
            if (p != mc.player && p.squaredDistanceTo(mc.player) > maxDistSq) continue;
            ItemStack main = p.getMainHandStack();
            String itemName = (main != null && !main.isEmpty()) ? main.getName().getString() : "";
            snaps.add(new EntitySnap(
                    p.getId(),
                    p.getName().getString(),
                    p == mc.player,
                    p.getX(), p.getY(), p.getZ(),
                    p.getYaw(), p.getPitch(), p.getHeadYaw(),
                    p.getHealth(), p.getMaxHealth(),
                    p.isSneaking(), p.isSprinting(),
                    p.handSwinging, p.hurtTime > 0,
                    itemName
            ));
        }
        if (snaps.isEmpty()) return;

        long maxAgeMs = (long) (bufferMinutes.getValue() * 60_000L);
        synchronized (this) {
            buffer.addLast(new ReplayFrame(now, snaps));
            while (!buffer.isEmpty() && (now - buffer.peekFirst().t) > maxAgeMs) {
                buffer.removeFirst();
            }
        }
    }

    @EventHandler
    public void onCameraPosition(CameraPositionEvent event) {
        if (activePlayback == null || !followSelf) return;
        List<EntitySnap> frame = sampleEntitiesAt(playTimeMs);
        for (int i = 0; i < frame.size(); i++) {
            EntitySnap e = frame.get(i);
            if (e.self) {
                double rad = Math.toRadians(e.yaw);
                double backX = Math.sin(rad) * 3.8;
                double backZ = -Math.cos(rad) * 3.8;
                event.setPos(new Vec3d(e.x + backX, e.y + 2.35, e.z + backZ));
                return;
            }
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (activePlayback == null || mc.world == null) return;
        advancePlaybackClock();

        List<EntitySnap> ents = sampleEntitiesAt(playTimeMs);
        for (int i = 0; i < ents.size(); i++) {
            EntitySnap e = ents.get(i);
            drawRecordedPlayer(e);
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (activePlayback == null || mc.world == null) return;
        List<EntitySnap> ents = sampleEntitiesAt(playTimeMs);
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();

        for (int i = 0; i < ents.size(); i++) {
            EntitySnap e = ents.get(i);
            double h = e.sneak ? 1.55 : 1.95;
            Vec3d screen = Projection.worldSpaceToScreenSpace(new Vec3d(e.x, e.y + h + 0.35, e.z));
            if (screen.z <= 0.0 || screen.z >= 1.0) continue;
            if (screen.x < 0 || screen.x > sw || screen.y < 0 || screen.y > sh) continue;

            String label = e.name + " · " + (int) Math.ceil(e.hp) + " HP"
                    + (e.item != null && !e.item.isEmpty() ? " [" + e.item + "]" : "");
            float fs = 5.8f;
            float tw = Ui.boldWidth(label, fs);
            float bw = tw + 10f;
            float bh = fs + 5f;
            float bx = (float) screen.x - bw * 0.5f;
            float by = (float) screen.y - bh * 0.5f;
            int accent = e.self ? 0xFF60CDFF : (e.hurt ? 0xFFFF5252 : 0xFF69F0AE);
            Render2D.rect(bx, by, bw, bh, 0xCC121218);
            Render2D.rect(bx, by, 2f, bh, accent);
            Ui.boldCenteredRow(label, bx + 1f, by, bw, bh, fs, 0xFFF2F4FA);
        }
    }

    private void advancePlaybackClock() {
        long now = System.nanoTime();
        if (lastRenderNs == 0L) lastRenderNs = now;
        long dtMs = (long) (((now - lastRenderNs) / 1_000_000.0) * playSpeed);
        lastRenderNs = now;
        if (playing && activePlayback != null && activePlayback.durationMs > 0) {
            playTimeMs += dtMs;
            if (playTimeMs >= activePlayback.durationMs) {
                playTimeMs = activePlayback.durationMs;
                playing = false;
            }
        }
    }

    private void drawRecordedPlayer(EntitySnap e) {
        int baseRgb = e.hurt ? 0xFF4444 : (e.self ? 0x60CDFF : 0x69F0AE);
        int fill = (e.hurt ? 0x77000000 : 0x44000000) | baseRgb;
        int line = 0xEE000000 | baseRgb;

        double height = e.sneak ? 1.50 : 1.80;
        double bodyTop = height - 0.48;
        // Тело
        Box body = new Box(e.x - 0.25, e.y + 0.55, e.z - 0.25, e.x + 0.25, e.y + bodyTop, e.z + 0.25);
        Render3D.drawBox(body, fill, 1.4f, false, true, false);
        Render3D.drawBox(body, line, 1.8f, true, false, false);

        // Голова
        Box head = new Box(e.x - 0.20, e.y + bodyTop + 0.02, e.z - 0.20, e.x + 0.20, e.y + height, e.z + 0.20);
        Render3D.drawBox(head, fill, 1.4f, false, true, false);
        Render3D.drawBox(head, line, 1.8f, true, false, false);

        // Вектор взгляда (куда смотрит игрок)
        double yawRad = Math.toRadians(e.headYaw);
        double pitchRad = Math.toRadians(e.pitch);
        double lx = -Math.sin(yawRad) * Math.cos(pitchRad);
        double ly = -Math.sin(pitchRad);
        double lz = Math.cos(yawRad) * Math.cos(pitchRad);
        double eyeY = e.y + height - 0.18;
        Render3D.drawLine(e.x, eyeY, e.z, e.x + lx * 0.9, eyeY + ly * 0.9, e.z + lz * 0.9,
                line, 0x44FFFFFF, 2.2f, false);

        // Взмах руки при ударе
        if (e.swing) {
            Render3D.drawLine(e.x, e.y + 1.15, e.z, e.x + lx * 1.4, e.y + 1.15 + ly * 1.4, e.z + lz * 1.4,
                    0xFFFFD740, 0x44FFD740, 3.0f, false);
        }
    }

    private List<EntitySnap> sampleEntitiesAt(long timeMs) {
        if (activePlayback == null || activePlayback.frames == null || activePlayback.frames.isEmpty()) {
            return List.of();
        }
        List<ReplayFrame> frames = activePlayback.frames;
        if (frames.size() == 1 || timeMs <= frames.get(0).t) return frames.get(0).entities;
        ReplayFrame last = frames.get(frames.size() - 1);
        if (timeMs >= last.t) return last.entities;

        int lo = 0;
        int hi = frames.size() - 1;
        while (lo + 1 < hi) {
            int mid = (lo + hi) >>> 1;
            if (frames.get(mid).t <= timeMs) lo = mid;
            else hi = mid;
        }
        ReplayFrame a = frames.get(lo);
        ReplayFrame b = frames.get(hi);
        long span = Math.max(1L, b.t - a.t);
        float alpha = MathHelper.clamp((float) (timeMs - a.t) / (float) span, 0f, 1f);

        Map<Integer, EntitySnap> bMap = new HashMap<>(b.entities.size() * 2);
        for (int i = 0; i < b.entities.size(); i++) {
            EntitySnap eb = b.entities.get(i);
            bMap.put(eb.id, eb);
        }

        List<EntitySnap> out = new ArrayList<>(a.entities.size());
        for (int i = 0; i < a.entities.size(); i++) {
            EntitySnap ea = a.entities.get(i);
            EntitySnap eb = bMap.get(ea.id);
            if (eb == null) {
                out.add(ea);
            } else {
                out.add(new EntitySnap(
                        ea.id, ea.name, ea.self,
                        MathHelper.lerp(alpha, ea.x, eb.x),
                        MathHelper.lerp(alpha, ea.y, eb.y),
                        MathHelper.lerp(alpha, ea.z, eb.z),
                        lerpAngle(alpha, ea.yaw, eb.yaw),
                        MathHelper.lerp(alpha, ea.pitch, eb.pitch),
                        lerpAngle(alpha, ea.headYaw, eb.headYaw),
                        MathHelper.lerp(alpha, ea.hp, eb.hp),
                        eb.maxHp,
                        alpha > 0.5f ? eb.sneak : ea.sneak,
                        alpha > 0.5f ? eb.sprint : ea.sprint,
                        ea.swing || eb.swing,
                        ea.hurt || eb.hurt,
                        alpha > 0.5f ? eb.item : ea.item
                ));
            }
        }
        return out;
    }

    private static float lerpAngle(float t, float a, float b) {
        return a + MathHelper.wrapDegrees(b - a) * t;
    }

    public static final class ReplayClipData {
        public String worldKey;
        public long createdAt;
        public long durationMs;
        public List<ReplayFrame> frames;

        public ReplayClipData() {}

        public ReplayClipData(String worldKey, long createdAt, long durationMs, List<ReplayFrame> frames) {
            this.worldKey = worldKey;
            this.createdAt = createdAt;
            this.durationMs = durationMs;
            this.frames = frames;
        }
    }

    public static final class ReplayFrame {
        public long t;
        public List<EntitySnap> entities;

        public ReplayFrame() {}

        public ReplayFrame(long t, List<EntitySnap> entities) {
            this.t = t;
            this.entities = entities;
        }
    }

    public static final class EntitySnap {
        public int id;
        public String name;
        public boolean self;
        public double x, y, z;
        public float yaw, pitch, headYaw;
        public float hp, maxHp;
        public boolean sneak, sprint, swing, hurt;
        public String item;

        public EntitySnap() {}

        public EntitySnap(int id, String name, boolean self,
                          double x, double y, double z,
                          float yaw, float pitch, float headYaw,
                          float hp, float maxHp,
                          boolean sneak, boolean sprint, boolean swing, boolean hurt,
                          String item) {
            this.id = id;
            this.name = name;
            this.self = self;
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.headYaw = headYaw;
            this.hp = hp;
            this.maxHp = maxHp;
            this.sneak = sneak;
            this.sprint = sprint;
            this.swing = swing;
            this.hurt = hurt;
            this.item = item;
        }
    }
}
