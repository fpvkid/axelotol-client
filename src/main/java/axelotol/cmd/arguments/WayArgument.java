package axelotol.cmd.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandSource;
import axelotol.util.repository.way.Way;
import axelotol.util.repository.way.WayRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class WayArgument implements ArgumentType<String> {

    public static WayArgument create() {
        return new WayArgument();
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        return reader.readString();
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        WayRepository repo = WayRepository.getInstance();
        String server = repo.getCurrentServer();
        List<String> names = new ArrayList<>();
        for (Way w : repo.getWayList()) {
            if (w.server().equalsIgnoreCase(server)) names.add(w.name());
        }
        return CommandSource.suggestMatching(names, builder);
    }

    @Override
    public Collection<String> getExamples() {
        WayRepository repo = WayRepository.getInstance();
        String server = repo.getCurrentServer();
        return repo.getWayList().stream()
                .filter(w -> w.server().equalsIgnoreCase(server))
                .map(Way::name)
                .limit(5)
                .toList();
    }
}
