package axelotol.cmd.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class AnyNameArgument implements ArgumentType<String> {

    public static AnyNameArgument create() {
        return new AnyNameArgument();
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        return reader.readString();
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        MinecraftClient client = MinecraftClient.getInstance();
        List<String> names = new ArrayList<>();
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().getPlayerList().forEach(e -> names.add(e.getProfile().name()));
        }
        return CommandSource.suggestMatching(names, builder);
    }

    @Override
    public Collection<String> getExamples() {
        MinecraftClient client = MinecraftClient.getInstance();
        List<String> examples = new ArrayList<>();
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().getPlayerList().stream().limit(5).forEach(e -> examples.add(e.getProfile().name()));
        }
        if (examples.isEmpty()) examples.addAll(List.of("Player1", "Player2"));
        return examples;
    }
}
