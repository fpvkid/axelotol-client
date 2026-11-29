package axelotol.util.panic;

import axelotol.AxelotolClient;
import axelotol.modules.impl.misc.SelfDestruct;
import axelotol.modules.impl.render.Hud;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.hud.NetworkWatcher;
import axelotol.util.IMinecraft;
import axelotol.events.api.EventManager;
import axelotol.util.config.ConfigSystem;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.util.collection.ArrayListDeque;
import axelotol.mixin.ChatHudAccessor;
import org.lwjgl.glfw.GLFW;

import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SelfDestructController implements IMinecraft {

    private static SelfDestructController instance;
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(SelfDestructController.class);
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Axelotol-Panic");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private final Map<ModuleStructure, Boolean> savedStates = new ConcurrentHashMap<>();
    private final Set<String> hudElements = new HashSet<>();
    private volatile boolean selfDestructed;
    private volatile ConfigRelocator configRelocator;
    private boolean restoring;
    private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);

    private SelfDestructController() {
        SelfDestructSaveState.State state = SelfDestructSaveState.readState();
        selfDestructed = state.active();
        if (!selfDestructed) return;
        if (state.hiddenPath() != null && !state.hiddenPath().isBlank()) {
            try {
                configRelocator = new ConfigRelocator(java.nio.file.Path.of(state.hiddenPath()));
            } catch (RuntimeException failure) {
                LOGGER.warn("Invalid saved config path", failure);
            }
        }
        if ((state.hiddenPath() == null || configRelocator != null)
                && shouldResetSelfDestruct() && (configRelocator == null || configRelocator.restore())
                && SelfDestructSaveState.saveSelfDestructed(false)) {
            selfDestructed = false;
            configRelocator = null;
            ConfigRelocator.unhideDev();
        } else {
            SelfDestructGuard.activate();
            resetWindowAppearance();
        }
    }

    public static synchronized SelfDestructController getInstance() {
        if (instance == null) {
            instance = new SelfDestructController();
        }
        return instance;
    }

    public boolean isSelfDestructed() {
        return selfDestructed;
    }

    public ConfigRelocator getConfigRelocator() {
        return configRelocator;
    }

    public void executeSelfDestruct() {
        if (!mc.isOnThread()) {
            mc.execute(this::executeSelfDestruct);
            return;
        }
        if (selfDestructed) return;
        selfDestructed = true;

        ConfigSystem configSystem = ConfigSystem.getInstance();
        if (configSystem != null) {
            configSystem.save();
        }

        try {
            configRelocator = new ConfigRelocator();
        } catch (Exception e) {
            configRelocator = null;
        }

        SelfDestructGuard.activate();

        saveCurrentState();
        executeActions();
        SelfDestructGuard.clearGuiTraces();
        SelfDestructGuard.clearHudTraces();
        resetWindowAppearance();
        pending = CompletableFuture.runAsync(() -> {
            ConfigRelocator relocator = configRelocator;
            boolean saved = SelfDestructSaveState.saveSelfDestructed(true,
                    relocator != null ? relocator.getHiddenPath().toString() : null);
            if (saved) moveConfigs();
            else LOGGER.warn("Config relocation skipped: cannot persist recovery state");
            cleanLogs();
            freezeIdea();
        }, IO).exceptionally(failure -> {
            LOGGER.warn("SelfDestruct background cleanup failed", failure);
            return null;
        });
    }

    private void saveCurrentState() {
        savedStates.clear();
        hudElements.clear();

        var repository = AxelotolClient.getInstance().getCore().getModuleRepository();
        if (repository != null) {
            for (ModuleStructure module : repository.allModules()) {
                if (!(module instanceof SelfDestruct)) {
                    savedStates.put(module, module.isState());
                }
            }
        }

        Hud hud = Hud.getInstance();
        if (hud != null) {
            for (String element : hud.interfaceSettings.getSelected()) {
                hudElements.add(element);
            }
        }
    }

    private void executeActions() {
        stopBackgroundServices();
        disableAllModules();
        hideHud();
        hideClickGui();
        cleanChat();
        closeScreens();
        disableSounds();
        resetCamera();
    }

    private void freezeIdea() {
        SelfDestruct selfDestruct = SelfDestruct.getInstance();
        if (selfDestruct != null && selfDestruct.freeIdea.isValue() && axelotol.core.AccessLevel.isExtended()) {
            IdeaFreezer.freeze();
        }
    }

    private void disableAllModules() {
        var repository = AxelotolClient.getInstance().getCore().getModuleRepository();
        if (repository == null) return;

        for (ModuleStructure module : new ArrayList<>(repository.allModules())) {
            if (module instanceof SelfDestruct) continue;
            try {
                if (module.isState()) {
                    module.setState(false);
                }
            } catch (Throwable ignored) {
            } finally {
                module.state = false;
                EventManager.unregister(module);
            }
        }
    }

    private void stopBackgroundServices() {
        axelotol.modules.module.script.ScriptReload.stop();
        try {
            ConfigSystem system = ConfigSystem.getInstance();
            if (system != null && system.getAutoSaver() != null) {
                system.getAutoSaver().stop();
            }
        } catch (Throwable ignored) {}
        try {
            NetworkWatcher.get().stop();
        } catch (Throwable ignored) {}
        try {
            axelotol.screens.hud.MediaPlayer.stop();
        } catch (Throwable ignored) {}
    }

    private void hideHud() {
        Hud hud = Hud.getInstance();
        if (hud != null) {
            hud.interfaceSettings.setSelected(new ArrayList<>());
            if (hud.isState()) {
                hud.setState(false);
            }
        }
    }

    private void hideClickGui() {
        if (ClickGui.isOpen()) {
            ClickGui.INSTANCE.close();
        }
    }

    private void cleanChat() {
        if (mc.inGameHud == null || mc.inGameHud.getChatHud() == null) return;
        try {
            ChatHud chatHud = mc.inGameHud.getChatHud();
            ChatHudAccessor accessor = (ChatHudAccessor) chatHud;
            List<ChatHudLine> messages = accessor.getMessages();
            if (messages != null) {
                messages.removeIf(line -> line != null && isClientChatMessage(line.content().getString()));
            }
            ArrayListDeque<String> history = accessor.getMessageHistory();
            if (history != null) {
                history.removeIf(SelfDestructController::isClientChatMessage);
            }
            accessor.invokeRefresh();
            chatHud.resetScroll();
        } catch (Throwable ignored) {}
    }

    private void cleanLogs() {
        LogSanitizer.clean();
    }

    public static boolean isClientChatMessage(String raw) {
        if (raw == null || raw.isBlank()) return false;
        String text = raw.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("axelotol")) return true;
        if (lower.contains("deeprage")) return true;
        if (lower.contains("kkkshkea")) return true;
        if (lower.contains("»") && (lower.contains("конфиг") || lower.contains("модул") || lower.contains("скрипт") || lower.contains("профил"))) return true;
        var cm = axelotol.cmd.CommandManager.getInstance();
        String prefix = cm != null ? cm.getPrefix() : ".";
        if (prefix != null && !prefix.isEmpty() && text.startsWith(prefix)) return true;
        if (text.startsWith(".") || text.startsWith("!")) {
            String first = text.substring(1).trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
            if (cm != null && cm.getCommand(first) != null) return true;
        }
        return false;
    }

    private void closeScreens() {
        if (mc.currentScreen != null) {
            mc.setScreen(null);
        }
    }

    private void moveConfigs() {
        ConfigSystem system = ConfigSystem.getInstance();

        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        while (configRelocator != null && selfDestructed) {
            if ((system == null || !system.isSaving()) && configRelocator.relocate()) return;
            if (System.nanoTime() >= deadline) break;
            try { Thread.sleep(50); }
            catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); break; }
        }
        LOGGER.warn("Config relocation did not finish; original data and recovery state retained");
    }

    private void disableSounds() {
        try {
            var soundManager = mc.getSoundManager();
            if (soundManager != null) {
                soundManager.stopAll();
            }
        } catch (Exception ignored) {}
    }

    private void resetCamera() {
        if (mc.player != null) {
            mc.player.setPitch(0);
            mc.player.setYaw(0);
        }
        if (mc.gameRenderer != null) {
            try {
                mc.gameRenderer.reset();
            } catch (Exception ignored) {}
        }
    }

    private void resetWindowAppearance() {
        if (mc.getWindow() != null) {
            mc.execute(() -> {
                mc.updateWindowTitle();
                if (SelfDestructGuard.originalIcons != null) {
                    try {
                        mc.getWindow().setIcon(mc.getDefaultResourcePack(), SelfDestructGuard.originalIcons);
                    } catch (Exception ignored) {}
                }
            });
        }
    }

    public void checkUnlockKey(int key, int action) {
        if (!selfDestructed) return;
        if (action != GLFW.GLFW_PRESS) return;

        SelfDestruct selfDestruct = SelfDestruct.getInstance();
        if (selfDestruct == null) return;

        if (key == selfDestruct.unlockKey.getKey()) {
            restore();
        }
    }

    public void restore() {
        if (!mc.isOnThread()) {
            mc.execute(this::restore);
            return;
        }
        if (!selfDestructed || restoring) return;
        restoring = true;
        pending.thenApplyAsync(ignored -> {
            IdeaFreezer.restore();
            if (configRelocator == null) {
                String path = SelfDestructSaveState.readHiddenPath();
                if (path != null && !path.isBlank()) configRelocator = new ConfigRelocator(java.nio.file.Path.of(path));
            }
            if (configRelocator != null && !configRelocator.restore()) return false;
            return SelfDestructSaveState.saveSelfDestructed(false);
        }, IO).whenComplete((success, failure) -> mc.execute(() -> {
            restoring = false;
            if (failure != null || !Boolean.TRUE.equals(success)) {
                LOGGER.warn("Config restore failed; recovery state retained for retry", failure);
                return;
            }
            finishRestore();
        }));
    }

    private void finishRestore() {
        boolean restoreFromMemory = !savedStates.isEmpty();
        configRelocator = null;
        SelfDestructGuard.deactivate();
        axelotol.modules.module.script.ScriptReload.start();
        if (!restoreFromMemory) {
            ConfigSystem system = ConfigSystem.getInstance();
            if (system != null) {
                if (system.isInitialized()) system.reload();
                else system.init();
            }
        }

        if (restoreFromMemory) {
            for (Map.Entry<ModuleStructure, Boolean> entry : savedStates.entrySet()) {
                if (entry.getValue()) {
                    try {
                        axelotol.util.config.module.ModulesConfig.getInstance().serializer().applyState(entry.getKey(), true);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }

        Hud hud = Hud.getInstance();
        if (hud != null && restoreFromMemory) {
            List<String> elementsToRestore = new ArrayList<>(hudElements);
            hud.interfaceSettings.setSelected(elementsToRestore);
        }

        savedStates.clear();
        hudElements.clear();
        selfDestructed = false;
        axelotol.util.config.module.ModulesConfig.getInstance().serializer().applyPending();
        ConfigSystem restored = ConfigSystem.getInstance();
        if (restored != null) restored.save();

        try {
            NetworkWatcher.get().start();
        } catch (Throwable ignored) {}
        try {
            ConfigSystem system = ConfigSystem.getInstance();
            if (system != null && system.getAutoSaver() != null) {
                system.getAutoSaver().start();
            }
        } catch (Throwable ignored) {}

        if (mc.getWindow() != null) {
            mc.execute(() -> {
                mc.updateWindowTitle();
                if (SelfDestructGuard.originalIcons != null) {
                    try {
                        mc.getWindow().setIcon(mc.getDefaultResourcePack(), SelfDestructGuard.originalIcons);
                    } catch (Exception ignored) {}
                }
            });
        }
    }

    private boolean shouldResetSelfDestruct() {
        if (ConfigRelocator.isDev()) return true;
        try {
            URL resource = SelfDestructController.class.getProtectionDomain().getCodeSource().getLocation();
            if (resource == null) return false;
            String jarName = java.nio.file.Path.of(resource.toURI()).getFileName().toString().toLowerCase(Locale.ROOT);
            String suffix = "-selfbind";
            SelfDestruct selfDestruct = SelfDestruct.getInstance();
            if (selfDestruct != null && selfDestruct.resetSuffix != null) {
                String text = selfDestruct.resetSuffix.getText();
                if (text != null && !text.isBlank()) {
                    suffix = text.toLowerCase(Locale.ROOT);
                }
            }

            if (jarName.contains(suffix) || jarName.contains("-selfbind")) {
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }
}
