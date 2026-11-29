package axelotol.util.perf;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.vulkanmod.vulkan.device.DeviceManager;
import net.vulkanmod.vulkan.memory.MemoryManager;
import axelotol.AxelotolClient;

final class PerfContext {
    static JsonObject read(MinecraftClient mc) {
        JsonObject out = new JsonObject();
        out.addProperty("phase", mc.getOverlay() != null ? "loading" : mc.world == null ? "menu" : "world");
        out.addProperty("screen", mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getName());
        out.addProperty("focused", mc.isWindowFocused());
        out.addProperty("paused", mc.isPaused());
        out.addProperty("width", mc.getWindow().getFramebufferWidth());
        out.addProperty("height", mc.getWindow().getFramebufferHeight());
        var target = mc.getFramebuffer().getColorAttachment();
        if (target != null) {
            out.addProperty("target_width", target.getWidth(0));
            out.addProperty("target_height", target.getHeight(0));
        }
        out.addProperty("view_distance", mc.options.getViewDistance().getValue());
        out.addProperty("simulation_distance", mc.options.getSimulationDistance().getValue());
        out.addProperty("fps_limit", mc.options.getMaxFps().getValue());
        out.addProperty("vsync", mc.options.getEnableVsync().getValue());
        out.addProperty("entities", mc.world == null ? 0 : mc.world.getRegularEntityCount());
        if (mc.world != null) out.addProperty("day_time", mc.world.getTimeOfDay() % 24000);
        var world = net.vulkanmod.render.chunk.WorldRenderer.getInstance();
        if (world != null && mc.world != null) out.addProperty("vulkan_chunks", world.getChunkStatistics());
        var memory = MemoryManager.getInstance();
        if (memory != null) {
            out.addProperty("vulkan_native_mib", memory.getNativeMemoryMB());
            out.addProperty("vulkan_device_mib", memory.getAllocatedDeviceMemoryMB());
        }
        if (DeviceManager.device != null) out.addProperty("vulkan_device", DeviceManager.device.deviceName);
        JsonArray modules = new JsonArray();
        var client = AxelotolClient.getInstance();
        if (client != null && client.getCore() != null && client.getCore().getModuleRepository() != null) {
            for (var module : client.getCore().getModuleRepository().modules()) {
                if (module.isState()) modules.add(module.getName());
            }
        }
        out.add("modules", modules);
        out.add("selfmedia", axelotol.util.media.SelfmediaRenderer.diagnostics());
        return out;
    }
}
