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
import axelotol.util.string.KeyHelper;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class KeyArgument implements ArgumentType<String> {

    private static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(
            name -> Text.literal("Клавиша '" + name + "' не распознана")
    );

    public static KeyArgument create() {
        return new KeyArgument();
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        String key = reader.readString();
        if (KeyHelper.getKeyCode(key) == -1) {
            throw NOT_FOUND.create(key);
        }
        return key;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        return CommandSource.suggestMatching(Arrays.asList(KeyHelper.getAllKeyNames()), builder);
    }

    @Override
    public Collection<String> getExamples() {
        return List.of("A", "B", "C", "SPACE", "ENTER");
    }
}
