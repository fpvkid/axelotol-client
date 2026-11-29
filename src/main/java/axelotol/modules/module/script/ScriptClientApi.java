package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import axelotol.AxelotolClient;
import axelotol.cmd.Chat;
import axelotol.cmd.CommandManager;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.util.repository.staff.StaffUtils;

import java.util.ArrayList;
import java.util.List;

public final class ScriptClientApi {

    private static final MinecraftClient MC = MinecraftClient.getInstance();

    public String name() {
        return AxelotolClient.CLIENT_NAME;
    }

    public String version() {
        return AxelotolClient.VERSION;
    }

    public String prefix() {
        return Chat.prefixString();
    }

    public boolean inGame() {
        return MC.player != null && MC.world != null;
    }

    public int fps() {
        return MC.getCurrentFps();
    }

    public int screenWidth() {
        return MC.getWindow().getScaledWidth();
    }

    public int screenHeight() {
        return MC.getWindow().getScaledHeight();
    }

    public double mouseX() {
        return MC.mouse.getScaledX(MC.getWindow());
    }

    public double mouseY() {
        return MC.mouse.getScaledY(MC.getWindow());
    }

    public long time() {
        return System.currentTimeMillis();
    }

    public String serverAddress() {
        try {
            if (MC.getCurrentServerEntry() != null && MC.getCurrentServerEntry().address != null) {
                return MC.getCurrentServerEntry().address;
            }
        } catch (Throwable ignored) {
        }
        return "singleplayer";
    }

    public String username() {
        return MC.getSession() == null ? "" : MC.getSession().getUsername();
    }

    public List<String> moduleNames() {
        List<String> names = new ArrayList<>();
        ModuleRepository repository = repository();
        if (repository != null) {
            for (ModuleStructure module : repository.allModules()) {
                names.add(module.getName());
            }
        }
        return names;
    }

    public boolean isEnabled(String moduleName) {
        ModuleStructure module = module(moduleName);
        return module != null && module.isState();
    }

    public boolean enable(String moduleName) {
        ModuleStructure module = module(moduleName);
        if (module == null) {
            return false;
        }
        module.setState(true);
        return true;
    }

    public boolean disable(String moduleName) {
        ModuleStructure module = module(moduleName);
        if (module == null) {
            return false;
        }
        module.setState(false);
        return true;
    }

    public boolean toggle(String moduleName) {
        ModuleStructure module = module(moduleName);
        if (module == null) {
            return false;
        }
        module.switchState();
        return module.isState();
    }

    public ModuleStructure module(String moduleName) {
        ModuleRepository repository = repository();
        return repository == null ? null : repository.findByName(moduleName);
    }

    public void notify(String message) {
        if (message != null) {
            NotificationCenter.get().info(message);
        }
    }

    public void notifyError(String message) {
        if (message != null) {
            NotificationCenter.get().error(message);
        }
    }

    public void command(String command) {
        if (command == null || command.isBlank()) {
            return;
        }
        CommandManager manager = CommandManager.getInstance();
        if (manager == null) {
            return;
        }
        String value = command.trim();
        if (value.startsWith(manager.getPrefix())) {
            value = value.substring(manager.getPrefix().length());
        }
        manager.execute(value);
    }

    public void say(String message) {
        if (message == null || message.isBlank() || MC.player == null) {
            return;
        }
        if (message.startsWith("/")) {
            MC.player.networkHandler.sendChatCommand(message.substring(1));
        } else {
            MC.player.networkHandler.sendChatMessage(message);
        }
    }

    public boolean isFriend(String playerName) {
        return FriendUtils.isFriend(playerName);
    }

    public void addFriend(String playerName) {
        FriendUtils.addFriendAndSave(playerName);
    }

    public void removeFriend(String playerName) {
        FriendUtils.removeFriendAndSave(playerName);
    }

    public boolean isStaff(String playerName) {
        return StaffUtils.isStaff(playerName);
    }

    private static ModuleRepository repository() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null) {
            return null;
        }
        return client.getCore().getModuleRepository();
    }
}
