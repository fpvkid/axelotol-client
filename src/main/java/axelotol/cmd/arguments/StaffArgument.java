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
import axelotol.util.repository.staff.StaffUtils;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class StaffArgument implements ArgumentType<String> {

    private static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(
            name -> Text.literal("Игрок '" + name + "' не в списке персонала")
    );

    public static StaffArgument create() {
        return new StaffArgument();
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        String name = reader.readString();
        if (!StaffUtils.isStaff(name)) {
            throw NOT_FOUND.create(name);
        }
        return name;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        return CommandSource.suggestMatching(StaffUtils.getStaffNames(), builder);
    }

    @Override
    public Collection<String> getExamples() {
        List<String> ex = StaffUtils.getStaffNames().stream().limit(5).toList();
        return ex.isEmpty() ? List.of("Staff1") : ex;
    }
}
