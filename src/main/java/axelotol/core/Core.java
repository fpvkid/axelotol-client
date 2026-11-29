package axelotol.core;

import lombok.Getter;
import axelotol.screens.hud.HudManager;
import axelotol.cmd.CommandManager;
import axelotol.events.api.EventManager;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikerConstructor;
import axelotol.modules.impl.misc.DiscordPresence;
import axelotol.modules.module.ModuleRepository;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.hud.NetworkWatcher;
import axelotol.util.config.ConfigSystem;
import axelotol.util.modules.ModuleProvider;
import axelotol.util.modules.ModuleSwitcher;
import axelotol.util.render.font.FontInitializer;
import axelotol.util.render.shader.RenderCore;
import axelotol.util.render.shader.Scissor;
import axelotol.util.repository.macro.MacroRepository;
import axelotol.util.repository.way.WayRepository;
import axelotol.util.tps.TPSCalculate;
import axelotol.util.panic.SelfDestructController;
import axelotol.util.panic.SelfDestructGuard;

@Getter
public class Core {
    public StrikerConstructor attackPerpetrator;
    private EventManager eventManager;
    private RenderCore renderCore;
    private Scissor scissor;
    private ModuleProvider moduleProvider;
    private ModuleRepository moduleRepository;
    private ModuleSwitcher moduleSwitcher;
    private ClickGui clickgui;
    private ConfigSystem configSystem;
    private CommandManager commandManager;
    private TPSCalculate tpsCalculate;
    private HudManager hudManager;

    public void init() {
        eventManager = new EventManager();
        attackPerpetrator = new StrikerConstructor();
        eventManager.register(new axelotol.events.api.types.EventListener());
        axelotol.util.config.storage.AxelotolPaths.init();
        SelfDestructController.getInstance();
        MacroRepository.getInstance().init();
        WayRepository.getInstance().init();
        FontInitializer.register();
        tpsCalculate = new TPSCalculate();
        clickgui = new ClickGui();
        renderCore = new RenderCore();
        scissor = new Scissor();
        hudManager = new HudManager();
        hudManager.initElements();
        moduleRepository = new ModuleRepository();
        moduleRepository.setup();
        moduleProvider = new ModuleProvider(moduleRepository.modules());
        moduleSwitcher = new ModuleSwitcher(moduleRepository.modules(), eventManager);
        configSystem = new ConfigSystem();
        configSystem.init();
        commandManager = new CommandManager();
        commandManager.init();
        axelotol.live.LiveSocket.get().start();
        if (!SelfDestructGuard.isActive()) {
            startEnabledServices();
            NetworkWatcher.get().start();
            axelotol.util.perf.ClassWarmup.start();
        }
    }

    private void startEnabledServices() {
        try {
            DiscordPresence discordPresence = moduleProvider.get(DiscordPresence.class);
            if (discordPresence != null && discordPresence.isState()) {
                discordPresence.startService();
            }
        } catch (Throwable ignored) {}
    }
}
