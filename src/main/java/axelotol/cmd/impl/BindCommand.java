package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import org.lwjgl.glfw.GLFW;
import axelotol.AxelotolClient;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.KeyArgument;
import axelotol.cmd.arguments.ModuleArgument;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.bind.ModuleBind;
import axelotol.util.config.ConfigSystem;
import axelotol.util.config.impl.bind.BindConfig;
import axelotol.util.string.KeyHelper;

import java.util.List;
import java.util.stream.Collectors;

@CommandRegister(
        name = "bind",
        description = "Бинды модулей на клавиши",
        aliases = {"b"},
        category = axelotol.cmd.CommandCategory.CONFIG,
        usage = {
                "bind list",
                "bind add <модуль> <клавиша>",
                "bind remove <модуль>",
                "bind info <модуль>",
                "bind clear"
        },
        examples = {"bind add Esp F", "bind remove Esp"}
)
public class BindCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showList(); return SINGLE_SUCCESS; });

        builder.then(literal("add")
                .then(argument("module", ModuleArgument.create())
                        .then(argument("key", KeyArgument.create()).executes(ctx -> {
                            ModuleRepository repo = getRepo();
                            if (repo == null) { err("Модули не найдены"); return SINGLE_SUCCESS; }
                            String moduleName = ctx.getArgument("module", String.class);
                            String keyName = ctx.getArgument("key", String.class);
                            ModuleStructure module = findModule(repo, moduleName);
                            if (module == null) { err("Модуль " + Chat.V + moduleName + Chat.E + " не найден"); return SINGLE_SUCCESS; }
                            int key = KeyHelper.getKeyCode(keyName);
                            module.setKey(key);
                            module.setType(key < 8 ? 0 : 1);
                            module.setBindModifiers(0);
                            ConfigSystem.getInstance().markDirty();
                            ok(Chat.V + module.getName() + Chat.G + " -> " + Chat.V + keyName.toLowerCase());
                            return SINGLE_SUCCESS;
                        }))));

        builder.then(literal("remove")
                .then(argument("module", ModuleArgument.create()).executes(ctx -> {
                    ModuleRepository repo = getRepo();
                    if (repo == null) { err("Модули не найдены"); return SINGLE_SUCCESS; }
                    String moduleName = ctx.getArgument("module", String.class);
                    ModuleStructure module = findModule(repo, moduleName);
                    if (module == null) { err("Модуль " + Chat.V + moduleName + Chat.E + " не найден"); return SINGLE_SUCCESS; }
                    module.setKey(GLFW.GLFW_KEY_UNKNOWN);
                    module.setBindModifiers(0);
                    ConfigSystem.getInstance().markDirty();
                    ok("Бинд " + Chat.V + module.getName() + Chat.G + " удалён");
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("info")
                .then(argument("module", ModuleArgument.create()).executes(ctx -> {
                    ModuleRepository repo = getRepo();
                    if (repo == null) { err("Модули не найдены"); return SINGLE_SUCCESS; }
                    String moduleName = ctx.getArgument("module", String.class);
                    ModuleStructure module = findModule(repo, moduleName);
                    if (module == null) { err("Модуль " + Chat.V + moduleName + Chat.E + " не найден"); return SINGLE_SUCCESS; }
                    int key = module.getKey();
                    String keyStr = (key == GLFW.GLFW_KEY_UNKNOWN || key == -1)
                            ? "нет" : ModuleBind.formatDisplay(key, module.getBindModifiers()).toLowerCase();
                    info(Chat.V + module.getName() + Chat.T + " -> " + Chat.V + keyStr);
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("list").executes(ctx -> { showList(); return SINGLE_SUCCESS; }));

        builder.then(literal("clear").executes(ctx -> {
            ModuleRepository repo = getRepo();
            if (repo == null) { err("Модули не найдены"); return SINGLE_SUCCESS; }
            int count = 0;
            for (ModuleStructure m : repo.modules()) {
                if (m.getKey() != GLFW.GLFW_KEY_UNKNOWN) {
                    m.setKey(GLFW.GLFW_KEY_UNKNOWN);
                    m.setBindModifiers(0);
                    count++;
                }
            }
            ConfigSystem.getInstance().markDirty();
            ok("Бинды очищены " + Chat.M + "(" + count + ")");
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("set")
                .then(literal("Bind")
                        .then(argument("key", KeyArgument.create()).executes(ctx -> {
                            String keyName = ctx.getArgument("key", String.class);
                            int key = KeyHelper.getKeyCode(keyName);
                            BindConfig.getInstance().setKeyAndSave(key);
                            ok("Клавиша Bind -> " + Chat.V + keyName.toLowerCase());
                            return SINGLE_SUCCESS;
                        }))));
    }

    private void showList() {
        ModuleRepository repo = getRepo();
        if (repo == null) { err("Модули не найдены"); return; }
        List<ModuleStructure> bound = repo.modules().stream()
                .filter(m -> m.getKey() != GLFW.GLFW_KEY_UNKNOWN && m.getKey() != -1)
                .collect(Collectors.toList());
        if (bound.isEmpty()) { warn("Биндов нет"); return; }
        String p = CommandManager.getInstance().getPrefix();
        info("Бинды " + Chat.M + "(" + Chat.V + bound.size() + Chat.M + ")");
        for (ModuleStructure m : bound) {
            String keyName = ModuleBind.formatDisplay(m.getKey(), m.getBindModifiers()).toLowerCase();
            send(
                    Chat.muted(" - "),
                    Chat.value(m.getName()),
                    Chat.muted(" [" + keyName + "] "),
                    Chat.run("[x]", p + "bind remove " + m.getName(), "Удалить бинд")
            );
        }
    }

    private ModuleRepository getRepo() {
        AxelotolClient init = AxelotolClient.getInstance();
        if (init != null && init.getCore() != null) return init.getCore().getModuleRepository();
        return null;
    }

    private ModuleStructure findModule(ModuleRepository repo, String name) {
        return repo.modules().stream().filter(m -> m.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
    }
}
