package axelotol.util.repository.macro;

import lombok.Getter;
import net.minecraft.client.MinecraftClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.KeyEvent;
import axelotol.events.impl.TickEvent;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.chat.HumanChatTyper;
import axelotol.util.config.impl.macro.MacroConfig;
import axelotol.util.string.KeyHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Getter
public class MacroRepository {
    private static MacroRepository instance;
    private final List<Macro> macroList = new ArrayList<>();
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final HumanChatTyper typer = new HumanChatTyper();

    public MacroRepository() {
        instance = this;
    }

    public static MacroRepository getInstance() {
        if (instance == null) {
            instance = new MacroRepository();
        }
        return instance;
    }

    public void init() {
        EventManager.register(this);
        MacroConfig.getInstance().load();
    }

    public void addMacro(String name, String message, int key) {
        addMacro(name, message, key, true, "Средне");
    }

    public void addMacro(String name, String message, int key, boolean letterByLetter, String speed) {
        macroList.add(new Macro(name, message, key, letterByLetter, speed == null ? "Средне" : speed));
        MacroConfig.getInstance().markDirty();
    }

    public void addMacroAndSave(String name, String message, int key) {
        addMacro(name, message, key);
        MacroConfig.getInstance().save();
    }

    public void addMacroAndSave(String name, String message, int key, boolean letterByLetter, String speed) {
        addMacro(name, message, key, letterByLetter, speed);
        MacroConfig.getInstance().save();
    }

    public boolean hasMacro(String name) {
        return macroList.stream().anyMatch(macro -> macro.name().equalsIgnoreCase(name));
    }

    public Optional<Macro> getMacro(String name) {
        return macroList.stream()
                .filter(macro -> macro.name().equalsIgnoreCase(name))
                .findFirst();
    }

    public void deleteMacro(String name) {
        if (macroList.removeIf(macro -> macro.name().equalsIgnoreCase(name))) {
            MacroConfig.getInstance().markDirty();
        }
    }

    public void deleteMacroAndSave(String name) {
        deleteMacro(name);
        MacroConfig.getInstance().save();
    }

    public void clearList() {
        if (!macroList.isEmpty()) {
            macroList.clear();
            MacroConfig.getInstance().markDirty();
        }
    }

    public void clearListAndSave() {
        clearList();
        MacroConfig.getInstance().save();
    }

    public int size() {
        return macroList.size();
    }

    public List<String> getMacroNames() {
        return macroList.stream().map(Macro::name).collect(Collectors.toList());
    }

    public void setMacros(List<Macro> macros) {
        macroList.clear();
        macroList.addAll(macros);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        typer.tick();
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (mc.player == null || mc.currentScreen != null) return;
        if (event.action() != 1) return;
        if (typer.isTyping()) return;
        axelotol.modules.impl.misc.Macros module = axelotol.util.Instance.get(axelotol.modules.impl.misc.Macros.class);
        if (module != null && !module.isState()) return;

        macroList.stream()
                .filter(macro -> macro.key() == event.key())
                .findFirst()
                .ifPresent(macro -> {
                    String message = macro.message();
                    if (message.length() > 256) {
                        message = message.substring(0, 256);
                    }
                    String keyLabel = macro.key() >= 0 ? KeyHelper.getKeyName(macro.key()).toLowerCase() : "-";
                    NotificationCenter.get().info("Macros: \"" + macro.name() + "\" [" + keyLabel + "]", 2200L);
                    if (macro.letterByLetter()) {
                        typer.start(message, macro.speed(), null);
                        return;
                    }
                    if (message.startsWith("/")) {
                        String cmd = message.substring(1);
                        if (cmd.length() > 256) {
                            cmd = cmd.substring(0, 256);
                        }
                        mc.player.networkHandler.sendChatCommand(cmd);
                    } else {
                        mc.player.networkHandler.sendChatMessage(message);
                    }
                });
    }
}
