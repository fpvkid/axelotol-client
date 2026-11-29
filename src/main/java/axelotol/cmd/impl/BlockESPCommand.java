package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.command.CommandSource;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import axelotol.AxelotolClient;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyStringArgument;
import axelotol.modules.impl.render.BlockESP;
import axelotol.util.config.impl.blockesp.BlockESPConfig;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@CommandRegister(
        name = "blockesp",
        description = "Список блоков для BlockESP",
        aliases = {"besp"},
        category = axelotol.cmd.CommandCategory.WORLD,
        usage = {"blockesp list", "blockesp add <id>", "blockesp remove <id>", "blockesp clear"},
        examples = {"blockesp add minecraft:diamond_ore"}
)
public class BlockESPCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showList(); return SINGLE_SUCCESS; });

        builder.then(literal("add")
                .then(argument("block", AnyStringArgument.create())
                        .suggests(this::suggestBlocks)
                        .executes(ctx -> {
                            String input = ctx.getArgument("block", String.class).toLowerCase();
                            String blockId = input.contains(":") ? input : "minecraft:" + input;
                            Block block = Registries.BLOCK.get(Identifier.tryParse(blockId));
                            if (block == null || block == Blocks.AIR) { err("Блок " + Chat.V + input + Chat.E + " не найден"); return SINGLE_SUCCESS; }
                            String name = Registries.BLOCK.getId(block).toString();
                            BlockESPConfig cfg = BlockESPConfig.getInstance();
                            if (cfg.hasBlock(name)) { err("Блок " + Chat.V + name + Chat.E + " уже в списке"); return SINGLE_SUCCESS; }
                            cfg.addBlockAndSave(name);
                            syncWithModule();
                            ok(Chat.V + name.replace("minecraft:", "") + Chat.G + " добавлен");
                            return SINGLE_SUCCESS;
                        })));

        builder.then(literal("remove")
                .then(argument("block", AnyStringArgument.create())
                        .suggests(this::suggestAdded)
                        .executes(ctx -> {
                            String input = ctx.getArgument("block", String.class).toLowerCase();
                            String blockId = input.contains(":") ? input : "minecraft:" + input;
                            Block block = Registries.BLOCK.get(Identifier.tryParse(blockId));
                            String name = block != null ? Registries.BLOCK.getId(block).toString() : blockId;
                            BlockESPConfig cfg = BlockESPConfig.getInstance();
                            if (!cfg.hasBlock(name)) { err("Блок " + Chat.V + name + Chat.E + " не в списке"); return SINGLE_SUCCESS; }
                            cfg.removeBlockAndSave(name);
                            syncWithModule();
                            ok(Chat.V + name.replace("minecraft:", "") + Chat.G + " удалён");
                            return SINGLE_SUCCESS;
                        })));

        builder.then(literal("list").executes(ctx -> { showList(); return SINGLE_SUCCESS; }));

        builder.then(literal("clear").executes(ctx -> {
            BlockESPConfig cfg = BlockESPConfig.getInstance();
            int count = cfg.size();
            cfg.clearAndSave();
            syncWithModule();
            ok("Список очищен " + Chat.M + "(" + count + ")");
            return SINGLE_SUCCESS;
        }));
    }

    private void showList() {
        List<String> blocks = BlockESPConfig.getInstance().getBlockList();
        if (blocks.isEmpty()) {
            warn("Список BlockESP пуст. Добавьте блок: " + CommandManager.getInstance().getPrefix() + "blockesp add minecraft:diamond_ore");
            return;
        }
        String p = CommandManager.getInstance().getPrefix();
        info("BlockESP " + Chat.M + "(" + Chat.V + blocks.size() + Chat.M + ")");
        for (String b : blocks) {
            send(
                    Chat.muted(" - "),
                    Chat.value(b.replace("minecraft:", "")),
                    Chat.muted(" "),
                    Chat.run("[x]", p + "blockesp remove " + b, "Удалить")
            );
        }
    }

    private void syncWithModule() {
        if (AxelotolClient.getInstance() == null || AxelotolClient.getInstance().getCore() == null) return;
        AxelotolClient.getInstance().getCore().getModuleRepository().modules().stream()
                .filter(m -> m instanceof BlockESP)
                .map(m -> (BlockESP) m)
                .findFirst()
                .ifPresent(module -> {
                    module.getBlocksToHighlight().clear();
                    module.getBlocksToHighlight().addAll(BlockESPConfig.getInstance().getBlocks());
                });
    }

    private CompletableFuture<Suggestions> suggestBlocks(CommandContext<CommandSource> ctx, SuggestionsBuilder sb) {
        String remaining = sb.getRemaining().toLowerCase();
        List<String> list = Registries.BLOCK.getIds().stream()
                .map(Identifier::toString)
                .filter(id -> id.toLowerCase().contains(remaining) || id.replace("minecraft:", "").toLowerCase().contains(remaining))
                .limit(100)
                .toList();
        return CommandSource.suggestMatching(list, sb);
    }

    private CompletableFuture<Suggestions> suggestAdded(CommandContext<CommandSource> ctx, SuggestionsBuilder sb) {
        return CommandSource.suggestMatching(BlockESPConfig.getInstance().getBlockList(), sb);
    }
}
