package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.text.Text;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.util.auction.AuctionUtils;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.IOException;

@CommandRegister(
        name = "guidump",
        description = "Записать содержимое GUI в файл",
        aliases = {"dumpgui", "ahdump"},
        category = axelotol.cmd.CommandCategory.UTIL,
        usage = {"guidump", "guidump stop"}
)
public class GuiDumpCommand extends Command {

    private enum DumpMode {
        OFF, NEXT, AUTO
    }

    private static DumpMode mode = DumpMode.OFF;
    private static Screen lastScreen = null;
    private static long screenOpenTime = 0;
    private static boolean loggedThisScreen = false;

    public GuiDumpCommand() {
        super();
        axelotol.events.api.EventManager.register(this);
    }

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            if (mc.currentScreen instanceof HandledScreen<?> screen) {
                dumpScreen(screen);
            } else {
                mode = DumpMode.NEXT;
                lastScreen = mc.currentScreen;
                loggedThisScreen = false;
                ok("Ожидание открытия GUI... Откройте нужное меню.");
            }
            return SINGLE_SUCCESS;
        });

        builder.then(literal("next").executes(ctx -> {
            mode = DumpMode.NEXT;
            lastScreen = mc.currentScreen;
            loggedThisScreen = false;
            ok("Ожидание открытия GUI... Откройте нужное меню.");
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("auto").executes(ctx -> {
            if (mode == DumpMode.AUTO) {
                mode = DumpMode.OFF;
                ok("Автоматическое отслеживание GUI выключено.");
            } else {
                mode = DumpMode.AUTO;
                lastScreen = mc.currentScreen;
                loggedThisScreen = false;
                ok("Автоматическое отслеживание GUI включено. Все открываемые GUI будут записываться в guidump.txt.");
            }
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("off").executes(ctx -> {
            mode = DumpMode.OFF;
            ok("Отслеживание GUI выключено.");
            return SINGLE_SUCCESS;
        }));
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mode == DumpMode.OFF) return;

        Screen current = mc.currentScreen;
        if (current != lastScreen) {
            lastScreen = current;
            screenOpenTime = System.currentTimeMillis();
            loggedThisScreen = false;
        }

        if (current instanceof HandledScreen<?> screen) {
            if (!loggedThisScreen && System.currentTimeMillis() - screenOpenTime > 350) {
                dumpScreen(screen);
                loggedThisScreen = true;
                if (mode == DumpMode.NEXT) {
                    mode = DumpMode.OFF;
                }
            }
        }
    }

    private void dumpScreen(HandledScreen<?> screen) {
        File file = new File(mc.runDirectory, "guidump.txt");
        boolean append = (mode == DumpMode.AUTO);
        try (PrintWriter writer = new PrintWriter(new FileWriter(file, append))) {
            writer.println("=== GUI DUMP ===");
            writer.println("Screen Title: " + screen.getTitle().getString());
            writer.println("Screen Class: " + screen.getClass().getName());
            writer.println("Handler Class: " + screen.getScreenHandler().getClass().getName());
            writer.println("Total Slots: " + screen.getScreenHandler().slots.size());
            writer.println();

            for (Slot slot : screen.getScreenHandler().slots) {
                ItemStack stack = slot.getStack();
                writer.println("Slot ID: " + slot.id + " (Index: " + slot.getIndex() + ")");
                if (stack.isEmpty()) {
                    writer.println("  [EMPTY]");
                } else {
                    String itemId = Registries.ITEM.getId(stack.getItem()).toString();
                    String displayName = stack.getName().getString();
                    int count = stack.getCount();
                    long parsedPrice = AuctionUtils.getPrice(stack);

                    writer.println("  Item ID: " + itemId);
                    writer.println("  Name: " + displayName);
                    writer.println("  Count: " + count);
                    writer.println("  Parsed Auction Price: " + parsedPrice);

                    var lore = stack.get(DataComponentTypes.LORE);
                    if (lore != null && !lore.lines().isEmpty()) {
                        writer.println("  Lore:");
                        for (Text line : lore.lines()) {
                            writer.println("    - " + line.getString());
                        }
                    }

                    var components = stack.getComponents();
                    if (components != null) {
                        writer.println("  Components: " + components.toString());
                    }
                }
                writer.println("----------------------------------------");
            }
            writer.println("=== END DUMP ===");
            writer.println();
            ok("GUI успешно сохранен в файл: " + file.getAbsolutePath());
        } catch (IOException e) {
            err("Ошибка при сохранении GUI: " + e.getMessage());
        }
    }
}
