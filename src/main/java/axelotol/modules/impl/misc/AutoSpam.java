package axelotol.modules.impl.misc;

import net.minecraft.client.MinecraftClient;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.config.impl.ConfigPath;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Random;

@FunctionRegister(name = "AutoSpam", category = ModuleCategory.MISC, description = "Автоматическая отправка сообщений в чат из файла")
public final class AutoSpam extends ModuleStructure {
    private final SliderSettings delay = new SliderSettings("Задержка (сек)", "Задержка между отправкой сообщений в секундах")
            .range(1, 120).setValue(5);
    private final BooleanSetting bypass = new BooleanSetting("Обход", "Добавляет случайные символы в конце для обхода анти-спама")
            .setValue(true);
    private final ButtonSetting openFolder = new ButtonSetting("Файл спама", "Открывает проводник с папкой текста для спама")
            .setButtonName("Открыть")
            .setRunnable(() -> {
                File file = getSpamFile();
                if (file != null) {
                    net.minecraft.util.Util.getOperatingSystem().open(file.getParentFile());
                }
            });

    private long lastSendTime;
    private int currentLineIndex = 0;
    private final Random random = new Random();
    private static final String BYPASS_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz";
    private static final String DEFAULT_TEXT =
            "# =========================================================================\n" +
            "# Файл настроек текста для модуля AutoSpam (axelotol)\n" +
            "# =========================================================================\n" +
            "# ОПИСАНИЕ:\n" +
            "# Этот файл содержит список сообщений, которые модуль AutoSpam будет\n" +
            "# автоматически по очереди отправлять в игровой чат или как команды.\n" +
            "#\n" +
            "# КАК ЭТО РАБОТАЕТ:\n" +
            "# 1. Каждая непустая строка (которая не начинается с символа # или //)\n" +
            "#    считается отдельным сообщением.\n" +
            "# 2. Сообщения отправляются по очереди (сверху вниз) с задержкой,\n" +
            "#    указанной в настройке \"Задержка (сек)\" в меню клиента.\n" +
            "# 3. После отправки последней строки список начинается сначала.\n" +
            "# 4. Если строка начинается с символа '/', она будет выполнена как команда.\n" +
            "# 5. Если в клиенте включена настройка \"Обход\", к каждому сообщению в конце\n" +
            "#    через пробел автоматически добавляются 10 случайных цифр и букв\n" +
            "#    (например: \"ww123rov 5934695609\") для обхода анти-спама на серверах.\n" +
            "#\n" +
            "# КАК ДОБАВЛЯТЬ И ИЗМЕНЯТЬ СООБЩЕНИЯ:\n" +
            "# Просто напишите нужный текст или команды ниже на новых строках.\n" +
            "# Строки, начинающиеся с символов # или //, игнорируются модулем.\n" +
            "# =========================================================================\n" +
            "!Надоели читеры? Пора дать им отпор!Заходите на наш сайт axelotol-recode,me регистрируйте аккаунт и следите за соцсетями, чтобы не пропустить выход клиента! Будет конкурс на 500 рублей. Так-же клиент на 1.21.11. Не нашли сайт? пиши в дс или тг ww123rov";

    public AutoSpam() {
        settings(delay, bypass, openFolder);
    }

    @Override
    public void activate() {
        lastSendTime = 0L;
    }

    @Override
    public void deactivate() {
        lastSendTime = 0L;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.player.networkHandler == null) {
            return;
        }

        long interval = delay.getInt() * 1000L;
        if (System.currentTimeMillis() - lastSendTime < interval && lastSendTime != 0L) {
            return;
        }

        File targetFile = getSpamFile();
        if (targetFile == null) {
            return;
        }

        try {
            List<String> lines = Files.readAllLines(targetFile.toPath(), StandardCharsets.UTF_8);
            lines.removeIf(line -> line.trim().isEmpty() || line.trim().startsWith("#") || line.trim().startsWith("//"));
            if (lines.isEmpty()) {
                return;
            }

            if (currentLineIndex >= lines.size() || currentLineIndex < 0) {
                currentLineIndex = 0;
            }

            String message = lines.get(currentLineIndex++).trim();
            if (bypass.isValue()) {
                int bypassLen = 5;
                StringBuilder sb = new StringBuilder(bypassLen);
                for (int i = 0; i < bypassLen; i++) {
                    sb.append(BYPASS_CHARS.charAt(random.nextInt(BYPASS_CHARS.length())));
                }
                if (message.length() + 1 + bypassLen > 256) {
                    message = message.substring(0, 256 - 1 - bypassLen).trim();
                }
                message = message + " " + sb.toString();
            }

            if (message.length() > 256) {
                message = message.substring(0, 256);
            }

            if (message.startsWith("/")) {
                String cmd = message.substring(1);
                if (cmd.length() > 256) {
                    cmd = cmd.substring(0, 256);
                }
                mc.player.networkHandler.sendChatCommand(cmd);
            } else {
                mc.player.networkHandler.sendChatMessage(message);
            }

            lastSendTime = System.currentTimeMillis();
        } catch (Exception ignored) {
        }
    }

    private File getSpamFile() {
        try {
            File targetFile = new File(ConfigPath.getRootDirectory().toFile(), "autospam.txt");
            if (targetFile.exists()) {
                String content = Files.readString(targetFile.toPath(), StandardCharsets.UTF_8);
                if (!content.contains("# ОПИСАНИЕ")) {
                    try (PrintWriter writer = new PrintWriter(new FileWriter(targetFile, StandardCharsets.UTF_8))) {
                        writer.println(DEFAULT_TEXT);
                    }
                }
                return targetFile;
            }

            MinecraftClient mcInstance = MinecraftClient.getInstance();
            if (mcInstance != null && mcInstance.runDirectory != null) {
                File altFile = new File(mcInstance.runDirectory, "autospam.txt");
                if (altFile.exists()) {
                    String content = Files.readString(altFile.toPath(), StandardCharsets.UTF_8);
                    if (!content.contains("# ОПИСАНИЕ")) {
                        try (PrintWriter writer = new PrintWriter(new FileWriter(altFile, StandardCharsets.UTF_8))) {
                            writer.println(DEFAULT_TEXT);
                        }
                    }
                    return altFile;
                }
            }

            File parent = targetFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            try (PrintWriter writer = new PrintWriter(new FileWriter(targetFile, StandardCharsets.UTF_8))) {
                writer.println(DEFAULT_TEXT);
            }
            return targetFile;
        } catch (Exception ignored) {
            return null;
        }
    }
}
