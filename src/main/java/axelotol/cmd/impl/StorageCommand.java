package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandCategory;
import axelotol.cmd.CommandRegister;
import axelotol.util.config.storage.LayoutMigrator;
import axelotol.util.config.storage.AxelotolPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

@CommandRegister(
        name = "storage",
        description = "Структура файлов клиента: пути, размеры, обслуживание",
        aliases = {"files", "paths"},
        category = CommandCategory.CONFIG,
        usage = {
                "storage",
                "storage tree",
                "storage open [root|configs|profiles|data|scripts]",
                "storage migrate",
                "storage clean"
        },
        examples = {
                "storage tree",
                "storage open configs"
        }
)
public final class StorageCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            showOverview();
            return SINGLE_SUCCESS;
        });

        builder.then(literal("tree").executes(ctx -> {
            showTree();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("open")
                .executes(ctx -> open(AxelotolPaths.root()))
                .then(literal("root").executes(ctx -> open(AxelotolPaths.root())))
                .then(literal("configs").executes(ctx -> open(AxelotolPaths.configs())))
                .then(literal("profiles").executes(ctx -> open(AxelotolPaths.profiles())))
                .then(literal("data").executes(ctx -> open(AxelotolPaths.data())))
                .then(literal("scripts").executes(ctx -> open(AxelotolPaths.scripts()))));

        builder.then(literal("migrate").executes(ctx -> {
            List<String> report = LayoutMigrator.runForced();
            if (report.isEmpty()) {
                ok("Структура уже в порядке — переносить нечего");
            } else {
                Chat.header("Перенесено", report.size());
                for (String line : report) {
                    Chat.bullet(line);
                }
            }
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("clean").executes(ctx -> {
            cleanTemporaryFiles();
            return SINGLE_SUCCESS;
        }));
    }

    private void showOverview() {
        Chat.header("Хранилище клиента");
        Chat.row("Версия структуры", LayoutMigrator.layoutVersion() + " / " + LayoutMigrator.targetVersion());
        Chat.row("Корень", AxelotolPaths.root().toString());
        Chat.hint("Дерево: " + Chat.prefixString() + "storage tree");
        Chat.hint("Открыть папку: " + Chat.prefixString() + "storage open");
    }

    private void showTree() {
        Chat.header("Структура каталогов");
        entry("configs", AxelotolPaths.configs(), "активный конфиг модулей");
        entry("configs/profiles", AxelotolPaths.profiles(), "именованные профили");
        entry("data", AxelotolPaths.data(), "друзья, точки, макросы, HUD");
        entry("scripts", AxelotolPaths.scripts(), "JS-скрипты");
        entry("scripts/docs", AxelotolPaths.scriptDocs(), "документация API");
        entry("scripts/examples", AxelotolPaths.scriptExamples(), "готовые примеры");
        entry("scripts/storage", AxelotolPaths.scriptStorage(), "данные скриптов");
        entry("media", AxelotolPaths.media(), "обложки и медиа");
        entry("cache", AxelotolPaths.cache(), "кеш");
        entry("backups", AxelotolPaths.backups(), "резервные копии");
    }

    private void entry(String label, Path path, String description) {
        boolean exists = Files.isDirectory(path);
        long files = countFiles(path);
        long bytes = directorySize(path);
        send(
                Chat.muted(" - "),
                exists ? Chat.accent(label) : Chat.muted(label),
                Chat.muted("  "),
                Chat.value(files + " ф."),
                Chat.muted("  "),
                Chat.value(formatSize(bytes)),
                Chat.muted("  — "),
                Chat.text(description)
        );
    }

    private int open(Path directory) {
        if (AxelotolPaths.open(directory)) {
            ok("Открыто: " + Chat.V + AxelotolPaths.describe(directory));
        } else {
            err("Не удалось открыть: " + Chat.M + AxelotolPaths.describe(directory));
            Chat.row("Путь", directory.toString());
        }
        return SINGLE_SUCCESS;
    }

    private void cleanTemporaryFiles() {
        int removed = 0;
        long freed = 0;
        try (Stream<Path> stream = Files.walk(AxelotolPaths.root())) {
            List<Path> candidates = stream.filter(Files::isRegularFile).filter(path -> {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                return name.endsWith(".tmp") || name.endsWith(".cloudtmp")
                        || name.endsWith(".old") || name.endsWith(".broken");
            }).toList();
            for (Path candidate : candidates) {
                long size = 0;
                try {
                    size = Files.size(candidate);
                    Files.delete(candidate);
                    removed++;
                    freed += size;
                } catch (IOException ignored) {
                }
            }
        } catch (IOException exception) {
            err("Обход каталога не удался: " + Chat.M + exception.getMessage());
            return;
        }
        if (removed == 0) {
            ok("Мусорных файлов не найдено");
        } else {
            ok("Удалено файлов: " + Chat.V + removed + Chat.G + ", освобождено " + Chat.V + formatSize(freed));
        }
    }

    private static long countFiles(Path directory) {
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile).count();
        } catch (IOException ignored) {
            return 0;
        }
    }

    private static long directorySize(Path directory) {
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            return stream.filter(Files::isRegularFile).mapToLong(path -> {
                try {
                    return Files.size(path);
                } catch (IOException ignored) {
                    return 0L;
                }
            }).sum();
        } catch (IOException ignored) {
            return 0;
        }
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " Б";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f КБ", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f МБ", bytes / (1024.0 * 1024.0));
        }
        return String.format(Locale.ROOT, "%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}
