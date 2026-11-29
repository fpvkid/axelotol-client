package axelotol.util.config;

import axelotol.AxelotolClient;
import axelotol.core.Core;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.config.impl.autobrew.AutoBrewConfig;
import axelotol.util.config.impl.bind.GuiConfig;
import axelotol.util.config.impl.blockesp.BlockESPConfig;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.config.impl.drag.DragConfig;
import axelotol.util.config.impl.friend.FriendConfig;
import axelotol.util.config.impl.macro.MacroConfig;
import axelotol.util.config.impl.swap.SwapWheelConfig;
import axelotol.util.config.impl.staff.StaffConfig;
import axelotol.util.config.impl.way.WayConfig;
import axelotol.util.config.impl.autosaver.ConfigAutoSaver;
import axelotol.util.config.module.ModulesConfig;
import axelotol.util.config.storage.LayoutMigrator;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.StorageLog;
import axelotol.util.config.impl.theme.ThemeConfig;
import axelotol.util.config.impl.cosmetics.CosmeticsConfig;
import axelotol.util.config.profile.ProfileManager;
import axelotol.util.theme.Palette;
import axelotol.util.config.unit.ConfigRegistry;
import axelotol.util.config.unit.ConfigUnit;
import axelotol.util.panic.SelfDestructGuard;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ConfigSystem {

    private static ConfigSystem instance;
    private static boolean shutdownHookRegistered;

    private final ConfigAutoSaver autoSaver;
    private final AtomicBoolean initialized = new AtomicBoolean();
    private final AtomicBoolean saving = new AtomicBoolean();
    private final AtomicBoolean loading = new AtomicBoolean();

    public ConfigSystem() {
        instance = this;
        this.autoSaver = new ConfigAutoSaver(this::saveDirtyInternal);
    }

    public static ConfigSystem getInstance() {
        return instance;
    }

    public void init() {
        if (SelfDestructGuard.isActive()) return;
        if (!initialized.compareAndSet(false, true)) {
            return;
        }
        AxelotolPaths.init();
        AxelotolPaths.createLayout();

        List<String> migration = LayoutMigrator.runIfNeeded();
        for (String line : migration) {
            StorageLog.info("Перенос: " + line);
        }

        registerUnits();

        boolean firstLaunch = !java.nio.file.Files.isRegularFile(AxelotolPaths.activeConfig());
        if (firstLaunch) {
            applyFirstLaunchDefaults();
        }

        load();
        String active = ClientConfig.getInstance().getActiveProfile();
        if (!active.isEmpty() && ProfileManager.exists(active)) {
            ProfileManager.load(active);
        }
        Palette.refresh();
        StorageLog.setVerbose(ClientConfig.getInstance().isVerboseStorage());
        if (firstLaunch) {
            ConfigRegistry.saveAll();
        }

        autoSaver.start();
        registerShutdownHook();
    }

    private void registerUnits() {
        ClientConfig.getInstance();
        ModulesConfig.getInstance();
        GuiConfig.getInstance();
        DragConfig.getInstance();
        ThemeConfig.getInstance();
        CosmeticsConfig.getInstance();
        FriendConfig.getInstance();
        StaffConfig.getInstance();
        WayConfig.getInstance();
        MacroConfig.getInstance();
        SwapWheelConfig.getInstance();
        BlockESPConfig.getInstance();
        AutoBrewConfig.getInstance();
    }

    private void registerShutdownHook() {
        synchronized (ConfigSystem.class) {
            if (shutdownHookRegistered) {
                return;
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                if (instance != null) {
                    instance.shutdown();
                }
            }, "Axelotol-ConfigShutdown"));
            shutdownHookRegistered = true;
        }
    }

    public void save() {
        if (SelfDestructGuard.isActive()) return;
        if (saveInternal()) {
            autoSaver.markSaved();
        }
    }

    private boolean saveDirtyInternal() {
        if (!initialized.get() || loading.get() || SelfDestructGuard.isActive()) return false;
        if (!saving.compareAndSet(false, true)) return false;
        try {
            int saved = ConfigRegistry.saveDirty();
            String active = ProfileManager.active();
            if (!active.isEmpty()) ProfileManager.save(active);
            if (saved > 0) StorageLog.debug("Автосохранение: сохранено " + saved + " конфигураций");
            return true;
        } catch (Exception exception) {
            StorageLog.error("Сохранение конфигурации не удалось", exception);
            return false;
        } finally {
            saving.set(false);
        }
    }

    private boolean saveInternal() {
        if (!initialized.get() || loading.get() || SelfDestructGuard.isActive()) return false;
        if (!saving.compareAndSet(false, true)) return false;
        try {
            int saved = ConfigRegistry.saveAll();
            String active = ProfileManager.active();
            if (!active.isEmpty()) ProfileManager.save(active);
            return saved > 0;
        } catch (Exception exception) {
            StorageLog.error("Сохранение конфигурации не удалось", exception);
            return false;
        } finally {
            saving.set(false);
        }
    }

    public void saveSoon() {
        if (SelfDestructGuard.isActive()) return;
        autoSaver.submit(this::save);
    }

    public CompletableFuture<Void> saveAsync() {
        return CompletableFuture.runAsync(this::save);
    }

    public void load() {
        loading.set(true);
        try {
            ConfigRegistry.loadAll();
            axelotol.util.auth.AuthPasswords.migrate();
        } catch (Exception exception) {
            StorageLog.error("Загрузка конфигурации не удалась", exception);
        } finally {
            loading.set(false);
        }
    }

    public void reload() {
        load();
    }

    public void reset() {
        loading.set(true);
        try {
            ConfigRegistry.resetAll();
        } finally {
            loading.set(false);
        }
        save();
    }

    public void markDirty() {
        if (!initialized.get() || loading.get()) {
            return;
        }
        autoSaver.markDirty();
    }

    private void applyFirstLaunchDefaults() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null) {
            return;
        }
        Core core = client.getCore();
        if (core == null) {
            return;
        }
        ModuleRepository repository = core.getModuleRepository();
        if (repository == null) {
            return;
        }
        for (ModuleStructure module : repository.allModules()) {
            if (module.isEnabledByDefault()) {
                ModulesConfig.getInstance().serializer().applyState(module, true);
            }
        }
        StorageLog.info("Первый запуск — применены значения по умолчанию");
    }

    public void shutdown() {
        if (!initialized.get() || SelfDestructGuard.isActive()) {
            return;
        }
        autoSaver.shutdown();
        save();
    }

    public boolean isInitialized() {
        return initialized.get();
    }

    public boolean isSaving() {
        return saving.get();
    }

    public boolean isLoading() {
        return loading.get();
    }

    public ConfigAutoSaver getAutoSaver() {
        return autoSaver;
    }

    public List<ConfigUnit> units() {
        return ConfigRegistry.units();
    }
}
