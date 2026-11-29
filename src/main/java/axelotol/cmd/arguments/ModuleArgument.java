package axelotol.cmd.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;
import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class ModuleArgument implements ArgumentType<String> {

    private static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(
            name -> Text.literal("Модуль '" + name + "' не найден")
    );

    public static ModuleArgument create() {
        return new ModuleArgument();
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        String name = reader.readUnquotedString();
        ModuleRepository repo = getRepository();
        if (repo != null) {
            boolean exists = repo.modules().stream().anyMatch(m -> m.getName().equalsIgnoreCase(name));
            if (!exists) throw NOT_FOUND.create(name);
        }
        return name;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        ModuleRepository repo = getRepository();
        if (repo == null) return builder.buildFuture();
        return CommandSource.suggestMatching(
                repo.modules().stream().map(ModuleStructure::getName).toList(),
                builder
        );
    }

    @Override
    public Collection<String> getExamples() {
        ModuleRepository repo = getRepository();
        if (repo == null) return List.of("KillAura", "Sprint");
        return repo.modules().stream().map(ModuleStructure::getName).limit(5).toList();
    }

    private static ModuleRepository getRepository() {
        AxelotolClient init = AxelotolClient.getInstance();
        if (init != null && init.getCore() != null) return init.getCore().getModuleRepository();
        return null;
    }
}
