package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ScriptManager;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.panic.SelfDestructGuard;

import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.Locale;

public final class ScriptReload {
    private static volatile Thread worker;
    private static WatchService watcher;
    private static volatile long debounce;

    private ScriptReload() {}

    public static synchronized void start() {
        if (worker != null || SelfDestructGuard.isActive()) return;
        Thread thread = new Thread(ScriptReload::watch, "axelotol-script-reload");
        thread.setDaemon(true);
        worker = thread;
        thread.start();
    }

    public static synchronized void stop() {
        Thread previous = worker;
        worker = null;
        if (watcher != null) {
            try { watcher.close(); } catch (java.io.IOException ignored) {}
            watcher = null;
        }
        if (previous != null) previous.interrupt();
    }

    private static void watch() {
        Thread owner = Thread.currentThread();
        try (WatchService service = FileSystems.getDefault().newWatchService()) {
            synchronized (ScriptReload.class) {
                if (worker != owner || SelfDestructGuard.isActive()) return;
                Path dir = AxelotolPaths.scripts();
                if (!AxelotolPaths.ensureDirectory(dir)) return;
                dir.register(service, StandardWatchEventKinds.ENTRY_MODIFY,
                        StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE);
                Path lib = dir.resolve("lib");
                if (Files.isDirectory(lib)) {
                    lib.register(service, StandardWatchEventKinds.ENTRY_MODIFY,
                            StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE);
                }
                watcher = service;
            }
            while (worker == owner && !SelfDestructGuard.isActive()) {
                WatchKey key = service.take();
                boolean js = false;
                String singleFile = null;
                int jsCount = 0;
                Path watchDir = key.watchable() instanceof Path p ? p : null;
                boolean isRootDir = watchDir != null && watchDir.equals(AxelotolPaths.scripts());
                for (WatchEvent<?> event : key.pollEvents()) {
                    Path name = (Path) event.context();
                    if (name != null && name.toString().toLowerCase(Locale.ROOT).endsWith(".js")) {
                        js = true;
                        jsCount++;
                        if (isRootDir && event.kind() == StandardWatchEventKinds.ENTRY_MODIFY) {
                            singleFile = name.toString();
                        } else {
                            singleFile = null;
                        }
                    }
                }
                if (!key.reset()) break;
                if (!js) continue;
                String targetFile = jsCount == 1 ? singleFile : null;
                debounce = System.currentTimeMillis();
                Thread.sleep(260);
                if (System.currentTimeMillis() - debounce < 240) continue;
                MinecraftClient.getInstance().execute(() -> {
                    if (worker != owner || SelfDestructGuard.isActive()) return;
                    AxelotolClient client = AxelotolClient.getInstance();
                    if (client == null || client.getCore() == null) return;
                    ModuleRepository repo = client.getCore().getModuleRepository();
                    if (targetFile != null && ScriptManager.getInstance().reloadScript(repo, targetFile)) {
                        ScriptConsole.info("Hot reload: " + targetFile);
                    } else {
                        ScriptManager.getInstance().reloadScripts(repo);
                        ScriptConsole.info("Live reload");
                    }
                    ScriptDts.write();
                });
            }
        } catch (Exception ignored) {
        } finally {
            synchronized (ScriptReload.class) {
                if (worker == owner) {
                    worker = null;
                    watcher = null;
                }
            }
        }
    }
}
