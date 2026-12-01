package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.hud.NotificationCenter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@FunctionRegister(
        name = "Duplicate",
        category = ModuleCategory.MISC,
        description = "Дупликейт — запускает от 2 до 10 окон Minecraft и раскладывает их по экрану для одновременной игры"
)
public class Duplicate extends ModuleStructure {
    public static final String PROP_SLOT = "axelotol.dup.slot";
    public static final String PROP_TOTAL = "axelotol.dup.total";
    public static final String PROP_LAYOUT = "axelotol.dup.layout";

    private static final String LAYOUT_SPLIT = "Пополам (50/50)";
    private static final String LAYOUT_GRID = "Сетка";
    private static final Map<Integer, Process> SPAWNED = new ConcurrentHashMap<>();
    private static volatile boolean startupApplied;
    private static int startupTickCount;

    private final SliderSettings windowCount = new SliderSettings("Количество окон", "Сколько всего окон должно работать одновременно (от 2 до 10)")
            .range(2, 10)
            .setValue(2);

    private final SelectSetting layoutMode = new SelectSetting("Раскладка", "Как разместить окна на экране")
            .value(LAYOUT_SPLIT, LAYOUT_GRID)
            .selected(LAYOUT_SPLIT);

    private final BooleanSetting noPauseOnLostFocus = new BooleanSetting("Не ставить паузу", "Отключает паузу при потере фокуса во всех окнах")
            .setValue(true);

    private final BooleanSetting autoTileMain = new BooleanSetting("Двигать текущее окно", "Выравнивает главное окно под первый слот")
            .setValue(true);

    private final BooleanSetting altNickname = new BooleanSetting("Ник с номером слота", "Добавляет _2, _3... к нику дочерних окон")
            .setValue(true);

    private final ButtonSetting launchBtn = new ButtonSetting("Запустить окна", "Открывает недостающие окна и раскладывает по экрану")
            .setButtonName("Раздвоить / Запустить")
            .setRunnable(this::launchOrTileAll);

    private final ButtonSetting retileBtn = new ButtonSetting("Выровнять окно", "Подгоняет текущее окно под его слот без запуска новых")
            .setButtonName("Выровнять")
            .setRunnable(this::tileCurrentWindow);

    private final ButtonSetting closeChildrenBtn = new ButtonSetting("Закрыть копии", "Закрывает все окна, запущенные из этого клиента")
            .setButtonName("Закрыть копии")
            .setRunnable(this::closeSpawnedChildren);

    public Duplicate() {
        settings(windowCount, layoutMode, noPauseOnLostFocus, autoTileMain, altNickname, launchBtn, retileBtn, closeChildrenBtn);
    }

    @Override
    public void activate() {
        super.activate();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.options != null && noPauseOnLostFocus.isValue()) {
            mc.options.pauseOnLostFocus = false;
        }
        if (isChildProcess()) {
            tileCurrentWindow();
            return;
        }
        if (autoTileMain.isValue()) {
            tileCurrentWindow();
        }
        if (countAliveChildren() == 0) {
            launchOrTileAll();
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        if (noPauseOnLostFocus.isValue() && mc.options != null && mc.options.pauseOnLostFocus) {
            mc.options.pauseOnLostFocus = false;
        }
    }

    public static void applyStartupSlotIfPresent() {
        if (startupApplied) return;
        int slot = Integer.getInteger(PROP_SLOT, -1);
        if (slot < 0) {
            startupApplied = true;
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || mc.getWindow().getHandle() == 0) {
            return;
        }
        long handle = mc.getWindow().getHandle();
        if (GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_VISIBLE) != GLFW.GLFW_TRUE) {
            return;
        }

        if (mc.options != null) {
            mc.options.pauseOnLostFocus = false;
        }

        int tick = startupTickCount++;
        if (tick == 0 || tick == 10 || tick == 25 || tick == 50) {
            int total = Math.max(2, Math.min(10, Integer.getInteger(PROP_TOTAL, 2)));
            String layout = System.getProperty(PROP_LAYOUT, "split");
            mc.execute(() -> tileWindowToSlot(handle, slot, total, layout));
        }
        if (tick >= 50 && mc.currentScreen != null) {
            startupApplied = true;
        }
    }

    public static boolean isChildProcess() {
        return Integer.getInteger(PROP_SLOT, -1) >= 0;
    }

    private int getDesiredTotal() {
        return Math.max(2, Math.min(10, Math.round(windowCount.getValue())));
    }

    private String getLayoutCode() {
        return LAYOUT_GRID.equals(layoutMode.getSelected()) ? "grid" : "split";
    }

    private void tileCurrentWindow() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || mc.getWindow().getHandle() == 0) return;
        int slot = Math.max(0, Integer.getInteger(PROP_SLOT, 0));
        int total = isChildProcess()
                ? Math.max(2, Math.min(10, Integer.getInteger(PROP_TOTAL, getDesiredTotal())))
                : getDesiredTotal();
        String layout = isChildProcess()
                ? System.getProperty(PROP_LAYOUT, getLayoutCode())
                : getLayoutCode();
        mc.execute(() -> tileWindowToSlot(mc.getWindow().getHandle(), slot, total, layout));
    }

    private void launchOrTileAll() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        if (isChildProcess()) {
            tileCurrentWindow();
            NotificationCenter.get().info("Это дочернее окно (слот " + (Integer.getInteger(PROP_SLOT, 0) + 1) + "). Новые окна запускаются из главного.", 3500L);
            return;
        }

        int total = getDesiredTotal();
        String layout = getLayoutCode();

        if (mc.options != null && noPauseOnLostFocus.isValue()) {
            mc.options.pauseOnLostFocus = false;
        }
        if (autoTileMain.isValue()) {
            tileCurrentWindow();
        }

        int launched = 0;
        for (int slot = 1; slot < total; slot++) {
            Process existing = SPAWNED.get(slot);
            if (existing != null && existing.isAlive()) {
                continue;
            }
            try {
                Process proc = spawnChild(slot, total, layout);
                SPAWNED.put(slot, proc);
                launched++;
            } catch (Exception e) {
                NotificationCenter.get().error("Дупликейт: ошибка запуска окна #" + (slot + 1) + ": " + e.getMessage());
            }
        }

        if (launched > 0) {
            NotificationCenter.get().success("Дупликейт: запущено окон: " + launched + " (всего слотов: " + total + ")", 3500L);
        } else {
            NotificationCenter.get().info("Дупликейт: все " + total + " окон уже запущены", 3000L);
        }
    }

    private void closeSpawnedChildren() {
        int closed = 0;
        for (Map.Entry<Integer, Process> entry : SPAWNED.entrySet()) {
            Process proc = entry.getValue();
            if (proc != null && proc.isAlive()) {
                proc.destroy();
                closed++;
            }
        }
        SPAWNED.clear();
        NotificationCenter.get().info("Дупликейт: закрыто копий: " + closed, 3000L);
    }

    private int countAliveChildren() {
        int alive = 0;
        for (Process proc : SPAWNED.values()) {
            if (proc != null && proc.isAlive()) alive++;
        }
        return alive;
    }

    private Process spawnChild(int slot, int total, String layout) throws IOException {
        Path parentGameDir = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
        Path childGameDir = prepareChildGameDir(parentGameDir, slot);

        String javaExe = resolveJavaExecutable();
        List<String> args = new ArrayList<>();

        for (String jvmArg : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
            if (jvmArg.startsWith("-D" + PROP_SLOT)
                    || jvmArg.startsWith("-D" + PROP_TOTAL)
                    || jvmArg.startsWith("-D" + PROP_LAYOUT)
                    || jvmArg.startsWith("-agentlib:jdwp")
                    || jvmArg.startsWith("-Xrunjdwp")
                    || jvmArg.equals("-Xdebug")) {
                continue;
            }
            args.add(jvmArg);
        }

        args.add("-D" + PROP_SLOT + "=" + slot);
        args.add("-D" + PROP_TOTAL + "=" + total);
        args.add("-D" + PROP_LAYOUT + "=" + layout);

        String classpath = System.getProperty("java.class.path");
        if (classpath != null && !classpath.isBlank()) {
            args.add("-cp");
            args.add(classpath);
        }

        args.add(resolveMainClass());

        String[] rawArgs = FabricLoader.getInstance().getLaunchArguments(true);
        boolean hasGameDir = false;
        for (int i = 0; i < rawArgs.length; i++) {
            String arg = rawArgs[i];
            if ("--gameDir".equals(arg) && i + 1 < rawArgs.length) {
                args.add("--gameDir");
                args.add(childGameDir.toString());
                hasGameDir = true;
                i++;
            } else if ("--username".equals(arg) && i + 1 < rawArgs.length) {
                args.add("--username");
                String baseName = rawArgs[i + 1];
                args.add(altNickname.isValue() ? buildSlotUsername(baseName, slot) : baseName);
                i++;
            } else {
                args.add(arg);
            }
        }
        if (!hasGameDir) {
            args.add("--gameDir");
            args.add(childGameDir.toString());
        }

        Path argFile = childGameDir.resolve("dup_launch.args");
        StringBuilder sb = new StringBuilder();
        for (String token : args) {
            sb.append(quoteArgFileToken(token)).append(System.lineSeparator());
        }
        Files.writeString(argFile, sb.toString(), StandardCharsets.UTF_8);

        ProcessBuilder pb = new ProcessBuilder(javaExe, "@" + argFile.toAbsolutePath());
        pb.directory(childGameDir.toFile());
        pb.redirectErrorStream(true);
        pb.redirectOutput(childGameDir.resolve("dup_launch.log").toFile());
        return pb.start();
    }

    private static String quoteArgFileToken(String arg) {
        String escaped = arg.replace("\\", "\\\\").replace("\"", "\\\"");
        return "\"" + escaped + "\"";
    }

    private static String buildSlotUsername(String baseName, int slot) {
        String clean = (baseName == null || baseName.isBlank()) ? "Player" : baseName.trim();
        String suffix = "_" + (slot + 1);
        int maxBase = Math.max(1, 16 - suffix.length());
        if (clean.length() > maxBase) {
            clean = clean.substring(0, maxBase);
        }
        return clean + suffix;
    }

    private static String resolveJavaExecutable() {
        String current = ProcessHandle.current().info().command().orElse("");
        if (!current.isBlank()) {
            Path p = Path.of(current);
            if (p.getFileName().toString().equalsIgnoreCase("java.exe")) {
                Path javaw = p.resolveSibling("javaw.exe");
                if (Files.isExecutable(javaw)) {
                    return javaw.toString();
                }
            }
            return current;
        }
        Path fallback = Path.of(System.getProperty("java.home"), "bin", "javaw.exe");
        if (Files.isExecutable(fallback)) {
            return fallback.toString();
        }
        return Path.of(System.getProperty("java.home"), "bin", "java.exe").toString();
    }

    private static String resolveMainClass() {
        String sunCmd = System.getProperty("sun.java.command", "");
        int space = sunCmd.indexOf(' ');
        String first = space > 0 ? sunCmd.substring(0, space) : sunCmd;
        if (!first.isBlank() && !first.endsWith(".jar")) {
            try {
                Class.forName(first, false, Duplicate.class.getClassLoader());
                return first;
            } catch (Throwable ignored) {
            }
        }
        return "net.fabricmc.loader.impl.launch.knot.KnotClient";
    }

    private static Path prepareChildGameDir(Path parentGameDir, int slot) throws IOException {
        Path childDir = parentGameDir.resolve("axelotol_dup").resolve("slot_" + slot);
        Files.createDirectories(childDir);

        String[] sharedDirs = {"mods", "config", "resourcepacks", "shaderpacks", "saves", "axelotol"};
        for (String dir : sharedDirs) {
            Path src = parentGameDir.resolve(dir);
            Path dst = childDir.resolve(dir);
            if (Files.exists(src) && !Files.exists(dst)) {
                createDirectoryJunction(dst, src);
            }
        }

        Path parentOptions = parentGameDir.resolve("options.txt");
        Path childOptions = childDir.resolve("options.txt");
        if (Files.isRegularFile(parentOptions) && !Files.exists(childOptions)) {
            String opts = Files.readString(parentOptions, StandardCharsets.UTF_8);
            if (opts.contains("pauseOnLostFocus:true")) {
                opts = opts.replace("pauseOnLostFocus:true", "pauseOnLostFocus:false");
            } else if (!opts.contains("pauseOnLostFocus:")) {
                opts = opts + System.lineSeparator() + "pauseOnLostFocus:false" + System.lineSeparator();
            }
            Files.writeString(childOptions, opts, StandardCharsets.UTF_8);
        }
        return childDir;
    }

    private static void createDirectoryJunction(Path dst, Path src) {
        try {
            Process p = new ProcessBuilder("cmd.exe", "/c", "mklink", "/J", dst.toString(), src.toString())
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            p.waitFor();
        } catch (Exception ignored) {
        }
    }

    public static void tileWindowToSlot(long handle, int slot, int total, String layout) {
        if (handle == 0) return;
        long monitor = GLFW.glfwGetPrimaryMonitor();
        if (monitor == 0) {
            monitor = GLFW.glfwGetWindowMonitor(handle);
        }
        if (monitor == 0) return;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer mx = stack.mallocInt(1);
            IntBuffer my = stack.mallocInt(1);
            IntBuffer mw = stack.mallocInt(1);
            IntBuffer mh = stack.mallocInt(1);
            GLFW.glfwGetMonitorWorkarea(monitor, mx, my, mw, mh);

            int workX = mx.get(0);
            int workY = my.get(0);
            int workW = mw.get(0);
            int workH = mh.get(0);
            if (workW <= 0 || workH <= 0) return;

            int cols;
            int rows;
            if (total <= 2 && "split".equals(layout)) {
                cols = 2;
                rows = 1;
            } else {
                cols = Math.max(1, (int) Math.ceil(Math.sqrt(total)));
                rows = Math.max(1, (int) Math.ceil((double) total / cols));
            }

            int clampedSlot = Math.max(0, Math.min(total - 1, slot));
            int col = clampedSlot % cols;
            int row = clampedSlot / cols;

            int cellW = workW / cols;
            int cellH = workH / rows;
            int cellX = workX + col * cellW;
            int cellY = workY + row * cellH;
            int finalCellW = (col == cols - 1) ? (workX + workW - cellX) : cellW;
            int finalCellH = (row == rows - 1) ? (workY + workH - cellY) : cellH;

            if (GLFW.glfwGetWindowMonitor(handle) != 0) {
                GLFW.glfwSetWindowMonitor(handle, 0, cellX, cellY, finalCellW, finalCellH, GLFW.GLFW_DONT_CARE);
            }
            if (GLFW.glfwGetWindowAttrib(handle, GLFW.GLFW_MAXIMIZED) == GLFW.GLFW_TRUE) {
                GLFW.glfwRestoreWindow(handle);
            }
            GLFW.glfwSetWindowAttrib(handle, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);

            IntBuffer fLeft = stack.mallocInt(1);
            IntBuffer fTop = stack.mallocInt(1);
            IntBuffer fRight = stack.mallocInt(1);
            IntBuffer fBottom = stack.mallocInt(1);
            GLFW.glfwGetWindowFrameSize(handle, fLeft, fTop, fRight, fBottom);

            int winX = cellX + fLeft.get(0);
            int winY = cellY + fTop.get(0);
            int winW = Math.max(240, finalCellW - fLeft.get(0) - fRight.get(0));
            int winH = Math.max(180, finalCellH - fTop.get(0) - fBottom.get(0));

            GLFW.glfwSetWindowSize(handle, winW, winH);
            GLFW.glfwSetWindowPos(handle, winX, winY);
            GLFW.glfwSetWindowSize(handle, winW, winH);
        }
    }
}
