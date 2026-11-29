package axelotol.cmd;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import lombok.Getter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;
import net.minecraft.text.MutableText;

import java.util.Locale;

@Getter
public abstract class Command {

    public static final int SINGLE_SUCCESS = 1;

    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    private final String name;
    private final String description;
    private final String[] aliases;
    private final CommandCategory category;
    private final String[] usage;
    private final String[] examples;

    public Command() {
        CommandRegister meta = getClass().getAnnotation(CommandRegister.class);
        if (meta == null) {
            throw new IllegalStateException("Команда " + getClass().getName() + " без @CommandRegister");
        }
        this.name = meta.name().toLowerCase(Locale.ROOT);
        this.description = meta.description();
        this.aliases = meta.aliases();
        this.category = meta.category();
        this.usage = meta.usage();
        this.examples = meta.examples();
    }

    public abstract void build(LiteralArgumentBuilder<CommandSource> builder);

    public final void register(CommandDispatcher<CommandSource> dispatcher) {
        LiteralArgumentBuilder<CommandSource> builder = LiteralArgumentBuilder.literal(name);
        build(builder);
        dispatcher.register(builder);
        for (String alias : aliases) {
            LiteralArgumentBuilder<CommandSource> aliasBuilder = LiteralArgumentBuilder.literal(alias.toLowerCase(Locale.ROOT));
            build(aliasBuilder);
            dispatcher.register(aliasBuilder);
        }
    }

    public final boolean matches(String token) {
        if (token == null) {
            return false;
        }
        if (name.equalsIgnoreCase(token)) {
            return true;
        }
        for (String alias : aliases) {
            if (alias.equalsIgnoreCase(token)) {
                return true;
            }
        }
        return false;
    }

    public final String firstUsage() {
        return usage.length > 0 ? usage[0] : name;
    }

    protected void info(String message) {
        Chat.info(message);
    }

    protected void ok(String message) {
        Chat.ok(message);
    }

    protected void warn(String message) {
        Chat.warn(message);
    }

    protected void err(String message) {
        Chat.err(message);
    }

    protected void send(MutableText... parts) {
        Chat.send(parts);
    }

    protected void header(String title, int count) {
        Chat.header(title, count);
    }

    protected void row(String label, String value) {
        Chat.row(label, value);
    }

    protected void row(String label, MutableText value) {
        Chat.row(label, value);
    }

    protected void row(MutableText label, MutableText value) {
        Chat.row(label, value);
    }

    protected void hint(String message) {
        Chat.hint(message);
    }

    protected void usageError() {
        Chat.err("Неверный синтаксис. Формат: " + Chat.V + Chat.prefixString() + firstUsage());
        Chat.hint("Подробнее: " + Chat.prefixString() + "help " + name);
    }

    public static <T> RequiredArgumentBuilder<CommandSource, T> argument(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    public static LiteralArgumentBuilder<CommandSource> literal(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    protected static String str(CommandContext<CommandSource> ctx, String name) {
        return ctx.getArgument(name, String.class);
    }

    protected static int integer(CommandContext<CommandSource> ctx, String name) {
        return com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, name);
    }

    protected static double decimal(CommandContext<CommandSource> ctx, String name) {
        return com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, name);
    }
}
