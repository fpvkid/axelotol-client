package axelotol.util.render.studio;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.texture.NativeImage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class AnimatedTexture {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final List<PixelCanvas> frames = new ArrayList<>();
    private final List<int[]> sequence = new ArrayList<>();
    private int frameW;
    private int frameH;
    private int activeFrame = 0;
    private int frametime = 2;
    private boolean interpolate = false;
    private boolean hasMeta = false;
    private JsonObject rawMeta;
    private boolean structureDirty = false;
    private int originalFrameCount = 1;

    private AnimatedTexture(int frameW, int frameH) {
        this.frameW = Math.max(1, Math.min(512, frameW));
        this.frameH = Math.max(1, Math.min(512, frameH));
    }

    public static AnimatedTexture empty(int w, int h) {
        AnimatedTexture tex = new AnimatedTexture(w, h);
        tex.frames.add(new PixelCanvas(tex.frameW, tex.frameH));
        tex.originalFrameCount = 1;
        tex.rebuildDefaultSequence();
        return tex;
    }

    public static AnimatedTexture fromImage(NativeImage img, String mcmetaJson, boolean allowStripFallback) {
        if (img == null) return empty(16, 16);
        int imgW = Math.max(1, img.getWidth());
        int imgH = Math.max(1, img.getHeight());

        JsonObject parsedMeta = null;
        JsonObject animObj = null;
        if (mcmetaJson != null && !mcmetaJson.isBlank()) {
            try {
                JsonElement el = JsonParser.parseString(mcmetaJson);
                if (el != null && el.isJsonObject()) {
                    parsedMeta = el.getAsJsonObject();
                    if (parsedMeta.has("animation") && parsedMeta.get("animation").isJsonObject()) {
                        animObj = parsedMeta.getAsJsonObject("animation");
                    }
                }
            } catch (Exception ignored) {
            }
        }

        int fw = imgW;
        int fh = imgH;
        int ft = 2;
        boolean interp = false;
        boolean animatedDetected = false;

        if (animObj != null) {
            animatedDetected = true;
            ft = animObj.has("frametime") && animObj.get("frametime").isJsonPrimitive()
                    ? Math.clamp(animObj.get("frametime").getAsInt(), 1, 40)
                    : 1;
            interp = animObj.has("interpolate") && animObj.get("interpolate").isJsonPrimitive()
                    && animObj.get("interpolate").getAsBoolean();

            int metaW = animObj.has("width") && animObj.get("width").isJsonPrimitive()
                    ? animObj.get("width").getAsInt() : 0;
            int metaH = animObj.has("height") && animObj.get("height").isJsonPrimitive()
                    ? animObj.get("height").getAsInt() : 0;
            if (metaW > 0 && metaH > 0) {
                fw = Math.min(imgW, metaW);
                fh = Math.min(imgH, metaH);
            } else if (metaW > 0) {
                fw = Math.min(imgW, metaW);
                fh = fw;
            } else if (metaH > 0) {
                fh = Math.min(imgH, metaH);
                fw = imgW;
            } else if (imgH >= imgW && imgH % imgW == 0) {
                fw = imgW;
                fh = imgW;
            }
        } else if (allowStripFallback && imgH >= imgW * 3 && imgH % imgW == 0) {
            animatedDetected = true;
            fw = imgW;
            fh = imgW;
            ft = 2;
        }

        int count = animatedDetected ? Math.max(1, imgH / Math.max(1, fh)) : 1;
        AnimatedTexture tex = new AnimatedTexture(fw, fh);
        tex.frametime = ft;
        tex.interpolate = interp;
        tex.hasMeta = animObj != null || count > 1;
        tex.rawMeta = parsedMeta;
        tex.originalFrameCount = count;

        for (int i = 0; i < count; i++) {
            PixelCanvas frame = new PixelCanvas(fw, fh);
            frame.loadRegion(img, 0, i * fh, fw, fh);
            tex.frames.add(frame);
        }

        if (animObj != null && animObj.has("frames") && animObj.get("frames").isJsonArray()) {
            JsonArray arr = animObj.getAsJsonArray("frames");
            for (JsonElement item : arr) {
                if (item.isJsonPrimitive() && item.getAsJsonPrimitive().isNumber()) {
                    int idx = item.getAsInt();
                    if (idx >= 0 && idx < count) {
                        tex.sequence.add(new int[]{idx, ft});
                    }
                } else if (item.isJsonObject()) {
                    JsonObject fo = item.getAsJsonObject();
                    int idx = fo.has("index") ? fo.get("index").getAsInt() : -1;
                    int t = fo.has("time") ? Math.clamp(fo.get("time").getAsInt(), 1, 40) : ft;
                    if (idx >= 0 && idx < count) {
                        tex.sequence.add(new int[]{idx, t});
                    }
                }
            }
        }
        if (tex.sequence.isEmpty()) {
            tex.rebuildDefaultSequence();
        }
        return tex;
    }

    private void rebuildDefaultSequence() {
        sequence.clear();
        for (int i = 0; i < frames.size(); i++) {
            sequence.add(new int[]{i, frametime});
        }
    }

    public int frameCount() {
        return frames.size();
    }

    public int frameWidth() {
        return frameW;
    }

    public int frameHeight() {
        return frameH;
    }

    public int stripHeight() {
        return frameH * frames.size();
    }

    public boolean isAnimated() {
        return frames.size() > 1 || hasMeta;
    }

    public int activeIndex() {
        return activeFrame;
    }

    public void setActiveIndex(int index) {
        if (frames.isEmpty()) {
            activeFrame = 0;
            return;
        }
        activeFrame = Math.floorMod(index, frames.size());
    }

    public void stepFrame(int delta) {
        if (frames.size() <= 1) return;
        activeFrame = Math.floorMod(activeFrame + delta, frames.size());
    }

    public PixelCanvas active() {
        if (frames.isEmpty()) return null;
        return frames.get(Math.clamp(activeFrame, 0, frames.size() - 1));
    }

    public PixelCanvas frame(int index) {
        if (frames.isEmpty()) return null;
        return frames.get(Math.clamp(index, 0, frames.size() - 1));
    }

    public PixelCanvas previousFrame() {
        if (frames.size() <= 1) return null;
        return frames.get(Math.floorMod(activeFrame - 1, frames.size()));
    }

    public void duplicateCurrentFrame() {
        PixelCanvas cur = active();
        PixelCanvas copy = cur != null ? cur.copy() : new PixelCanvas(frameW, frameH);
        int insertAt = Math.min(frames.size(), activeFrame + 1);
        frames.add(insertAt, copy);
        activeFrame = insertAt;
        hasMeta = true;
        structureDirty = true;
        rebuildDefaultSequence();
    }

    public void addBlankFrame() {
        int insertAt = Math.min(frames.size(), activeFrame + 1);
        frames.add(insertAt, new PixelCanvas(frameW, frameH));
        activeFrame = insertAt;
        hasMeta = true;
        structureDirty = true;
        rebuildDefaultSequence();
    }

    public boolean deleteCurrentFrame() {
        if (frames.size() <= 1) return false;
        frames.remove(activeFrame);
        activeFrame = Math.clamp(activeFrame, 0, frames.size() - 1);
        if (frames.size() == 1) {
            hasMeta = false;
        }
        structureDirty = true;
        rebuildDefaultSequence();
        return true;
    }

    public boolean moveCurrentFrame(int delta) {
        if (frames.size() <= 1) return false;
        int next = activeFrame + delta;
        if (next < 0 || next >= frames.size()) return false;
        PixelCanvas cur = frames.remove(activeFrame);
        frames.add(next, cur);
        activeFrame = next;
        structureDirty = true;
        rebuildDefaultSequence();
        return true;
    }

    public void applyToAllFrames(Consumer<PixelCanvas> op) {
        for (PixelCanvas frame : frames) {
            op.accept(frame);
        }
    }

    public int frametime() {
        return frametime;
    }

    public void setFrametime(int ticks) {
        int clamped = Math.clamp(ticks, 1, 40);
        if (clamped != frametime) {
            frametime = clamped;
            structureDirty = true;
            if (sequence.size() == frames.size()) {
                for (int[] step : sequence) step[1] = frametime;
            }
        }
    }

    public boolean interpolate() {
        return interpolate;
    }

    public void setInterpolate(boolean value) {
        if (interpolate != value) {
            interpolate = value;
            structureDirty = true;
        }
    }

    public int playbackFrameIndex(long nowMs) {
        if (frames.size() <= 1) return 0;
        if (sequence.isEmpty()) rebuildDefaultSequence();
        long totalMs = 0L;
        for (int[] step : sequence) {
            totalMs += Math.max(1, step[1]) * 50L;
        }
        if (totalMs <= 0L) return 0;
        long pos = Math.floorMod(nowMs, totalMs);
        long acc = 0L;
        for (int[] step : sequence) {
            acc += Math.max(1, step[1]) * 50L;
            if (pos < acc) {
                return Math.clamp(step[0], 0, frames.size() - 1);
            }
        }
        return 0;
    }

    public boolean dirty() {
        if (structureDirty) return true;
        for (PixelCanvas f : frames) {
            if (f.dirty()) return true;
        }
        return false;
    }

    public void clearDirty() {
        structureDirty = false;
        for (PixelCanvas f : frames) {
            f.clearDirty();
        }
    }

    public NativeImage toStripImage() {
        int totalH = Math.max(1, frameH * frames.size());
        NativeImage out = new NativeImage(frameW, totalH, true);
        for (int i = 0; i < frames.size(); i++) {
            frames.get(i).writeToImage(out, 0, i * frameH);
        }
        return out;
    }

    public String buildMcmetaJson() {
        if (!isAnimated()) return null;
        JsonObject root = new JsonObject();
        if (rawMeta != null) {
            for (String key : rawMeta.keySet()) {
                if (!"animation".equals(key)) {
                    root.add(key, rawMeta.get(key).deepCopy());
                }
            }
        }
        JsonObject anim = new JsonObject();
        anim.addProperty("frametime", frametime);
        if (interpolate) {
            anim.addProperty("interpolate", true);
        }
        if (rawMeta != null && rawMeta.has("animation") && rawMeta.get("animation").isJsonObject()
                && !structureDirty && frames.size() == originalFrameCount) {
            JsonObject oldAnim = rawMeta.getAsJsonObject("animation");
            if (oldAnim.has("frames")) {
                anim.add("frames", oldAnim.get("frames").deepCopy());
            }
            if (oldAnim.has("width")) {
                anim.add("width", oldAnim.get("width").deepCopy());
            }
            if (oldAnim.has("height")) {
                anim.add("height", oldAnim.get("height").deepCopy());
            }
        }
        root.add("animation", anim);
        return GSON.toJson(root);
    }
}
