package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

import axelotol.util.animations.Direction;
public class MediaPlayer extends AbstractHudElement {

    private static final float WIDTH = 112.0f;
    private static final float HEIGHT = 30.0f;
    private static final float RADIUS = HudKit.R;
    private static final float PAD = 4.0f;
    private static final float ART_SIZE = 22.0f;
    private static final float ART_RADIUS = 3.0f;
    private static final float TEXT_X = PAD + ART_SIZE + 5.0f;
    private static final float TEXT_MAX_W = WIDTH - TEXT_X - PAD;
    private static final float TITLE_Y = 2.8f;
    private static final float META_Y = 11.0f;
    private static final float ROW_Y = 18.6f;
    private static final float ROW_H = 8.2f;
    private static final float BTN = 8.2f;
    private static final float BTN_GAP = 3.6f;
    private static final float BTN_ICON = 7.2f;
    private static final float BTN_R = HudKit.R_SM;
    private static final float BTN_GROUP = BTN * 3f + BTN_GAP * 2f;
    private static final float BAR_GAP = 5.0f;
    private static final float BAR_H = 1.8f;
    private static final float VOL_TOP_PAD = 3.0f;
    private static final float VOL_ROW_H = 7.5f;
    private static final float VOL_GAP = 2.0f;
    private static final float VOL_ICON = 7.0f;
    private static final float VOL_PCT = 13.0f;
    private static final float VOL_BOTTOM_PAD = 2.5f;
    private static final float VOL_SHOW = 0.2f;
    private static final float EXTRA_H = VOL_TOP_PAD + VOL_ROW_H * 2f + VOL_GAP + VOL_BOTTOM_PAD;

    private static File getAlbumArtFile() {
        return mediaFile("axelotol_album.png");
    }
    private static File getMediaScriptFile() {
        return mediaFile("axelotol_media.ps1");
    }
    private static File mediaFile(String name) {
        java.nio.file.Path directory = axelotol.util.config.storage.AxelotolPaths.media();
        axelotol.util.config.storage.AxelotolPaths.ensureDirectory(directory);
        return directory.resolve(name).toFile();
    }
    private static final Identifier ALBUM_ART_TEXTURE_ID = Identifier.of("axelotol", "axelotol_album");

    private static volatile String currentTitle = "Not Playing";
    private static volatile String currentArtist = "";
    private static volatile String currentStatus = "Closed";
    private static volatile long currentPositionMs = 0L;
    private static volatile long currentDurationMs = 0L;
    private static volatile long positionUpdatedAtMs = 0L;
    private static volatile boolean threadStarted = false;
    private static Process powerShellProcess = null;

    public static void stop() {
        Process p = powerShellProcess;
        if (p != null) {
            try {
                p.destroyForcibly();
            } catch (Throwable ignored) {}
            powerShellProcess = null;
        }
        threadStarted = false;
    }
    private static volatile BufferedWriter mediaStdin;
    private static volatile String currentSourceApp = "";
    private static volatile float systemVolume = -1f;
    private static volatile float appVolume = -1f;
    private static volatile boolean appVolumeAvailable = false;
    private static volatile long volLock;
    private static volatile long seekHold;
    private static volatile long seekTarget;

    private static volatile Identifier albumArtTexId = null;
    private static final long ALBUM_ART_POLL_MS = 420L;
    private static volatile long lastLoadedTime = 0L;
    private static volatile long loadedSignature = 0L;
    private static volatile long pendingModified = -1L;
    private static volatile int stableModifiedPolls = 0;
    private static volatile int missingFilePolls = 0;
    private static volatile long lastAlbumPollTime = 0L;
    private static final java.util.concurrent.atomic.AtomicBoolean albumPollRunning =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private static final java.util.concurrent.ExecutorService ALBUM_WORKER =
            java.util.concurrent.Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Axelotol-AlbumArt");
                thread.setDaemon(true);
                return thread;
            });

    private boolean seekingProgress;
    private float seekPreviewRatio = -1f;
    private final Spring progress = new Spring(0f, 18f);
    private final Spring[] btnHover = {
            new Spring(0f, 22f), new Spring(0f, 22f), new Spring(0f, 22f)
    };
    private final Spring reveal = new Spring(0f, HudKit.FADE);
    private long lastRenderFrameMs = 0L;

    private boolean draggingSysVol;
    private boolean draggingAppVol;
    private long lastVolRequestAt;
    private long lastVolSendMs;

    private float titleScrollOffset = 0f;
    private boolean titleScrollForward = true;
    private long lastScrollTime = 0L;
    private long scrollPauseUntil = 0L;

    private Hud cachedHud;
    private long lastHudCheck;

    private String timeTitle;
    private float timeTitleW;

    private String artistSource;
    private float artistMaxWidth = -1f;
    private String artistClipped;

    private long timeSeconds = Long.MIN_VALUE;
    private long timeDuration = Long.MIN_VALUE;
    private String timeText;
    private float timeTextW;

    private Hud hud() {
        long now = System.currentTimeMillis();
        if (cachedHud == null || now - lastHudCheck > 5000) {
            cachedHud = Hud.getInstance();
            lastHudCheck = now;
        }
        return cachedHud;
    }

    private boolean showProgressBar() {
        Hud hud = hud();
        return hud == null || hud.mediaShowProgress.isValue();
    }

    private float firstButtonX(float panelX) {
        float areaX = panelX + TEXT_X;
        return showProgressBar() ? areaX : areaX + (TEXT_MAX_W - BTN_GROUP) * 0.5f;
    }

    private float buttonRowY(float panelY) {
        return panelY + ROW_Y;
    }

    private float barX(float panelX) {
        return panelX + TEXT_X + BTN_GROUP + BAR_GAP;
    }

    private float barW() {
        return WIDTH - PAD - TEXT_X - BTN_GROUP - BAR_GAP;
    }

    private boolean showVolumeControls() {
        Hud hud = hud();
        return hud == null || hud.mediaShowVolume.isValue();
    }

    private float volRowY(float panelY, int index) {
        return panelY + HEIGHT + VOL_TOP_PAD + index * (VOL_ROW_H + VOL_GAP);
    }

    private float volTrackX(float panelX) {
        return panelX + PAD + VOL_ICON + 3.5f;
    }

    private float volTrackW(float panelX) {
        return panelX + WIDTH - PAD - VOL_PCT - 2.5f - volTrackX(panelX);
    }

    public MediaPlayer() {
        super("MediaPlayer", Anchor.BOTTOM_LEFT, 20, 90, (int) WIDTH, (int) HEIGHT, true);
        startAnimation();
        startMediaThread();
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

    @Override
    public void tick() {
        boolean show = !"Closed".equalsIgnoreCase(currentStatus)
                && !"Stopped".equalsIgnoreCase(currentStatus)
                && !"Not Playing".equalsIgnoreCase(currentTitle)
                && !"None".equalsIgnoreCase(currentTitle)
                && !currentTitle.isEmpty();
        if (show || isChat(mc.currentScreen)) {
            updateVisibility(true);
        } else {
            updateVisibility(false);
        }
    }

    private void updateProgressAnimation(float dt) {
        long now = System.currentTimeMillis();
        if (seekingProgress && seekPreviewRatio >= 0f) {
            progress.snap(seekPreviewRatio);
        } else {
            long dur = currentDurationMs;
            float target = dur > 0L
                    ? Math.max(0f, Math.min(1f, interpolatedPosition(now) / (float) dur))
                    : 0f;
            progress.set(target);
            progress.update(dt);
        }
        for (Spring spring : btnHover) spring.update(dt);
    }

    private long interpolatedPosition(long now) {
        long pos = currentPositionMs;
        if (!seekingProgress && "Playing".equalsIgnoreCase(currentStatus) && positionUpdatedAtMs > 0L) {
            pos += now - positionUpdatedAtMs;
        }
        if (currentDurationMs > 0L && pos > currentDurationMs) {
            pos = currentDurationMs;
        }
        return Math.max(0L, pos);
    }

    private void updateAlbumArt() {
        long now = System.currentTimeMillis();
        if (now - lastAlbumPollTime < ALBUM_ART_POLL_MS) {
            return;
        }
        triggerAlbumArtRefresh();
    }

    private static void triggerAlbumArtRefresh() {
        lastAlbumPollTime = System.currentTimeMillis();
        if (!albumPollRunning.compareAndSet(false, true)) {
            return;
        }
        try {
            ALBUM_WORKER.execute(MediaPlayer::pollAlbumArt);
        } catch (Throwable ignored) {
            albumPollRunning.set(false);
        }
    }

    private static void pollAlbumArt() {
        try {
            File albumArt = getAlbumArtFile();
            if (!albumArt.exists() || albumArt.length() <= 0) {
                missingFilePolls++;
                if (missingFilePolls > 2) {
                    albumArtTexId = null;
                    loadedSignature = 0L;
                }
                return;
            }

            missingFilePolls = 0;
            byte[] bytes = java.nio.file.Files.readAllBytes(albumArt.toPath());
            if (bytes.length <= 0) {
                return;
            }

            long signature = artworkSignature(bytes);
            if (signature == loadedSignature && albumArtTexId != null) {
                return;
            }

            net.minecraft.client.texture.NativeImage image = decodeArtwork(bytes);
            if (image == null) {
                return;
            }

            if (!hasVisiblePixels(image)) {
                image.close();
                albumArtTexId = null;
                loadedSignature = signature;
                return;
            }

            loadedSignature = signature;
            net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
            client.execute(() -> uploadArtwork(client, image));
        } catch (Exception ignored) {
        } finally {
            albumPollRunning.set(false);
        }
    }

    private static long artworkSignature(byte[] bytes) {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(bytes, 0, bytes.length);
        return (crc.getValue() << 24) ^ bytes.length;
    }

    private static void uploadArtwork(net.minecraft.client.MinecraftClient client,
                                      net.minecraft.client.texture.NativeImage image) {
        net.minecraft.client.texture.NativeImageBackedTexture texture = null;
        try {
            texture = new net.minecraft.client.texture.NativeImageBackedTexture(() -> "axelotol_album", image);
            client.getTextureManager().registerTexture(ALBUM_ART_TEXTURE_ID, texture);
            albumArtTexId = ALBUM_ART_TEXTURE_ID;
        } catch (Throwable failure) {
            albumArtTexId = null;
            loadedSignature = 0L;
            if (texture != null) {
                try {
                    texture.close();
                } catch (Throwable ignored) {
                }
            } else {
                try {
                    image.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static net.minecraft.client.texture.NativeImage decodeArtwork(byte[] bytes) {
        try (java.io.ByteArrayInputStream in = new java.io.ByteArrayInputStream(bytes)) {
            net.minecraft.client.texture.NativeImage direct =
                    net.minecraft.client.texture.NativeImage.read(in);
            if (direct != null) return direct;
        } catch (Throwable ignored) {
        }
        try {
            java.awt.image.BufferedImage buffered =
                    javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            if (buffered == null) return null;
            int width = buffered.getWidth();
            int height = buffered.getHeight();
            if (width < 4 || height < 4) return null;
            boolean hasAlpha = buffered.getColorModel().hasAlpha();
            net.minecraft.client.texture.NativeImage image =
                    new net.minecraft.client.texture.NativeImage(width, height, false);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = buffered.getRGB(x, y);
                    image.setColorArgb(x, y, hasAlpha ? argb : (argb | 0xFF000000));
                }
            }
            return image;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean hasVisiblePixels(net.minecraft.client.texture.NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width < 4 || height < 4) return false;
        int stepX = Math.max(1, width / 16);
        int stepY = Math.max(1, height / 16);
        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {
                if (((image.getColorArgb(x, y) >>> 24) & 0xFF) > 8) return true;
            }
        }
        return false;
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        float x = Math.round(getX());
        float y = Math.round(getY());

        double mx = -1e4, my = -1e4;
        if (isChatEditMode()) {
            var window = mc.getWindow();
            if (window != null && window.getWidth() > 0 && window.getHeight() > 0) {
                mx = mc.mouse.getX() * (double) Render2D.getFixedScaledWidth() / (double) window.getWidth();
                my = mc.mouse.getY() * (double) Render2D.getFixedScaledHeight() / (double) window.getHeight();
            }
        } else if (draggingSysVol || draggingAppVol || seekingProgress) {
            draggingSysVol = false;
            draggingAppVol = false;
            seekingProgress = false;
            seekPreviewRatio = -1f;
        }

        long now = System.currentTimeMillis();
        float dt = lastRenderFrameMs == 0L ? 0.016f : Math.min(0.05f, (now - lastRenderFrameMs) / 1000f);
        lastRenderFrameMs = now;

        boolean showVolume = showVolumeControls();
        boolean overBase = mx >= x && mx <= x + WIDTH && my >= y && my <= y + HEIGHT;
        boolean overExpanded = showVolume && (reveal.get() > 0.01f || draggingSysVol || draggingAppVol)
                && mx >= x && mx <= x + WIDTH && my >= y && my <= y + HEIGHT + EXTRA_H + 3f;
        boolean overCard = overBase || overExpanded || draggingSysVol || draggingAppVol;
        float hoverReveal = reveal.set(showVolume && overCard ? 1f : 0f).update(dt);
        updateProgressAnimation(dt);

        float extraH = EXTRA_H * hoverReveal;
        float cardH = HEIGHT + extraH;
        setWidth((int) WIDTH);
        setHeight((int) Math.ceil(cardH));

        updateAlbumArt();

        HudKit.plate(x, y, WIDTH, cardH, alpha, RADIUS);

        float artX = x + PAD;
        float artY = y + (HEIGHT - ART_SIZE) * 0.5f;
        Identifier texId = albumArtTexId;
        if (texId != null) {
            Render2D.texture(texId, artX, artY, ART_SIZE, ART_SIZE, 0f, ART_RADIUS, UiTheme.sheen(alpha));
        } else {
            Ui.fill(artX, artY, ART_SIZE, ART_SIZE, ART_RADIUS, UiTheme.lift(HudKit.fade(alpha, 0.07f)));
            Icon.MUSIC.drawInBox(artX, artY, ART_SIZE, ART_SIZE, 10f, UiTheme.iconOn(HudKit.fade(alpha, 0.8f)));
        }

        float textX = x + TEXT_X;
        String title = currentTitle;
        if (title != timeTitle) {
            timeTitle = title;
            timeTitleW = Ui.titleWidth(title, HudKit.TEXT);
        }
        if (timeTitleW > TEXT_MAX_W) {
            updateTitleScroll(timeTitleW);
            HudKit.clipStart(textX, y, TEXT_MAX_W, HEIGHT);
            Ui.title(title, textX - titleScrollOffset, y + TITLE_Y, HudKit.TEXT, UiTheme.text(alpha));
            HudKit.clipEnd();
        } else {
            titleScrollOffset = 0f;
            Ui.title(title, textX, y + TITLE_Y, HudKit.TEXT, UiTheme.text(alpha));
        }

        String artist = currentArtist.isEmpty() ? "Windows Media" : currentArtist;
        long duration = currentDurationMs;
        float artistMaxW = TEXT_MAX_W;
        if (duration > 0L) {
            long posMs = (seekingProgress && seekPreviewRatio >= 0f)
                    ? (long) (duration * seekPreviewRatio)
                    : interpolatedPosition(System.currentTimeMillis());
            long position = posMs / 1000L;
            if (position != timeSeconds || duration != timeDuration) {
                timeSeconds = position;
                timeDuration = duration;
                timeText = formatTime(position * 1000L) + " / " + formatTime(duration);
                timeTextW = HudKit.w(timeText, HudKit.LABEL);
            }
            artistMaxW = TEXT_MAX_W - timeTextW - 3.5f;
            HudKit.text(timeText, x + WIDTH - PAD - timeTextW, y + META_Y + 0.3f, HudKit.LABEL,
                    UiTheme.textGhost(alpha));
        }
        float artistLimit = Math.max(10f, artistMaxW);
        if (artist != artistSource || artistLimit != artistMaxWidth) {
            artistSource = artist;
            artistMaxWidth = artistLimit;
            artistClipped = HudKit.clip(artist, artistLimit, HudKit.LABEL);
        }
        HudKit.text(artistClipped, textX, y + META_Y, HudKit.LABEL, UiTheme.textGhost(alpha));

        drawProgressBar(x, y, alpha, mx, my);

        boolean isPlaying = "Playing".equalsIgnoreCase(currentStatus);
        float btnY = buttonRowY(y);
        float first = firstButtonX(x);

        drawControl(0, first, btnY, Icon.MEDIA_PREV, alpha, mx, my, false);
        drawControl(1, first + BTN + BTN_GAP, btnY, isPlaying ? Icon.MEDIA_PAUSE : Icon.MEDIA_PLAY, alpha, mx, my, true);
        drawControl(2, first + (BTN + BTN_GAP) * 2f, btnY, Icon.MEDIA_NEXT, alpha, mx, my, false);

        if (showVolume && hoverReveal > VOL_SHOW) {
            int volAlpha = HudKit.fade(alpha, Ease.clamp01((hoverReveal - VOL_SHOW) / (1f - VOL_SHOW)));
            requestVolumes(now);
            HudKit.clipStart(x, y + HEIGHT, WIDTH, extraH);
            Ui.divider(x + PAD, y + HEIGHT, WIDTH - PAD * 2f, volAlpha);
            drawVolumeRow(x, volRowY(y, 0), false, systemVolume, systemVolume >= 0f, draggingSysVol, mx, my, volAlpha);
            drawVolumeRow(x, volRowY(y, 1), true, appVolume, appVolumeAvailable, draggingAppVol, mx, my, volAlpha);
            HudKit.clipEnd();
        }
    }

    private void drawVolumeRow(float panelX, float rowY, boolean app, float value, boolean available,
                               boolean active, double mx, double my, int alpha) {
        float iconX = panelX + PAD;
        float iconY = rowY + (VOL_ROW_H - VOL_ICON) * 0.5f;
        int iconColor = available ? UiTheme.iconOn(HudKit.fade(alpha, 0.85f)) : UiTheme.icon(HudKit.fade(alpha, 0.5f));
        Identifier texId = app ? albumArtTexId : null;
        if (!app) {
            Icon.MEDIA_VOLUME.drawInRow(iconX, rowY, VOL_ROW_H, VOL_ICON, iconColor);
        } else if (texId != null) {
            Render2D.texture(texId, iconX, iconY, VOL_ICON, VOL_ICON, 0f, 1.5f,
                    UiTheme.sheen(HudKit.fade(alpha, available ? 1f : 0.45f)));
        } else {
            Ui.fill(iconX, iconY, VOL_ICON, VOL_ICON, 1.5f, UiTheme.lift(HudKit.fade(alpha, 0.09f)));
            Icon.MEDIA_PLAY.drawInBox(iconX, iconY, VOL_ICON, VOL_ICON, 4.4f, iconColor);
        }

        float trackX = volTrackX(panelX);
        float trackW = volTrackW(panelX);
        float trackY = rowY + (VOL_ROW_H - 2.2f) * 0.5f;
        if (!available) {
            Ui.sliderTrack(trackX, trackY, trackW, 2.2f, 0f, HudKit.fade(alpha, 0.35f));
            return;
        }
        boolean hovered = mx >= trackX - 2 && mx <= trackX + trackW + 2 && my >= rowY - 1 && my <= rowY + VOL_ROW_H + 1;
        float ratio = Ease.clamp01(value);
        Ui.sliderTrack(trackX, trackY, trackW, 2.2f, ratio, alpha);
        Ui.sliderKnob(trackX + trackW * ratio, trackY + 1.1f, (active || hovered) ? 3.4f : 2.8f, alpha,
                active ? 1f : 0f);
        HudKit.rightRow(HudKit.percent(ratio), panelX + WIDTH - PAD, rowY, VOL_ROW_H, HudKit.LABEL,
                UiTheme.textGhost(HudKit.fade(alpha, active || hovered ? 1f : 0.8f)));
    }

    private void drawControl(int index, float bx, float by, Icon glyph, int alpha,
                             double mx, double my, boolean primary) {
        boolean hovered = mx >= bx && mx <= bx + BTN && my >= by && my <= by + BTN;
        btnHover[index].toward(hovered);
        float emphasis = btnHover[index].get();

        if (!primary) {
            if (emphasis > 0.01f) Ui.hover(bx, by, BTN, BTN, BTN_R, alpha, emphasis);
            glyph.drawInBox(bx, by, BTN, BTN, BTN_ICON,
                    UiTheme.mix(UiTheme.textFaint(alpha), UiTheme.text(alpha), emphasis));
            return;
        }
        Render2D.pushTransform(0f, 0f, bx + BTN * 0.5f, by + BTN * 0.5f, 1f + 0.07f * emphasis);
        Ui.activeFill(bx, by, BTN, BTN, BTN_R, alpha);
        glyph.drawInBox(bx, by, BTN, BTN, BTN_ICON - 0.4f, UiTheme.onAccent(alpha));
        Render2D.popTransform();
    }

    private void drawProgressBar(float panelX, float panelY, int alpha, double mx, double my) {
        if (!showProgressBar()) return;
        float barX = barX(panelX);
        float barY = panelY + ROW_Y + (ROW_H - BAR_H) * 0.5f;
        float barW = barW();

        float ratio = Ease.clamp01(seekingProgress && seekPreviewRatio >= 0f ? seekPreviewRatio : progress.get());
        boolean active = seekingProgress || (mx >= barX - 2 && mx <= barX + barW + 2
                && my >= barY - 3.5 && my <= barY + BAR_H + 3.5);

        Ui.sliderTrack(barX, barY, barW, BAR_H, ratio, alpha);
        Ui.sliderKnob(barX + barW * ratio, barY + BAR_H * 0.5f, active ? 3.8f : 3f, alpha, active ? 1f : 0f);
    }

    private float progressRatioAt(double mouseX, float panelX) {
        return (float) ((mouseX - barX(panelX)) / barW());
    }

    private boolean isProgressHit(double mouseX, double mouseY, float panelX, float panelY) {
        float barX = barX(panelX);
        float barY = panelY + ROW_Y + (ROW_H - BAR_H) * 0.5f;
        float barW = barW();
        return mouseX >= barX - 3 && mouseX <= barX + barW + 3
                && mouseY >= barY - 4 && mouseY <= barY + BAR_H + 4;
    }

    private static String formatTime(long ms) {
        if (ms < 0L) ms = 0L;
        long totalSec = ms / 1000L;
        long min = totalSec / 60L;
        long sec = totalSec % 60L;
        return min + ":" + (sec < 10 ? "0" : "") + sec;
    }

    private void updateTitleScroll(float fullWidth) {
        long now = System.currentTimeMillis();
        if (lastScrollTime == 0L) {
            lastScrollTime = now;
            scrollPauseUntil = now + 1500;
            return;
        }
        if (now < scrollPauseUntil) {
            lastScrollTime = now;
            return;
        }

        float maxOff = fullWidth - TEXT_MAX_W;
        float dt = Math.min(0.05f, (now - lastScrollTime) / 1000f);
        lastScrollTime = now;

        float speed = 18.0f;
        if (titleScrollForward) {
            titleScrollOffset += speed * dt;
            if (titleScrollOffset >= maxOff) {
                titleScrollOffset = maxOff;
                titleScrollForward = false;
                scrollPauseUntil = now + 1400;
                lastScrollTime = now;
            }
        } else {
            titleScrollOffset -= speed * dt;
            if (titleScrollOffset <= 0) {
                titleScrollOffset = 0;
                titleScrollForward = true;
                scrollPauseUntil = now + 1500;
                lastScrollTime = now;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible() || button != 0) return false;
        float rx = getX(), ry = getY();

        float first = firstButtonX(rx);
        float second = first + BTN + BTN_GAP;
        float third = first + (BTN + BTN_GAP) * 2f;
        float btnY = buttonRowY(ry);
        if (showProgressBar() && isProgressHit(mouseX, mouseY, rx, ry)) {
            seekingProgress = true;
            seekPreviewRatio = Ease.clamp01(progressRatioAt(mouseX, rx));
            progress.snap(seekPreviewRatio);
            return true;
        }

        if (mouseX >= first - 1 && mouseX <= first + BTN && mouseY >= btnY - 1 && mouseY <= btnY + BTN) {
            sendMediaCommand("Prev"); return true;
        }
        if (mouseX >= second - 1 && mouseX <= second + BTN && mouseY >= btnY - 1 && mouseY <= btnY + BTN) {
            sendMediaCommand("PlayPause"); return true;
        }
        if (mouseX >= third - 1 && mouseX <= third + BTN && mouseY >= btnY - 1 && mouseY <= btnY + BTN) {
            sendMediaCommand("Next"); return true;
        }

        if (showVolumeControls() && reveal.get() > VOL_SHOW) {
            float trackX = volTrackX(rx);
            float trackW = volTrackW(rx);
            if (rowHit(mouseX, mouseY, trackX, trackW, volRowY(ry, 0))) {
                draggingSysVol = true;
                sendVolume(true, volumeRatioAt(mouseX, trackX, trackW));
                return true;
            }
            if (appVolumeAvailable && rowHit(mouseX, mouseY, trackX, trackW, volRowY(ry, 1))) {
                draggingAppVol = true;
                sendVolume(false, volumeRatioAt(mouseX, trackX, trackW));
                return true;
            }
        }
        return false;
    }

    private boolean rowHit(double mouseX, double mouseY, float trackX, float trackW, float rowY) {
        return mouseX >= trackX - 2 && mouseX <= trackX + trackW + 2 && mouseY >= rowY - 1.5 && mouseY <= rowY + VOL_ROW_H + 1.5;
    }

    private float volumeRatioAt(double mouseX, float trackX, float trackW) {
        return Ease.clamp01((float) ((mouseX - trackX) / trackW));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (!visible() || button != 0) return false;
        if (seekingProgress) {
            seekPreviewRatio = Ease.clamp01(progressRatioAt(mouseX, getX()));
            progress.snap(seekPreviewRatio);
            return true;
        }
        if (draggingSysVol || draggingAppVol) {
            float ratio = volumeRatioAt(mouseX, volTrackX(getX()), volTrackW(getX()));
            long now = System.currentTimeMillis();
            if (now - lastVolSendMs >= 60L) {
                lastVolSendMs = now;
                sendVolume(draggingSysVol, ratio);
            } else if (draggingSysVol) {
                systemVolume = ratio;
            } else {
                appVolume = ratio;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (draggingSysVol || draggingAppVol) {
            sendVolume(draggingSysVol, draggingSysVol ? systemVolume : appVolume);
            draggingSysVol = false;
            draggingAppVol = false;
            return true;
        }
        if (!seekingProgress) return false;
        if (seekPreviewRatio >= 0f) {
            progress.snap(seekPreviewRatio);
            if (currentDurationMs > 0L) {
                long targetMs = (long) (currentDurationMs * seekPreviewRatio);
                currentPositionMs = targetMs;
                positionUpdatedAtMs = System.currentTimeMillis();
                seekTarget = targetMs;
                seekHold = positionUpdatedAtMs + 1200L;
                sendMediaCommand("Seek", String.valueOf(targetMs));
            }
        }
        seekingProgress = false;
        seekPreviewRatio = -1f;
        return true;
    }

    private static void startMediaThread() {
        if (threadStarted) return;
        threadStarted = true;

        Thread t = new Thread(() -> {
            try {
                File scriptFile = getMediaScriptFile();
                File parent = scriptFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                String albumArtPath = getAlbumArtFile().getAbsolutePath().replace('\\', '/');
                String albumArtTmpPath = new File(getAlbumArtFile().getParentFile(), "axelotol_album.tmp").getAbsolutePath().replace('\\', '/');
                try (FileWriter fw = new FileWriter(scriptFile, StandardCharsets.UTF_8)) {
                    fw.write("[Console]::OutputEncoding = [System.Text.Encoding]::UTF8\n" +
                            "try {\n" +
                            "    [void][System.Reflection.Assembly]::LoadWithPartialName(\"System.Runtime.WindowsRuntime\")\n" +
                            "} catch {}\n" +
                            "[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media, ContentType = WindowsRuntime] | Out-Null\n" +
                            "[Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage, ContentType = WindowsRuntime] | Out-Null\n" +
                            "$asyncOp = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()\n" +
                            "$asTaskMethod = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {\n" +
                            "    $_.Name -eq \"AsTask\" -and\n" +
                            "    $_.GetParameters().Count -eq 1 -and\n" +
                            "    $_.GetParameters()[0].ParameterType.Name.StartsWith(\"IAsyncOperation\")\n" +
                            "} | Select-Object -First 1\n" +
                            "$closedAsTask = $asTaskMethod.MakeGenericMethod([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])\n" +
                            "$closedAsTaskProps = $asTaskMethod.MakeGenericMethod([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])\n" +
                            "$closedAsTaskBool = $asTaskMethod.MakeGenericMethod([bool])\n" +
                            "$closedAsTaskStream = $asTaskMethod.MakeGenericMethod([Windows.Storage.Streams.IRandomAccessStreamWithContentType])\n" +
                            "$asStreamMethod = [System.IO.WindowsRuntimeStreamExtensions].GetMethods() | Where-Object {\n" +
                            "    $_.Name -eq \"AsStreamForRead\" -and $_.GetParameters().Count -eq 1\n" +
                            "} | Select-Object -First 1\n" +
                            "$task = $closedAsTask.Invoke($null, @($asyncOp))\n" +
                            "$manager = $task.Result\n" +
                            "try {\n" +
                            "$audioSrc = @'\n" +
                            "using System;\n" +
                            "using System.Collections.Concurrent;\n" +
                            "using System.Diagnostics;\n" +
                            "using System.Runtime.InteropServices;\n" +
                            "using System.Threading;\n" +
                            "public static class AxelotolAudio {\n" +
                            "    private static readonly ConcurrentQueue<string> Commands = new ConcurrentQueue<string>();\n" +
                            "    private static readonly AutoResetEvent CommandSignal = new AutoResetEvent(false);\n" +
                            "    private static bool pumpStarted;\n" +
                            "    public static void StartPump() {\n" +
                            "        if (pumpStarted) return;\n" +
                            "        pumpStarted = true;\n" +
                            "        var t = new Thread(() => {\n" +
                            "            string l;\n" +
                            "            while ((l = Console.In.ReadLine()) != null) {\n" +
                            "                Commands.Enqueue(l);\n" +
                            "                CommandSignal.Set();\n" +
                            "            }\n" +
                            "        });\n" +
                            "        t.IsBackground = true;\n" +
                            "        t.Start();\n" +
                            "    }\n" +
                            "    public static string NextCommand() {\n" +
                            "        string l;\n" +
                            "        return Commands.TryDequeue(out l) ? l : null;\n" +
                            "    }\n" +
                            "    public static bool WaitForCommand(int timeoutMs) {\n" +
                            "        if (!Commands.IsEmpty) return true;\n" +
                            "        return CommandSignal.WaitOne(timeoutMs);\n" +
                            "    }\n" +
                            "    [ComImport, Guid(\"BCDE0395-E52F-467C-8E3D-C4579291692E\")] private class Enumerator {}\n" +
                            "    private enum EDataFlow { eRender, eCapture, eAll }\n" +
                            "    private enum ERole { eConsole, eMultimedia, eCommunications }\n" +
                            "    [ComImport, Guid(\"A95664D2-9614-4F35-A746-DE8DB63617E6\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
                            "    private interface IMMDeviceEnumerator {\n" +
                            "        int NotImpl1();\n" +
                            "        int GetDefaultAudioEndpoint(EDataFlow dataFlow, ERole role, out IMMDevice ppDevice);\n" +
                            "    }\n" +
                            "    [ComImport, Guid(\"D666063F-1587-4E43-81F1-B948E807363F\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
                            "    private interface IMMDevice {\n" +
                            "        int Activate(ref Guid iid, int ctx, IntPtr activationParams, [MarshalAs(UnmanagedType.IUnknown)] out object ppInterface);\n" +
                            "    }\n" +
                            "    [ComImport, Guid(\"5CDF2C82-841E-4546-9722-0CF74078229A\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
                            "    private interface IAudioEndpointVolume {\n" +
                            "        int NotImpl1(); int NotImpl2(); int NotImpl3(); int NotImpl4();\n" +
                            "        int SetMasterVolumeLevelScalar(float level, ref Guid ctx);\n" +
                            "        int NotImpl6();\n" +
                            "        int GetMasterVolumeLevelScalar(out float level);\n" +
                            "    }\n" +
                            "    [ComImport, Guid(\"77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
                            "    private interface IAudioSessionManager2 {\n" +
                            "        int NotImpl1(); int NotImpl2();\n" +
                            "        int GetSessionEnumerator(out IAudioSessionEnumerator sessionEnum);\n" +
                            "    }\n" +
                            "    [ComImport, Guid(\"E2F5BB11-0570-40CA-ACDD-3AA01277DEE8\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
                            "    private interface IAudioSessionEnumerator {\n" +
                            "        int GetCount(out int count);\n" +
                            "        int GetSession(int index, out IAudioSessionControl2 session);\n" +
                            "    }\n" +
                            "    [ComImport, Guid(\"BFB7FF88-7239-4FC9-8FA2-07C950BE9C6D\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
                            "    private interface IAudioSessionControl2 {\n" +
                            "        int NotImpl1(); int NotImpl2(); int NotImpl3(); int NotImpl4(); int NotImpl5();\n" +
                            "        int NotImpl6(); int NotImpl7(); int NotImpl8(); int NotImpl9(); int NotImpl10(); int NotImpl11();\n" +
                            "        int GetProcessId(out uint pid);\n" +
                            "    }\n" +
                            "    [ComImport, Guid(\"87CE5498-68D6-44E5-9215-6DA47EF883D8\"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]\n" +
                            "    private interface ISimpleAudioVolume {\n" +
                            "        int SetMasterVolume(float level, ref Guid ctx);\n" +
                            "        int GetMasterVolume(out float level);\n" +
                            "    }\n" +
                            "    private static IMMDevice Speakers() {\n" +
                            "        var e = (IMMDeviceEnumerator)new Enumerator();\n" +
                            "        IMMDevice d; e.GetDefaultAudioEndpoint(EDataFlow.eRender, ERole.eMultimedia, out d);\n" +
                            "        return d;\n" +
                            "    }\n" +
                            "    public static float GetSystemVolume() {\n" +
                            "        try {\n" +
                            "            var iid = typeof(IAudioEndpointVolume).GUID; object o;\n" +
                            "            Speakers().Activate(ref iid, 0, IntPtr.Zero, out o);\n" +
                            "            float v; ((IAudioEndpointVolume)o).GetMasterVolumeLevelScalar(out v);\n" +
                            "            return v;\n" +
                            "        } catch { return -1f; }\n" +
                            "    }\n" +
                            "    public static void SetSystemVolume(float level) {\n" +
                            "        try {\n" +
                            "            var iid = typeof(IAudioEndpointVolume).GUID; object o;\n" +
                            "            Speakers().Activate(ref iid, 0, IntPtr.Zero, out o);\n" +
                            "            var ctx = Guid.Empty;\n" +
                            "            ((IAudioEndpointVolume)o).SetMasterVolumeLevelScalar(Math.Max(0f, Math.Min(1f, level)), ref ctx);\n" +
                            "        } catch {}\n" +
                            "    }\n" +
                            "    private static ISimpleAudioVolume FindSession(string keyword) {\n" +
                            "        try {\n" +
                            "            keyword = (keyword ?? \"\").ToLowerInvariant();\n" +
                            "            if (keyword.Length == 0) return null;\n" +
                            "            var iid = typeof(IAudioSessionManager2).GUID; object o;\n" +
                            "            Speakers().Activate(ref iid, 0, IntPtr.Zero, out o);\n" +
                            "            var mgr = (IAudioSessionManager2)o;\n" +
                            "            IAudioSessionEnumerator sessions; mgr.GetSessionEnumerator(out sessions);\n" +
                            "            int count; sessions.GetCount(out count);\n" +
                            "            for (int i = 0; i < count; i++) {\n" +
                            "                IAudioSessionControl2 ctl; sessions.GetSession(i, out ctl);\n" +
                            "                if (ctl == null) continue;\n" +
                            "                uint pid; ctl.GetProcessId(out pid);\n" +
                            "                string name = \"\";\n" +
                            "                try { name = Process.GetProcessById((int)pid).ProcessName.ToLowerInvariant(); } catch {}\n" +
                            "                if (name.Length > 0 && (name.Contains(keyword) || keyword.Contains(name))) return ctl as ISimpleAudioVolume;\n" +
                            "            }\n" +
                            "        } catch {}\n" +
                            "        return null;\n" +
                            "    }\n" +
                            "    public static float GetAppVolume(string keyword) {\n" +
                            "        var vol = FindSession(keyword);\n" +
                            "        if (vol == null) return -1f;\n" +
                            "        float v; vol.GetMasterVolume(out v);\n" +
                            "        return v;\n" +
                            "    }\n" +
                            "    public static void SetAppVolume(string keyword, float level) {\n" +
                            "        var vol = FindSession(keyword);\n" +
                            "        if (vol == null) return;\n" +
                            "        var ctx = Guid.Empty;\n" +
                            "        vol.SetMasterVolume(Math.Max(0f, Math.Min(1f, level)), ref ctx);\n" +
                            "    }\n" +
                            "}\n" +
                            "'@\n" +
                            "Add-Type -TypeDefinition $audioSrc -ErrorAction SilentlyContinue\n" +
                            "[AxelotolAudio]::StartPump()\n" +
                            "} catch {}\n" +
                            "function Get-ActiveSession {\n" +
                            "    $sessions = $manager.GetSessions()\n" +
                            "    if ($sessions -eq $null -or $sessions.Count -eq 0) { return $null }\n" +
                            "    foreach ($s in $sessions) {\n" +
                            "        $st = \"Closed\"\n" +
                            "        try { $st = $s.GetPlaybackInfo().PlaybackStatus.ToString() } catch {}\n" +
                            "        if ($st -eq \"Playing\") { return $s }\n" +
                            "    }\n" +
                            "    foreach ($s in $sessions) {\n" +
                            "        if ($s.SourceAppId -ne $null -and $s.SourceAppId.ToLower().Contains(\"spotify\")) {\n" +
                            "            return $s\n" +
                            "        }\n" +
                            "    }\n" +
                            "    $cur = $manager.GetCurrentSession()\n" +
                            "    if ($cur -ne $null) { return $cur }\n" +
                            "    if ($sessions.Count -gt 0) { return $sessions[0] }\n" +
                            "    return $null\n" +
                            "}\n" +
                            "$script:burstUntil = [int64]0\n" +
                            "function Drain-Commands {\n" +
                            "try {\n" +
                            "    while ($true) {\n" +
                            "        $cmdLine = [AxelotolAudio]::NextCommand()\n" +
                            "        if ($cmdLine -eq $null) { break }\n" +
                            "        try {\n" +
                            "            $cp = $cmdLine.Split(' ')\n" +
                            "            $inv = [System.Globalization.CultureInfo]::InvariantCulture\n" +
                            "            if ($cp.Length -ge 2 -and $cp[0] -eq \"GETVOL\" -and $cp[1] -eq \"SYS\") {\n" +
                            "                Write-Output \"VOL|SYS|$([AxelotolAudio]::GetSystemVolume().ToString($inv))\"\n" +
                            "                [System.Console]::Out.Flush()\n" +
                            "            } elseif ($cp.Length -ge 3 -and $cp[0] -eq \"GETVOL\" -and $cp[1] -eq \"APP\") {\n" +
                            "                Write-Output \"VOL|APP|$($cp[2])|$([AxelotolAudio]::GetAppVolume($cp[2]).ToString($inv))\"\n" +
                            "                [System.Console]::Out.Flush()\n" +
                            "            } elseif ($cp.Length -ge 3 -and $cp[0] -eq \"SETVOL\" -and $cp[1] -eq \"SYS\") {\n" +
                            "                [AxelotolAudio]::SetSystemVolume([float]::Parse($cp[2], $inv))\n" +
                            "            } elseif ($cp.Length -ge 4 -and $cp[0] -eq \"SETVOL\" -and $cp[1] -eq \"APP\") {\n" +
                            "                [AxelotolAudio]::SetAppVolume($cp[2], [float]::Parse($cp[3], $inv))\n" +
                            "            } elseif ($cp.Length -ge 2 -and $cp[0] -eq \"CMD\") {\n" +
                            "                $targetSession = Get-ActiveSession\n" +
                            "                if ($targetSession -eq $null -and $cp[1] -eq \"PlayPause\") {\n" +
                            "                    try { Start-Process \"spotify:\" -WindowStyle Minimized } catch {}\n" +
                            "                } elseif ($targetSession -ne $null) {\n" +
                            "                    $op = $null\n" +
                            "                    if ($cp[1] -eq \"Next\") { $op = $targetSession.TrySkipNextAsync() }\n" +
                            "                    elseif ($cp[1] -eq \"Prev\") { $op = $targetSession.TrySkipPreviousAsync() }\n" +
                            "                    elseif ($cp[1] -eq \"PlayPause\") { $op = $targetSession.TryTogglePlayPauseAsync() }\n" +
                            "                    elseif ($cp[1] -eq \"Seek\" -and $cp.Length -ge 3) {\n" +
                            "                        $ticks = [int64]$cp[2] * 10000\n" +
                            "                        $op = $targetSession.TryChangePlaybackPositionAsync($ticks)\n" +
                            "                    }\n" +
                            "                    if ($op -ne $null) {\n" +
                            "                        try { [void]$closedAsTaskBool.Invoke($null, @($op)).Wait(250) } catch {}\n" +
                            "                    }\n" +
                            "                }\n" +
                            "                $script:burstUntil = [DateTime]::UtcNow.Ticks + 6000000\n" +
                            "            }\n" +
                            "        } catch {}\n" +
                            "    }\n" +
                            "} catch {}\n" +
                            "}\n" +
                            "$lastStatus = \"\"\n" +
                            "$lastThumbKey = \"\"\n" +
                            "$thumbRefreshAt = [int64]0\n" +
                            "$thumbRetries = 0\n" +
                            "while ($true) {\n" +
                            "    Drain-Commands\n" +
                            "    try {\n" +
                            "        $session = Get-ActiveSession\n" +
                            "        if ($session -eq $null) {\n" +
                            "            if ($lastStatus -ne \"NONE\") {\n" +
                            "                Write-Output \"MEDIA|NONE|NONE|NONE\"\n" +
                            "                [System.Console]::Out.Flush()\n" +
                            "                $lastStatus = \"NONE\"\n" +
                            "            }\n" +
                            "            $lastThumbKey = \"\"\n" +
                            "            $thumbRefreshAt = [int64]0\n" +
                            "            $thumbRetries = 0\n" +
                            "            if (Test-Path \"" + albumArtPath + "\") {\n" +
                            "                Remove-Item \"" + albumArtPath + "\" -ErrorAction SilentlyContinue\n" +
                            "                Write-Output \"ART|NONE\"\n" +
                            "                [System.Console]::Out.Flush()\n" +
                            "            }\n" +
                            "        } else {\n" +
                            "            $appKeyword = \"\"\n" +
                            "            try {\n" +
                            "                $srcLower = $session.SourceAppId.ToLower()\n" +
                            "                if ($srcLower.Contains(\"spotify\")) { $appKeyword = \"spotify\" }\n" +
                            "                else { $appKeyword = ($srcLower -split '[^a-z0-9]')[0] }\n" +
                            "            } catch {}\n" +
                            "            $propsOp = $session.TryGetMediaPropertiesAsync()\n" +
                            "            $props = $closedAsTaskProps.Invoke($null, @($propsOp)).Result\n" +
                            "            $status = \"Closed\"\n" +
                            "            try { $status = $session.GetPlaybackInfo().PlaybackStatus.ToString() } catch {}\n" +
                            "            $title = \"Unknown Title\"\n" +
                            "            $artist = \"Unknown Artist\"\n" +
                            "            if ($props -ne $null) {\n" +
                            "                if ($props.Title -ne $null -and $props.Title -ne \"\") { $title = $props.Title }\n" +
                            "                if ($props.Artist -ne $null -and $props.Artist -ne \"\") { $artist = $props.Artist }\n" +
                            "            }\n" +
                            "            $posMs = 0\n" +
                            "            $durMs = 0\n" +
                            "            try {\n" +
                            "                $tl = $session.GetTimelineProperties()\n" +
                            "                if ($tl -ne $null) {\n" +
                            "                    $startMs = [int64]$tl.StartTime.TotalMilliseconds\n" +
                            "                    $endMs = [int64]$tl.EndTime.TotalMilliseconds\n" +
                            "                    $posMs = [int64]$tl.Position.TotalMilliseconds - $startMs\n" +
                            "                    $durMs = [Math]::Max(0, $endMs - $startMs)\n" +
                            "                    if ($durMs -gt 0 -and $posMs -gt $durMs) { $posMs = $durMs }\n" +
                            "                    if ($posMs -lt 0) { $posMs = 0 }\n" +
                            "                }\n" +
                            "            } catch {}\n" +
                            "            Write-Output \"MEDIA|$title|$artist|$status|$posMs|$durMs|$appKeyword\"\n" +
                            "            [System.Console]::Out.Flush()\n" +
                            "            $lastStatus = $status\n" +
                            "            $trackKey = \"$appKeyword|$title|$artist\"\n" +
                            "            $nowTicks = [DateTime]::UtcNow.Ticks\n" +
                            "            $trackChanged = ($trackKey -ne $lastThumbKey)\n" +
                            "            $dueRefresh = ($thumbRefreshAt -gt 0 -and $nowTicks -ge $thumbRefreshAt)\n" +
                            "            if ($trackChanged -or $dueRefresh) {\n" +
                            "                $hasThumbnail = $false\n" +
                            "                if ($props -ne $null -and $props.Thumbnail -ne $null) {\n" +
                            "                    try {\n" +
                            "                        $openOp = $props.Thumbnail.OpenReadAsync()\n" +
                            "                        $stream = $closedAsTaskStream.Invoke($null, @($openOp)).Result\n" +
                            "                        if ($stream -ne $null) {\n" +
                            "                            $netStream = $asStreamMethod.Invoke($null, @($stream))\n" +
                            "                            if ($netStream -ne $null) {\n" +
                            "                                $tmpFile = \"" + albumArtTmpPath + "\"\n" +
                            "                                $fileStream = $null\n" +
                            "                                try {\n" +
                            "                                    $fileStream = [System.IO.File]::Create($tmpFile)\n" +
                            "                                    $netStream.CopyTo($fileStream)\n" +
                            "                                } finally {\n" +
                            "                                    if ($fileStream -ne $null) { $fileStream.Close() }\n" +
                            "                                    $netStream.Close()\n" +
                            "                                }\n" +
                            "                                Move-Item -Path $tmpFile -Destination \"" + albumArtPath + "\" -Force\n" +
                            "                                $hasThumbnail = $true\n" +
                            "                            }\n" +
                            "                        }\n" +
                            "                    } catch {}\n" +
                            "                }\n" +
                            "                if ($hasThumbnail) {\n" +
                            "                    Write-Output \"ART|UPDATED\"\n" +
                            "                    [System.Console]::Out.Flush()\n" +
                            "                } else {\n" +
                            "                    if (Test-Path \"" + albumArtPath + "\") { Remove-Item \"" + albumArtPath + "\" -ErrorAction SilentlyContinue }\n" +
                            "                    Write-Output \"ART|NONE\"\n" +
                            "                    [System.Console]::Out.Flush()\n" +
                            "                }\n" +
                            "                if ($trackChanged) {\n" +
                            "                    $lastThumbKey = $trackKey\n" +
                            "                    $thumbRefreshAt = $nowTicks + 7000000\n" +
                            "                    $thumbRetries = if ($hasThumbnail) { 0 } else { 2 }\n" +
                            "                } else {\n" +
                            "                    if ($hasThumbnail -or $thumbRetries -le 0) {\n" +
                            "                        $thumbRefreshAt = [int64]0\n" +
                            "                    } else {\n" +
                            "                        $thumbRetries--\n" +
                            "                        $thumbRefreshAt = $nowTicks + 7000000\n" +
                            "                    }\n" +
                            "                }\n" +
                            "            }\n" +
                            "        }\n" +
                            "    } catch {\n" +
                            "        Write-Output \"MEDIA|NONE|NONE|NONE\"\n" +
                            "        [System.Console]::Out.Flush()\n" +
                            "    }\n" +
                            "    $waitMs = if ([DateTime]::UtcNow.Ticks -lt $script:burstUntil) { 40 } else { 120 }\n" +
                            "    try { [void][AxelotolAudio]::WaitForCommand($waitMs) } catch { Start-Sleep -Milliseconds $waitMs }\n" +
                            "}\n");
                }

                ProcessBuilder pb = new ProcessBuilder("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", scriptFile.getAbsolutePath());
                pb.redirectErrorStream(true);
                powerShellProcess = pb.start();
                mediaStdin = new BufferedWriter(new OutputStreamWriter(powerShellProcess.getOutputStream(), StandardCharsets.UTF_8));

                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    Process p = powerShellProcess;
                    if (p != null && p.isAlive()) p.destroyForcibly();
                }));

                try (BufferedReader reader = new BufferedReader(new InputStreamReader(powerShellProcess.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("MEDIA|")) {
                            String[] parts = line.split("\\|", 7);
                            if (parts.length >= 4) {
                                String title = parts[1];
                                String artist = parts[2];
                                String status = parts[3];
                                long posMs = 0L;
                                long durMs = 0L;
                                if (parts.length >= 6) {
                                    try { posMs = Long.parseLong(parts[4]); } catch (Exception ignored) {}
                                    try { durMs = Long.parseLong(parts[5]); } catch (Exception ignored) {}
                                }
                                currentSourceApp = parts.length >= 7 ? parts[6] : "";
                                if ("NONE".equals(title)) {
                                    currentTitle = "Not Playing";
                                    currentArtist = "";
                                    currentStatus = "Closed";
                                    currentPositionMs = 0L;
                                    currentDurationMs = 0L;
                                    positionUpdatedAtMs = 0L;
                                } else {
                                    currentTitle = title;
                                    currentArtist = artist;
                                    currentStatus = status;
                                    long pos = Math.max(0L, posMs);
                                    long at = System.currentTimeMillis();
                                    if (at < seekHold && Math.abs(pos - seekTarget) > 1500L) pos = seekTarget;
                                    currentPositionMs = pos;
                                    currentDurationMs = Math.max(0L, durMs);
                                    positionUpdatedAtMs = at;
                                }
                            }
                        } else if (line.startsWith("ART|")) {
                            if ("ART|NONE".equals(line)) {
                                albumArtTexId = null;
                                loadedSignature = 0L;
                            } else {
                                triggerAlbumArtRefresh();
                            }
                        } else if (line.startsWith("VOL|")) {
                            String[] parts = line.split("\\|");
                            boolean locked = System.currentTimeMillis() < volLock;
                            if (parts.length >= 3 && "SYS".equals(parts[1])) {
                                if (!locked) {
                                    try { systemVolume = Float.parseFloat(parts[2]); } catch (Exception ignored) {}
                                }
                            } else if (parts.length >= 4 && "APP".equals(parts[1])) {
                                try {
                                    float v = Float.parseFloat(parts[3]);
                                    appVolumeAvailable = v >= 0f;
                                    if (appVolumeAvailable && !locked) appVolume = v;
                                } catch (Exception ignored) {}
                            }
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                threadStarted = false;
            }
        }, "Axelotol-MediaPlayer-Thread");
        t.setDaemon(true);
        t.start();
    }

    private static void writeMediaCommand(String line) {
        BufferedWriter writer = mediaStdin;
        if (writer == null) return;
        try {
            synchronized (writer) {
                writer.write(line);
                writer.newLine();
                writer.flush();
            }
        } catch (Exception ignored) {}
    }

    private static String sourceKeyword() {
        String app = currentSourceApp;
        return app == null || app.isEmpty() ? "spotify" : app;
    }

    private void requestVolumes(long now) {
        if (draggingSysVol || draggingAppVol || now < volLock) return;
        if (now - lastVolRequestAt < 900L) return;
        lastVolRequestAt = now;
        writeMediaCommand("GETVOL SYS");
        writeMediaCommand("GETVOL APP " + sourceKeyword());
    }

    private void sendVolume(boolean sys, float value) {
        float level = Ease.clamp01(value);
        volLock = System.currentTimeMillis() + 700L;
        if (sys) {
            systemVolume = level;
            writeMediaCommand("SETVOL SYS " + level);
        } else {
            appVolume = level;
            writeMediaCommand("SETVOL APP " + sourceKeyword() + " " + level);
        }
    }

    private static void sendMediaCommand(String cmd) {
        sendMediaCommand(cmd, null);
    }

    private static void sendMediaCommand(String cmd, String arg) {
        if (cmd == null || cmd.isEmpty()) return;
        writeMediaCommand(arg != null && !arg.isEmpty() ? "CMD " + cmd + " " + arg : "CMD " + cmd);
    }

    @Override
    public String getDisplayName() {
        return "Media Player";
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = hud();
        if (hud == null) return List.of();
        return List.of(
                new HudSetting("Полоса времени",
                        () -> hud.mediaShowProgress.isValue(), hud.mediaShowProgress::setValue),
                new HudSetting("Громкость по наведению",
                        () -> hud.mediaShowVolume.isValue(), hud.mediaShowVolume::setValue)
        );
    }
}
