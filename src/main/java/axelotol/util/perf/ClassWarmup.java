package axelotol.util.perf;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import axelotol.modules.impl.cosmetics.AccessoryModel;
import axelotol.util.panic.SelfDestructGuard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

public final class ClassWarmup {
    private static final long START_DELAY_MS = 8_000L;
    private static final AtomicBoolean STARTED = new AtomicBoolean();

    private ClassWarmup() {}

    public static void start() {
        if (Boolean.getBoolean("axelotol.warmup.off") || !STARTED.compareAndSet(false, true)) return;
        Thread thread = new Thread(ClassWarmup::run, "Axelotol-ClassWarmup");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static void run() {
        try {
            Thread.sleep(START_DELAY_MS);
        } catch (InterruptedException interrupted) {
            return;
        }
        ClassLoader loader = ClassWarmup.class.getClassLoader();
        String self = ClassWarmup.class.getName();
        for (String name : classNames()) {
            if (SelfDestructGuard.isActive()) return;
            if (name.equals(self)) continue;
            try {
                Class.forName(name, false, loader);
            } catch (Throwable ignored) {
            }
        }
        try {
            Class.forName(AccessoryModel.class.getName(), true, loader);
        } catch (Throwable ignored) {
        }
    }

    private static List<String> classNames() {
        List<String> names = new ArrayList<>();
        ModContainer mod = FabricLoader.getInstance().getModContainer("moreculling").orElse(null);
        if (mod == null) return names;
        for (Path root : mod.getRootPaths()) {
            try (Stream<Path> files = Files.walk(root)) {
                files.forEach(file -> {
                    String path = root.relativize(file).toString().replace('\\', '/');
                    if (!path.endsWith(".class") || path.endsWith("module-info.class") || path.endsWith("package-info.class")) return;
                    if (path.startsWith("META-INF/") || path.startsWith("axelotol/mixin/")) return;
                    names.add(path.substring(0, path.length() - 6).replace('/', '.'));
                });
            } catch (IOException | RuntimeException ignored) {
            }
        }
        return names;
    }
}
