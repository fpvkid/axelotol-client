package axelotol.cmd.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import axelotol.AxelotolClient;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyStringArgument;
import axelotol.modules.impl.player.AutoBrewing;
import axelotol.util.autobrew.AutoBrewRepository;
import axelotol.util.autobrew.AutoBrewRepository.LocationType;
import axelotol.util.autobrew.BindSelector;
import axelotol.util.autobrew.BlockInteractionHelper;

import java.util.List;

@CommandRegister(
        name = "autobrew",
        description = "Управление авто-варкой зелий",
        aliases = {"brew", "ab"},
        category = axelotol.cmd.CommandCategory.WORLD,
        usage = {
                "autobrew",
                "autobrew add",
                "autobrew save",
                "autobrew cancel",
                "autobrew add <тип>",
                "autobrew remove [тип] [x y z]",
                "autobrew list",
                "autobrew clear [тип]",
                "autobrew start",
                "autobrew stop",
                "autobrew status"
        },
        examples = {
                "autobrew add",
                "autobrew save",
                "autobrew add brewing_stand",
                "autobrew clear water_source",
                "autobrew start"
        }
)
public class AutoBrewCommand extends Command {

    private final BindSelector selector = BindSelector.getInstance();

    private AutoBrewing module() {
        AutoBrewing module = AutoBrewing.getInstance();
        if (module == null) {
            try {
                module = (AutoBrewing) AxelotolClient.getInstance().getCore()
                        .getModuleRepository().findByName("autobrewing");
            } catch (Exception ignored) {
            }
        }
        return module;
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            showHelp();
            return SINGLE_SUCCESS;
        });

        builder.then(literal("start").executes(ctx -> toggle(true)));
        builder.then(literal("stop").executes(ctx -> toggle(false)));

        builder.then(literal("status").executes(ctx -> {
            showStatus();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("add")
                .executes(ctx -> {
                    selector.begin();
                    return SINGLE_SUCCESS;
                })
                .then(argument("type", AnyStringArgument.create())
                        .suggests(this::suggestTypes)
                        .executes(ctx -> {
                            LocationType type = parseType(ctx.getArgument("type", String.class));
                            return type == null ? SINGLE_SUCCESS : addAt(type, resolveFor(type));
                        })));

        builder.then(literal("save").executes(ctx -> {
            selector.save();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("cancel").executes(ctx -> {
            selector.cancel();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("remove")
                .executes(ctx -> removeDetected())
                .then(argument("type", AnyStringArgument.create())
                        .suggests(this::suggestTypes)
                        .executes(ctx -> {
                            LocationType type = parseType(ctx.getArgument("type", String.class));
                            return type == null ? SINGLE_SUCCESS : removeAt(type, aimedBlock());
                        })
                        .then(argument("x", IntegerArgumentType.integer())
                                .then(argument("y", IntegerArgumentType.integer())
                                        .then(argument("z", IntegerArgumentType.integer()).executes(ctx -> {
                                            LocationType type = parseType(ctx.getArgument("type", String.class));
                                            if (type == null) {
                                                return SINGLE_SUCCESS;
                                            }
                                            return removeAt(type, new BlockPos(
                                                    IntegerArgumentType.getInteger(ctx, "x"),
                                                    IntegerArgumentType.getInteger(ctx, "y"),
                                                    IntegerArgumentType.getInteger(ctx, "z")));
                                        }))))));

        builder.then(literal("list").executes(ctx -> {
            showList();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("clear")
                .executes(ctx -> {
                    AutoBrewRepository repo = AutoBrewRepository.getInstance();
                    int total = repo.totalCount();
                    boolean wasBinding = selector.isActive();
                    repo.clearAll();
                    if (total == 0) {
                        warn("Точек не было, очищать нечего");
                    } else {
                        ok("Удалено точек: " + Chat.V + total);
                    }
                    if (wasBinding) {
                        Chat.hint("Выделение в режиме привязки тоже сброшено");
                    }
                    return SINGLE_SUCCESS;
                })
                .then(argument("type", AnyStringArgument.create())
                        .suggests(this::suggestTypes)
                        .executes(ctx -> {
                            LocationType type = parseType(ctx.getArgument("type", String.class));
                            if (type == null) {
                                return SINGLE_SUCCESS;
                            }
                            AutoBrewRepository repo = AutoBrewRepository.getInstance();
                            int count = repo.getList(type).size();
                            repo.clearLocations(type);
                            if (count == 0) {
                                warn(Chat.V + type.getDisplayName() + Chat.W + " — точек не было");
                            } else {
                                ok("Удалено " + Chat.V + type.getDisplayName() + Chat.G + ": " + Chat.V + count);
                            }
                            return SINGLE_SUCCESS;
                        })));
    }

    private java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestTypes(
            com.mojang.brigadier.context.CommandContext<CommandSource> ctx,
            com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        for (LocationType type : LocationType.values()) {
            builder.suggest(type.getKey());
        }
        return builder.buildFuture();
    }

    private int toggle(boolean enable) {
        AutoBrewing module = module();
        if (module == null) {
            err("Модуль AutoBrewing не найден");
            return SINGLE_SUCCESS;
        }
        module.setState(enable);
        return SINGLE_SUCCESS;
    }

    private LocationType parseType(String raw) {
        LocationType type = LocationType.fromKey(raw);
        if (type == null) {
            err("Неизвестный тип " + Chat.V + raw);
            info("Доступно: " + Chat.V + "chest" + Chat.T + " (обычный сундук), "
                    + Chat.V + "output" + Chat.T + " (только под выгрузку), "
                    + Chat.V + "brewing_stand" + Chat.T + ", " + Chat.V + "water_source");
        }
        return type;
    }

    private int removeDetected() {
        BlockPos pos = aimedBlock();
        if (pos == null) {
            return SINGLE_SUCCESS;
        }

        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        for (LocationType type : LocationType.values()) {
            if (repo.getList(type).contains(pos)) {
                return removeAt(type, pos);
            }
        }

        err("Блок " + Chat.V + plain(pos) + Chat.E + " не привязан");
        return SINGLE_SUCCESS;
    }

    private int addAt(LocationType type, BlockPos pos) {
        if (pos == null) {
            return SINGLE_SUCCESS;
        }

        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        int before = repo.getList(type).size();

        if (repo.addLocation(type, pos, mc.world)) {
            int added = repo.getList(type).size() - before;
            String pair = added > 1 ? Chat.M + " + парная половина" : "";
            ok(Chat.V + type.getDisplayName() + Chat.G + " привязана " + coords(pos) + pair);
        } else {
            warn(Chat.V + type.getDisplayName() + Chat.W + " уже была на " + Chat.V + plain(pos));
        }
        return SINGLE_SUCCESS;
    }

    private int removeAt(LocationType type, BlockPos pos) {
        if (pos == null) {
            return SINGLE_SUCCESS;
        }

        if (AutoBrewRepository.getInstance().removeLocation(type, pos)) {
            ok(Chat.V + type.getDisplayName() + Chat.G + " удалена " + coords(pos));
        } else {
            err("Точка " + Chat.V + plain(pos) + Chat.E + " не найдена");
        }
        return SINGLE_SUCCESS;
    }

    private BlockPos aimedBlock() {
        if (mc.world == null || mc.player == null) {
            return null;
        }
        if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) {
            return ((BlockHitResult) mc.crosshairTarget).getBlockPos();
        }
        err("Наведите прицел на блок");
        return null;
    }

    private BlockPos resolveFor(LocationType type) {
        if (type != LocationType.WATER_SOURCE) {
            return aimedBlock();
        }

        BlockPos water = BlockInteractionHelper.raycastWater(6.0);
        if (water != null) {
            return water;
        }

        if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) {
            BlockPos hit = ((BlockHitResult) mc.crosshairTarget).getBlockPos();
            if (BlockInteractionHelper.isWaterSource(hit)) {
                return hit;
            }
            if (BlockInteractionHelper.isWaterSource(hit.up())) {
                return hit.up();
            }
        }

        err("Вода не найдена в прицеле");
        info("Вода не выделяется как блок, подойдите ближе и смотрите прямо в неё");
        return null;
    }

    private void showStatus() {
        AutoBrewing module = module();
        if (module == null) {
            err("Модуль AutoBrewing не найден");
            return;
        }

        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        info("Состояние " + Chat.M + "(" + Chat.V + module.statusLine() + Chat.M + ")");

        List<String> missing = repo.describeMissing();
        if (missing.isEmpty()) {
            send(Chat.muted(" - "), Chat.text("точки: "), Chat.okT("все привязаны"));
        } else {
            send(Chat.muted(" - "), Chat.text("не хватает: "), Chat.errT(String.join(", ", missing)));
        }

        if (selector.isActive()) {
            selector.status();
        }
    }

    private void showList() {
        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        int total = repo.totalCount();

        if (total == 0) {
            warn("Список точек варки пуст");
            info("Наведитесь на блок и введите " + Chat.A + prefix() + "autobrew add");
            return;
        }

        info("Точки варки " + Chat.M + "(" + Chat.V + total + Chat.M + ")");

        for (LocationType type : LocationType.values()) {
            List<BlockPos> list = repo.getList(type);
            if (list.isEmpty()) {
                continue;
            }

            send(Chat.muted(" "), Chat.accent(type.getDisplayName()),
                    Chat.muted(" ("), Chat.value(String.valueOf(list.size())), Chat.muted(")"));

            for (BlockPos pos : list) {
                send(
                        Chat.muted("   - "),
                        Chat.value(plain(pos)),
                        Chat.muted(" "),
                        Chat.run("[x]", prefix() + "autobrew remove " + type.getKey() + " " + plain(pos), "Удалить точку")
                );
            }
        }
    }

    private void showHelp() {
        String p = prefix();
        AutoBrewRepository repo = AutoBrewRepository.getInstance();
        AutoBrewing module = module();

        Chat.header("Авто-варка");
        Chat.row("Модуль", module == null ? "не найден" : (module.isState() ? "работает" : "выключен"));
        Chat.row("Точек привязано", String.valueOf(repo.totalCount()));

        List<String> missing = repo.describeMissing();
        if (missing.isEmpty()) {
            send(Chat.muted(" · "), Chat.text("Точки: "), Chat.okT("все привязаны"));
        } else {
            send(Chat.muted(" · "), Chat.text("Не привязано: "), Chat.errT(String.join(", ", missing)));
        }

        if (selector.isActive()) {
            send(
                    Chat.muted(" · "),
                    Chat.text("Режим привязки: "),
                    Chat.okT("активен"),
                    Chat.muted("  "),
                    Chat.run("[Сохранить]", p + "autobrew save", "Сохранить выделенные блоки"),
                    Chat.muted(" "),
                    Chat.run("[Отмена]", p + "autobrew cancel", "Сбросить выделение"));
        } else {
            send(
                    Chat.muted(" · "),
                    Chat.text("Привязать блоки: "),
                    Chat.run("[Начать выделение]", p + "autobrew add", "Кликай ПКМ по блокам"));
        }

        send(
                Chat.muted(" · "),
                Chat.run("[Список точек]", p + "autobrew list", "Показать все точки"),
                Chat.muted("  "),
                Chat.run(module != null && module.isState() ? "[Стоп]" : "[Старт]",
                        p + "autobrew " + (module != null && module.isState() ? "stop" : "start"),
                        "Переключить варку"));

        Chat.hint("Полный синтаксис: " + p + "help autobrew");
    }

    private String prefix() {
        CommandManager manager = CommandManager.getInstance();
        return manager != null ? manager.getPrefix() : ".";
    }

    private String plain(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private String coords(BlockPos pos) {
        return Chat.M + "(" + Chat.V + plain(pos) + Chat.M + ")";
    }
}
